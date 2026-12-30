package com.example.data

import android.content.Context
import android.util.Log
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale

private const val TAG = "MeshStorage"
const val MESH_DB_NAME = "biomechanics_mesh_db"
const val MESH_SETTINGS_KEY = "mesh_config"
private const val MESH_BIN_DIR = "custom_meshes"

@Entity(tableName = "meshes")
data class PersistedMeshEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val slotId: String?,
    val kind: String, // "bone", "muscle", or "unassigned"
    val visible: Boolean,
    val localFileName: String,
    val byteLength: Long,
    val scale: Float = 1.0f,
    val offsetY: Float = 0.0f,
    val rotationYDeg: Float = 0.0f,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "settings")
data class PersistedMeshSettingsEntity(
    @PrimaryKey val key: String = MESH_SETTINGS_KEY,
    val activeMode: String = "procedural", // "procedural" or "custom"
    val coRegistered: Boolean = true,
    val globalScale: Float = 1.0f,
    val globalYOffset: Float = 0.0f,
    val flip180: Boolean = false,
    val lastSavedAt: Long = System.currentTimeMillis()
)

data class MeshBinarySaveEntry(
    val id: String,
    val fileName: String,
    val slotId: String?,
    val kind: String,
    val visible: Boolean,
    val rawBytes: ByteArray,
    val scale: Float = 1.0f,
    val offsetY: Float = 0.0f,
    val rotationYDeg: Float = 0.0f,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface MeshStorageDao {
    @Query("SELECT * FROM meshes ORDER BY updatedAt ASC")
    fun observeAllMeshes(): Flow<List<PersistedMeshEntity>>

    @Query("SELECT * FROM meshes ORDER BY updatedAt ASC")
    suspend fun getAllMeshes(): List<PersistedMeshEntity>

    @Query("SELECT * FROM meshes WHERE id = :id LIMIT 1")
    suspend fun getMeshById(id: String): PersistedMeshEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeshes(entities: List<PersistedMeshEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMesh(entity: PersistedMeshEntity)

    @Query("UPDATE meshes SET slotId = :slotId, kind = :kind, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMeshSlot(id: String, slotId: String?, kind: String, updatedAt: Long)

    @Query("UPDATE meshes SET visible = :visible, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMeshVisibility(id: String, visible: Boolean, updatedAt: Long)

    @Query("UPDATE meshes SET scale = :scale, offsetY = :offsetY, rotationYDeg = :rotationYDeg, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMeshTransform(id: String, scale: Float, offsetY: Float, rotationYDeg: Float, updatedAt: Long)

    @Query("DELETE FROM meshes WHERE id = :id")
    suspend fun deleteMeshById(id: String)

    @Query("DELETE FROM meshes")
    suspend fun deleteAllMeshes()

    @Query("SELECT * FROM settings WHERE key = :key LIMIT 1")
    suspend fun getSettings(key: String = MESH_SETTINGS_KEY): PersistedMeshSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: PersistedMeshSettingsEntity)

    @Query("DELETE FROM settings")
    suspend fun deleteAllSettings()
}

@Database(
    entities = [PersistedMeshEntity::class, PersistedMeshSettingsEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MeshStorageDatabase : RoomDatabase() {
    abstract fun meshStorageDao(): MeshStorageDao

    companion object {
        @Volatile
        private var INSTANCE: MeshStorageDatabase? = null

        fun getInstance(context: Context): MeshStorageDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MeshStorageDatabase::class.java,
                    MESH_DB_NAME
                ).build().also { INSTANCE = it }
            }
    }
}

sealed class StorageResult<out T> {
    data class Ok<T>(val value: T) : StorageResult<T>()
    data class Unavailable(val reason: String, val cause: Throwable? = null) : StorageResult<Nothing>()
}

/**
 * Device-local offline mesh cache combining Room (metadata & calibration settings)
 * with raw binary .glb/.gltf files stored directly under app-private filesDir/custom_meshes/
 * (zero Base64 bloat). All file I/O runs outside database transactions so Room stays responsive.
 */
class MeshStorageRepository(context: Context) {
    private val appContext = context.applicationContext
    private val meshDir: File = File(appContext.filesDir, MESH_BIN_DIR)
    private val db: MeshStorageDatabase? = try {
        MeshStorageDatabase.getInstance(appContext)
    } catch (e: Throwable) {
        Log.e(TAG, "Unable to open Room mesh database; falling back to session-only mode", e)
        null
    }
    private val dao: MeshStorageDao? = db?.meshStorageDao()

    private fun ensureDir(): Boolean = try {
        if (!meshDir.exists()) meshDir.mkdirs() else true
    } catch (e: Throwable) {
        Log.e(TAG, "Unable to create custom mesh cache directory", e)
        false
    }

    private fun fileFor(localFileName: String): File = File(meshDir, localFileName)

    private fun sanitizeFileToken(id: String): String =
        id.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(80)

    suspend fun getAllMeshes(): StorageResult<List<PersistedMeshEntity>> = withContext(Dispatchers.IO) {
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        try {
            StorageResult.Ok(d.getAllMeshes())
        } catch (e: Throwable) {
            Log.e(TAG, "Failed reading cached meshes", e)
            StorageResult.Unavailable(e.localizedMessage ?: "Failed reading local cache.", e)
        }
    }

    suspend fun readMeshBytes(entity: PersistedMeshEntity): ByteArray? = withContext(Dispatchers.IO) {
        try {
            val f = fileFor(entity.localFileName)
            if (!f.exists() || !f.canRead()) return@withContext null
            f.readBytes().copyOf()
        } catch (e: Throwable) {
            Log.e(TAG, "Failed reading cached mesh binary for ${entity.fileName}", e)
            null
        }
    }

    /**
     * Writes raw binary mesh bytes to private app storage FIRST (outside any DB transaction),
     * then inserts metadata rows into Room in a single self-contained transaction.
     */
    suspend fun saveMeshes(entries: List<MeshBinarySaveEntry>): StorageResult<Long> = withContext(Dispatchers.IO) {
        if (entries.isEmpty()) return@withContext StorageResult.Ok(0L)
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        if (!ensureDir()) return@withContext StorageResult.Unavailable("Unable to access device storage.")

        val entities = ArrayList<PersistedMeshEntity>(entries.size)
        val writtenFiles = ArrayList<File>(entries.size)
        try {
            for (entry in entries) {
                val safeName = "${sanitizeFileToken(entry.id)}.bin"
                val dest = fileFor(safeName)
                val copyBytes = entry.rawBytes.copyOf()
                dest.writeBytes(copyBytes)
                writtenFiles.add(dest)
                entities.add(
                    PersistedMeshEntity(
                        id = entry.id,
                        fileName = entry.fileName,
                        slotId = entry.slotId,
                        kind = entry.kind,
                        visible = entry.visible,
                        localFileName = safeName,
                        byteLength = copyBytes.size.toLong(),
                        scale = entry.scale,
                        offsetY = entry.offsetY,
                        rotationYDeg = entry.rotationYDeg,
                        updatedAt = entry.updatedAt
                    )
                )
            }
            d.upsertMeshes(entities)
            StorageResult.Ok(entities.sumOf { it.byteLength })
        } catch (e: IOException) {
            Log.e(TAG, "Storage quota or I/O failure while saving meshes", e)
            writtenFiles.forEach { runCatching { it.delete() } }
            StorageResult.Unavailable("Device storage full or unavailable.", e)
        } catch (e: Throwable) {
            Log.e(TAG, "Unexpected error while persisting meshes", e)
            writtenFiles.forEach { runCatching { it.delete() } }
            StorageResult.Unavailable(e.localizedMessage ?: "Failed saving to local cache.", e)
        }
    }

    suspend fun updateMeshSlot(id: String, slotId: String?): StorageResult<Unit> = withContext(Dispatchers.IO) {
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        try {
            d.updateMeshSlot(id, slotId, slotKindString(slotId), System.currentTimeMillis())
            StorageResult.Ok(Unit)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed updating cached slot for $id", e)
            StorageResult.Unavailable("Failed updating cached metadata.", e)
        }
    }

    suspend fun updateMeshVisibility(id: String, visible: Boolean): StorageResult<Unit> = withContext(Dispatchers.IO) {
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        try {
            d.updateMeshVisibility(id, visible, System.currentTimeMillis())
            StorageResult.Ok(Unit)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed updating cached visibility for $id", e)
            StorageResult.Unavailable("Failed updating cached visibility.", e)
        }
    }

    suspend fun updateMeshTransform(id: String, transform: ImportedMeshTransform): StorageResult<Unit> =
        withContext(Dispatchers.IO) {
            val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
            try {
                d.updateMeshTransform(
                    id = id,
                    scale = transform.scale,
                    offsetY = transform.offsetY,
                    rotationYDeg = transform.rotationYDeg,
                    updatedAt = System.currentTimeMillis()
                )
                StorageResult.Ok(Unit)
            } catch (e: Throwable) {
                Log.e(TAG, "Failed updating cached transform for $id", e)
                StorageResult.Unavailable("Failed updating cached transform.", e)
            }
        }

    suspend fun deleteMesh(id: String): StorageResult<Long> = withContext(Dispatchers.IO) {
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        try {
            val existing = d.getMeshById(id)
            d.deleteMeshById(id)
            if (existing != null) {
                runCatching { fileFor(existing.localFileName).delete() }
            }
            val remainingBytes = d.getAllMeshes().sumOf { it.byteLength }
            StorageResult.Ok(remainingBytes)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed deleting cached mesh $id", e)
            StorageResult.Unavailable("Failed removing mesh from local cache.", e)
        }
    }

    suspend fun saveSettings(
        activeMode: MeshRenderMode,
        packAlignmentMode: PackAlignmentMode,
        calibration: GlobalPackCalibration
    ): StorageResult<Unit> = withContext(Dispatchers.IO) {
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        try {
            d.upsertSettings(
                PersistedMeshSettingsEntity(
                    key = MESH_SETTINGS_KEY,
                    activeMode = if (activeMode == MeshRenderMode.CUSTOM) "custom" else "procedural",
                    coRegistered = packAlignmentMode == PackAlignmentMode.CO_REGISTERED_PACK,
                    globalScale = calibration.scale,
                    globalYOffset = calibration.offsetY,
                    flip180 = calibration.flipY180,
                    lastSavedAt = System.currentTimeMillis()
                )
            )
            StorageResult.Ok(Unit)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed saving cached mesh settings", e)
            StorageResult.Unavailable("Failed saving settings locally.", e)
        }
    }

    suspend fun getSettings(): StorageResult<PersistedMeshSettingsEntity?> = withContext(Dispatchers.IO) {
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        try {
            StorageResult.Ok(d.getSettings(MESH_SETTINGS_KEY))
        } catch (e: Throwable) {
            Log.e(TAG, "Failed reading cached mesh settings", e)
            StorageResult.Unavailable("Failed reading cached settings.", e)
        }
    }

    suspend fun clearAll(): StorageResult<Unit> = withContext(Dispatchers.IO) {
        val d = dao ?: return@withContext StorageResult.Unavailable("Local storage unavailable.")
        try {
            d.deleteAllMeshes()
            d.deleteAllSettings()
            if (meshDir.exists()) {
                meshDir.listFiles()?.forEach { runCatching { it.delete() } }
            }
            StorageResult.Ok(Unit)
        } catch (e: Throwable) {
            Log.e(TAG, "Failed clearing local mesh cache", e)
            StorageResult.Unavailable("Failed clearing local cache.", e)
        }
    }

    companion object {
        @Volatile
        private var sharedInstance: MeshStorageRepository? = null

        fun getInstance(context: Context): MeshStorageRepository =
            sharedInstance ?: synchronized(this) {
                sharedInstance ?: MeshStorageRepository(context.applicationContext).also { sharedInstance = it }
            }

        fun slotKindString(slotId: String?): String = when (slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.kind }) {
            MeshSlotKind.BONE -> "bone"
            MeshSlotKind.MUSCLE -> "muscle"
            null -> "unassigned"
        }

        fun formatCacheSizeMb(totalBytes: Long): String {
            val mb = totalBytes.coerceAtLeast(0L).toDouble() / (1024.0 * 1024.0)
            return if (mb < 0.1 && totalBytes > 0L) {
                String.format(Locale.US, "%.2f MB", mb)
            } else {
                String.format(Locale.US, "%.1f MB", mb)
            }
        }
    }
}
