package com.example.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.util.Log
import com.example.data.*
import kotlin.math.*
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

data class ProjectedLabel(
    val structureId: String,
    val muscleId: String?,
    val displayName: String,
    val screenX: Float,
    val screenY: Float,
    val state: MuscleStateType,
    val isPrimary: Boolean,
    val isSelected: Boolean,
    val visible: Boolean
)

data class SceneProjectionState(
    val viewWidth: Float = 0f,
    val viewHeight: Float = 0f,
    val skeletonLeft: Float = 0f,
    val skeletonRight: Float = 0f,
    val skeletonTop: Float = 0f,
    val skeletonBottom: Float = 0f,
    val labels: List<ProjectedLabel> = emptyList()
)

private data class HitTarget(
    val muscleId: String,
    val side: Side,
    val screenX: Float,
    val screenY: Float
)

data class SceneRenderInput(
    val movement: MovementDef? = null,
    val progress: Float = 0f,
    val selectedStructureId: String? = null,
    val cameraPreset: CameraPreset = CameraPreset(Vec3(0f, 0.50f, 0f), 2.15f, 16f, 8f),
    val sheetFraction: Float = 0.48f,
    val cameraResetToken: Int = 0,
    val meshRenderMode: MeshRenderMode = MeshRenderMode.PROCEDURAL,
    val importedMeshes: List<ImportedMeshRecord> = emptyList(),
    val showAllMusclesOnHome: Boolean = false,
    val packAlignmentMode: PackAlignmentMode = PackAlignmentMode.CO_REGISTERED_PACK,
    val packCalibration: GlobalPackCalibration = GlobalPackCalibration()
)

class AnatomyRenderer(
    private val onProjectionUpdate: (SceneProjectionState) -> Unit,
    private val onMuscleTap: (String?) -> Unit
) : GLSurfaceView.Renderer {

    private var boneProgram = 0
    private var muscleProgram = 0
    private lateinit var boneMeshes: Map<BoneId, GpuMesh>
    private var dynamicHalluxMeshL: GpuMesh? = null
    private var lastHalluxDegL = 0f

    private val rig = SkeletonRig()
    private val ghostRig = SkeletonRig()
    private val customGpuMeshCache = HashMap<String, GpuCustomMesh>()
    private var cachedCustomRig: CustomSkeletonRig? = null
    private var cachedCustomGhostRig: CustomSkeletonRig? = null
    private var lastCustomRigSignature: Int = 0

    private val tmpModel = FloatArray(16)
    private val tmpLocal = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16)

    // Smoothly damped camera state
    @Volatile private var targetYaw = 16f
    @Volatile private var targetPitch = 8f
    @Volatile private var targetDist = 2.15f
    @Volatile private var targetFocus = Vec3(0f, 0.52f, 0f)
    @Volatile private var currentYaw = 16f
    @Volatile private var currentPitch = 8f
    @Volatile private var currentDist = 2.15f
    @Volatile private var currentFocus = Vec3(0f, 0.52f, 0f)
    private var currentSheetFraction = 0.48f

    private var lastCameraPreset: CameraPreset? = null
    private var lastResetToken = -1
    private var lastCameraAutoFrameKey: String? = null
    private var viewportWidth = 1
    private var viewportHeight = 1
    private var frameCounter = 0

    @Volatile private var inputState = SceneRenderInput()
    @Volatile private var hitTargets: List<HitTarget> = emptyList()
    @Volatile private var activeStructureIds: Map<String, String> = emptyMap()

    fun updateInput(newInput: SceneRenderInput) {
        val presetChanged = newInput.cameraPreset != lastCameraPreset || newInput.cameraResetToken != lastResetToken
        if (presetChanged) {
            lastCameraPreset = newInput.cameraPreset
            lastResetToken = newInput.cameraResetToken
            targetFocus = newInput.cameraPreset.target
            targetDist = newInput.cameraPreset.distance
            targetYaw = newInput.cameraPreset.yawDeg
            targetPitch = newInput.cameraPreset.pitchDeg
            lastCameraAutoFrameKey = null
        }
        inputState = newInput
    }

    fun orbitBy(dxPx: Float, dyPx: Float) {
        targetYaw -= dxPx * 0.28f
        targetPitch = (targetPitch + dyPx * 0.24f).coerceIn(-82f, 84f)
    }

    fun zoomBy(scaleFactor: Float) {
        if (scaleFactor > 0.01f) {
            targetDist = (targetDist / scaleFactor).coerceIn(0.32f, 3.8f)
        }
    }

    fun handleTap(tapX: Float, tapY: Float) {
        val targets = hitTargets
        var best: HitTarget? = null
        var bestDist = 92f
        for (t in targets) {
            val d = hypot(tapX - t.screenX, tapY - t.screenY)
            if (d < bestDist) {
                bestDist = d
                best = t
            }
        }
        if (best != null) {
            val key = "${best.muscleId}_${best.side.name}"
            val structId = activeStructureIds[key] ?: activeStructureIds[best.muscleId]
            onMuscleTap(structId)
        } else {
            onMuscleTap(null)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        // Double-sided rendering so thin CT iliac wings / pelvic floor sheets never cull out
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        boneProgram = createProgram(GlShaders.BONE_VERTEX_SHADER, GlShaders.BONE_FRAGMENT_SHADER)
        muscleProgram = createProgram(GlShaders.MUSCLE_VERTEX_SHADER, GlShaders.MUSCLE_FRAGMENT_SHADER)
        boneMeshes = MeshBuilder.buildBoneMeshes()
        Matrix.setIdentityM(identityMatrix, 0)
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportWidth = width.coerceAtLeast(1)
        viewportHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val state = inputState
        val customActive = state.meshRenderMode == MeshRenderMode.CUSTOM && state.importedMeshes.isNotEmpty()
        val isPackMode = customActive && state.packAlignmentMode == PackAlignmentMode.CO_REGISTERED_PACK

        syncCustomMeshCache(state.importedMeshes)

        var customRig: CustomSkeletonRig? = null
        var customGhostRig: CustomSkeletonRig? = null
        if (customActive && isPackMode) {
            val sig = computeCustomRigSignature(state.importedMeshes, state.packAlignmentMode, state.packCalibration)
            if (cachedCustomRig == null || sig != lastCustomRigSignature) {
                cachedCustomRig = CustomSkeletonRig.build(state.importedMeshes, state.packAlignmentMode, state.packCalibration)
                cachedCustomGhostRig = CustomSkeletonRig.build(state.importedMeshes, state.packAlignmentMode, state.packCalibration)
                lastCustomRigSignature = sig
                lastCameraAutoFrameKey = null
            }
            customRig = cachedCustomRig
            customGhostRig = cachedCustomGhostRig
        } else if (!customActive) {
            cachedCustomRig = null
            cachedCustomGhostRig = null
            lastCustomRigSignature = 0
        }

        // Auto-frame Home / Region camera using real combined bounding box of active rig
        val movement = state.movement
        if (movement == null) {
            val autoKey = "${isPackMode}_${lastCustomRigSignature}_${state.cameraResetToken}_${state.cameraPreset}"
            if (lastCameraAutoFrameKey != autoKey) {
                lastCameraAutoFrameKey = autoKey
                val bounds = if (isPackMode && customRig != null) {
                    customRig.combinedBounds
                } else {
                    Aabb(Vec3(-0.18f, 0.0f, -0.12f), Vec3(0.18f, 1.04f, 0.22f))
                }
                val isHome = state.cameraPreset.target.y in 0.45f..0.55f && state.cameraPreset.distance >= 2.0f
                if (isHome) {
                    val h = bounds.size.y.coerceAtLeast(0.4f)
                    targetFocus = Vec3(bounds.center.x, bounds.min.y + h * 0.50f, bounds.center.z)
                    // Fit height neatly inside the visible band above the bottom sheet (FOV = 38°)
                    val fovRad = Math.toRadians(38.0)
                    val visibleFraction = (1f - state.sheetFraction * 0.85f).coerceIn(0.32f, 0.90f)
                    val neededDist = ((h * 0.62f) / tan(fovRad * 0.5).toFloat()) / visibleFraction
                    targetDist = neededDist.coerceIn(1.55f, 3.2f)
                }
            }
        }

        val ease = 0.14f
        currentYaw += shortestAngleDelta(currentYaw, targetYaw) * ease
        currentPitch += (targetPitch - currentPitch) * ease
        currentDist += (targetDist - currentDist) * ease
        currentFocus = currentFocus.lerp(targetFocus, ease)
        currentSheetFraction += (state.sheetFraction - currentSheetFraction) * 0.18f

        val yawRad = Math.toRadians(currentYaw.toDouble())
        val pitchRad = Math.toRadians(currentPitch.toDouble())
        val camX = currentFocus.x + (currentDist * cos(pitchRad) * sin(yawRad)).toFloat()
        val camY = currentFocus.y + (currentDist * sin(pitchRad)).toFloat()
        val camZ = currentFocus.z + (currentDist * cos(pitchRad) * cos(yawRad)).toFloat()
        val camPos = Vec3(camX, camY, camZ)

        Matrix.setLookAtM(
            viewMatrix, 0,
            camX, camY, camZ,
            currentFocus.x, currentFocus.y, currentFocus.z,
            0f, 1f, 0f
        )

        val aspect = viewportWidth.toFloat() / viewportHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 38f, aspect, 0.04f, 14f)
        val shiftNdc = (currentSheetFraction * 0.72f).coerceIn(0f, 0.56f)
        projMatrix[9] = -shiftNdc
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        val easedT = smoothPingPong(state.progress)
        val livePose = if (movement != null) {
            SkeletonRig.lerpPose(movement.startPose, movement.peakPose, easedT)
        } else {
            JointPose()
        }

        // Solve procedural rig (always needed for procedural mode AND for fallback tiny muscles in custom mode)
        rig.solve(livePose)
        customRig?.solve(livePose)

        if (abs(livePose.halluxValgusDegL - lastHalluxDegL) > 0.6f) {
            lastHalluxDegL = livePose.halluxValgusDegL
            dynamicHalluxMeshL = MeshBuilder.buildToesMeshForAngle(1f, lastHalluxDegL)
        }

        val isolatedFootMode = movement?.id == "preview_dorsal_interossei"
        val visibleBones: Set<BoneId> = if (isolatedFootMode) {
            setOf(BoneId.TALUS_L, BoneId.CALCANEUS_L, BoneId.MIDFOOT_L, BoneId.METATARSALS_L, BoneId.TOES_L)
        } else {
            BoneId.entries.toSet()
        }

        // Group imported meshes by slot (supporting multi-file bones & bilateral muscle files!)
        val customByBone = HashMap<BoneId, MutableList<ImportedMeshRecord>>()
        val customByMuscle = HashMap<String, MutableList<ImportedMeshRecord>>()
        val unassignedCustom = ArrayList<ImportedMeshRecord>()
        if (customActive) {
            for (rec in state.importedMeshes) {
                if (!rec.visible) continue
                val slot = rec.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it] }
                when (slot?.kind) {
                    MeshSlotKind.BONE -> slot.boneId?.let { bId ->
                        customByBone.getOrPut(bId) { ArrayList() }.add(rec)
                    }
                    MeshSlotKind.MUSCLE -> slot.muscleId?.let { mId ->
                        customByMuscle.getOrPut(mId) { ArrayList() }.add(rec)
                    }
                    null -> unassignedCustom.add(rec)
                }
            }
        }

        // 1. RENDER SKELETON
        if (customActive && isPackMode && customRig != null) {
            // Completely hide procedural rig when Custom CT / BodyParts3D Pack mode is active!
            for ((boneId, records) in customByBone) {
                if (boneId !in visibleBones) continue
                val pivotId = CustomSkeletonRig.pivotForBone(boneId)
                customRig.computeMeshModelMatrix(pivotId, tmpModel)
                for (rec in records) {
                    val gpu = customGpuMeshCache[rec.id] ?: continue
                    drawCustomBone(gpu, tmpModel, camPos, IVORY_CT_BONE, 1.0f, false)
                }
            }
            // Render unassigned meshes with exact global packMatrix anchored at pelvis pivot
            customRig.computeMeshModelMatrix(CustomPivotId.PELVIS, tmpModel)
            for (rec in unassignedCustom) {
                val gpu = customGpuMeshCache[rec.id] ?: continue
                drawCustomBone(gpu, tmpModel, camPos, IVORY_CT_BONE, 0.92f, false)
            }
        } else {
            // Procedural skeleton OR Single Standalone overlay mode
            for (boneId in visibleBones) {
                val records = if (customActive) customByBone[boneId] else null
                val parentModel = rig.worldMatrices.getValue(boneId)
                if (!records.isNullOrEmpty()) {
                    for (rec in records) {
                        val gpu = customGpuMeshCache[rec.id] ?: continue
                        composeStandaloneModel(parentModel, rec.geometry, rec.transform, tmpModel)
                        drawCustomBone(gpu, tmpModel, camPos, IVORY_CT_BONE, 1.0f, false)
                    }
                    continue
                }
                val mesh = if (boneId == BoneId.TOES_L && dynamicHalluxMeshL != null) {
                    dynamicHalluxMeshL!!
                } else {
                    boneMeshes[boneId] ?: continue
                }
                drawBone(mesh, parentModel, camPos, IVORY_CT_BONE, 1.0f, false)
            }
            for (rec in unassignedCustom) {
                val gpu = customGpuMeshCache[rec.id] ?: continue
                composeStandaloneModel(rig.worldMatrices.getValue(BoneId.PELVIS), rec.geometry, rec.transform, tmpModel)
                drawCustomBone(gpu, tmpModel, camPos, IVORY_CT_BONE, 0.92f, false)
            }
        }

        // 2. RENDER MUSCLES (Smart visibility: clean skeleton on Home/Region Hub; ONLY active muscles in Simulation!)
        val newHitTargets = ArrayList<HitTarget>()
        val projectedLabels = ArrayList<ProjectedLabel>()
        val projectedAnchorByStructId = HashMap<String, Vec3>()

        drawMusclesAndCollectTargets(
            movement = movement,
            livePose = livePose,
            easedT = easedT,
            camPos = camPos,
            selectedStructureId = state.selectedStructureId,
            showAllOnHome = state.showAllMusclesOnHome,
            customActive = customActive,
            customRig = if (isPackMode) customRig else null,
            customByMuscle = customByMuscle,
            newHitTargets = newHitTargets,
            projectedAnchorByStructId = projectedAnchorByStructId
        )
        hitTargets = newHitTargets

        // 3. RENDER 22% TEAL GHOST ALIGNMENT CLONE IN PATHOKINEMATICS
        if (movement != null && movement.showGhostNormal) {
            GLES20.glDepthMask(false)
            if (customActive && isPackMode && customGhostRig != null) {
                customGhostRig.solve(movement.ghostPose)
                for ((boneId, records) in customByBone) {
                    if (boneId !in visibleBones) continue
                    val pivotId = CustomSkeletonRig.pivotForBone(boneId)
                    customGhostRig.computeMeshModelMatrix(pivotId, tmpModel)
                    for (rec in records) {
                        val gpu = customGpuMeshCache[rec.id] ?: continue
                        drawCustomBone(gpu, tmpModel, camPos, TEAL_GHOST, 0.22f, true)
                    }
                }
            } else {
                ghostRig.solve(movement.ghostPose)
                for (boneId in visibleBones) {
                    val parentModel = ghostRig.worldMatrices.getValue(boneId)
                    val records = if (customActive) customByBone[boneId] else null
                    if (!records.isNullOrEmpty()) {
                        for (rec in records) {
                            val gpu = customGpuMeshCache[rec.id] ?: continue
                            composeStandaloneModel(parentModel, rec.geometry, rec.transform, tmpModel)
                            drawCustomBone(gpu, tmpModel, camPos, TEAL_GHOST, 0.22f, true)
                        }
                        continue
                    }
                    val mesh = boneMeshes[boneId] ?: continue
                    drawBone(mesh, parentModel, camPos, TEAL_GHOST, 0.85f, true)
                }
            }
            GLES20.glDepthMask(true)
        }

        // 4. COMPUTE SKELETON 2D BBOX & LEADER LINE PROJECTIONS (throttled every 2 frames)
        frameCounter++
        if (frameCounter % 2 == 0) {
            var minX = Float.MAX_VALUE
            var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE
            var maxY = -Float.MAX_VALUE

            if (customActive && isPackMode && customRig != null) {
                val cb = customRig.combinedBounds
                val corners = listOf(
                    Vec3(cb.min.x, cb.min.y, cb.min.z),
                    Vec3(cb.max.x, cb.min.y, cb.min.z),
                    Vec3(cb.min.x, cb.max.y, cb.min.z),
                    Vec3(cb.max.x, cb.max.y, cb.min.z),
                    Vec3(cb.min.x, cb.min.y, cb.max.z),
                    Vec3(cb.max.x, cb.min.y, cb.max.z),
                    Vec3(cb.min.x, cb.max.y, cb.max.z),
                    Vec3(cb.max.x, cb.max.y, cb.max.z)
                )
                for (c in corners) {
                    val s = project(c) ?: continue
                    minX = min(minX, s.first); maxX = max(maxX, s.first)
                    minY = min(minY, s.second); maxY = max(maxY, s.second)
                }
            } else {
                for (boneId in visibleBones) {
                    val p = rig.transformPoint(boneId, Vec3(0f, 0f, 0f))
                    val s = project(p) ?: continue
                    minX = min(minX, s.first); maxX = max(maxX, s.first)
                    minY = min(minY, s.second); maxY = max(maxY, s.second)
                    val tipOffset = when (boneId) {
                        BoneId.PELVIS -> Vec3(0.135f, 0.08f, 0f)
                        BoneId.FEMUR_L, BoneId.FEMUR_R -> Vec3(0f, -0.42f, 0f)
                        BoneId.TIBIA_L, BoneId.TIBIA_R -> Vec3(0f, -0.39f, 0f)
                        BoneId.METATARSALS_L, BoneId.METATARSALS_R -> Vec3(0f, 0f, 0.068f)
                        else -> null
                    }
                    if (tipOffset != null) {
                        val ps = project(rig.transformPoint(boneId, tipOffset))
                        if (ps != null) {
                            minX = min(minX, ps.first); maxX = max(maxX, ps.first)
                            minY = min(minY, ps.second); maxY = max(maxY, ps.second)
                        }
                        if (boneId == BoneId.PELVIS) {
                            val ps2 = project(rig.transformPoint(boneId, Vec3(-0.135f, 0.08f, 0f)))
                            if (ps2 != null) {
                                minX = min(minX, ps2.first); maxX = max(maxX, ps2.first)
                                minY = min(minY, ps2.second); maxY = max(maxY, ps2.second)
                            }
                        }
                    }
                }
            }

            if (minX == Float.MAX_VALUE) {
                minX = viewportWidth * 0.35f; maxX = viewportWidth * 0.65f
                minY = viewportHeight * 0.15f; maxY = viewportHeight * 0.45f
            }

            movement?.structures?.take(6)?.forEach { st ->
                val anchorWorld = projectedAnchorByStructId[st.id]
                    ?: if (st.labelAnchorBone != null && st.labelAnchorOffset != null) {
                        if (customActive && isPackMode && customRig != null) {
                            val piv = CustomSkeletonRig.pivotForBone(st.labelAnchorBone)
                            val procPos = rig.transformPoint(st.labelAnchorBone, st.labelAnchorOffset)
                            customRig.transformNormalizedPoint(piv, procPos)
                        } else {
                            rig.transformPoint(st.labelAnchorBone, st.labelAnchorOffset)
                        }
                    } else null
                if (anchorWorld != null) {
                    val sc = project(anchorWorld)
                    if (sc != null) {
                        projectedLabels.add(
                            ProjectedLabel(
                                structureId = st.id,
                                muscleId = st.muscleId,
                                displayName = st.displayName,
                                screenX = sc.first,
                                screenY = sc.second,
                                state = st.state,
                                isPrimary = st.isPrimary,
                                isSelected = st.id == state.selectedStructureId,
                                visible = true
                            )
                        )
                    }
                }
            }

            onProjectionUpdate(
                SceneProjectionState(
                    viewWidth = viewportWidth.toFloat(),
                    viewHeight = viewportHeight.toFloat(),
                    skeletonLeft = minX,
                    skeletonRight = maxX,
                    skeletonTop = minY,
                    skeletonBottom = maxY,
                    labels = projectedLabels
                )
            )
        }
    }

    private val muscleMeshCache = HashMap<String, GpuMesh>()
    private var lastMeshPose: JointPose? = null
    private var lastMeshMovementId: String? = null

    private fun getOrBuildMuscleMesh(
        key: String,
        muscle: MuscleDef,
        side: Side,
        pose: JointPose,
        bulge: Float
    ): GpuMesh {
        val cached = muscleMeshCache[key]
        if (cached != null && lastMeshPose == pose && lastMeshMovementId == inputState.movement?.id) {
            return cached
        }
        val worldPts = buildMuscleWorldPts(muscle, side, pose)
        return MeshBuilder.updateDynamicMuscleMesh(worldPts, muscle.baseRadius, muscle.architecture, bulge).also {
            muscleMeshCache[key] = it
        }
    }

    private fun drawMusclesAndCollectTargets(
        movement: MovementDef?,
        livePose: JointPose,
        easedT: Float,
        camPos: Vec3,
        selectedStructureId: String?,
        showAllOnHome: Boolean,
        customActive: Boolean,
        customRig: CustomSkeletonRig?,
        customByMuscle: Map<String, List<ImportedMeshRecord>>,
        newHitTargets: MutableList<HitTarget>,
        projectedAnchorByStructId: MutableMap<String, Vec3>
    ) {
        val involvementByKey = HashMap<String, StructureInvolvement>()
        val involvedMuscleIds = HashSet<String>()
        val structLookup = HashMap<String, String>()
        movement?.structures?.forEach { st ->
            if (st.muscleId != null) {
                involvedMuscleIds.add(st.muscleId)
                if (st.side != null) {
                    involvementByKey["${st.muscleId}_${st.side.name}"] = st
                    structLookup["${st.muscleId}_${st.side.name}"] = st.id
                } else {
                    involvementByKey[st.muscleId] = st
                    structLookup[st.muscleId] = st.id
                }
            }
        }
        activeStructureIds = structLookup

        val isPreviewOrSim = movement != null
        // Requirement 4: On Home / Region Hub, hide ALL muscles by default unless user explicitly toggles Muscles: On
        if (!isPreviewOrSim && !showAllOnHome) {
            return
        }

        val hasSelection = selectedStructureId != null
        val deferredTranslucent = ArrayList<() -> Unit>()

        if (lastMeshPose != livePose || lastMeshMovementId != movement?.id) {
            muscleMeshCache.clear()
        }

        // Smart visibility set for simulations/previews: ONLY participating muscles show!
        val showOnly = movement?.showOnlyMuscleIds
        val renderMuscleIds: Set<String>? = if (isPreviewOrSim) {
            if (showOnly != null) showOnly else involvedMuscleIds
        } else {
            null
        }

        for (muscle in ALL_MUSCLES) {
            if (renderMuscleIds != null && muscle.id !in renderMuscleIds) continue

            val customRecords = if (customActive) customByMuscle[muscle.id] else null

            // Home / Region Hub with Muscles: ON
            if (!isPreviewOrSim) {
                if (!customRecords.isNullOrEmpty() && customRig != null) {
                    for (rec in customRecords) {
                        val gpu = customGpuMeshCache[rec.id] ?: continue
                        val pivotId = CustomSkeletonRig.pivotForMuscle(muscle, Side.LEFT, rec.fileName)
                        val modelCopy = FloatArray(16)
                        customRig.computeMeshModelMatrix(pivotId, modelCopy)
                        deferredTranslucent.add {
                            drawCustomMuscle(gpu, modelCopy, camPos, COLOR_ACTIVE, 0.56f, 0f)
                        }
                    }
                    continue
                }
                val sides = if (muscle.sideMode == SideMode.BILATERAL) listOf(Side.LEFT, Side.RIGHT) else listOf(Side.LEFT)
                for (side in sides) {
                    if (!customRecords.isNullOrEmpty() && side == Side.LEFT) {
                        for (rec in customRecords) {
                            val gpu = customGpuMeshCache[rec.id] ?: continue
                            val modelCopy = FloatArray(16)
                            composeStandaloneModel(rig.worldMatrices.getValue(muscle.originAttach.bone), rec.geometry, rec.transform, modelCopy)
                            deferredTranslucent.add {
                                drawCustomMuscle(gpu, modelCopy, camPos, COLOR_ACTIVE, 0.56f, 0f)
                            }
                        }
                        continue
                    }
                    val cacheKey = "${muscle.id}_${side.name}"
                    val mesh = getOrBuildMuscleMesh(cacheKey, muscle, side, livePose, 0.94f)
                    val isBip = muscle.architecture == MuscleArchitecture.BIPENNATE
                    deferredTranslucent.add {
                        drawMuscle(mesh, camPos, COLOR_ACTIVE, 0.44f, isBip, true, 0f)
                    }
                }
                continue
            }

            // Simulation / Preview: draw custom co-registered muscles if present (all sides uploaded!)
            if (!customRecords.isNullOrEmpty() && customRig != null) {
                for (rec in customRecords) {
                    val gpu = customGpuMeshCache[rec.id] ?: continue
                    val inferredSide = CustomSkeletonRig.inferSideFromFileName(rec.fileName, Side.LEFT)
                    val inv = involvementByKey["${muscle.id}_${inferredSide.name}"] ?: involvementByKey[muscle.id]
                    val isSelected = inv != null && inv.id == selectedStructureId
                    val color = when {
                        isSelected -> COLOR_SELECTED
                        inv != null -> colorForState(inv.state)
                        else -> COLOR_ACTIVE
                    }
                    val alpha = when {
                        isSelected -> 1.0f
                        hasSelection && inv != null -> 0.34f
                        else -> 0.96f
                    }
                    val pivotId = CustomSkeletonRig.pivotForMuscle(muscle, inferredSide, rec.fileName)
                    val modelCopy = FloatArray(16)
                    customRig.computeMeshModelMatrix(pivotId, modelCopy)
                    val selGlow = if (isSelected) 1f else 0f
                    if (alpha >= 0.9f) {
                        drawCustomMuscle(gpu, modelCopy, camPos, color, alpha, selGlow)
                    } else {
                        deferredTranslucent.add {
                            drawCustomMuscle(gpu, modelCopy, camPos, color, alpha, selGlow)
                        }
                    }

                    // Project center of this custom muscle mesh for raycast tap hit-target & leader anchor
                    val midWorld = customRig.transformPackPoint(pivotId, rec.geometry.bboxMin.lerp(rec.geometry.bboxMax, 0.5f))
                    val screen = project(midWorld)
                    if (screen != null) {
                        newHitTargets.add(HitTarget(muscle.id, inferredSide, screen.first, screen.second))
                        if (inv != null && !projectedAnchorByStructId.containsKey(inv.id)) {
                            projectedAnchorByStructId[inv.id] = midWorld
                        }
                    }
                }
                continue
            }

            // Procedural fallback (used in Procedural mode OR for any of the tiny muscles missing from BodyParts3D!)
            val sides = if (movement.id == "preview_dorsal_interossei" || movement.id == "preview_sartorius") {
                listOf(Side.LEFT)
            } else if (muscle.sideMode == SideMode.BILATERAL) {
                listOf(Side.LEFT, Side.RIGHT)
            } else {
                listOf(Side.LEFT)
            }

            for (side in sides) {
                val inv = involvementByKey["${muscle.id}_${side.name}"] ?: involvementByKey[muscle.id]
                val isSelected = inv != null && inv.id == selectedStructureId
                val color = when {
                    isSelected -> COLOR_SELECTED
                    inv != null -> colorForState(inv.state)
                    showOnly != null -> COLOR_ACTIVE
                    else -> COLOR_ACTIVE
                }
                val alpha = when {
                    isSelected -> 1.0f
                    hasSelection && inv != null -> 0.34f
                    else -> 0.96f
                }

                if (!customRecords.isNullOrEmpty() && side == Side.LEFT) {
                    // Single standalone custom muscle overlay
                    for (rec in customRecords) {
                        val gpu = customGpuMeshCache[rec.id] ?: continue
                        val modelCopy = FloatArray(16)
                        composeStandaloneModel(rig.worldMatrices.getValue(muscle.originAttach.bone), rec.geometry, rec.transform, modelCopy)
                        val selGlow = if (isSelected) 1f else 0f
                        if (alpha >= 0.9f) {
                            drawCustomMuscle(gpu, modelCopy, camPos, color, alpha, selGlow)
                        } else {
                            deferredTranslucent.add {
                                drawCustomMuscle(gpu, modelCopy, camPos, color, alpha, selGlow)
                            }
                        }
                        val midWorld = Vec3(modelCopy[12], modelCopy[13], modelCopy[14])
                        project(midWorld)?.let { sc ->
                            newHitTargets.add(HitTarget(muscle.id, side, sc.first, sc.second))
                            if (inv != null && !projectedAnchorByStructId.containsKey(inv.id)) {
                                projectedAnchorByStructId[inv.id] = midWorld
                            }
                        }
                    }
                    continue
                }

                val bulge = when {
                    inv?.state == MuscleStateType.CONTRACTING -> 1.0f + easedT * 0.22f
                    inv?.state == MuscleStateType.LENGTHENING -> 1.0f - easedT * 0.12f
                    else -> 1.0f
                }
                val isBip = muscle.architecture == MuscleArchitecture.BIPENNATE
                val cacheKey = "${muscle.id}_${side.name}"
                val mesh = getOrBuildMuscleMesh(cacheKey, muscle, side, livePose, bulge)

                if (alpha >= 0.9f) {
                    drawMuscle(mesh, camPos, color, alpha, isBip, true, if (isSelected) 1f else 0f)
                } else {
                    deferredTranslucent.add {
                        drawMuscle(mesh, camPos, color, alpha, isBip, true, if (isSelected) 1f else 0f)
                    }
                }

                val worldPts = buildMuscleWorldPts(muscle, side, livePose)
                val midWorld = if (worldPts.size == 2) worldPts[0].lerp(worldPts[1], 0.5f) else worldPts[worldPts.size / 2]
                project(midWorld)?.let { screen ->
                    newHitTargets.add(HitTarget(muscle.id, side, screen.first, screen.second))
                    if (inv != null && !projectedAnchorByStructId.containsKey(inv.id)) {
                        projectedAnchorByStructId[inv.id] = midWorld
                    }
                }
            }
        }

        if (deferredTranslucent.isNotEmpty()) {
            GLES20.glDepthMask(false)
            deferredTranslucent.forEach { it() }
            GLES20.glDepthMask(true)
        }

        lastMeshPose = livePose
        lastMeshMovementId = movement?.id
    }

    private fun buildMuscleWorldPts(muscle: MuscleDef, side: Side, pose: JointPose): List<Vec3> {
        val pfLift = if (muscle.region == MuscleRegion.PELVIC_FLOOR) pose.pelvicFloorLiftY else 0f
        val pts = ArrayList<Vec3>(2 + muscle.midOffsets.size)
        pts.add(rig.resolveAttachment(muscle.originAttach, side, pfLift))
        for (mid in muscle.midOffsets) {
            pts.add(rig.resolveAttachment(mid, side, pfLift))
        }
        pts.add(rig.resolveAttachment(muscle.insertionAttach, side, pfLift))
        return pts
    }

    private fun drawBone(
        mesh: GpuMesh,
        model: FloatArray,
        camPos: Vec3,
        color: FloatArray,
        alpha: Float,
        isGhost: Boolean
    ) {
        GLES20.glUseProgram(boneProgram)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)

        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(boneProgram, "uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(boneProgram, "uModel"), 1, false, model, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(boneProgram, "uBaseColor"), 1, color, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(boneProgram, "uCameraPos"), camPos.x, camPos.y, camPos.z)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(boneProgram, "uAlpha"), alpha)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(boneProgram, "uIsGhost"), if (isGhost) 1f else 0f)

        val posLoc = GLES20.glGetAttribLocation(boneProgram, "aPosition")
        val normLoc = GLES20.glGetAttribLocation(boneProgram, "aNormal")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(normLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.vertexBuffer)
        GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuffer)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indexCount, GLES20.GL_UNSIGNED_SHORT, mesh.indexBuffer)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(normLoc)
    }

    private fun drawMuscle(
        mesh: GpuMesh,
        camPos: Vec3,
        color: FloatArray,
        alpha: Float,
        isBipennate: Boolean,
        hasTendonEnds: Boolean,
        selectedGlow: Float
    ) {
        GLES20.glUseProgram(muscleProgram)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(muscleProgram, "uMVP"), 1, false, vpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(muscleProgram, "uModel"), 1, false, identityMatrix, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(muscleProgram, "uBaseColor"), 1, color, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(muscleProgram, "uCameraPos"), camPos.x, camPos.y, camPos.z)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uAlpha"), alpha)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uPennateMode"), if (isBipennate) 1f else 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uHasTendonEnds"), if (hasTendonEnds) 1f else 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uSelectedGlow"), selectedGlow)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uUseWorldStria"), 0f)

        val posLoc = GLES20.glGetAttribLocation(muscleProgram, "aPosition")
        val normLoc = GLES20.glGetAttribLocation(muscleProgram, "aNormal")
        val uvLoc = GLES20.glGetAttribLocation(muscleProgram, "aUv")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(normLoc)
        GLES20.glEnableVertexAttribArray(uvLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.vertexBuffer)
        GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuffer)
        GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, 0, mesh.uvBuffer)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, mesh.indexCount, GLES20.GL_UNSIGNED_SHORT, mesh.indexBuffer)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(normLoc)
        GLES20.glDisableVertexAttribArray(uvLoc)
    }

    private fun syncCustomMeshCache(records: List<ImportedMeshRecord>) {
        val aliveIds = records.mapTo(HashSet()) { it.id }
        val iterator = customGpuMeshCache.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.key !in aliveIds) {
                entry.value.vertexBuffer.clear()
                entry.value.normalBuffer.clear()
                entry.value.uvBuffer.clear()
                iterator.remove()
            }
        }
        for (rec in records) {
            if (!customGpuMeshCache.containsKey(rec.id)) {
                customGpuMeshCache[rec.id] = GpuCustomMesh.fromParsed(rec.geometry)
            }
        }
    }

    private fun computeCustomRigSignature(
        records: List<ImportedMeshRecord>,
        mode: PackAlignmentMode,
        cal: GlobalPackCalibration
    ): Int {
        var h = mode.hashCode()
        h = 31 * h + cal.hashCode()
        h = 31 * h + records.size
        for (r in records) {
            h = 31 * h + r.id.hashCode()
            h = 31 * h + (r.slotId?.hashCode() ?: 0)
            h = 31 * h + if (r.visible) 1 else 0
        }
        return h
    }

    /**
     * Used ONLY in Single Standalone Mesh mode (when a user uploads 1 isolated mesh that needs
     * individual centering and fitting). Never used in Co-Registered Pack mode!
     */
    private fun composeStandaloneModel(
        parent: FloatArray,
        geometry: ParsedMeshGeometry,
        transform: ImportedMeshTransform,
        out: FloatArray
    ) {
        val center = geometry.bboxMin.lerp(geometry.bboxMax, 0.5f)
        val span = max(
            geometry.bboxMax.x - geometry.bboxMin.x,
            max(geometry.bboxMax.y - geometry.bboxMin.y, geometry.bboxMax.z - geometry.bboxMin.z)
        ).coerceAtLeast(1e-4f)
        val fitScale = (0.36f / span) * transform.scale

        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, 0f, transform.offsetY, 0f)
        Matrix.rotateM(tmpLocal, 0, transform.rotationYDeg, 0f, 1f, 0f)
        Matrix.scaleM(tmpLocal, 0, fitScale, fitScale, fitScale)
        Matrix.translateM(tmpLocal, 0, -center.x, -center.y, -center.z)
        Matrix.multiplyMM(out, 0, parent, 0, tmpLocal, 0)
    }

    private fun drawCustomBone(
        mesh: GpuCustomMesh,
        model: FloatArray,
        camPos: Vec3,
        color: FloatArray,
        alpha: Float,
        isGhost: Boolean
    ) {
        GLES20.glUseProgram(boneProgram)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(boneProgram, "uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(boneProgram, "uModel"), 1, false, model, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(boneProgram, "uBaseColor"), 1, color, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(boneProgram, "uCameraPos"), camPos.x, camPos.y, camPos.z)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(boneProgram, "uAlpha"), alpha)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(boneProgram, "uIsGhost"), if (isGhost) 1f else 0f)

        val posLoc = GLES20.glGetAttribLocation(boneProgram, "aPosition")
        val normLoc = GLES20.glGetAttribLocation(boneProgram, "aNormal")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(normLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.vertexBuffer)
        GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(normLoc)
    }

    private fun drawCustomMuscle(
        mesh: GpuCustomMesh,
        model: FloatArray,
        camPos: Vec3,
        color: FloatArray,
        alpha: Float,
        selectedGlow: Float
    ) {
        GLES20.glUseProgram(muscleProgram)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, model, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(muscleProgram, "uMVP"), 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(muscleProgram, "uModel"), 1, false, model, 0)
        GLES20.glUniform3fv(GLES20.glGetUniformLocation(muscleProgram, "uBaseColor"), 1, color, 0)
        GLES20.glUniform3f(GLES20.glGetUniformLocation(muscleProgram, "uCameraPos"), camPos.x, camPos.y, camPos.z)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uAlpha"), alpha)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uPennateMode"), 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uHasTendonEnds"), 0f)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uSelectedGlow"), selectedGlow)
        GLES20.glUniform1f(GLES20.glGetUniformLocation(muscleProgram, "uUseWorldStria"), 1f)

        val posLoc = GLES20.glGetAttribLocation(muscleProgram, "aPosition")
        val normLoc = GLES20.glGetAttribLocation(muscleProgram, "aNormal")
        val uvLoc = GLES20.glGetAttribLocation(muscleProgram, "aUv")
        GLES20.glEnableVertexAttribArray(posLoc)
        GLES20.glEnableVertexAttribArray(normLoc)
        GLES20.glEnableVertexAttribArray(uvLoc)
        GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.vertexBuffer)
        GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, 0, mesh.normalBuffer)
        GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, 0, mesh.uvBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, mesh.vertexCount)
        GLES20.glDisableVertexAttribArray(posLoc)
        GLES20.glDisableVertexAttribArray(normLoc)
        GLES20.glDisableVertexAttribArray(uvLoc)
    }

    private fun project(world: Vec3): Pair<Float, Float>? {
        val v = floatArrayOf(world.x, world.y, world.z, 1f)
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, vpMatrix, 0, v, 0)
        if (out[3] <= 0.001f) return null
        val ndcX = out[0] / out[3]
        val ndcY = out[1] / out[3]
        val sx = (ndcX * 0.5f + 0.5f) * viewportWidth
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportHeight
        return sx to sy
    }

    private fun smoothPingPong(t: Float): Float = 0.5f - 0.5f * cos(t * PI).toFloat()

    private fun shortestAngleDelta(from: Float, to: Float): Float {
        var d = (to - from) % 360f
        if (d > 180f) d -= 360f
        if (d < -180f) d += 360f
        return d
    }

    private fun createProgram(vs: String, fs: String): Int {
        val vShader = compileShader(GLES20.GL_VERTEX_SHADER, vs)
        val fShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
        if (vShader == 0 || fShader == 0) {
            if (vShader != 0) GLES20.glDeleteShader(vShader)
            if (fShader != 0) GLES20.glDeleteShader(fShader)
            return 0
        }
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vShader)
        GLES20.glAttachShader(program, fShader)
        GLES20.glLinkProgram(program)
        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            Log.e("AnatomyRenderer", "Program link failed: ${GLES20.glGetProgramInfoLog(program)}")
            GLES20.glDeleteProgram(program)
            GLES20.glDeleteShader(vShader)
            GLES20.glDeleteShader(fShader)
            return 0
        }
        GLES20.glDeleteShader(vShader)
        GLES20.glDeleteShader(fShader)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val compileStatus = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compileStatus, 0)
        if (compileStatus[0] == 0) {
            val label = if (type == GLES20.GL_VERTEX_SHADER) "vertex" else "fragment"
            Log.e("AnatomyRenderer", "Shader ($label) compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    private fun colorForState(state: MuscleStateType): FloatArray = when (state) {
        MuscleStateType.CONTRACTING -> COLOR_ACTIVE
        MuscleStateType.LENGTHENING -> COLOR_LENGTHENING
        MuscleStateType.WEAK -> COLOR_WEAK
        MuscleStateType.UNDER_TENSION -> COLOR_TENSION
        MuscleStateType.UNDER_COMPRESSION -> COLOR_COMPRESSION
    }

    companion object {
        private val IVORY_CT_BONE = floatArrayOf(0.918f, 0.886f, 0.816f)     // #EAE2D0
        private val TEAL_GHOST = floatArrayOf(0.306f, 0.804f, 0.769f)        // #4ECDC4
        private val COLOR_ACTIVE = floatArrayOf(0.722f, 0.227f, 0.196f)      // #B83A32
        private val COLOR_SELECTED = floatArrayOf(1.000f, 0.420f, 0.341f)    // #FF6B57
        private val COLOR_LENGTHENING = floatArrayOf(0.471f, 0.431f, 0.400f) // #786E66
        private val COLOR_WEAK = floatArrayOf(0.357f, 0.510f, 0.678f)        // #5B82AD
        private val COLOR_TENSION = floatArrayOf(0.863f, 0.510f, 0.204f)     // #DC8234
        private val COLOR_COMPRESSION = floatArrayOf(0.659f, 0.141f, 0.141f) // #A82424
    }
}
