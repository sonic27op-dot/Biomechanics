package com.example.engine

import android.opengl.Matrix
import com.example.data.*
import kotlin.math.abs

enum class CustomPivotId {
    PELVIS,
    HIP_L, HIP_R,
    KNEE_L, KNEE_R,
    ANKLE_L, ANKLE_R,
    SUBTALAR_L, SUBTALAR_R,
    TOE_L, TOE_R
}

/**
 * Built once whenever imported meshes, alignment mode, or global calibration change.
 * Holds ONE uniform global pack matrix + real anatomical joint pivots computed directly
 * from the normalized imported bone bounding boxes so that at rotation = (0,0,0) every
 * imported bone & muscle aligns with zero gaps.
 */
class CustomSkeletonRig(
    val packMatrix: FloatArray,
    val combinedBounds: Aabb,
    val boneBoxes: Map<BoneId, Aabb>,
    val neutralPivots: Map<CustomPivotId, Vec3>,
    val isPackMode: Boolean
) {
    val pivotWorldMatrices: Map<CustomPivotId, FloatArray> =
        CustomPivotId.entries.associateWith { FloatArray(16) }

    // Scratch arrays reused per frame (zero GC pressure during 60fps playback)
    private val tmpLocal = FloatArray(16)
    private val tmpMul = FloatArray(16)
    private val tmpInvPivot = FloatArray(16)

    fun solve(pose: JointPose) {
        val pelvisP = neutralPivots.getValue(CustomPivotId.PELVIS)
        val pelvis = pivotWorldMatrices.getValue(CustomPivotId.PELVIS)
        Matrix.setIdentityM(pelvis, 0)
        Matrix.translateM(pelvis, 0, pelvisP.x, pelvisP.y + pose.pelvisDropY, pelvisP.z)
        Matrix.rotateM(pelvis, 0, -pose.pelvisObliquityZ, 0f, 0f, 1f)
        Matrix.rotateM(pelvis, 0, pose.pelvisTiltX, 1f, 0f, 0f)

        solveLegChain(
            side = Side.LEFT,
            pelvisMatrix = pelvis,
            pelvisP = pelvisP,
            hipFlex = pose.hipFlexL,
            hipAbd = pose.hipAbdL,
            hipRot = pose.hipRotL,
            kneeFlex = pose.kneeFlexL,
            kneeVarus = pose.kneeVarusL,
            ankleDorsi = pose.ankleDorsiL,
            subtalarInv = pose.subtalarInvL,
            mtpExt = pose.mtpExtL
        )
        solveLegChain(
            side = Side.RIGHT,
            pelvisMatrix = pelvis,
            pelvisP = pelvisP,
            hipFlex = pose.hipFlexR,
            hipAbd = pose.hipAbdR,
            hipRot = pose.hipRotR,
            kneeFlex = pose.kneeFlexR,
            kneeVarus = pose.kneeVarusR,
            ankleDorsi = pose.ankleDorsiR,
            subtalarInv = pose.subtalarInvR,
            mtpExt = pose.mtpExtR
        )
    }

    private fun solveLegChain(
        side: Side,
        pelvisMatrix: FloatArray,
        pelvisP: Vec3,
        hipFlex: Float,
        hipAbd: Float,
        hipRot: Float,
        kneeFlex: Float,
        kneeVarus: Float,
        ankleDorsi: Float,
        subtalarInv: Float,
        mtpExt: Float
    ) {
        val s = if (side == Side.LEFT) 1f else -1f
        val hipId = if (side == Side.LEFT) CustomPivotId.HIP_L else CustomPivotId.HIP_R
        val kneeId = if (side == Side.LEFT) CustomPivotId.KNEE_L else CustomPivotId.KNEE_R
        val ankleId = if (side == Side.LEFT) CustomPivotId.ANKLE_L else CustomPivotId.ANKLE_R
        val subId = if (side == Side.LEFT) CustomPivotId.SUBTALAR_L else CustomPivotId.SUBTALAR_R
        val toeId = if (side == Side.LEFT) CustomPivotId.TOE_L else CustomPivotId.TOE_R

        val hipP = neutralPivots.getValue(hipId)
        val kneeP = neutralPivots.getValue(kneeId)
        val ankleP = neutralPivots.getValue(ankleId)
        val subP = neutralPivots.getValue(subId)
        val toeP = neutralPivots.getValue(toeId)

        // Hip pivot (child of pelvis)
        val hipMat = pivotWorldMatrices.getValue(hipId)
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, hipP.x - pelvisP.x, hipP.y - pelvisP.y, hipP.z - pelvisP.z)
        Matrix.rotateM(tmpLocal, 0, -hipFlex, 1f, 0f, 0f)
        Matrix.rotateM(tmpLocal, 0, s * hipAbd, 0f, 0f, 1f)
        Matrix.rotateM(tmpLocal, 0, s * hipRot, 0f, 1f, 0f)
        Matrix.multiplyMM(hipMat, 0, pelvisMatrix, 0, tmpLocal, 0)

        // Knee pivot (child of hip)
        val kneeMat = pivotWorldMatrices.getValue(kneeId)
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, kneeP.x - hipP.x, kneeP.y - hipP.y, kneeP.z - hipP.z)
        Matrix.rotateM(tmpLocal, 0, kneeFlex, 1f, 0f, 0f)
        Matrix.rotateM(tmpLocal, 0, -s * kneeVarus, 0f, 0f, 1f)
        Matrix.multiplyMM(kneeMat, 0, hipMat, 0, tmpLocal, 0)

        // Ankle pivot (child of knee)
        val ankleMat = pivotWorldMatrices.getValue(ankleId)
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, ankleP.x - kneeP.x, ankleP.y - kneeP.y, ankleP.z - kneeP.z)
        Matrix.rotateM(tmpLocal, 0, -ankleDorsi, 1f, 0f, 0f)
        Matrix.multiplyMM(ankleMat, 0, kneeMat, 0, tmpLocal, 0)

        // Subtalar pivot (child of ankle)
        val subMat = pivotWorldMatrices.getValue(subId)
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, subP.x - ankleP.x, subP.y - ankleP.y, subP.z - ankleP.z)
        Matrix.rotateM(tmpLocal, 0, -s * subtalarInv, 0f, 0f, 1f)
        Matrix.rotateM(tmpLocal, 0, -s * subtalarInv * 0.25f, 0f, 1f, 0f)
        Matrix.multiplyMM(subMat, 0, ankleMat, 0, tmpLocal, 0)

        // Toe pivot (child of subtalar)
        val toeMat = pivotWorldMatrices.getValue(toeId)
        Matrix.setIdentityM(tmpLocal, 0)
        Matrix.translateM(tmpLocal, 0, toeP.x - subP.x, toeP.y - subP.y, toeP.z - subP.z)
        Matrix.rotateM(tmpLocal, 0, -mtpExt, 1f, 0f, 0f)
        Matrix.multiplyMM(toeMat, 0, subMat, 0, tmpLocal, 0)
    }

    /**
     * Computes exact mesh world matrix by subtracting the parent pivot's neutral world position:
     *   out = pivotWorld * translate(-neutralPivot) * packMatrix
     * At neutral pose (all rotations = 0), pivotWorld * translate(-neutralPivot) == I,
     * preserving exact zero-gap CT scan alignment.
     */
    fun computeMeshModelMatrix(pivotId: CustomPivotId, out: FloatArray) {
        val pivotNeutral = neutralPivots.getValue(pivotId)
        val pivotWorld = pivotWorldMatrices.getValue(pivotId)
        Matrix.setIdentityM(tmpInvPivot, 0)
        Matrix.translateM(tmpInvPivot, 0, -pivotNeutral.x, -pivotNeutral.y, -pivotNeutral.z)
        Matrix.multiplyMM(tmpMul, 0, pivotWorld, 0, tmpInvPivot, 0)
        Matrix.multiplyMM(out, 0, tmpMul, 0, packMatrix, 0)
    }

    /**
     * Computes a transformed point inside a bone's animated pivot frame from a raw pack-space point.
     */
    fun transformPackPoint(pivotId: CustomPivotId, rawPoint: Vec3): Vec3 {
        val m = FloatArray(16)
        computeMeshModelMatrix(pivotId, m)
        val inp = floatArrayOf(rawPoint.x, rawPoint.y, rawPoint.z, 1f)
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, m, 0, inp, 0)
        return Vec3(out[0], out[1], out[2])
    }

    /**
     * Transforms a point defined in normalized pack-world space (neutral pose) by the pivot's
     * current animation delta, used for procedural fallback muscles anchored to CT bone boxes.
     */
    fun transformNormalizedPoint(pivotId: CustomPivotId, neutralPoint: Vec3): Vec3 {
        val pivotNeutral = neutralPivots.getValue(pivotId)
        val pivotWorld = pivotWorldMatrices.getValue(pivotId)
        val dx = neutralPoint.x - pivotNeutral.x
        val dy = neutralPoint.y - pivotNeutral.y
        val dz = neutralPoint.z - pivotNeutral.z
        val out = FloatArray(4)
        Matrix.multiplyMV(out, 0, pivotWorld, 0, floatArrayOf(dx, dy, dz, 1f), 0)
        return Vec3(out[0], out[1], out[2])
    }

    companion object {
        // Matches procedural rig height (pelvis ~0.90m, iliac crest ~1.06m, feet at 0.0m)
        const val TARGET_PACK_HEIGHT = 1.06f

        fun pivotForBone(boneId: BoneId): CustomPivotId = when (boneId) {
            BoneId.PELVIS, BoneId.SACRUM -> CustomPivotId.PELVIS
            BoneId.FEMUR_L, BoneId.PATELLA_L -> CustomPivotId.HIP_L
            BoneId.FEMUR_R, BoneId.PATELLA_R -> CustomPivotId.HIP_R
            BoneId.TIBIA_L, BoneId.FIBULA_L -> CustomPivotId.KNEE_L
            BoneId.TIBIA_R, BoneId.FIBULA_R -> CustomPivotId.KNEE_R
            BoneId.TALUS_L -> CustomPivotId.ANKLE_L
            BoneId.TALUS_R -> CustomPivotId.ANKLE_R
            BoneId.CALCANEUS_L, BoneId.MIDFOOT_L, BoneId.METATARSALS_L -> CustomPivotId.SUBTALAR_L
            BoneId.CALCANEUS_R, BoneId.MIDFOOT_R, BoneId.METATARSALS_R -> CustomPivotId.SUBTALAR_R
            BoneId.TOES_L -> CustomPivotId.TOE_L
            BoneId.TOES_R -> CustomPivotId.TOE_R
        }

        fun inferSideFromFileName(fileName: String?, fallback: Side): Side {
            // Tokenize filename stem so substrings like "_longus", "_lateralis", or "_rectus" don't misread as "_l" or "_r"
            val stem = fileName
                ?.substringAfterLast('/')
                ?.substringAfterLast('\\')
                ?.substringBeforeLast('.')
                ?.lowercase()
                .orEmpty()
            val tokens = stem.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
            return when {
                "r" in tokens || "right" in tokens || "dx" in tokens -> Side.RIGHT
                "l" in tokens || "left" in tokens || "sx" in tokens -> Side.LEFT
                else -> fallback
            }
        }

        fun pivotForMuscle(muscle: MuscleDef, side: Side, fileNameHint: String? = null): CustomPivotId {
            val explicitSide = inferSideFromFileName(fileNameHint, side)
            val bone = if (explicitSide == Side.LEFT) {
                muscle.originAttach.bone
            } else {
                when (muscle.originAttach.bone) {
                    BoneId.FEMUR_L -> BoneId.FEMUR_R
                    BoneId.PATELLA_L -> BoneId.PATELLA_R
                    BoneId.TIBIA_L -> BoneId.TIBIA_R
                    BoneId.FIBULA_L -> BoneId.FIBULA_R
                    BoneId.TALUS_L -> BoneId.TALUS_R
                    BoneId.CALCANEUS_L -> BoneId.CALCANEUS_R
                    BoneId.MIDFOOT_L -> BoneId.MIDFOOT_R
                    BoneId.METATARSALS_L -> BoneId.METATARSALS_R
                    BoneId.TOES_L -> BoneId.TOES_R
                    else -> muscle.originAttach.bone
                }
            }
            return pivotForBone(bone)
        }

        fun build(
            records: List<ImportedMeshRecord>,
            packMode: PackAlignmentMode,
            calibration: GlobalPackCalibration
        ): CustomSkeletonRig {
            val activeRecords = records.filter { it.visible }
            val boneRecords = activeRecords.filter { rec ->
                rec.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.kind == MeshSlotKind.BONE } == true
            }
            val boundsSource = if (boneRecords.isNotEmpty()) boneRecords else activeRecords

            val rawCombined = if (boundsSource.isNotEmpty()) {
                var acc = Aabb(boundsSource.first().geometry.bboxMin, boundsSource.first().geometry.bboxMax)
                for (i in 1 until boundsSource.size) {
                    acc = acc.expand(Aabb(boundsSource[i].geometry.bboxMin, boundsSource[i].geometry.bboxMax))
                }
                acc
            } else {
                Aabb(Vec3(-0.2f, 0f, -0.15f), Vec3(0.2f, TARGET_PACK_HEIGHT, 0.2f))
            }

            val rawCenter = rawCombined.center
            val rawHeight = rawCombined.size.y.coerceAtLeast(1e-4f)
            val baseScale = TARGET_PACK_HEIGHT / rawHeight
            val finalScale = baseScale * calibration.scale.coerceIn(0.25f, 3.0f)

            val packMat = FloatArray(16)
            Matrix.setIdentityM(packMat, 0)
            Matrix.translateM(packMat, 0, 0f, calibration.offsetY, 0f)
            if (calibration.flipY180) {
                Matrix.rotateM(packMat, 0, 180f, 0f, 1f, 0f)
            }
            Matrix.scaleM(packMat, 0, finalScale, finalScale, finalScale)
            Matrix.translateM(packMat, 0, -rawCenter.x, -rawCombined.min.y, -rawCenter.z)

            // Compute normalized AABB for combined rig and each mapped BoneId
            val normCombined = transformAabb(rawCombined, packMat)
            val boneBoxes = HashMap<BoneId, Aabb>()
            for (rec in boneRecords) {
                val boneId = rec.slotId?.let { MeshSlotCatalog.SLOT_BY_ID[it]?.boneId } ?: continue
                val normBox = transformAabb(Aabb(rec.geometry.bboxMin, rec.geometry.bboxMax), packMat)
                val existing = boneBoxes[boneId]
                boneBoxes[boneId] = if (existing != null) existing.expand(normBox) else normBox
            }

            // Compute true anatomical joint centers directly from normalized bone AABBs
            val pivots = HashMap<CustomPivotId, Vec3>()
            val pelvisBox = boneBoxes[BoneId.PELVIS]
            val pelvisP = Vec3(
                pelvisBox?.center?.x ?: 0f,
                pelvisBox?.center?.y ?: (normCombined.min.y + normCombined.size.y * 0.86f),
                pelvisBox?.center?.z ?: 0f
            )
            pivots[CustomPivotId.PELVIS] = pelvisP

            fun computeSidePivots(side: Side) {
                val s = if (side == Side.LEFT) 1f else -1f
                val femurBox = boneBoxes[if (side == Side.LEFT) BoneId.FEMUR_L else BoneId.FEMUR_R]
                val tibiaBox = boneBoxes[if (side == Side.LEFT) BoneId.TIBIA_L else BoneId.TIBIA_R]
                val talusBox = boneBoxes[if (side == Side.LEFT) BoneId.TALUS_L else BoneId.TALUS_R]
                val calcBox = boneBoxes[if (side == Side.LEFT) BoneId.CALCANEUS_L else BoneId.CALCANEUS_R]
                val midBox = boneBoxes[if (side == Side.LEFT) BoneId.MIDFOOT_L else BoneId.MIDFOOT_R]
                val metaBox = boneBoxes[if (side == Side.LEFT) BoneId.METATARSALS_L else BoneId.METATARSALS_R]
                val toeBox = boneBoxes[if (side == Side.LEFT) BoneId.TOES_L else BoneId.TOES_R]

                val hipP = if (femurBox != null) {
                    // Superior-medial head of femur: top 6% Y, shifted medially toward midline X=0
                    val medialSign = if (abs(femurBox.center.x) > 0.005f) {
                        if (femurBox.center.x > 0f) -1f else 1f
                    } else -s
                    Vec3(
                        x = femurBox.center.x + medialSign * femurBox.size.x * 0.24f,
                        y = femurBox.min.y + femurBox.size.y * 0.94f,
                        z = femurBox.center.z
                    )
                } else {
                    Vec3(s * 0.095f, normCombined.min.y + normCombined.size.y * 0.83f, 0f)
                }

                val kneeP = if (femurBox != null) {
                    // Distal condyle center of femur: bottom 5% Y
                    Vec3(
                        x = femurBox.center.x,
                        y = femurBox.min.y + femurBox.size.y * 0.05f,
                        z = femurBox.center.z
                    )
                } else if (tibiaBox != null) {
                    Vec3(tibiaBox.center.x, tibiaBox.max.y, tibiaBox.center.z)
                } else {
                    Vec3(hipP.x, normCombined.min.y + normCombined.size.y * 0.44f, hipP.z)
                }

                val ankleP = when {
                    talusBox != null -> Vec3(talusBox.center.x, talusBox.max.y - talusBox.size.y * 0.1f, talusBox.center.z)
                    tibiaBox != null -> Vec3(tibiaBox.center.x, tibiaBox.min.y + tibiaBox.size.y * 0.03f, tibiaBox.center.z)
                    else -> Vec3(kneeP.x, normCombined.min.y + normCombined.size.y * 0.07f, kneeP.z)
                }

                val subtalarP = when {
                    talusBox != null && calcBox != null -> Vec3(
                        x = (talusBox.center.x + calcBox.center.x) * 0.5f,
                        y = (talusBox.min.y + calcBox.max.y) * 0.5f,
                        z = (talusBox.center.z + calcBox.center.z) * 0.5f
                    )
                    calcBox != null -> Vec3(calcBox.center.x, calcBox.max.y, calcBox.center.z)
                    else -> Vec3(ankleP.x, (ankleP.y + normCombined.min.y) * 0.5f, ankleP.z)
                }

                val toeP = when {
                    metaBox != null -> Vec3(metaBox.center.x, metaBox.center.y, metaBox.max.z)
                    midBox != null -> Vec3(midBox.center.x, midBox.center.y, midBox.max.z)
                    toeBox != null -> Vec3(toeBox.center.x, toeBox.center.y, toeBox.min.z)
                    else -> Vec3(subtalarP.x, normCombined.min.y + 0.02f, normCombined.max.z * 0.72f)
                }

                pivots[if (side == Side.LEFT) CustomPivotId.HIP_L else CustomPivotId.HIP_R] = hipP
                pivots[if (side == Side.LEFT) CustomPivotId.KNEE_L else CustomPivotId.KNEE_R] = kneeP
                pivots[if (side == Side.LEFT) CustomPivotId.ANKLE_L else CustomPivotId.ANKLE_R] = ankleP
                pivots[if (side == Side.LEFT) CustomPivotId.SUBTALAR_L else CustomPivotId.SUBTALAR_R] = subtalarP
                pivots[if (side == Side.LEFT) CustomPivotId.TOE_L else CustomPivotId.TOE_R] = toeP
            }

            computeSidePivots(Side.LEFT)
            computeSidePivots(Side.RIGHT)

            return CustomSkeletonRig(
                packMatrix = packMat,
                combinedBounds = normCombined,
                boneBoxes = boneBoxes,
                neutralPivots = pivots,
                isPackMode = packMode == PackAlignmentMode.CO_REGISTERED_PACK
            )
        }

        fun transformAabb(box: Aabb, mat: FloatArray): Aabb {
            val corners = arrayOf(
                floatArrayOf(box.min.x, box.min.y, box.min.z, 1f),
                floatArrayOf(box.max.x, box.min.y, box.min.z, 1f),
                floatArrayOf(box.min.x, box.max.y, box.min.z, 1f),
                floatArrayOf(box.max.x, box.max.y, box.min.z, 1f),
                floatArrayOf(box.min.x, box.min.y, box.max.z, 1f),
                floatArrayOf(box.max.x, box.min.y, box.max.z, 1f),
                floatArrayOf(box.min.x, box.max.y, box.max.z, 1f),
                floatArrayOf(box.max.x, box.max.y, box.max.z, 1f)
            )
            val out = FloatArray(4)
            var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
            var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
            var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
            for (c in corners) {
                Matrix.multiplyMV(out, 0, mat, 0, c, 0)
                if (out[0] < minX) minX = out[0]; if (out[0] > maxX) maxX = out[0]
                if (out[1] < minY) minY = out[1]; if (out[1] > maxY) maxY = out[1]
                if (out[2] < minZ) minZ = out[2]; if (out[2] > maxZ) maxZ = out[2]
            }
            return Aabb(Vec3(minX, minY, minZ), Vec3(maxX, maxY, maxZ))
        }
    }
}
