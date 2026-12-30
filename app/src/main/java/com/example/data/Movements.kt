package com.example.data

import com.example.data.BoneId.*
import com.example.data.JointRegion.*
import com.example.data.MovementMode.*
import com.example.data.MuscleStateType.*

val ALL_MOVEMENTS: List<MovementDef> = listOf(
    // ── PELVIC FLOOR ─────────────────────────────────────────────────────
    MovementDef(
        id = "pf_contraction_lift",
        region = PELVIC_FLOOR,
        mode = KINEMATICS,
        title = "Pelvic floor contraction and lift",
        subtitle = "Levator ani sling elevates and closes pelvic hiatus",
        description = "Coordinated concentric contraction of the levator ani draws the anorectal junction anteriorly and cranially while closing the urogenital hiatus. The puborectalis forms a continuous U-shaped sling with no bony insertion posteriorly.",
        romText = "Range lift, no joint range.",
        camera = CameraPreset(target = Vec3(0f, 0.85f, 0.0f), distance = 0.72f, yawDeg = 20f, pitchDeg = -46f),
        startPose = JointPose(pelvicFloorLiftY = -0.008f),
        peakPose = JointPose(pelvicFloorLiftY = 0.028f),
        structures = listOf(
            StructureInvolvement(
                id = "pf_puborectalis",
                muscleId = "puborectalis",
                displayName = "Puborectalis",
                state = CONTRACTING,
                detail = "U-shaped sling from posterior pubic bones looping behind anorectal junction; lifts cranially and forward.",
                isPrimary = true
            ),
            StructureInvolvement(
                id = "pf_pubococcygeus_l",
                muscleId = "pubococcygeus",
                displayName = "Pubococcygeus (left)",
                state = CONTRACTING,
                detail = "Posterior pubis → coccyx; elevates central pelvic diaphragm.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "pf_pubococcygeus_r",
                muscleId = "pubococcygeus",
                displayName = "Pubococcygeus (right)",
                state = CONTRACTING,
                detail = "Posterior pubis → coccyx; balances bilateral visceral lift.",
                side = Side.RIGHT
            ),
            StructureInvolvement(
                id = "pf_iliococcygeus_l",
                muscleId = "iliococcygeus",
                displayName = "Iliococcygeus (left)",
                state = CONTRACTING,
                detail = "Ischial spine → anococcygeal raphe; reinforces posterior hammock.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "pf_iliococcygeus_r",
                muscleId = "iliococcygeus",
                displayName = "Iliococcygeus (right)",
                state = CONTRACTING,
                detail = "Ischial spine → anococcygeal raphe; stabilizes posterior floor.",
                side = Side.RIGHT
            ),
            StructureInvolvement(
                id = "pf_coccygeus",
                muscleId = "coccygeus",
                displayName = "Coccygeus",
                state = CONTRACTING,
                detail = "Ischial spine → sacrum/coccyx; completes posterosuperior wall."
            )
        )
    ),
    MovementDef(
        id = "pf_descent",
        region = PELVIC_FLOOR,
        mode = PATHOKINEMATICS,
        title = "Pelvic floor descent",
        subtitle = "Weakened levator ani sagging below normal sling height",
        description = "Under elevated intra-abdominal pressure with fatigued or denervated levator ani support, the pelvic diaphragm descends caudally and the anorectal angle widens. The teal ghost indicates the healthy baseline sling height.",
        romText = "Abnormal caudal drop · no joint range.",
        camera = CameraPreset(target = Vec3(0f, 0.83f, 0.0f), distance = 0.74f, yawDeg = 24f, pitchDeg = -40f),
        startPose = JointPose(pelvicFloorLiftY = 0.0f),
        peakPose = JointPose(pelvicFloorLiftY = -0.056f, pelvisTiltX = 6f),
        showGhostNormal = true,
        ghostPose = JointPose(pelvicFloorLiftY = 0.0f),
        structures = listOf(
            StructureInvolvement(
                id = "pfd_puborectalis",
                muscleId = "puborectalis",
                displayName = "Puborectalis",
                state = WEAK,
                detail = "Fails to maintain anorectal angle; descends below teal reference line under load.",
                isPrimary = true
            ),
            StructureInvolvement(
                id = "pfd_pubococcygeus",
                muscleId = "pubococcygeus",
                displayName = "Pubococcygeus",
                state = LENGTHENING,
                detail = "Elongates downward with loss of resting tone and hiatal closure."
            ),
            StructureInvolvement(
                id = "pfd_iliococcygeus",
                muscleId = "iliococcygeus",
                displayName = "Iliococcygeus",
                state = WEAK,
                detail = "Thinning posterior hammock bows inferiorly during Valsalva load."
            ),
            StructureInvolvement(
                id = "pfd_coccygeus",
                muscleId = "coccygeus",
                displayName = "Coccygeus",
                state = UNDER_TENSION,
                detail = "Passive fascial drag on sacrospinous attachment during descent."
            )
        )
    ),

    // ── HIP JOINT ────────────────────────────────────────────────────────
    MovementDef(
        id = "hip_flexion",
        region = HIP,
        mode = KINEMATICS,
        title = "Hip flexion",
        subtitle = "Anterior swing of femur within acetabulum",
        description = "Sagittal plane elevation of the left femur driven by the iliopsoas complex and assisted by rectus femoris and sartorius. Posterior gluteal and hamstring fibers lengthen smoothly.",
        romText = "ROM: 0°–120°",
        camera = CameraPreset(target = Vec3(0.06f, 0.72f, 0.10f), distance = 1.65f, yawDeg = 68f, pitchDeg = 10f),
        startPose = JointPose(hipFlexL = 0f, kneeFlexL = 8f),
        peakPose = JointPose(hipFlexL = 78f, kneeFlexL = 32f, pelvisTiltX = -8f),
        structures = listOf(
            StructureInvolvement(
                id = "hf_psoas",
                muscleId = "psoas_major",
                displayName = "Psoas major",
                state = CONTRACTING,
                detail = "L1–L5 → lesser trochanter; strongest deep hip flexor.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "hf_iliacus",
                muscleId = "iliacus",
                displayName = "Iliacus",
                state = CONTRACTING,
                detail = "Iliac fossa → lesser trochanter; pairs with psoas major.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "hf_rectus",
                muscleId = "rectus_femoris",
                displayName = "Rectus femoris",
                state = CONTRACTING,
                detail = "AIIS → patella; assists flexion when knee bends.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "hf_sartorius",
                muscleId = "sartorius",
                displayName = "Sartorius",
                state = CONTRACTING,
                detail = "ASIS → pes anserinus; synergist for flexion and external rotation.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "hf_glute_max",
                muscleId = "gluteus_maximus",
                displayName = "Gluteus maximus",
                state = LENGTHENING,
                detail = "Eccentrically lengthens across posterior hip.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "hf_biceps_long",
                muscleId = "biceps_femoris_long",
                displayName = "Biceps femoris (long head)",
                state = LENGTHENING,
                detail = "Posterior hamstring stretches as femur swings forward.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "hip_extension",
        region = HIP,
        mode = KINEMATICS,
        title = "Hip extension",
        subtitle = "Posterior propulsion of femur during push-off",
        description = "Sagittal posterior swing of the femur powered by gluteus maximus and biarticular hamstrings, essential for upright gait propulsion and stair climbing.",
        romText = "ROM: 0°–30°",
        camera = CameraPreset(target = Vec3(0.06f, 0.72f, -0.06f), distance = 1.65f, yawDeg = 112f, pitchDeg = 10f),
        startPose = JointPose(hipFlexL = 0f),
        peakPose = JointPose(hipFlexL = -28f, pelvisTiltX = 6f),
        structures = listOf(
            StructureInvolvement(
                id = "he_glute_max",
                muscleId = "gluteus_maximus",
                displayName = "Gluteus maximus",
                state = CONTRACTING,
                detail = "Posterior ilium/sacrum → gluteal tuberosity & IT tract; primary extensor.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "he_semitendinosus",
                muscleId = "semitendinosus",
                displayName = "Semitendinosus",
                state = CONTRACTING,
                detail = "Ischial tuberosity → pes anserinus; extends hip.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "he_semimembranosus",
                muscleId = "semimembranosus",
                displayName = "Semimembranosus",
                state = CONTRACTING,
                detail = "Ischial tuberosity → medial tibia; forceful extensor.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "he_biceps_long",
                muscleId = "biceps_femoris_long",
                displayName = "Biceps femoris (long head)",
                state = CONTRACTING,
                detail = "Lateral hamstring assisting extension.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "he_psoas",
                muscleId = "psoas_major",
                displayName = "Psoas major",
                state = LENGTHENING,
                detail = "Elongates anteriorly as femur travels posteriorly.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "hip_abduction",
        region = HIP,
        mode = KINEMATICS,
        title = "Hip abduction",
        subtitle = "Frontal plane lateral elevation away from midline",
        description = "Lateral swing of the femur in the frontal plane generated by gluteus medius and minimus, resisted passively by the medial adductor group.",
        romText = "ROM: 0°–45°",
        camera = CameraPreset(target = Vec3(0.08f, 0.72f, 0.0f), distance = 1.72f, yawDeg = 12f, pitchDeg = 6f),
        startPose = JointPose(hipAbdL = 0f),
        peakPose = JointPose(hipAbdL = 42f),
        structures = listOf(
            StructureInvolvement(
                id = "ha_glute_med",
                muscleId = "gluteus_medius",
                displayName = "Gluteus medius",
                state = CONTRACTING,
                detail = "External ilium → greater trochanter; primary frontal abductor.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ha_glute_min",
                muscleId = "gluteus_minimus",
                displayName = "Gluteus minimus",
                state = CONTRACTING,
                detail = "Deep ilium → anterior trochanter; centers femoral head.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ha_tfl",
                muscleId = "tensor_fasciae_latae",
                displayName = "Tensor fasciae latae",
                state = CONTRACTING,
                detail = "ASIS → IT tract; assists frontal abduction.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ha_add_long",
                muscleId = "adductor_longus",
                displayName = "Adductor longus",
                state = LENGTHENING,
                detail = "Medial compartment lengthens during abduction.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ha_gracilis",
                muscleId = "gracilis",
                displayName = "Gracilis",
                state = LENGTHENING,
                detail = "Stretches along medial thigh.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "hip_trendelenburg",
        region = HIP,
        mode = PATHOKINEMATICS,
        title = "Trendelenburg gait",
        subtitle = "Weak gluteus medius with contralateral pelvic drop",
        description = "During left single-leg stance, weakness of the left gluteus medius fails to stabilize the pelvis, causing the opposite (right) hemipelvis to drop downward. The teal ghost displays normal level pelvic alignment.",
        romText = "Abnormal pelvic drop: ~12°–15°",
        camera = CameraPreset(target = Vec3(0f, 0.72f, 0.0f), distance = 1.85f, yawDeg = 6f, pitchDeg = 6f),
        startPose = JointPose(pelvisObliquityZ = 0f),
        peakPose = JointPose(pelvisObliquityZ = 14f, pelvisDropY = -0.025f, hipAbdL = -14f, hipFlexR = 22f, kneeFlexR = 32f),
        showGhostNormal = true,
        ghostPose = JointPose(hipFlexR = 22f, kneeFlexR = 32f),
        structures = listOf(
            StructureInvolvement(
                id = "tr_glute_med",
                muscleId = "gluteus_medius",
                displayName = "Gluteus medius (left)",
                state = WEAK,
                detail = "Insufficient abduction torque allows contralateral right hemipelvis to drop.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tr_glute_min",
                muscleId = "gluteus_minimus",
                displayName = "Gluteus minimus (left)",
                state = WEAK,
                detail = "Fails to assist lateral pelvic leveling in single-leg stance.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tr_tfl",
                muscleId = "tensor_fasciae_latae",
                displayName = "Tensor fasciae latae",
                state = UNDER_TENSION,
                detail = "Overloaded lateral band absorbs passive varus torque across hip.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tr_add_mag",
                muscleId = "adductor_magnus",
                displayName = "Adductor magnus",
                state = LENGTHENING,
                detail = "Shortened/altered moment arm under pelvic tilt.",
                side = Side.RIGHT
            )
        )
    ),

    // ── KNEE JOINT ───────────────────────────────────────────────────────
    MovementDef(
        id = "knee_flexion",
        region = KNEE,
        mode = KINEMATICS,
        title = "Knee flexion",
        subtitle = "Tibial rollback and flexion behind femur",
        description = "Modified hinge flexion combining posterior rolling and gliding of the tibia beneath the femoral condyles, powered by the hamstrings while the quadriceps elongate eccentrically.",
        romText = "ROM: 0°–135°",
        camera = CameraPreset(target = Vec3(0.08f, 0.44f, -0.04f), distance = 1.48f, yawDeg = 78f, pitchDeg = 10f),
        startPose = JointPose(kneeFlexL = 0f),
        peakPose = JointPose(kneeFlexL = 122f),
        structures = listOf(
            StructureInvolvement(
                id = "kf_biceps_long",
                muscleId = "biceps_femoris_long",
                displayName = "Biceps femoris (long head)",
                state = CONTRACTING,
                detail = "Ischial tuberosity → fibular head; powerful lateral knee flexor.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "kf_semitend",
                muscleId = "semitendinosus",
                displayName = "Semitendinosus",
                state = CONTRACTING,
                detail = "Ischial tuberosity → pes anserinus; medial flexor.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "kf_semimemb",
                muscleId = "semimembranosus",
                displayName = "Semimembranosus",
                state = CONTRACTING,
                detail = "Ischial tuberosity → medial tibial condyle.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "kf_gastroc",
                muscleId = "gastrocnemius",
                displayName = "Gastrocnemius",
                state = CONTRACTING,
                detail = "Femoral condyles → Achilles; assists knee flexion.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "kf_rectus",
                muscleId = "rectus_femoris",
                displayName = "Rectus femoris",
                state = LENGTHENING,
                detail = "Lengthens over anterior knee as tibia swings back.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "kf_vas_lat",
                muscleId = "vastus_lateralis",
                displayName = "Vastus lateralis",
                state = LENGTHENING,
                detail = "Quadriceps belly elongates smoothly.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "knee_extension",
        region = KNEE,
        mode = KINEMATICS,
        title = "Knee extension",
        subtitle = "Quadriceps straightens tibia with terminal lock",
        description = "Powerful extension driven by all four quadriceps heads through the patellar tendon. Vastus medialis stabilizes the patella medially during terminal extension.",
        romText = "ROM: 135°–0°",
        camera = CameraPreset(target = Vec3(0.08f, 0.44f, 0.05f), distance = 1.48f, yawDeg = 58f, pitchDeg = 10f),
        startPose = JointPose(kneeFlexL = 110f),
        peakPose = JointPose(kneeFlexL = 0f),
        structures = listOf(
            StructureInvolvement(
                id = "ke_rectus",
                muscleId = "rectus_femoris",
                displayName = "Rectus femoris",
                state = CONTRACTING,
                detail = "AIIS → patella; drives central extensor torque.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ke_vas_med",
                muscleId = "vastus_medialis",
                displayName = "Vastus medialis",
                state = CONTRACTING,
                detail = "Medial linea aspera → patella; stabilizes terminal tracking.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ke_vas_lat",
                muscleId = "vastus_lateralis",
                displayName = "Vastus lateralis",
                state = CONTRACTING,
                detail = "Lateral femur → patella; largest extensor volume.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ke_vas_int",
                muscleId = "vastus_intermedius",
                displayName = "Vastus intermedius",
                state = CONTRACTING,
                detail = "Anterior femoral shaft → deep quadriceps tendon.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ke_biceps_long",
                muscleId = "biceps_femoris_long",
                displayName = "Biceps femoris (long head)",
                state = LENGTHENING,
                detail = "Posterior hamstring stretches toward full extension.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "knee_genu_varum",
        region = KNEE,
        mode = PATHOKINEMATICS,
        title = "Genu varum",
        subtitle = "Bow leg · medial compression & lateral tension",
        description = "Mechanical load axis shifts medial to the knee center, bowing the knees apart while keeping the ankles together. Compressive force concentrates in the medial tibiofemoral compartment while lateral stabilizers are pulled taut. Teal ghost shows normal neutral alignment.",
        romText = "Abnormal varus angulation: ~14°",
        camera = CameraPreset(target = Vec3(0f, 0.43f, 0.0f), distance = 1.68f, yawDeg = 0f, pitchDeg = 6f),
        startPose = JointPose(),
        peakPose = JointPose(hipAbdL = 5f, hipAbdR = 5f, kneeVarusL = 14f, kneeVarusR = 14f),
        showGhostNormal = true,
        ghostPose = JointPose(),
        structures = listOf(
            StructureInvolvement(
                id = "gv_medial_comp",
                muscleId = null,
                displayName = "Medial compartment",
                state = UNDER_COMPRESSION,
                detail = "Compressive overload; medial meniscus and articular cartilage wear first — named only, no model mesh.",
                isPrimary = true,
                namedOnly = true,
                side = Side.LEFT,
                labelAnchorBone = TIBIA_L,
                labelAnchorOffset = Vec3(-0.032f, 0.0f, 0.0f)
            ),
            StructureInvolvement(
                id = "gv_lcl",
                muscleId = null,
                displayName = "Lateral collateral ligament (LCL)",
                state = UNDER_TENSION,
                detail = "Tensile stretch across lateral joint line resisting varus gapping — named ligament.",
                namedOnly = true,
                side = Side.LEFT,
                labelAnchorBone = FIBULA_L,
                labelAnchorOffset = Vec3(0.015f, 0.025f, 0.0f)
            ),
            StructureInvolvement(
                id = "gv_it_tract",
                muscleId = "tensor_fasciae_latae",
                displayName = "Iliotibial tract",
                state = UNDER_TENSION,
                detail = "Increased lateral tensile load from lateral bowing moment.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "gv_biceps",
                muscleId = "biceps_femoris_long",
                displayName = "Biceps femoris",
                state = UNDER_TENSION,
                detail = "Lateral hamstring insertion at fibular head placed under tensile strain.",
                side = Side.LEFT
            )
        )
    ),

    // ── ANKLE JOINT ──────────────────────────────────────────────────────
    MovementDef(
        id = "ankle_dorsiflexion",
        region = ANKLE,
        mode = KINEMATICS,
        title = "Ankle dorsiflexion",
        subtitle = "Talus glides posteriorly as forefoot lifts",
        description = "Raising the dorsum of the foot toward the anterior tibia brings the wider anterior talar dome snugly into the ankle mortise for maximum bony stability.",
        romText = "ROM: 0°–20°",
        camera = CameraPreset(target = Vec3(0.09f, 0.14f, 0.06f), distance = 0.92f, yawDeg = 68f, pitchDeg = 12f),
        startPose = JointPose(ankleDorsiL = 0f),
        peakPose = JointPose(ankleDorsiL = 22f),
        structures = listOf(
            StructureInvolvement(
                id = "ad_tib_ant",
                muscleId = "tibialis_anterior",
                displayName = "Tibialis anterior",
                state = CONTRACTING,
                detail = "Lateral tibia → medial cuneiform/M1; primary dorsiflexor.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ad_edl",
                muscleId = "extensor_digitorum_longus",
                displayName = "Extensor digitorum longus",
                state = CONTRACTING,
                detail = "Assists dorsiflexion and lifts lesser toes.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ad_ehl",
                muscleId = "extensor_hallucis_longus",
                displayName = "Extensor hallucis longus",
                state = CONTRACTING,
                detail = "Draws hallux and ankle upward.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ad_gastroc",
                muscleId = "gastrocnemius",
                displayName = "Gastrocnemius",
                state = LENGTHENING,
                detail = "Elongates posteriorly as talus rolls back.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ad_soleus",
                muscleId = "soleus",
                displayName = "Soleus",
                state = LENGTHENING,
                detail = "Deep calf lengthens across Achilles tendon.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "ankle_plantarflexion",
        region = ANKLE,
        mode = KINEMATICS,
        title = "Ankle plantarflexion",
        subtitle = "Push-off torque driven by triceps surae",
        description = "Pointing the foot downward via the Achilles tendon delivers primary propulsive force during terminal stance and jumping.",
        romText = "ROM: 0°–50°",
        camera = CameraPreset(target = Vec3(0.09f, 0.14f, 0.02f), distance = 0.96f, yawDeg = 108f, pitchDeg = 10f),
        startPose = JointPose(ankleDorsiL = 0f),
        peakPose = JointPose(ankleDorsiL = -44f),
        structures = listOf(
            StructureInvolvement(
                id = "ap_gastroc",
                muscleId = "gastrocnemius",
                displayName = "Gastrocnemius",
                state = CONTRACTING,
                detail = "Femoral condyles → calcaneus; explosive push-off plantarflexor.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ap_soleus",
                muscleId = "soleus",
                displayName = "Soleus",
                state = CONTRACTING,
                detail = "Soleal line → Achilles; sustained postural plantarflexion.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ap_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = CONTRACTING,
                detail = "Reinforces medial arch during plantarflexion.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ap_tib_ant",
                muscleId = "tibialis_anterior",
                displayName = "Tibialis anterior",
                state = LENGTHENING,
                detail = "Anterior compartment stretches smoothly.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "ankle_inv_sprain",
        region = ANKLE,
        mode = PATHOKINEMATICS,
        title = "Lateral ankle inversion sprain",
        subtitle = "Plantarflexed inversion stresses lateral complex",
        description = "When the foot rolls sharply inward while plantarflexed (loose-packed mortise), lateral stabilizers including the ATFL and fibularis tendons endure high tensile overload. Teal ghost shows neutral ankle alignment.",
        romText = "Abnormal forced inversion: ~32°",
        camera = CameraPreset(target = Vec3(0.09f, 0.10f, 0.04f), distance = 0.85f, yawDeg = 46f, pitchDeg = 14f),
        startPose = JointPose(),
        peakPose = JointPose(ankleDorsiL = -24f, subtalarInvL = 32f),
        showGhostNormal = true,
        ghostPose = JointPose(),
        structures = listOf(
            StructureInvolvement(
                id = "sp_fib_brevis",
                muscleId = "fibularis_brevis",
                displayName = "Fibularis brevis",
                state = UNDER_TENSION,
                detail = "Sudden eccentric traction on base of 5th metatarsal resisting inversion.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "sp_fib_longus",
                muscleId = "fibularis_longus",
                displayName = "Fibularis longus",
                state = UNDER_TENSION,
                detail = "Delayed peroneal reaction allows excessive hindfoot roll.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "sp_atfl",
                muscleId = null,
                displayName = "Anterior talofibular ligament (ATFL)",
                state = UNDER_TENSION,
                detail = "Most frequently injured ligament in plantarflexed inversion — named only.",
                namedOnly = true,
                side = Side.LEFT,
                labelAnchorBone = TALUS_L,
                labelAnchorOffset = Vec3(0.025f, 0.0f, 0.025f)
            ),
            StructureInvolvement(
                id = "sp_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = UNDER_COMPRESSION,
                detail = "Medial mortise structures undergo impingement/compression during rolling.",
                side = Side.LEFT
            )
        )
    ),

    // ── SUBTALAR JOINT ───────────────────────────────────────────────────
    MovementDef(
        id = "subtalar_inversion",
        region = SUBTALAR,
        mode = KINEMATICS,
        title = "Subtalar inversion",
        subtitle = "Calcaneus rolls medially beneath talus",
        description = "Triplanar inversion turns the sole medially and locks the transverse tarsal joint to build a rigid lever for propulsion.",
        romText = "ROM: 0°–25°",
        camera = CameraPreset(target = Vec3(0.09f, 0.07f, 0.0f), distance = 0.78f, yawDeg = 162f, pitchDeg = 12f),
        startPose = JointPose(subtalarInvL = 0f),
        peakPose = JointPose(subtalarInvL = 24f),
        structures = listOf(
            StructureInvolvement(
                id = "si_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = CONTRACTING,
                detail = "Primary dynamic invertor lifting medial navicular and calcaneus.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "si_tib_ant",
                muscleId = "tibialis_anterior",
                displayName = "Tibialis anterior",
                state = CONTRACTING,
                detail = "Assists inversion during swing and dorsiflexion.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "si_fib_longus",
                muscleId = "fibularis_longus",
                displayName = "Fibularis longus",
                state = LENGTHENING,
                detail = "Lateral evertor elongates across lateral malleolus.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "subtalar_eversion",
        region = SUBTALAR,
        mode = KINEMATICS,
        title = "Subtalar eversion",
        subtitle = "Calcaneus rolls laterally to unlock midfoot",
        description = "Turning the sole laterally unlocks the midfoot during loading response, allowing shock absorption across uneven ground.",
        romText = "ROM: 0°–15°",
        camera = CameraPreset(target = Vec3(0.09f, 0.07f, 0.0f), distance = 0.78f, yawDeg = 152f, pitchDeg = 12f),
        startPose = JointPose(subtalarInvL = 0f),
        peakPose = JointPose(subtalarInvL = -16f),
        structures = listOf(
            StructureInvolvement(
                id = "se_fib_longus",
                muscleId = "fibularis_longus",
                displayName = "Fibularis longus",
                state = CONTRACTING,
                detail = "Primary subtalar evertor stabilizing lateral column.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "se_fib_brevis",
                muscleId = "fibularis_brevis",
                displayName = "Fibularis brevis",
                state = CONTRACTING,
                detail = "Pulls 5th metatarsal laterally into eversion.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "se_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = LENGTHENING,
                detail = "Eccentrically controls eversion speed at heel strike.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "subtalar_pes_planus",
        region = SUBTALAR,
        mode = PATHOKINEMATICS,
        title = "Hindfoot valgus / Pes planus",
        subtitle = "Chronic calcaneal eversion with medial arch drop",
        description = "Tibialis posterior insufficiency permits the calcaneus to collapse into excessive valgus/eversion while the navicular drops medially toward the floor. Teal ghost marks neutral hindfoot vertical alignment.",
        romText = "Abnormal valgus: ~18°",
        camera = CameraPreset(target = Vec3(0.09f, 0.07f, 0.0f), distance = 0.80f, yawDeg = 166f, pitchDeg = 10f),
        startPose = JointPose(),
        peakPose = JointPose(subtalarInvL = -20f, midfootFlattenL = 1f),
        showGhostNormal = true,
        ghostPose = JointPose(),
        structures = listOf(
            StructureInvolvement(
                id = "pp_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = WEAK,
                detail = "Loss of dynamic sling lets calcaneus drift into valgus and arch sag.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "pp_abd_hal",
                muscleId = "abductor_hallucis",
                displayName = "Abductor hallucis",
                state = UNDER_TENSION,
                detail = "Stretched along flattened medial longitudinal arch.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "pp_fib_brevis",
                muscleId = "fibularis_brevis",
                displayName = "Fibularis brevis",
                state = UNDER_COMPRESSION,
                detail = "Lateral sinus tarsi / calcaneofibular space compresses in valgus.",
                side = Side.LEFT
            )
        )
    ),

    // ── MIDFOOT JOINTS ───────────────────────────────────────────────────
    MovementDef(
        id = "midfoot_pronation",
        region = MIDFOOT,
        mode = KINEMATICS,
        title = "Pronation & arch flattening",
        subtitle = "Flexible midfoot absorbs impact during stance",
        description = "Midtarsal and tarsometatarsal axes become parallel during pronation, unlocking the arch to conform to the ground and attenuate loading shock.",
        romText = "Arch drop: ~6–10 mm",
        camera = CameraPreset(target = Vec3(0.09f, 0.05f, 0.10f), distance = 0.72f, yawDeg = 80f, pitchDeg = 14f),
        startPose = JointPose(midfootFlattenL = 0f),
        peakPose = JointPose(midfootFlattenL = 0.65f, subtalarInvL = -8f),
        structures = listOf(
            StructureInvolvement(
                id = "mp_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = LENGTHENING,
                detail = "Eccentrically decelerates arch drop during midstance.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "mp_abd_hal",
                muscleId = "abductor_hallucis",
                displayName = "Abductor hallucis",
                state = LENGTHENING,
                detail = "Intrinsic arch tie-beam elongates gently under load.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "mp_fib_longus",
                muscleId = "fibularis_longus",
                displayName = "Fibularis longus",
                state = CONTRACTING,
                detail = "Stabilizes 1st ray plantarward against ground reaction force.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "midfoot_supination",
        region = MIDFOOT,
        mode = KINEMATICS,
        title = "Supination & rigid lever",
        subtitle = "Arch rises and locks for efficient push-off",
        description = "Midtarsal axes diverge into a locked osseous beam while intrinsic plantar muscles and tibialis posterior elevate the medial longitudinal arch.",
        romText = "Arch rise: ~8–12 mm",
        camera = CameraPreset(target = Vec3(0.09f, 0.05f, 0.10f), distance = 0.72f, yawDeg = 76f, pitchDeg = 16f),
        startPose = JointPose(midfootFlattenL = 0.5f),
        peakPose = JointPose(midfootFlattenL = -0.35f, subtalarInvL = 14f),
        structures = listOf(
            StructureInvolvement(
                id = "ms_abd_hal",
                muscleId = "abductor_hallucis",
                displayName = "Abductor hallucis",
                state = CONTRACTING,
                detail = "Draws calcaneus and 1st ray closer to dome medial arch.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ms_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = CONTRACTING,
                detail = "Suspends navicular tuberosity superiorly.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "ms_fdb",
                muscleId = "flexor_digitorum_brevis",
                displayName = "Flexor digitorum brevis",
                state = CONTRACTING,
                detail = "Acts as muscular bowstring reinforcing longitudinal arch.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "midfoot_collapse",
        region = MIDFOOT,
        mode = PATHOKINEMATICS,
        title = "Midfoot arch collapse",
        subtitle = "Ligamentous laxity flattens navicular to floor",
        description = "Failure of the active muscular slings and passive spring ligament lets the midfoot sag plantarly with painful dorsal compression. Teal ghost shows healthy arch curvature.",
        romText = "Abnormal sagittal sag",
        camera = CameraPreset(target = Vec3(0.09f, 0.04f, 0.10f), distance = 0.74f, yawDeg = 86f, pitchDeg = 10f),
        startPose = JointPose(),
        peakPose = JointPose(midfootFlattenL = 1.25f, subtalarInvL = -14f),
        showGhostNormal = true,
        ghostPose = JointPose(),
        structures = listOf(
            StructureInvolvement(
                id = "mc_tib_post",
                muscleId = "tibialis_posterior",
                displayName = "Tibialis posterior",
                state = WEAK,
                detail = "Unable to suspend navicular and cuneiforms against body weight.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "mc_fdb",
                muscleId = "flexor_digitorum_brevis",
                displayName = "Flexor digitorum brevis",
                state = UNDER_TENSION,
                detail = "Plantar fascia and FDB stretched excessively as arch elongates.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "mc_dorsal_tmt",
                muscleId = null,
                displayName = "Dorsal midfoot joints",
                state = UNDER_COMPRESSION,
                detail = "Dorsal articular margins jam together during collapse — named only.",
                namedOnly = true,
                side = Side.LEFT,
                labelAnchorBone = MIDFOOT_L,
                labelAnchorOffset = Vec3(0f, 0.022f, 0.02f)
            )
        )
    ),

    // ── TOE JOINTS ───────────────────────────────────────────────────────
    MovementDef(
        id = "toes_windlass",
        region = TOES,
        mode = KINEMATICS,
        title = "MTP extension (Windlass mechanism)",
        subtitle = "Toe dorsiflexion winds plantar fascia to lift arch",
        description = "Dorsiflexion of the metatarsophalangeal joints wraps the plantar aponeurosis around the metatarsal heads like a cable on a drum, automatically raising and stiffening the arch before toe-off.",
        romText = "ROM: 0°–70° MTP ext.",
        camera = CameraPreset(target = Vec3(0.09f, 0.04f, 0.14f), distance = 0.68f, yawDeg = 56f, pitchDeg = 22f),
        startPose = JointPose(mtpExtL = 0f),
        peakPose = JointPose(mtpExtL = 60f, midfootFlattenL = -0.35f),
        structures = listOf(
            StructureInvolvement(
                id = "tw_ehl",
                muscleId = "extensor_hallucis_longus",
                displayName = "Extensor hallucis longus",
                state = CONTRACTING,
                detail = "Extends hallux MTP joint to engage Windlass effect.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tw_edl",
                muscleId = "extensor_digitorum_longus",
                displayName = "Extensor digitorum longus",
                state = CONTRACTING,
                detail = "Extends lesser toes 2–5 in synchrony.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tw_edb",
                muscleId = "extensor_digitorum_brevis",
                displayName = "Extensor digitorum brevis",
                state = CONTRACTING,
                detail = "Assists intrinsic dorsal toe lift.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tw_fhb",
                muscleId = "flexor_hallucis_brevis",
                displayName = "Flexor hallucis brevis",
                state = LENGTHENING,
                detail = "Eccentrically loaded across sesamoid pulley.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "toes_flexion",
        region = TOES,
        mode = KINEMATICS,
        title = "Toe flexion",
        subtitle = "Plantar grip stabilizes forefoot at push-off",
        description = "Intrinsic and extrinsic toe flexors press the distal pads into the ground, expanding forefoot contact area and generating propulsive grip.",
        romText = "ROM: 0°–40° MTP flex.",
        camera = CameraPreset(target = Vec3(0.09f, 0.04f, 0.14f), distance = 0.68f, yawDeg = 52f, pitchDeg = -28f),
        startPose = JointPose(mtpExtL = 0f),
        peakPose = JointPose(mtpExtL = -36f),
        structures = listOf(
            StructureInvolvement(
                id = "tf_fhl",
                muscleId = "flexor_hallucis_longus",
                displayName = "Flexor hallucis longus",
                state = CONTRACTING,
                detail = "Flexes hallux IP and MTP joints for terminal push-off.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tf_fdl",
                muscleId = "flexor_digitorum_longus",
                displayName = "Flexor digitorum longus",
                state = CONTRACTING,
                detail = "Grips toes 2–5 distally.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tf_fdb",
                muscleId = "flexor_digitorum_brevis",
                displayName = "Flexor digitorum brevis",
                state = CONTRACTING,
                detail = "Flexes middle phalanges of lesser toes.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "tf_fhb",
                muscleId = "flexor_hallucis_brevis",
                displayName = "Flexor hallucis brevis",
                state = CONTRACTING,
                detail = "Stabilizes proximal phalanx of hallux.",
                side = Side.LEFT
            )
        )
    ),
    MovementDef(
        id = "toes_hallux_valgus",
        region = TOES,
        mode = PATHOKINEMATICS,
        title = "Hallux valgus",
        subtitle = "Lateral drift of great toe with medial eminence",
        description = "Progressive lateral deviation of the proximal phalanx of the hallux with medial drift of the 1st metatarsal head. Adductor hallucis acts as a lateral bowstring while medial stabilizers attenuate. Teal ghost shows neutral hallux axis.",
        romText = "Abnormal HV angle: ~28°",
        camera = CameraPreset(target = Vec3(0.09f, 0.04f, 0.16f), distance = 0.58f, yawDeg = 18f, pitchDeg = 58f),
        startPose = JointPose(),
        peakPose = JointPose(halluxValgusDegL = 28f),
        showGhostNormal = true,
        ghostPose = JointPose(),
        structures = listOf(
            StructureInvolvement(
                id = "hv_add_hal",
                muscleId = "adductor_hallucis",
                displayName = "Adductor hallucis",
                state = UNDER_TENSION,
                detail = "Pulls proximal phalanx laterally into progressive valgus deformity.",
                isPrimary = true,
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "hv_abd_hal",
                muscleId = "abductor_hallucis",
                displayName = "Abductor hallucis",
                state = WEAK,
                detail = "Shifts plantarly, losing mechanical leverage to counter lateral drift.",
                side = Side.LEFT
            ),
            StructureInvolvement(
                id = "hv_fhb",
                muscleId = "flexor_hallucis_brevis",
                displayName = "Flexor hallucis brevis",
                state = UNDER_TENSION,
                detail = "Lateral sesamoid subluxes into intermetatarsal space.",
                side = Side.LEFT
            )
        )
    )
)

val PREVIEW_DORSAL_INTEROSSEI = MovementDef(
    id = "preview_dorsal_interossei",
    region = TOES,
    mode = KINEMATICS,
    title = "Dorsal interossei preview",
    subtitle = "All four, bipennate between the metatarsals",
    description = "Isolated dorsal view of the left forefoot showcasing all four bipennate dorsal interossei occupying the intermetatarsal spaces. They abduct toes 2–4 relative to the axial 2nd ray, flex the MTP joints, and extend the IP joints.",
    romText = "Architecture: Bipennate (4 of 4)",
    camera = CameraPreset(target = Vec3(0.095f, 0.03f, 0.14f), distance = 0.44f, yawDeg = 12f, pitchDeg = 72f),
    startPose = JointPose(mtpExtL = 0f),
    peakPose = JointPose(mtpExtL = 18f),
    showOnlyMuscleIds = setOf(
        "dorsal_interosseous_1",
        "dorsal_interosseous_2",
        "dorsal_interosseous_3",
        "dorsal_interosseous_4"
    ),
    structures = listOf(
        StructureInvolvement(
            id = "p_di1",
            muscleId = "dorsal_interosseous_1",
            displayName = "1st Dorsal interosseous",
            state = CONTRACTING,
            detail = "Between M1–M2 → medial base of 2nd proximal phalanx.",
            isPrimary = true,
            side = Side.LEFT
        ),
        StructureInvolvement(
            id = "p_di2",
            muscleId = "dorsal_interosseous_2",
            displayName = "2nd Dorsal interosseous",
            state = CONTRACTING,
            detail = "Between M2–M3 → lateral base of 2nd proximal phalanx.",
            side = Side.LEFT
        ),
        StructureInvolvement(
            id = "p_di3",
            muscleId = "dorsal_interosseous_3",
            displayName = "3rd Dorsal interosseous",
            state = CONTRACTING,
            detail = "Between M3–M4 → lateral base of 3rd proximal phalanx.",
            side = Side.LEFT
        ),
        StructureInvolvement(
            id = "p_di4",
            muscleId = "dorsal_interosseous_4",
            displayName = "4th Dorsal interosseous",
            state = CONTRACTING,
            detail = "Between M4–M5 → lateral base of 4th proximal phalanx.",
            side = Side.LEFT
        )
    )
)

val PREVIEW_SARTORIUS = MovementDef(
    id = "preview_sartorius",
    region = HIP,
    mode = KINEMATICS,
    title = "Sartorius preview",
    subtitle = "Isolated left sartorius · ASIS to pes anserinus",
    description = "The longest muscle in the human body, isolated along its true diagonal helical path from the anterior superior iliac spine (ASIS), wrapping medially across the thigh to insert on the pes anserinus of the superior medial tibia.",
    romText = "Architecture: Parallel strap (longest muscle)",
    camera = CameraPreset(target = Vec3(0.06f, 0.62f, 0.04f), distance = 1.40f, yawDeg = 26f, pitchDeg = 12f),
    startPose = JointPose(hipFlexL = 0f, kneeFlexL = 0f),
    peakPose = JointPose(hipFlexL = 38f, hipAbdL = 16f, hipRotL = 18f, kneeFlexL = 42f),
    showOnlyMuscleIds = setOf("sartorius"),
    structures = listOf(
        StructureInvolvement(
            id = "p_sartorius",
            muscleId = "sartorius",
            displayName = "Sartorius (left)",
            state = CONTRACTING,
            detail = "Origin: ASIS → Insertion: Pes anserinus (superior medial tibia). Parallel strap fibers flex, abduct, and externally rotate hip while flexing knee.",
            isPrimary = true,
            side = Side.LEFT
        )
    )
)

fun movementsFor(region: JointRegion, mode: MovementMode): List<MovementDef> =
    ALL_MOVEMENTS.filter { it.region == region && it.mode == mode }

fun countMovements(region: JointRegion, mode: MovementMode): Int =
    ALL_MOVEMENTS.count { it.region == region && it.mode == mode }
