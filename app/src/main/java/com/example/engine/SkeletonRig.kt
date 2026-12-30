package com.example.engine

import android.opengl.Matrix
import com.example.data.AttachmentPoint
import com.example.data.BoneId
import com.example.data.BoneId.*
import com.example.data.JointPose
import com.example.data.Side
import com.example.data.Vec3

class SkeletonRig {
    val worldMatrices: Map<BoneId, FloatArray> = BoneId.entries.associateWith { FloatArray(16) }

    fun solve(pose: JointPose) {
        val pelvis = worldMatrices.getValue(PELVIS)
        Matrix.setIdentityM(pelvis, 0)
        Matrix.translateM(pelvis, 0, 0f, 0.90f + pose.pelvisDropY, 0f)
        // Positive obliquity Z dips the right hemipelvis downward (Trendelenburg on left stance).
        Matrix.rotateM(pelvis, 0, -pose.pelvisObliquityZ, 0f, 0f, 1f)
        Matrix.rotateM(pelvis, 0, pose.pelvisTiltX, 1f, 0f, 0f)

        val sacrum = worldMatrices.getValue(SACRUM)
        Matrix.setIdentityM(sacrum, 0)
        Matrix.translateM(sacrum, 0, 0f, 0.03f, -0.075f)
        mul(pelvis, sacrum, sacrum)

        solveLeg(
            side = Side.LEFT,
            pelvis = pelvis,
            hipFlex = pose.hipFlexL,
            hipAbd = pose.hipAbdL,
            hipRot = pose.hipRotL,
            kneeFlex = pose.kneeFlexL,
            kneeVarus = pose.kneeVarusL,
            ankleDorsi = pose.ankleDorsiL,
            subtalarInv = pose.subtalarInvL,
            midfootFlatten = pose.midfootFlattenL,
            mtpExt = pose.mtpExtL
        )
        solveLeg(
            side = Side.RIGHT,
            pelvis = pelvis,
            hipFlex = pose.hipFlexR,
            hipAbd = pose.hipAbdR,
            hipRot = pose.hipRotR,
            kneeFlex = pose.kneeFlexR,
            kneeVarus = pose.kneeVarusR,
            ankleDorsi = pose.ankleDorsiR,
            subtalarInv = pose.subtalarInvR,
            midfootFlatten = pose.midfootFlattenR,
            mtpExt = pose.mtpExtR
        )
    }

    private fun solveLeg(
        side: Side,
        pelvis: FloatArray,
        hipFlex: Float,
        hipAbd: Float,
        hipRot: Float,
        kneeFlex: Float,
        kneeVarus: Float,
        ankleDorsi: Float,
        subtalarInv: Float,
        midfootFlatten: Float,
        mtpExt: Float
    ) {
        val s = if (side == Side.LEFT) 1f else -1f
        val femurId = if (side == Side.LEFT) FEMUR_L else FEMUR_R
        val patellaId = if (side == Side.LEFT) PATELLA_L else PATELLA_R
        val tibiaId = if (side == Side.LEFT) TIBIA_L else TIBIA_R
        val fibulaId = if (side == Side.LEFT) FIBULA_L else FIBULA_R
        val talusId = if (side == Side.LEFT) TALUS_L else TALUS_R
        val calcId = if (side == Side.LEFT) CALCANEUS_L else CALCANEUS_R
        val midId = if (side == Side.LEFT) MIDFOOT_L else MIDFOOT_R
        val metaId = if (side == Side.LEFT) METATARSALS_L else METATARSALS_R
        val toesId = if (side == Side.LEFT) TOES_L else TOES_R

        val femur = worldMatrices.getValue(femurId)
        val local = FloatArray(16)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, s * 0.095f, -0.02f, 0f)
        // Flexion swings distal femur (+Z anterior) -> negative X rotation
        Matrix.rotateM(local, 0, -hipFlex, 1f, 0f, 0f)
        // Abduction moves distal left femur (+X outward) -> positive Z rotation on left
        Matrix.rotateM(local, 0, s * hipAbd, 0f, 0f, 1f)
        // External rotation on left turns anterior face outward (+X) -> positive Y rotation
        Matrix.rotateM(local, 0, s * hipRot, 0f, 1f, 0f)
        mul(pelvis, local, femur)

        val patella = worldMatrices.getValue(patellaId)
        Matrix.setIdentityM(local, 0)
        // Subtle patellar tracking shift with flexion
        val patY = -0.415f - (kneeFlex / 135f) * 0.028f
        val patZ = 0.056f - (kneeFlex / 135f) * 0.016f
        Matrix.translateM(local, 0, 0f, patY, patZ)
        Matrix.rotateM(local, 0, kneeFlex * 0.42f, 1f, 0f, 0f)
        mul(femur, local, patella)

        val tibia = worldMatrices.getValue(tibiaId)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, 0f, -0.43f, 0f)
        // Knee flexion swings distal tibia posteriorly (-Z) -> positive X rotation
        Matrix.rotateM(local, 0, kneeFlex, 1f, 0f, 0f)
        // Genu varum bows knees outward (hip abducted, tibia angles medially back to midline)
        Matrix.rotateM(local, 0, -s * kneeVarus, 0f, 0f, 1f)
        mul(femur, local, tibia)

        val fibula = worldMatrices.getValue(fibulaId)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, s * 0.030f, -0.025f, -0.015f)
        mul(tibia, local, fibula)

        val talus = worldMatrices.getValue(talusId)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, 0f, -0.39f, 0f)
        // Dorsiflexion lifts forefoot (+Z upward) -> negative X rotation
        Matrix.rotateM(local, 0, -ankleDorsi, 1f, 0f, 0f)
        mul(tibia, local, talus)

        val calc = worldMatrices.getValue(calcId)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, 0f, -0.035f, -0.025f)
        // Inversion turns sole medially -> rotates around Z (-s * inv)
        Matrix.rotateM(local, 0, -s * subtalarInv, 0f, 0f, 1f)
        // Subtle adduction coupling in inversion
        Matrix.rotateM(local, 0, -s * subtalarInv * 0.25f, 0f, 1f, 0f)
        mul(talus, local, calc)

        val mid = worldMatrices.getValue(midId)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, 0f, -0.010f - midfootFlatten * 0.016f, 0.072f)
        Matrix.rotateM(local, 0, -midfootFlatten * 12f, 1f, 0f, 0f)
        mul(calc, local, mid)

        val meta = worldMatrices.getValue(metaId)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, 0f, -0.006f + midfootFlatten * 0.008f, 0.052f)
        Matrix.rotateM(local, 0, midfootFlatten * 10f, 1f, 0f, 0f)
        mul(mid, local, meta)

        val toes = worldMatrices.getValue(toesId)
        Matrix.setIdentityM(local, 0)
        Matrix.translateM(local, 0, 0f, -0.007f, 0.068f)
        // MTP extension lifts toes upward -> negative X rotation
        Matrix.rotateM(local, 0, -mtpExt, 1f, 0f, 0f)
        mul(meta, local, toes)
    }

    fun transformPoint(bone: BoneId, offset: Vec3, extraY: Float = 0f): Vec3 {
        val m = worldMatrices.getValue(bone)
        val inVec = floatArrayOf(offset.x, offset.y, offset.z, 1f)
        val outVec = FloatArray(4)
        Matrix.multiplyMV(outVec, 0, m, 0, inVec, 0)
        return Vec3(outVec[0], outVec[1] + extraY, outVec[2])
    }

    fun resolveAttachment(ap: AttachmentPoint, side: Side, pelvicFloorLiftY: Float = 0f): Vec3 {
        val bone = if (side == Side.LEFT) ap.bone else mirrorBone(ap.bone)
        val x = if (side == Side.LEFT) ap.offset.x else -ap.offset.x
        val isPelvicFloorBone = ap.bone == BoneId.PELVIS || ap.bone == BoneId.SACRUM
        val extraY = if (isPelvicFloorBone) pelvicFloorLiftY else 0f
        return transformPoint(bone, Vec3(x, ap.offset.y, ap.offset.z), extraY)
    }

    private fun mirrorBone(b: BoneId): BoneId = when (b) {
        FEMUR_L -> FEMUR_R
        PATELLA_L -> PATELLA_R
        TIBIA_L -> TIBIA_R
        FIBULA_L -> FIBULA_R
        TALUS_L -> TALUS_R
        CALCANEUS_L -> CALCANEUS_R
        MIDFOOT_L -> MIDFOOT_R
        METATARSALS_L -> METATARSALS_R
        TOES_L -> TOES_R
        else -> b
    }

    private fun mul(parent: FloatArray, child: FloatArray, out: FloatArray) {
        val tmp = FloatArray(16)
        Matrix.multiplyMM(tmp, 0, parent, 0, child, 0)
        System.arraycopy(tmp, 0, out, 0, 16)
    }

    companion object {
        fun lerpPose(a: JointPose, b: JointPose, t: Float): JointPose {
            fun l(x: Float, y: Float) = x + (y - x) * t
            return JointPose(
                pelvisTiltX = l(a.pelvisTiltX, b.pelvisTiltX),
                pelvisObliquityZ = l(a.pelvisObliquityZ, b.pelvisObliquityZ),
                pelvisDropY = l(a.pelvisDropY, b.pelvisDropY),
                pelvicFloorLiftY = l(a.pelvicFloorLiftY, b.pelvicFloorLiftY),
                hipFlexL = l(a.hipFlexL, b.hipFlexL),
                hipFlexR = l(a.hipFlexR, b.hipFlexR),
                hipAbdL = l(a.hipAbdL, b.hipAbdL),
                hipAbdR = l(a.hipAbdR, b.hipAbdR),
                hipRotL = l(a.hipRotL, b.hipRotL),
                hipRotR = l(a.hipRotR, b.hipRotR),
                kneeFlexL = l(a.kneeFlexL, b.kneeFlexL),
                kneeFlexR = l(a.kneeFlexR, b.kneeFlexR),
                kneeVarusL = l(a.kneeVarusL, b.kneeVarusL),
                kneeVarusR = l(a.kneeVarusR, b.kneeVarusR),
                ankleDorsiL = l(a.ankleDorsiL, b.ankleDorsiL),
                ankleDorsiR = l(a.ankleDorsiR, b.ankleDorsiR),
                subtalarInvL = l(a.subtalarInvL, b.subtalarInvL),
                subtalarInvR = l(a.subtalarInvR, b.subtalarInvR),
                midfootFlattenL = l(a.midfootFlattenL, b.midfootFlattenL),
                midfootFlattenR = l(a.midfootFlattenR, b.midfootFlattenR),
                mtpExtL = l(a.mtpExtL, b.mtpExtL),
                mtpExtR = l(a.mtpExtR, b.mtpExtR),
                halluxValgusDegL = l(a.halluxValgusDegL, b.halluxValgusDegL),
                halluxValgusDegR = l(a.halluxValgusDegR, b.halluxValgusDegR)
            )
        }
    }
}
