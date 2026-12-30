package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.*
import com.example.data.*
import com.example.engine.GltfMeshLoader
import com.example.ui.components.BottomSheetTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import java.util.UUID

data class BiomechanicsUiState(
    val backStack: List<AppScreen> = listOf(AppScreen.Home),
    val isPlaying: Boolean = true,
    val progress: Float = 0f,
    val selectedStructureId: String? = null,
    val sheetSnap: SheetSnap = SheetSnap.BALANCED,
    val auditExpanded: Boolean = false,
    val cameraResetToken: Int = 0,
    val audit: AuditResult = computeMuscleAudit(),
    val meshManagerOpen: Boolean = false,
    val meshRenderMode: MeshRenderMode = MeshRenderMode.PROCEDURAL,
    val importedMeshes: List<ImportedMeshRecord> = emptyList(),
    val packAlignmentMode: PackAlignmentMode = PackAlignmentMode.CO_REGISTERED_PACK,
    val packCalibration: GlobalPackCalibration = GlobalPackCalibration(),
    val showAllMusclesOnHome: Boolean = false,
    val isImportingMeshes: Boolean = false,
    val importProgressCurrent: Int = 0,
    val importProgressTotal: Int = 0,
    val importSummaryBadge: String? = null,
    val importStatusMessage: String? = null,
    val isHydratingMeshes: Boolean = false,
    val hydrateProgressCurrent: Int = 0,
    val hydrateProgressTotal: Int = 0,
    val cachedMeshBytes: Long = 0L,
    val storageUnavailable: Boolean = false,
    val storageWarningMessage: String? = null,
    val sheetTab: BottomSheetTab = BottomSheetTab.INSPECTOR,
    val tutorMessages: List<TutorChatMessage> = emptyList(),
    val tutorStreamingText: String = "",
    val tutorLoading: Boolean = false,
    val tutorError: String? = null
) {
    val hasActiveCustomMeshes: Boolean
        get() = meshRenderMode == MeshRenderMode.CUSTOM && importedMeshes.any { it.visible }

    val tutorContextPayload: TutorContextPayload
        get() = buildTutorContext(
            screen = currentScreen,
            activeMovement = activeMovement,
            progress = progress,
            isPlaying = isPlaying,
            selectedStructureId = selectedStructureId
        )
    val currentScreen: AppScreen get() = backStack.lastOrNull() ?: AppScreen.Home

    val activeMovement: MovementDef?
        get() = when (val s = currentScreen) {
            is AppScreen.Simulation -> s.movement
            AppScreen.PreviewDorsalInterossei -> PREVIEW_DORSAL_INTEROSSEI
            AppScreen.PreviewSartorius -> PREVIEW_SARTORIUS
            else -> null
        }

    val activeCameraPreset: CameraPreset
        get() = when (val s = currentScreen) {
            AppScreen.Home -> CameraPreset(Vec3(0f, 0.48f, 0f), 2.15f, 16f, 8f)
            is AppScreen.RegionHub -> s.region.cameraPreset
            is AppScreen.MovementList -> s.region.cameraPreset
            is AppScreen.Simulation -> s.movement.camera
            AppScreen.PreviewDorsalInterossei -> PREVIEW_DORSAL_INTEROSSEI.camera
            AppScreen.PreviewSartorius -> PREVIEW_SARTORIUS.camera
        }

    val topTitle: String
        get() = when (val s = currentScreen) {
            AppScreen.Home -> "Biomechanics"
            is AppScreen.RegionHub -> s.region.title
            is AppScreen.MovementList -> s.mode.label
            is AppScreen.Simulation -> s.movement.title
            AppScreen.PreviewDorsalInterossei -> "Dorsal interossei preview"
            AppScreen.PreviewSartorius -> "Sartorius preview"
        }

    val topBreadcrumb: String?
        get() = when (val s = currentScreen) {
            AppScreen.Home -> null
            is AppScreen.RegionHub -> "Atlas"
            is AppScreen.MovementList -> s.region.title
            is AppScreen.Simulation -> "${s.movement.region.title} › ${s.movement.mode.label}"
            AppScreen.PreviewDorsalInterossei -> "Architecture preview"
            AppScreen.PreviewSartorius -> "Architecture preview"
        }
}

class BiomechanicsViewModel : ViewModel() {
    private val _uiState = MutableStateFlow(BiomechanicsUiState())
    val uiState: StateFlow<BiomechanicsUiState> = _uiState.asStateFlow()

    private val tutorRepository: TutorRepository = FirebaseTutorService()
    private var meshStorage: MeshStorageRepository? = null
    private var hasStartedHydration = false
    private var animJob: Job? = null
    private var tutorJob: Job? = null
    private var importJob: Job? = null
    private var hydrateJob: Job? = null
    private var settingsSaveJob: Job? = null
    private val transformSaveJobs = HashMap<String, Job>()

    init {
        startAnimationLoop()
    }

    private fun ensureStorage(context: Context): MeshStorageRepository =
        meshStorage ?: MeshStorageRepository.getInstance(context.applicationContext).also { meshStorage = it }

    private fun markStorageUnavailable(reason: String) {
        _uiState.update {
            it.copy(
                storageUnavailable = true,
                storageWarningMessage = reason
            )
        }
    }

    private fun persistSettings(immediate: Boolean = false) {
        val repo = meshStorage ?: return
        settingsSaveJob?.cancel()
        settingsSaveJob = viewModelScope.launch {
            if (!immediate) delay(SETTINGS_DEBOUNCE_MS)
            val snap = _uiState.value
            val res = repo.saveSettings(
                activeMode = snap.meshRenderMode,
                packAlignmentMode = snap.packAlignmentMode,
                calibration = snap.packCalibration
            )
            if (res is StorageResult.Unavailable) {
                markStorageUnavailable(res.reason)
            }
        }
    }

    /**
     * Auto-hydrates saved CT / BodyParts3D meshes and calibration settings from local offline
     * storage once per ViewModel lifecycle. Parses sequentially in chunks of 4, then commits all
     * hydrated meshes + settings atomically so the global co-registered rig builds ONCE.
     */
    fun hydrateSavedMeshes(context: Context) {
        if (hasStartedHydration) return
        hasStartedHydration = true
        val repo = ensureStorage(context)

        hydrateJob?.cancel()
        hydrateJob = viewModelScope.launch {
            val settingsRes = repo.getSettings()
            val savedSettings = when (settingsRes) {
                is StorageResult.Ok -> settingsRes.value
                is StorageResult.Unavailable -> {
                    markStorageUnavailable(settingsRes.reason)
                    return@launch
                }
            }

            val savedMeshesRes = repo.getAllMeshes()
            val savedEntities = when (savedMeshesRes) {
                is StorageResult.Ok -> savedMeshesRes.value
                is StorageResult.Unavailable -> {
                    markStorageUnavailable(savedMeshesRes.reason)
                    return@launch
                }
            }

            val restoredMode = if (savedSettings?.activeMode == "custom" && savedEntities.isNotEmpty()) {
                MeshRenderMode.CUSTOM
            } else {
                MeshRenderMode.PROCEDURAL
            }
            val restoredPackMode = if (savedSettings?.coRegistered == false) {
                PackAlignmentMode.SINGLE_STANDALONE
            } else {
                PackAlignmentMode.CO_REGISTERED_PACK
            }
            val restoredCalibration = GlobalPackCalibration(
                scale = savedSettings?.globalScale?.coerceIn(0.50f, 2.00f) ?: 1.0f,
                offsetY = savedSettings?.globalYOffset?.coerceIn(-0.45f, 0.45f) ?: 0.0f,
                flipY180 = savedSettings?.flip180 ?: false
            )

            if (savedEntities.isEmpty()) {
                _uiState.update {
                    it.copy(
                        packAlignmentMode = restoredPackMode,
                        packCalibration = restoredCalibration,
                        cachedMeshBytes = 0L
                    )
                }
                return@launch
            }

            val total = savedEntities.size
            _uiState.update {
                it.copy(
                    isHydratingMeshes = true,
                    hydrateProgressCurrent = 0,
                    hydrateProgressTotal = total
                )
            }

            val hydratedRecords = ArrayList<ImportedMeshRecord>(total)
            var totalCachedBytes = 0L
            var processed = 0

            for (batch in savedEntities.chunked(IMPORT_BATCH_SIZE)) {
                val parsedChunk = withContext(Dispatchers.IO) {
                    val out = ArrayList<ImportedMeshRecord>(batch.size)
                    var chunkBytes = 0L
                    for (entity in batch) {
                        val rawBytes = repo.readMeshBytes(entity)
                        if (rawBytes != null && rawBytes.isNotEmpty()) {
                            val parsedRes = GltfMeshLoader.loadFromBytes(
                                fileName = entity.fileName,
                                sourceUri = "local_cache://${entity.id}",
                                bytes = rawBytes.copyOf(),
                                overrideId = entity.id
                            )
                            parsedRes.onSuccess { parsed ->
                                chunkBytes += rawBytes.size.toLong()
                                out.add(
                                    ImportedMeshRecord(
                                        id = entity.id,
                                        fileName = entity.fileName,
                                        sourceUri = parsed.sourceUri,
                                        nodeNames = parsed.geometry.nodeNames,
                                        vertexCount = parsed.geometry.vertexCount,
                                        slotId = entity.slotId,
                                        visible = entity.visible,
                                        transform = ImportedMeshTransform(
                                            scale = entity.scale,
                                            offsetY = entity.offsetY,
                                            rotationYDeg = entity.rotationYDeg
                                        ),
                                        geometry = parsed.geometry
                                    )
                                )
                            }
                        }
                    }
                    out to chunkBytes
                }

                hydratedRecords.addAll(parsedChunk.first)
                totalCachedBytes += parsedChunk.second
                processed += batch.size

                _uiState.update {
                    it.copy(
                        hydrateProgressCurrent = processed,
                        hydrateProgressTotal = total
                    )
                }
                yield()
                delay(16L)
            }

            // Atomic single commit so AnatomyRenderer builds ONE global co-registered AABB & rig
            _uiState.update { state ->
                val effectiveMode = if (hydratedRecords.isNotEmpty()) restoredMode else MeshRenderMode.PROCEDURAL
                val summary = buildSummaryBadge(hydratedRecords)
                state.copy(
                    importedMeshes = hydratedRecords,
                    meshRenderMode = effectiveMode,
                    packAlignmentMode = restoredPackMode,
                    packCalibration = restoredCalibration,
                    cachedMeshBytes = totalCachedBytes,
                    isHydratingMeshes = false,
                    hydrateProgressCurrent = total,
                    hydrateProgressTotal = total,
                    importSummaryBadge = summary,
                    importStatusMessage = summary
                )
            }
        }
    }

    fun navigateHome() {
        _uiState.update {
            it.copy(
                backStack = listOf(AppScreen.Home),
                selectedStructureId = null,
                sheetSnap = SheetSnap.BALANCED,
                sheetTab = BottomSheetTab.INSPECTOR,
                progress = 0f,
                isPlaying = true
            )
        }
    }

    fun navigateBack() {
        _uiState.update { state ->
            if (state.backStack.size <= 1) state
            else state.copy(
                backStack = state.backStack.dropLast(1),
                selectedStructureId = null,
                progress = 0f,
                isPlaying = true
            )
        }
    }

    fun openRegion(region: JointRegion) {
        _uiState.update {
            it.copy(
                backStack = it.backStack + AppScreen.RegionHub(region),
                selectedStructureId = null,
                sheetSnap = SheetSnap.BALANCED
            )
        }
    }

    fun openMovementList(region: JointRegion, mode: MovementMode) {
        _uiState.update {
            it.copy(
                backStack = it.backStack + AppScreen.MovementList(region, mode),
                selectedStructureId = null,
                sheetSnap = SheetSnap.BALANCED
            )
        }
    }

    fun openMovement(movement: MovementDef) {
        _uiState.update {
            it.copy(
                backStack = it.backStack + AppScreen.Simulation(movement),
                selectedStructureId = null,
                progress = 0f,
                isPlaying = true,
                sheetSnap = SheetSnap.BALANCED
            )
        }
    }

    fun openDorsalInterosseiPreview() {
        _uiState.update {
            it.copy(
                backStack = it.backStack + AppScreen.PreviewDorsalInterossei,
                selectedStructureId = null,
                progress = 0f,
                isPlaying = true,
                sheetSnap = SheetSnap.BALANCED
            )
        }
    }

    fun openSartoriusPreview() {
        _uiState.update {
            it.copy(
                backStack = it.backStack + AppScreen.PreviewSartorius,
                selectedStructureId = null,
                progress = 0f,
                isPlaying = true,
                sheetSnap = SheetSnap.BALANCED
            )
        }
    }

    fun togglePlayPause() {
        _uiState.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun scrubTo(value: Float) {
        _uiState.update {
            it.copy(
                isPlaying = false,
                progress = value.coerceIn(0f, 1f)
            )
        }
    }

    fun toggleSelectStructure(structureId: String?) {
        _uiState.update { state ->
            val next = if (structureId == null || state.selectedStructureId == structureId) null else structureId
            state.copy(selectedStructureId = next)
        }
    }

    fun setSheetSnap(snap: SheetSnap) {
        _uiState.update { it.copy(sheetSnap = snap) }
    }

    fun toggleAuditExpanded() {
        _uiState.update { it.copy(auditExpanded = !it.auditExpanded) }
    }

    fun resetCamera() {
        _uiState.update { it.copy(cameraResetToken = it.cameraResetToken + 1) }
    }

    fun setMeshManagerOpen(open: Boolean) {
        _uiState.update { it.copy(meshManagerOpen = open, importStatusMessage = if (open) it.importStatusMessage else null) }
    }

    fun setMeshRenderMode(mode: MeshRenderMode) {
        _uiState.update { it.copy(meshRenderMode = mode) }
        persistSettings(immediate = true)
    }

    fun toggleShowMusclesOnHome() {
        _uiState.update { it.copy(showAllMusclesOnHome = !it.showAllMusclesOnHome) }
    }

    fun setPackAlignmentMode(mode: PackAlignmentMode) {
        _uiState.update { it.copy(packAlignmentMode = mode) }
        persistSettings(immediate = true)
    }

    fun updatePackCalibration(calibration: GlobalPackCalibration) {
        _uiState.update { it.copy(packCalibration = calibration) }
        persistSettings(immediate = false)
    }

    fun flipPack180() {
        _uiState.update { state ->
            state.copy(
                packCalibration = state.packCalibration.copy(flipY180 = !state.packCalibration.flipY180)
            )
        }
        persistSettings(immediate = true)
    }

    fun resetPackCalibration() {
        _uiState.update { it.copy(packCalibration = GlobalPackCalibration()) }
        persistSettings(immediate = true)
    }

    fun importMeshFiles(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val appContext = context.applicationContext
        val repo = ensureStorage(appContext)
        hydrateJob?.cancel()
        importJob?.cancel()
        importJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isHydratingMeshes = false,
                    isImportingMeshes = true,
                    importProgressCurrent = 0,
                    importProgressTotal = 0,
                    importSummaryBadge = null,
                    importStatusMessage = "Inspecting selected files…"
                )
            }

            val errors = ArrayList<String>()
            val pendingBatch = ArrayList<ImportedMeshRecord>(4)
            val pendingSaveBatch = ArrayList<MeshBinarySaveEntry>(4)
            var processedCount = 0
            var totalExpected = 0
            var totalLoaded = 0
            var newlySavedBytes = 0L
            var storageFailedDuringImport = false
            var containsZip = false

            // Pass 1: Classify URIs & count valid entries inside any .zip archives without holding mesh bytes in RAM
            val classified = withContext(Dispatchers.IO) {
                uris.map { uri ->
                    val name = GltfMeshLoader.queryDisplayName(appContext, uri) ?: uri.lastPathSegment ?: ""
                    val isZip = GltfMeshLoader.isZipArchive(appContext, uri, name)
                    if (isZip) containsZip = true
                    uri to isZip
                }
            }

            withContext(Dispatchers.IO) {
                for ((uri, isZip) in classified) {
                    if (isZip) {
                        val cntRes = GltfMeshLoader.countZipMeshEntries(appContext, uri)
                        cntRes.onSuccess { c ->
                            totalExpected += c
                        }.onFailure { err ->
                            errors.add(err.message ?: "Unable to open .zip archive.")
                        }
                    } else {
                        totalExpected += 1
                    }
                }
            }

            if (totalExpected == 0) {
                _uiState.update {
                    it.copy(
                        isImportingMeshes = false,
                        importProgressCurrent = 0,
                        importProgressTotal = 0,
                        importStatusMessage = errors.firstOrNull() ?: "No .glb or .gltf meshes found inside archive."
                    )
                }
                return@launch
            }

            val actionPrefix = if (containsZip) "Unzipping & mounting" else "Loading & mounting"
            _uiState.update {
                it.copy(
                    importProgressCurrent = 0,
                    importProgressTotal = totalExpected,
                    importStatusMessage = "$actionPrefix 0 / $totalExpected meshes…"
                )
            }

            // Flush chunk of 3-4 meshes to UI/OpenGL state & persist raw binary bytes outside DB tx
            suspend fun flushBatch(force: Boolean = false) {
                if (pendingBatch.isEmpty()) return
                if (!force && pendingBatch.size < IMPORT_BATCH_SIZE) return
                val snapshot = pendingBatch.toList()
                val saveSnapshot = pendingSaveBatch.toList()
                pendingBatch.clear()
                pendingSaveBatch.clear()

                if (saveSnapshot.isNotEmpty() && !storageFailedDuringImport) {
                    when (val saveRes = repo.saveMeshes(saveSnapshot)) {
                        is StorageResult.Ok -> newlySavedBytes += saveRes.value
                        is StorageResult.Unavailable -> {
                            storageFailedDuringImport = true
                            markStorageUnavailable(saveRes.reason)
                        }
                    }
                }

                _uiState.update { state ->
                    state.copy(
                        importedMeshes = state.importedMeshes + snapshot,
                        cachedMeshBytes = if (storageFailedDuringImport) state.cachedMeshBytes else state.cachedMeshBytes + saveSnapshot.sumOf { it.rawBytes.size.toLong() },
                        importProgressCurrent = processedCount,
                        importProgressTotal = totalExpected,
                        importStatusMessage = "$actionPrefix $processedCount / $totalExpected meshes…"
                    )
                }
                // Brief frame yield so Compose & GLSurfaceView stay fluid without blocking or OOM spikes
                yield()
                delay(16L)
            }

            // Pass 2: Stream & parse sequentially on IO, mounting 3-4 meshes per batch
            for ((uri, isZip) in classified) {
                if (isZip) {
                    val streamRes = withContext(Dispatchers.IO) {
                        GltfMeshLoader.streamZipMeshEntries(appContext, uri) { cleanFileName, bytes ->
                            val parsedRes = GltfMeshLoader.loadFromBytes(
                                fileName = cleanFileName,
                                sourceUri = "$uri#$cleanFileName",
                                bytes = bytes
                            )
                            processedCount++
                            parsedRes.onSuccess { parsed ->
                                totalLoaded++
                                pendingBatch.add(
                                    ImportedMeshRecord(
                                        id = parsed.id,
                                        fileName = parsed.fileName,
                                        sourceUri = parsed.sourceUri,
                                        nodeNames = parsed.geometry.nodeNames,
                                        vertexCount = parsed.geometry.vertexCount,
                                        slotId = parsed.autoMatchedSlotId,
                                        visible = true,
                                        transform = ImportedMeshTransform(),
                                        geometry = parsed.geometry
                                    )
                                )
                                pendingSaveBatch.add(
                                    MeshBinarySaveEntry(
                                        id = parsed.id,
                                        fileName = parsed.fileName,
                                        slotId = parsed.autoMatchedSlotId,
                                        kind = MeshStorageRepository.slotKindString(parsed.autoMatchedSlotId),
                                        visible = true,
                                        rawBytes = bytes.copyOf()
                                    )
                                )
                            }.onFailure { err ->
                                errors.add(err.message ?: "Failed to parse $cleanFileName.")
                            }

                            if (pendingBatch.size >= IMPORT_BATCH_SIZE) {
                                withContext(Dispatchers.Main) {
                                    flushBatch(force = true)
                                }
                            } else if (processedCount % IMPORT_BATCH_SIZE == 0) {
                                _uiState.update { state ->
                                    state.copy(
                                        importProgressCurrent = processedCount,
                                        importProgressTotal = totalExpected,
                                        importStatusMessage = "$actionPrefix $processedCount / $totalExpected meshes…"
                                    )
                                }
                            }
                        }
                    }
                    streamRes.onFailure { err ->
                        errors.add(err.message ?: "Failed while reading .zip archive.")
                    }
                } else {
                    val parsedRes = withContext(Dispatchers.IO) {
                        GltfMeshLoader.loadFromUriWithBytes(appContext, uri)
                    }
                    processedCount++
                    parsedRes.onSuccess { (parsed, rawBytes) ->
                        totalLoaded++
                        pendingBatch.add(
                            ImportedMeshRecord(
                                id = parsed.id,
                                fileName = parsed.fileName,
                                sourceUri = parsed.sourceUri,
                                nodeNames = parsed.geometry.nodeNames,
                                vertexCount = parsed.geometry.vertexCount,
                                slotId = parsed.autoMatchedSlotId,
                                visible = true,
                                transform = ImportedMeshTransform(),
                                geometry = parsed.geometry
                            )
                        )
                        pendingSaveBatch.add(
                            MeshBinarySaveEntry(
                                id = parsed.id,
                                fileName = parsed.fileName,
                                slotId = parsed.autoMatchedSlotId,
                                kind = MeshStorageRepository.slotKindString(parsed.autoMatchedSlotId),
                                visible = true,
                                rawBytes = rawBytes.copyOf()
                            )
                        )
                    }.onFailure { err ->
                        errors.add(err.message ?: "Failed to parse mesh.")
                    }
                    flushBatch(force = false)
                }
            }

            // Flush any remaining meshes from the final partial batch
            flushBatch(force = true)

            _uiState.update { state ->
                val allLoaded = state.importedMeshes
                val boneCount = allLoaded.count { rec ->
                    rec.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.kind == MeshSlotKind.BONE } == true
                }
                val muscleCount = allLoaded.count { rec ->
                    rec.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.kind == MeshSlotKind.MUSCLE } == true
                }
                val unassignedCount = (allLoaded.size - boneCount - muscleCount).coerceAtLeast(0)

                val summary = if (allLoaded.isNotEmpty()) {
                    buildString {
                        append("Loaded ${allLoaded.size} mesh${if (allLoaded.size == 1) "" else "es"}")
                        val parts = ArrayList<String>(3)
                        if (boneCount > 0) parts.add("$boneCount bone${if (boneCount == 1) "" else "s"}")
                        if (muscleCount > 0) parts.add("$muscleCount muscle${if (muscleCount == 1) "" else "s"}")
                        if (unassignedCount > 0) parts.add("$unassignedCount unassigned")
                        if (parts.isNotEmpty()) {
                            append(" · ")
                            append(parts.joinToString(", "))
                        }
                    }
                } else {
                    null
                }

                val statusMsg = when {
                    totalLoaded > 0 && errors.isEmpty() -> summary
                    totalLoaded > 0 -> "$summary (${errors.size} skipped)"
                    else -> errors.firstOrNull() ?: "No meshes imported."
                }

                state.copy(
                    meshRenderMode = if (totalLoaded > 0) MeshRenderMode.CUSTOM else state.meshRenderMode,
                    isImportingMeshes = false,
                    importProgressCurrent = processedCount,
                    importProgressTotal = totalExpected,
                    importSummaryBadge = summary,
                    importStatusMessage = statusMsg
                )
            }
            if (totalLoaded > 0) {
                persistSettings(immediate = true)
            }
        }
    }

    fun reassignMeshSlot(meshId: String, newSlotId: String?) {
        _uiState.update { state ->
            val updated = state.importedMeshes.map { rec ->
                if (rec.id == meshId) rec.copy(slotId = newSlotId) else rec
            }
            state.copy(
                importedMeshes = updated,
                importSummaryBadge = buildSummaryBadge(updated)
            )
        }
        meshStorage?.let { repo ->
            viewModelScope.launch {
                val res = repo.updateMeshSlot(meshId, newSlotId)
                if (res is StorageResult.Unavailable) markStorageUnavailable(res.reason)
            }
        }
    }

    fun toggleMeshVisibility(meshId: String) {
        var newVisible = true
        _uiState.update { state ->
            state.copy(
                importedMeshes = state.importedMeshes.map { rec ->
                    if (rec.id == meshId) {
                        newVisible = !rec.visible
                        rec.copy(visible = newVisible)
                    } else rec
                }
            )
        }
        meshStorage?.let { repo ->
            viewModelScope.launch {
                val res = repo.updateMeshVisibility(meshId, newVisible)
                if (res is StorageResult.Unavailable) markStorageUnavailable(res.reason)
            }
        }
    }

    fun updateMeshTransform(meshId: String, transform: ImportedMeshTransform) {
        _uiState.update { state ->
            state.copy(
                importedMeshes = state.importedMeshes.map { rec ->
                    if (rec.id == meshId) rec.copy(transform = transform) else rec
                }
            )
        }
        meshStorage?.let { repo ->
            transformSaveJobs[meshId]?.cancel()
            transformSaveJobs[meshId] = viewModelScope.launch {
                delay(SETTINGS_DEBOUNCE_MS)
                val res = repo.updateMeshTransform(meshId, transform)
                if (res is StorageResult.Unavailable) markStorageUnavailable(res.reason)
            }
        }
    }

    fun removeMesh(meshId: String) {
        transformSaveJobs.remove(meshId)?.cancel()
        var becameEmpty = false
        _uiState.update { state ->
            val remaining = state.importedMeshes.filterNot { it.id == meshId }
            becameEmpty = remaining.isEmpty()
            state.copy(
                importedMeshes = remaining,
                meshRenderMode = if (becameEmpty) MeshRenderMode.PROCEDURAL else state.meshRenderMode,
                importSummaryBadge = buildSummaryBadge(remaining),
                importStatusMessage = if (becameEmpty) "All custom meshes removed." else state.importStatusMessage
            )
        }
        meshStorage?.let { repo ->
            viewModelScope.launch {
                when (val res = repo.deleteMesh(meshId)) {
                    is StorageResult.Ok -> _uiState.update { it.copy(cachedMeshBytes = res.value) }
                    is StorageResult.Unavailable -> markStorageUnavailable(res.reason)
                }
                if (becameEmpty) persistSettings(immediate = true)
            }
        }
    }

    fun clearAllMeshes(context: Context? = null) {
        hydrateJob?.cancel()
        importJob?.cancel()
        settingsSaveJob?.cancel()
        transformSaveJobs.values.forEach { it.cancel() }
        transformSaveJobs.clear()
        val repo = context?.let { ensureStorage(it) } ?: meshStorage
        _uiState.update {
            it.copy(
                importedMeshes = emptyList(),
                meshRenderMode = MeshRenderMode.PROCEDURAL,
                packAlignmentMode = PackAlignmentMode.CO_REGISTERED_PACK,
                packCalibration = GlobalPackCalibration(),
                isImportingMeshes = false,
                isHydratingMeshes = false,
                importProgressCurrent = 0,
                importProgressTotal = 0,
                cachedMeshBytes = 0L,
                storageWarningMessage = if (it.storageUnavailable) it.storageWarningMessage else null,
                importSummaryBadge = null,
                importStatusMessage = "Cleared all imported meshes and offline cache."
            )
        }
        repo?.let { r ->
            viewModelScope.launch {
                val res = r.clearAll()
                if (res is StorageResult.Unavailable) markStorageUnavailable(res.reason)
            }
        }
    }

    private fun buildSummaryBadge(meshes: List<ImportedMeshRecord>): String? {
        if (meshes.isEmpty()) return null
        val boneCount = meshes.count { rec ->
            rec.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.kind == MeshSlotKind.BONE } == true
        }
        val muscleCount = meshes.count { rec ->
            rec.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.kind == MeshSlotKind.MUSCLE } == true
        }
        val unassignedCount = (meshes.size - boneCount - muscleCount).coerceAtLeast(0)
        val parts = ArrayList<String>(3)
        if (boneCount > 0) parts.add("$boneCount bone${if (boneCount == 1) "" else "s"}")
        if (muscleCount > 0) parts.add("$muscleCount muscle${if (muscleCount == 1) "" else "s"}")
        if (unassignedCount > 0) parts.add("$unassignedCount unassigned")
        val prefix = "Loaded ${meshes.size} mesh${if (meshes.size == 1) "" else "es"}"
        return if (parts.isNotEmpty()) "$prefix · ${parts.joinToString(", ")}" else prefix
    }

    private fun startAnimationLoop() {
        animJob?.cancel()
        animJob = viewModelScope.launch {
            while (true) {
                delay(16L)
                val state = _uiState.value
                if (state.isPlaying && state.activeMovement != null) {
                    val step = 0.0052f // ~3.2s smooth cycle
                    var next = state.progress + step
                    if (next > 1f) next -= 1f
                    _uiState.update { it.copy(progress = next) }
                }
            }
        }
    }

    fun setSheetTab(tab: BottomSheetTab) {
        _uiState.update { it.copy(sheetTab = tab) }
    }

    fun retryLastTutorQuestion() {
        val lastUser = _uiState.value.tutorMessages.lastOrNull { it.isUser }?.text ?: return
        askTutor(lastUser, replacingTrailingUnansweredUser = true)
    }

    fun askTutor(rawQuestion: String, replacingTrailingUnansweredUser: Boolean = false) {
        val question = rawQuestion.trim()
        if (question.isEmpty()) return
        val snapshot = _uiState.value
        val ctx = snapshot.tutorContextPayload
        val baseHistory = if (replacingTrailingUnansweredUser && snapshot.tutorMessages.lastOrNull()?.isUser == true) {
            snapshot.tutorMessages.dropLast(1)
        } else {
            snapshot.tutorMessages
        }
        val userMsg = TutorChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = question,
            contextTag = ctx.badgeSummary
        )

        tutorJob?.cancel()
        _uiState.update {
            it.copy(
                sheetTab = BottomSheetTab.TUTOR,
                tutorMessages = baseHistory + userMsg,
                tutorStreamingText = "",
                tutorLoading = true,
                tutorError = null
            )
        }

        tutorJob = viewModelScope.launch {
            var latestText = ""
            try {
                tutorRepository.streamReply(ctx, baseHistory, question).collect { accumulated ->
                    latestText = accumulated
                    _uiState.update { state ->
                        state.copy(tutorStreamingText = accumulated)
                    }
                }
                if (latestText.isNotBlank()) {
                    val replyMsg = TutorChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = latestText,
                        contextTag = ctx.badgeSummary
                    )
                    _uiState.update { state ->
                        state.copy(
                            tutorMessages = state.tutorMessages + replyMsg,
                            tutorStreamingText = "",
                            tutorLoading = false
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            tutorStreamingText = "",
                            tutorLoading = false,
                            tutorError = "Tutor returned an empty response. Tap Retry to try again."
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _uiState.update { state ->
                    state.copy(
                        tutorStreamingText = "",
                        tutorLoading = false,
                        tutorError = com.example.ai.formatTutorErrorMessage(e)
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                android.util.Log.e("BiomechanicsVM", "Tutor stream failed", e)
                _uiState.update { state ->
                    state.copy(
                        tutorStreamingText = "",
                        tutorLoading = false,
                        tutorError = com.example.ai.formatTutorErrorMessage(e)
                    )
                }
            }
        }
    }

    fun clearTutorChat() {
        tutorJob?.cancel()
        _uiState.update {
            it.copy(
                tutorMessages = emptyList(),
                tutorStreamingText = "",
                tutorLoading = false,
                tutorError = null
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        animJob?.cancel()
        tutorJob?.cancel()
        importJob?.cancel()
        hydrateJob?.cancel()
        settingsSaveJob?.cancel()
        transformSaveJobs.values.forEach { it.cancel() }
    }

    companion object {
        private const val IMPORT_BATCH_SIZE = 4
        private const val SETTINGS_DEBOUNCE_MS = 250L
    }
}
