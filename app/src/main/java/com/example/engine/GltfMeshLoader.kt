package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.MeshSlotCatalog
import com.example.data.ParsedMeshGeometry
import com.example.data.Vec3
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Pure-Kotlin GLB / glTF 2.0 loader with automatic pivot centering, bounding-box normalization,
 * smooth normal generation when normals are omitted, and safe non-indexed FloatBuffer output
 * (supports meshes > 65,535 vertices cleanly on OpenGL ES 2.0).
 *
 * Also provides memory-safe streaming `.zip` archive inspection & extraction (ignoring folders,
 * `__MACOSX`, and hidden dotfiles starting with `.`) for bulk BodyParts3D / CT mesh packs.
 */
class GpuCustomMesh(
    val vertexBuffer: FloatBuffer,
    val normalBuffer: FloatBuffer,
    val uvBuffer: FloatBuffer,
    val vertexCount: Int
) {
    companion object {
        fun fromParsed(g: ParsedMeshGeometry): GpuCustomMesh {
            val vb = ByteBuffer.allocateDirect(g.positions.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            vb.put(g.positions); vb.position(0)
            val nb = ByteBuffer.allocateDirect(g.normals.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            nb.put(g.normals); nb.position(0)
            val ub = ByteBuffer.allocateDirect(g.uvs.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            ub.put(g.uvs); ub.position(0)
            return GpuCustomMesh(vb, nb, ub, g.vertexCount)
        }
    }
}

data class LoadMeshResult(
    val id: String,
    val fileName: String,
    val sourceUri: String,
    val geometry: ParsedMeshGeometry,
    val autoMatchedSlotId: String?
)

object GltfMeshLoader {
    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_BIN = 0x004E4942  // "BIN\0"
    private const val MAX_ENTRY_BYTES = 64 * 1024 * 1024 // 64 MB safety cap per mesh entry

    fun queryDisplayName(context: Context, uri: Uri): String? {
        return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }

    fun isZipArchive(context: Context, uri: Uri, displayName: String? = null): Boolean {
        val name = (displayName ?: queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "").lowercase()
        if (name.endsWith(".zip")) return true
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val header = ByteArray(4)
                val read = stream.read(header)
                read >= 4 &&
                    header[0] == 0x50.toByte() && // 'P'
                    header[1] == 0x4B.toByte() && // 'K'
                    (header[2] == 0x03.toByte() || header[2] == 0x05.toByte() || header[2] == 0x07.toByte())
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * Checks whether a ZIP entry path should be extracted as a mesh asset.
     * Ignores directories, `__MACOSX`, hidden dotfiles starting with `.`, and non-GLB/glTF files.
     */
    fun extractCleanMeshFileName(entry: ZipEntry): String? {
        if (entry.isDirectory) return null
        val normalized = entry.name.replace('\\', '/').trim('/')
        if (normalized.isEmpty()) return null
        val segments = normalized.split('/')
        if (segments.any { it.equals("__MACOSX", ignoreCase = true) || it.startsWith(".") }) {
            return null
        }
        val baseName = segments.last()
        if (baseName.startsWith(".")) return null
        val lower = baseName.lowercase()
        if (!lower.endsWith(".glb") && !lower.endsWith(".gltf")) return null
        return baseName
    }

    /**
     * Lightweight first pass over a `.zip` archive to count valid `.glb` / `.gltf` entries
     * without allocating mesh ByteArrays in memory.
     */
    fun countZipMeshEntries(context: Context, uri: Uri): Result<Int> = runCatching {
        var count = 0
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw, 16 * 1024)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (extractCleanMeshFileName(entry) != null) {
                        count++
                    }
                    zis.closeEntry()
                }
            }
        } ?: error("Unable to open selected .zip archive.")
        count
    }

    /**
     * Streams valid `.glb` / `.gltf` entries from a `.zip` archive one at a time, invoking
     * [onMeshEntry] with the clean base filename and raw bytes so each entry can be parsed
     * and garbage-collected immediately without exhausting mobile memory.
     */
    suspend fun streamZipMeshEntries(
        context: Context,
        uri: Uri,
        onMeshEntry: suspend (cleanFileName: String, bytes: ByteArray) -> Unit
    ): Result<Unit> = runCatching {
        val copyBuffer = ByteArray(16 * 1024)
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(BufferedInputStream(raw, 16 * 1024)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val cleanName = extractCleanMeshFileName(entry)
                    if (cleanName != null) {
                        val out = ByteArrayOutputStream()
                        var totalRead = 0
                        var exceeded = false
                        while (true) {
                            val n = zis.read(copyBuffer)
                            if (n <= 0) break
                            totalRead += n
                            if (totalRead > MAX_ENTRY_BYTES) {
                                exceeded = true
                                break
                            }
                            out.write(copyBuffer, 0, n)
                        }
                        zis.closeEntry()
                        if (!exceeded && totalRead > 0) {
                            onMeshEntry(cleanName, out.toByteArray())
                        }
                    } else {
                        zis.closeEntry()
                    }
                }
            }
        } ?: error("Unable to read selected .zip archive.")
    }

    fun loadFromUri(context: Context, uri: Uri): Result<LoadMeshResult> =
        loadFromUriWithBytes(context, uri).map { it.first }

    fun loadFromUriWithBytes(context: Context, uri: Uri): Result<Pair<LoadMeshResult, ByteArray>> = runCatching {
        val fileName = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "model.glb"
        val cleanName = fileName.replace('\\', '/').substringAfterLast('/').ifBlank { "model.glb" }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("Unable to read selected file.")
        val parsed = loadFromBytes(cleanName, uri.toString(), bytes.copyOf()).getOrThrow()
        parsed to bytes
    }

    fun loadFromBytes(
        fileName: String,
        sourceUri: String,
        bytes: ByteArray,
        overrideId: String? = null
    ): Result<LoadMeshResult> = runCatching {
        if (bytes.size < 12) error("$fileName is too small to be a valid GLB or glTF asset.")

        val safeBytes = bytes.copyOf()
        val rawGeometry = if (isGlb(safeBytes)) {
            parseGlb(safeBytes)
        } else {
            parseGltfJson(String(safeBytes, Charsets.UTF_8), null)
        }

        // CRITICAL: Do NOT center or rescale meshes individually here.
        // BodyParts3D / CT packs already share one global coordinate space.
        // We only weld coincident seam vertices and compute silky smooth area-weighted normals.
        val smoothed = weldAndComputeSmoothNormals(rawGeometry)
        val matched = MeshSlotCatalog.matchSlot(fileName, smoothed.nodeNames)
        LoadMeshResult(
            id = overrideId ?: UUID.randomUUID().toString(),
            fileName = fileName,
            sourceUri = sourceUri,
            geometry = smoothed,
            autoMatchedSlotId = matched?.id
        )
    }

    private fun isGlb(bytes: ByteArray): Boolean {
        val magic = ByteBuffer.wrap(bytes, 0, 4).order(ByteOrder.LITTLE_ENDIAN).int
        return magic == GLB_MAGIC
    }

    private fun parseGlb(bytes: ByteArray): ParsedMeshGeometry {
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.int // magic
        val version = buf.int
        if (version != 2) error("Only glTF 2.0 binary (.glb) files are supported (found v$version).")
        val totalLen = buf.int.coerceAtMost(bytes.size)

        var jsonText: String? = null
        var binChunk: ByteArray? = null
        var offset = 12
        while (offset + 8 <= totalLen) {
            buf.position(offset)
            val chunkLen = buf.int
            val chunkType = buf.int
            val dataStart = offset + 8
            if (dataStart + chunkLen > bytes.size) break
            when (chunkType) {
                CHUNK_JSON -> jsonText = String(bytes, dataStart, chunkLen, Charsets.UTF_8).trimEnd('\u0000', ' ')
                CHUNK_BIN -> binChunk = bytes.copyOfRange(dataStart, dataStart + chunkLen)
            }
            offset = dataStart + chunkLen
        }
        val json = jsonText ?: error("Missing JSON chunk inside .glb file.")
        return parseGltfJson(json, binChunk)
    }

    private fun parseGltfJson(jsonString: String, embeddedBin: ByteArray?): ParsedMeshGeometry {
        val root = JSONObject(jsonString)
        val buffers = ArrayList<ByteArray>()
        val buffersArr = root.optJSONArray("buffers")
        if (buffersArr != null) {
            for (i in 0 until buffersArr.length()) {
                val bObj = buffersArr.getJSONObject(i)
                val uri = bObj.optString("uri", "")
                when {
                    uri.startsWith("data:") -> {
                        val b64 = uri.substringAfter("base64,", "")
                        buffers.add(Base64.decode(b64, Base64.DEFAULT))
                    }
                    uri.isEmpty() && embeddedBin != null -> buffers.add(embeddedBin)
                    else -> error("External .bin buffer references are not supported in self-contained upload; please export as .glb or embedded .gltf.")
                }
            }
        } else if (embeddedBin != null) {
            buffers.add(embeddedBin)
        }

        val bufferViews = root.optJSONArray("bufferViews") ?: JSONArray()
        val accessors = root.optJSONArray("accessors") ?: JSONArray()
        val meshes = root.optJSONArray("meshes") ?: error("glTF contains no meshes.")

        val nodeNames = ArrayList<String>()
        root.optJSONArray("nodes")?.let { nodes ->
            for (i in 0 until nodes.length()) {
                val name = nodes.getJSONObject(i).optString("name", "")
                if (name.isNotBlank()) nodeNames.add(name)
            }
        }

        val outPos = ArrayList<Float>()
        val outNorm = ArrayList<Float>()
        val outUv = ArrayList<Float>()

        for (mIdx in 0 until meshes.length()) {
            val meshObj = meshes.getJSONObject(mIdx)
            val mName = meshObj.optString("name", "")
            if (mName.isNotBlank()) nodeNames.add(mName)

            val primitives = meshObj.optJSONArray("primitives") ?: continue
            for (pIdx in 0 until primitives.length()) {
                val prim = primitives.getJSONObject(pIdx)
                val mode = prim.optInt("mode", 4)
                if (mode != 4) continue // TRIANGLES only
                val attrs = prim.optJSONObject("attributes") ?: continue
                val posAccIdx = attrs.optInt("POSITION", -1)
                if (posAccIdx < 0) continue

                val positions = readFloatVecAccessor(accessors.getJSONObject(posAccIdx), bufferViews, buffers, 3)
                val normAccIdx = attrs.optInt("NORMAL", -1)
                val normals = if (normAccIdx >= 0) {
                    readFloatVecAccessor(accessors.getJSONObject(normAccIdx), bufferViews, buffers, 3)
                } else null
                val uvAccIdx = attrs.optInt("TEXCOORD_0", -1)
                val uvs = if (uvAccIdx >= 0) {
                    readFloatVecAccessor(accessors.getJSONObject(uvAccIdx), bufferViews, buffers, 2)
                } else null

                val vertCount = positions.size / 3
                val indicesArr = if (prim.has("indices")) {
                    readIndicesAccessor(accessors.getJSONObject(prim.getInt("indices")), bufferViews, buffers)
                } else {
                    IntArray(vertCount) { it }
                }

                // Append expanded triangles so we support arbitrary index sizes cleanly on GLES 2.0
                var i = 0
                while (i + 2 < indicesArr.size) {
                    val i0 = indicesArr[i].coerceIn(0, vertCount - 1)
                    val i1 = indicesArr[i + 1].coerceIn(0, vertCount - 1)
                    val i2 = indicesArr[i + 2].coerceIn(0, vertCount - 1)

                    val p0 = Vec3(positions[i0 * 3], positions[i0 * 3 + 1], positions[i0 * 3 + 2])
                    val p1 = Vec3(positions[i1 * 3], positions[i1 * 3 + 1], positions[i1 * 3 + 2])
                    val p2 = Vec3(positions[i2 * 3], positions[i2 * 3 + 1], positions[i2 * 3 + 2])
                    val faceNormal = (p1 - p0).cross(p2 - p0).normalized()

                    val tri = intArrayOf(i0, i1, i2)
                    for (vi in tri) {
                        outPos.add(positions[vi * 3])
                        outPos.add(positions[vi * 3 + 1])
                        outPos.add(positions[vi * 3 + 2])
                        if (normals != null && vi * 3 + 2 < normals.size) {
                            outNorm.add(normals[vi * 3])
                            outNorm.add(normals[vi * 3 + 1])
                            outNorm.add(normals[vi * 3 + 2])
                        } else {
                            outNorm.add(faceNormal.x)
                            outNorm.add(faceNormal.y)
                            outNorm.add(faceNormal.z)
                        }
                        if (uvs != null && vi * 2 + 1 < uvs.size) {
                            outUv.add(uvs[vi * 2])
                            outUv.add(uvs[vi * 2 + 1])
                        } else {
                            outUv.add(0.5f)
                            outUv.add(0.5f)
                        }
                    }
                    i += 3
                }
            }
        }

        if (outPos.isEmpty()) error("No triangle geometry found in uploaded asset.")
        return ParsedMeshGeometry(
            positions = outPos.toFloatArray(),
            normals = outNorm.toFloatArray(),
            uvs = outUv.toFloatArray(),
            vertexCount = outPos.size / 3,
            bboxMin = Vec3(0f, 0f, 0f),
            bboxMax = Vec3(0f, 0f, 0f),
            nodeNames = nodeNames.distinct()
        )
    }

    private fun readFloatVecAccessor(
        acc: JSONObject,
        bufferViews: JSONArray,
        buffers: List<ByteArray>,
        components: Int
    ): FloatArray {
        val bvIdx = acc.getInt("bufferView")
        val bv = bufferViews.getJSONObject(bvIdx)
        val buf = buffers[bv.getInt("buffer")]
        val bvOffset = bv.optInt("byteOffset", 0)
        val accOffset = acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")
        val stride = bv.optInt("byteStride", components * 4).coerceAtLeast(components * 4)
        val compType = acc.getInt("componentType")
        if (compType != 5126) error("Expected FLOAT accessor for vertex attributes.")

        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(count * components)
        for (i in 0 until count) {
            val base = bvOffset + accOffset + i * stride
            for (c in 0 until components) {
                out[i * components + c] = bb.getFloat(base + c * 4)
            }
        }
        return out
    }

    private fun readIndicesAccessor(
        acc: JSONObject,
        bufferViews: JSONArray,
        buffers: List<ByteArray>
    ): IntArray {
        val bv = bufferViews.getJSONObject(acc.getInt("bufferView"))
        val buf = buffers[bv.getInt("buffer")]
        val base = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val count = acc.getInt("count")
        val compType = acc.getInt("componentType")
        val bb = ByteBuffer.wrap(buf).order(ByteOrder.LITTLE_ENDIAN)
        val out = IntArray(count)
        for (i in 0 until count) {
            out[i] = when (compType) {
                5121 -> buf[base + i].toInt() and 0xFF                // UNSIGNED_BYTE
                5123 -> bb.getShort(base + i * 2).toInt() and 0xFFFF  // UNSIGNED_SHORT
                5125 -> bb.getInt(base + i * 4)                       // UNSIGNED_INT
                else -> error("Unsupported index componentType: $compType")
            }
        }
        return out
    }

    /**
     * Welds duplicate seam vertices (equivalent to Three.js mergeVertices with epsilon ~1e-4 of span),
     * strips any broken/faceted incoming normals, computes smooth area-weighted vertex normals,
     * and preserves exact raw world coordinates + accurate bounding box for global co-registration.
     */
    fun weldAndComputeSmoothNormals(raw: ParsedMeshGeometry, relativeTolerance: Float = 1e-4f): ParsedMeshGeometry {
        val pos = raw.positions
        val vertCount = raw.vertexCount
        if (vertCount < 3 || pos.size < 9) return raw

        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        var i = 0
        while (i + 2 < pos.size) {
            val x = pos[i]; val y = pos[i + 1]; val z = pos[i + 2]
            if (x < minX) minX = x; if (x > maxX) maxX = x
            if (y < minY) minY = y; if (y > maxY) maxY = y
            if (z < minZ) minZ = z; if (z > maxZ) maxZ = z
            i += 3
        }

        val maxSpan = max(maxX - minX, max(maxY - minY, maxZ - minZ)).coerceAtLeast(1e-5f)
        val eps = (maxSpan * relativeTolerance).coerceAtLeast(1e-6f)
        val invEps = 1.0f / eps

        // Spatial hash mapping quantized vertex positions -> accumulated smooth normal [nx, ny, nz]
        val normalAccum = HashMap<Long, FloatArray>(vertCount / 2)
        val vertexKeys = LongArray(vertCount)

        fun packKey(x: Float, y: Float, z: Float): Long {
            val qx = Math.round(((x - minX) * invEps).toDouble()).toLong() and 0x1FFFFFL
            val qy = Math.round(((y - minY) * invEps).toDouble()).toLong() and 0x1FFFFFL
            val qz = Math.round(((z - minZ) * invEps).toDouble()).toLong() and 0x1FFFFFL
            return (qx shl 42) or (qy shl 21) or qz
        }

        for (v in 0 until vertCount) {
            val base = v * 3
            val key = packKey(pos[base], pos[base + 1], pos[base + 2])
            vertexKeys[v] = key
            if (!normalAccum.containsKey(key)) {
                normalAccum[key] = FloatArray(3)
            }
        }

        // Accumulate unnormalized cross-product face normals (area-weighted for smooth organic shading)
        var t = 0
        while (t + 2 < vertCount) {
            val b0 = t * 3; val b1 = (t + 1) * 3; val b2 = (t + 2) * 3
            val e1x = pos[b1] - pos[b0]
            val e1y = pos[b1 + 1] - pos[b0 + 1]
            val e1z = pos[b1 + 2] - pos[b0 + 2]
            val e2x = pos[b2] - pos[b0]
            val e2y = pos[b2 + 1] - pos[b0 + 1]
            val e2z = pos[b2 + 2] - pos[b0 + 2]

            val nx = e1y * e2z - e1z * e2y
            val ny = e1z * e2x - e1x * e2z
            val nz = e1x * e2y - e1y * e2x

            val a0 = normalAccum[vertexKeys[t]]!!
            a0[0] += nx; a0[1] += ny; a0[2] += nz
            val a1 = normalAccum[vertexKeys[t + 1]]!!
            a1[0] += nx; a1[1] += ny; a1[2] += nz
            val a2 = normalAccum[vertexKeys[t + 2]]!!
            a2[0] += nx; a2[1] += ny; a2[2] += nz
            t += 3
        }

        // Normalize accumulated normals
        for (acc in normalAccum.values) {
            val len = kotlin.math.sqrt(acc[0] * acc[0] + acc[1] * acc[1] + acc[2] * acc[2])
            if (len > 1e-8f) {
                val inv = 1f / len
                acc[0] *= inv; acc[1] *= inv; acc[2] *= inv
            } else {
                acc[0] = 0f; acc[1] = 1f; acc[2] = 0f
            }
        }

        // Write silky smooth normals back to each corner vertex
        val outNormals = FloatArray(pos.size)
        for (v in 0 until vertCount) {
            val acc = normalAccum[vertexKeys[v]]!!
            val base = v * 3
            outNormals[base] = acc[0]
            outNormals[base + 1] = acc[1]
            outNormals[base + 2] = acc[2]
        }

        return raw.copy(
            normals = outNormals,
            bboxMin = Vec3(minX, minY, minZ),
            bboxMax = Vec3(maxX, maxY, maxZ)
        )
    }
}
