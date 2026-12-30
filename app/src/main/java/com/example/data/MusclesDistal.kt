package com.example.data

import com.example.data.BoneId.*
import com.example.data.MuscleArchitecture.*
import com.example.data.MuscleRegion.*

internal val DISTAL_MUSCLES: List<MuscleDef> = listOf(
    // ── Anterior Leg (4) ─────────────────────────────────────────────────
    MuscleDef(
        id = "tibialis_anterior",
        name = "Tibialis anterior",
        region = ANTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Lateral tibial condyle and upper lateral shaft",
        insertion = "Medial cuneiform and base of 1st metatarsal",
        action = "Primary ankle dorsiflexor and subtalar invertor",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(TIBIA_L, Vec3(0.018f, -0.060f, 0.018f)),
        insertionAttach = AttachmentPoint(MIDFOOT_L, Vec3(-0.026f, 0.004f, 0.024f)),
        midOffsets = listOf(AttachmentPoint(TIBIA_L, Vec3(0.014f, -0.240f, 0.026f))),
        baseRadius = 0.019f
    ),
    MuscleDef(
        id = "extensor_hallucis_longus",
        name = "Extensor hallucis longus",
        region = ANTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Middle anterior fibula and interosseous membrane",
        insertion = "Distal phalanx of hallux",
        action = "Extends great toe and assists ankle dorsiflexion",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(FIBULA_L, Vec3(-0.006f, -0.155f, 0.012f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.028f, 0.010f, 0.036f)),
        midOffsets = listOf(AttachmentPoint(TALUS_L, Vec3(-0.008f, 0.010f, 0.036f))),
        baseRadius = 0.011f
    ),
    MuscleDef(
        id = "extensor_digitorum_longus",
        name = "Extensor digitorum longus",
        region = ANTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Lateral tibial condyle and upper anterior fibula",
        insertion = "Middle and distal phalanges of toes 2–5",
        action = "Extends lesser toes and dorsiflexes ankle",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(FIBULA_L, Vec3(-0.004f, -0.055f, 0.014f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.014f, 0.008f, 0.030f)),
        midOffsets = listOf(AttachmentPoint(TIBIA_L, Vec3(0.022f, -0.240f, 0.024f))),
        baseRadius = 0.014f
    ),
    MuscleDef(
        id = "fibularis_tertius",
        name = "Fibularis tertius",
        region = ANTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Distal third of anterior fibula",
        insertion = "Dorsal base of 5th metatarsal",
        action = "Assists ankle dorsiflexion and eversion",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(FIBULA_L, Vec3(0.0f, -0.235f, 0.012f)),
        insertionAttach = AttachmentPoint(METATARSALS_L, Vec3(0.036f, 0.010f, 0.004f)),
        baseRadius = 0.010f
    ),

    // ── Lateral Leg (2) ──────────────────────────────────────────────────
    MuscleDef(
        id = "fibularis_longus",
        name = "Fibularis longus",
        region = LATERAL_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Head and upper two-thirds of lateral fibula",
        insertion = "Plantar medial cuneiform and base of 1st metatarsal",
        action = "Primary evertor; plantarflexes 1st ray and supports transverse arch",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(FIBULA_L, Vec3(0.012f, -0.035f, 0.0f)),
        insertionAttach = AttachmentPoint(MIDFOOT_L, Vec3(-0.024f, -0.020f, 0.026f)),
        midOffsets = listOf(
            AttachmentPoint(FIBULA_L, Vec3(0.014f, -0.265f, -0.008f)),
            AttachmentPoint(CALCANEUS_L, Vec3(0.026f, -0.012f, 0.022f))
        ),
        baseRadius = 0.016f
    ),
    MuscleDef(
        id = "fibularis_brevis",
        name = "Fibularis brevis",
        region = LATERAL_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Distal two-thirds of lateral fibula",
        insertion = "Tuberosity of base of 5th metatarsal",
        action = "Everts subtalar joint; resists inversion sprain",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(FIBULA_L, Vec3(0.010f, -0.135f, 0.002f)),
        insertionAttach = AttachmentPoint(METATARSALS_L, Vec3(0.040f, 0.002f, 0.002f)),
        midOffsets = listOf(AttachmentPoint(FIBULA_L, Vec3(0.012f, -0.340f, -0.010f))),
        baseRadius = 0.014f
    ),

    // ── Superficial Posterior Leg (3) ────────────────────────────────────
    MuscleDef(
        id = "gastrocnemius",
        name = "Gastrocnemius",
        region = SUPERFICIAL_POSTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Medial and lateral femoral condyles",
        insertion = "Posterior calcaneal tuberosity via Achilles tendon",
        action = "Powerful ankle plantarflexor and knee flexor",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(FEMUR_L, Vec3(0.0f, -0.405f, -0.028f)),
        insertionAttach = AttachmentPoint(CALCANEUS_L, Vec3(0.0f, 0.006f, -0.042f)),
        midOffsets = listOf(AttachmentPoint(TIBIA_L, Vec3(0.0f, -0.135f, -0.056f))),
        baseRadius = 0.032f
    ),
    MuscleDef(
        id = "soleus",
        name = "Soleus",
        region = SUPERFICIAL_POSTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Soleal line of tibia and posterior head of fibula",
        insertion = "Posterior calcaneal tuberosity via Achilles tendon",
        action = "Postural ankle plantarflexor active with knee bent or straight",
        architecture = MULTIPENNATE,
        originAttach = AttachmentPoint(TIBIA_L, Vec3(0.006f, -0.095f, -0.026f)),
        insertionAttach = AttachmentPoint(CALCANEUS_L, Vec3(0.0f, 0.004f, -0.040f)),
        midOffsets = listOf(AttachmentPoint(TIBIA_L, Vec3(0.0f, -0.220f, -0.046f))),
        baseRadius = 0.028f
    ),
    MuscleDef(
        id = "plantaris",
        name = "Plantaris",
        region = SUPERFICIAL_POSTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Lateral supracondylar line of femur",
        insertion = "Medial posterior calcaneal tuberosity",
        action = "Weakly assists plantarflexion and knee flexion; proprioceptive role",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(FEMUR_L, Vec3(0.022f, -0.398f, -0.024f)),
        insertionAttach = AttachmentPoint(CALCANEUS_L, Vec3(-0.010f, 0.004f, -0.038f)),
        midOffsets = listOf(AttachmentPoint(TIBIA_L, Vec3(-0.006f, -0.175f, -0.038f))),
        baseRadius = 0.007f
    ),

    // ── Deep Posterior Leg (4) ───────────────────────────────────────────
    MuscleDef(
        id = "popliteus",
        name = "Popliteus",
        region = DEEP_POSTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Lateral femoral condyle",
        insertion = "Posterior proximal tibia above soleal line",
        action = "Unlocks extended knee by rotating tibia medially (or femur laterally)",
        architecture = FAN,
        originAttach = AttachmentPoint(FEMUR_L, Vec3(0.032f, -0.415f, -0.018f)),
        insertionAttach = AttachmentPoint(TIBIA_L, Vec3(-0.016f, -0.056f, -0.018f)),
        baseRadius = 0.014f
    ),
    MuscleDef(
        id = "flexor_hallucis_longus",
        name = "Flexor hallucis longus",
        region = DEEP_POSTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Distal two-thirds of posterior fibula",
        insertion = "Plantar distal phalanx of hallux",
        action = "Flexes great toe, plantarflexes ankle, reinforces medial arch",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(FIBULA_L, Vec3(-0.004f, -0.140f, -0.014f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.028f, -0.008f, 0.034f)),
        midOffsets = listOf(AttachmentPoint(CALCANEUS_L, Vec3(-0.020f, -0.012f, 0.008f))),
        baseRadius = 0.014f
    ),
    MuscleDef(
        id = "flexor_digitorum_longus",
        name = "Flexor digitorum longus",
        region = DEEP_POSTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Middle posterior tibia below soleal line",
        insertion = "Plantar distal phalanges of toes 2–5",
        action = "Flexes lesser toes and supports longitudinal arch",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(TIBIA_L, Vec3(-0.008f, -0.125f, -0.020f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.014f, -0.008f, 0.028f)),
        midOffsets = listOf(AttachmentPoint(CALCANEUS_L, Vec3(-0.022f, -0.010f, 0.018f))),
        baseRadius = 0.013f
    ),
    MuscleDef(
        id = "tibialis_posterior",
        name = "Tibialis posterior",
        region = DEEP_POSTERIOR_LEG,
        sideMode = SideMode.BILATERAL,
        origin = "Posterior tibia, fibula, and interosseous membrane",
        insertion = "Navicular tuberosity, cuneiforms, metatarsals 2–4",
        action = "Primary dynamic medial longitudinal arch sling; inverts & plantarflexes",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(TIBIA_L, Vec3(0.010f, -0.095f, -0.020f)),
        insertionAttach = AttachmentPoint(MIDFOOT_L, Vec3(-0.022f, -0.012f, 0.012f)),
        midOffsets = listOf(
            AttachmentPoint(TIBIA_L, Vec3(-0.018f, -0.340f, -0.018f)),
            AttachmentPoint(TALUS_L, Vec3(-0.026f, -0.016f, 0.008f))
        ),
        baseRadius = 0.016f
    ),

    // ── Dorsal Foot (2) ──────────────────────────────────────────────────
    MuscleDef(
        id = "extensor_digitorum_brevis",
        name = "Extensor digitorum brevis",
        region = DORSAL_FOOT,
        sideMode = SideMode.BILATERAL,
        origin = "Dorsal lateral calcaneus",
        insertion = "Extensor hoods of toes 2–4",
        action = "Assists extension of toes 2–4",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(CALCANEUS_L, Vec3(0.022f, 0.014f, 0.028f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.008f, 0.010f, 0.016f)),
        baseRadius = 0.010f
    ),
    MuscleDef(
        id = "extensor_hallucis_brevis",
        name = "Extensor hallucis brevis",
        region = DORSAL_FOOT,
        sideMode = SideMode.BILATERAL,
        origin = "Dorsal anterior calcaneus",
        insertion = "Base of proximal phalanx of hallux",
        action = "Extends MTP joint of great toe",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(CALCANEUS_L, Vec3(0.012f, 0.015f, 0.032f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.026f, 0.010f, 0.014f)),
        baseRadius = 0.008f
    ),

    // ── Plantar Foot Layer 1 (3) ─────────────────────────────────────────
    MuscleDef(
        id = "abductor_hallucis",
        name = "Abductor hallucis",
        region = PLANTAR_LAYER_1,
        sideMode = SideMode.BILATERAL,
        origin = "Medial process of calcaneal tuberosity",
        insertion = "Medial base of proximal phalanx of hallux",
        action = "Abducts/flexes hallux and dynamically supports medial arch",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(CALCANEUS_L, Vec3(-0.018f, -0.022f, -0.012f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.036f, -0.006f, 0.012f)),
        midOffsets = listOf(AttachmentPoint(MIDFOOT_L, Vec3(-0.028f, -0.020f, 0.016f))),
        baseRadius = 0.011f
    ),
    MuscleDef(
        id = "flexor_digitorum_brevis",
        name = "Flexor digitorum brevis",
        region = PLANTAR_LAYER_1,
        sideMode = SideMode.BILATERAL,
        origin = "Medial calcaneal tuberosity and plantar aponeurosis",
        insertion = "Middle phalanges of toes 2–5",
        action = "Flexes PIP joints of toes 2–5 and supports longitudinal arch",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(CALCANEUS_L, Vec3(0.0f, -0.022f, -0.012f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.010f, -0.010f, 0.018f)),
        baseRadius = 0.012f
    ),
    MuscleDef(
        id = "abductor_digiti_minimi",
        name = "Abductor digiti minimi",
        region = PLANTAR_LAYER_1,
        sideMode = SideMode.BILATERAL,
        origin = "Lateral calcaneal tuberosity",
        insertion = "Lateral base of proximal phalanx of 5th toe",
        action = "Abducts/flexes 5th toe and supports lateral arch",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(CALCANEUS_L, Vec3(0.018f, -0.022f, -0.012f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.036f, -0.008f, 0.010f)),
        baseRadius = 0.009f
    ),

    // ── Plantar Foot Layer 2 (5) ─────────────────────────────────────────
    MuscleDef(
        id = "quadratus_plantae",
        name = "Quadratus plantae",
        region = PLANTAR_LAYER_2,
        sideMode = SideMode.BILATERAL,
        origin = "Medial and lateral plantar calcaneus",
        insertion = "Lateral tendon of flexor digitorum longus",
        action = "Redirects oblique pull of FDL into straight toe flexion",
        architecture = STRAP,
        originAttach = AttachmentPoint(CALCANEUS_L, Vec3(0.0f, -0.018f, 0.004f)),
        insertionAttach = AttachmentPoint(MIDFOOT_L, Vec3(0.0f, -0.018f, 0.016f)),
        baseRadius = 0.010f
    ),
    MuscleDef(
        id = "lumbrical_1",
        name = "1st Lumbrical",
        region = PLANTAR_LAYER_2,
        sideMode = SideMode.BILATERAL,
        origin = "Medial side of 1st FDL tendon (2nd toe)",
        insertion = "Medial extensor hood of 2nd toe",
        action = "Flexes MTP and extends IP joints of 2nd toe",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(-0.012f, -0.012f, 0.008f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.012f, 0.002f, 0.014f)),
        baseRadius = 0.0045f
    ),
    MuscleDef(
        id = "lumbrical_2",
        name = "2nd Lumbrical",
        region = PLANTAR_LAYER_2,
        sideMode = SideMode.BILATERAL,
        origin = "Adjacent FDL tendons (toes 2–3)",
        insertion = "Medial extensor hood of 3rd toe",
        action = "Flexes MTP and extends IP joints of 3rd toe",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.002f, -0.012f, 0.008f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.004f, 0.002f, 0.014f)),
        baseRadius = 0.0045f
    ),
    MuscleDef(
        id = "lumbrical_3",
        name = "3rd Lumbrical",
        region = PLANTAR_LAYER_2,
        sideMode = SideMode.BILATERAL,
        origin = "Adjacent FDL tendons (toes 3–4)",
        insertion = "Medial extensor hood of 4th toe",
        action = "Flexes MTP and extends IP joints of 4th toe",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.015f, -0.012f, 0.006f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.018f, 0.002f, 0.012f)),
        baseRadius = 0.0045f
    ),
    MuscleDef(
        id = "lumbrical_4",
        name = "4th Lumbrical",
        region = PLANTAR_LAYER_2,
        sideMode = SideMode.BILATERAL,
        origin = "Adjacent FDL tendons (toes 4–5)",
        insertion = "Medial extensor hood of 5th toe",
        action = "Flexes MTP and extends IP joints of 5th toe",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.026f, -0.012f, 0.004f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.030f, 0.002f, 0.010f)),
        baseRadius = 0.0045f
    ),

    // ── Plantar Foot Layer 3 (4) ─────────────────────────────────────────
    MuscleDef(
        id = "flexor_hallucis_brevis",
        name = "Flexor hallucis brevis",
        region = PLANTAR_LAYER_3,
        sideMode = SideMode.BILATERAL,
        origin = "Plantar cuboid and lateral cuneiform",
        insertion = "Medial & lateral sesamoids and proximal phalanx of hallux",
        action = "Flexes 1st MTP joint and stabilizes hallux at push-off",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(MIDFOOT_L, Vec3(-0.010f, -0.016f, 0.024f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.028f, -0.010f, 0.008f)),
        baseRadius = 0.0085f
    ),
    MuscleDef(
        id = "adductor_hallucis",
        name = "Adductor hallucis",
        region = PLANTAR_LAYER_3,
        sideMode = SideMode.BILATERAL,
        origin = "Oblique: bases of M2–M4; Transverse: plantar MTP ligaments 3–5",
        insertion = "Lateral base of proximal phalanx of hallux",
        action = "Adducts hallux and maintains transverse metatarsal arch; pulls laterally in hallux valgus",
        architecture = FAN,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.016f, -0.014f, 0.036f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.020f, -0.008f, 0.008f)),
        baseRadius = 0.0085f
    ),
    MuscleDef(
        id = "flexor_digiti_minimi_brevis",
        name = "Flexor digiti minimi brevis",
        region = PLANTAR_LAYER_3,
        sideMode = SideMode.BILATERAL,
        origin = "Base of 5th metatarsal",
        insertion = "Plantar base of proximal phalanx of 5th toe",
        action = "Flexes 5th MTP joint",
        architecture = FUSIFORM,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.034f, -0.010f, 0.008f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.034f, -0.008f, 0.008f)),
        baseRadius = 0.006f
    ),
    MuscleDef(
        id = "opponens_digiti_minimi",
        name = "Opponens digiti minimi",
        region = PLANTAR_LAYER_3,
        sideMode = SideMode.BILATERAL,
        origin = "Long plantar ligament and base of 5th metatarsal",
        insertion = "Distal lateral shaft of 5th metatarsal",
        action = "Draws 5th metatarsal medially and plantarly to cup arch",
        architecture = STRAP,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.036f, -0.012f, 0.010f)),
        insertionAttach = AttachmentPoint(METATARSALS_L, Vec3(0.036f, -0.010f, 0.056f)),
        baseRadius = 0.0055f
    ),

    // ── Plantar Foot Layer 4 (7) ─────────────────────────────────────────
    MuscleDef(
        id = "plantar_interosseous_1",
        name = "1st Plantar interosseous",
        region = PLANTAR_LAYER_4,
        sideMode = SideMode.BILATERAL,
        origin = "Medial shaft of 3rd metatarsal",
        insertion = "Medial base of proximal phalanx of 3rd toe",
        action = "Adducts 3rd toe toward 2nd toe axis; flexes MTP",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.004f, -0.008f, 0.012f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.002f, -0.004f, 0.010f)),
        baseRadius = 0.005f
    ),
    MuscleDef(
        id = "plantar_interosseous_2",
        name = "2nd Plantar interosseous",
        region = PLANTAR_LAYER_4,
        sideMode = SideMode.BILATERAL,
        origin = "Medial shaft of 4th metatarsal",
        insertion = "Medial base of proximal phalanx of 4th toe",
        action = "Adducts 4th toe toward 2nd toe axis; flexes MTP",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.017f, -0.008f, 0.012f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.016f, -0.004f, 0.010f)),
        baseRadius = 0.005f
    ),
    MuscleDef(
        id = "plantar_interosseous_3",
        name = "3rd Plantar interosseous",
        region = PLANTAR_LAYER_4,
        sideMode = SideMode.BILATERAL,
        origin = "Medial shaft of 5th metatarsal",
        insertion = "Medial base of proximal phalanx of 5th toe",
        action = "Adducts 5th toe toward 2nd toe axis; flexes MTP",
        architecture = UNIPENNATE,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.029f, -0.008f, 0.010f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.028f, -0.004f, 0.008f)),
        baseRadius = 0.005f
    ),
    MuscleDef(
        id = "dorsal_interosseous_1",
        name = "1st Dorsal interosseous",
        region = PLANTAR_LAYER_4,
        sideMode = SideMode.BILATERAL,
        origin = "Adjacent shafts of 1st and 2nd metatarsals",
        insertion = "Medial base of proximal phalanx of 2nd toe",
        action = "Stabilizes/abducts 2nd toe medially; flexes MTP, extends IP",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(-0.020f, 0.004f, 0.008f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.011f, 0.004f, 0.012f)),
        baseRadius = 0.0068f
    ),
    MuscleDef(
        id = "dorsal_interosseous_2",
        name = "2nd Dorsal interosseous",
        region = PLANTAR_LAYER_4,
        sideMode = SideMode.BILATERAL,
        origin = "Adjacent shafts of 2nd and 3rd metatarsals",
        insertion = "Lateral base of proximal phalanx of 2nd toe",
        action = "Abducts 2nd toe laterally; flexes MTP, extends IP",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(-0.002f, 0.004f, 0.008f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(-0.003f, 0.004f, 0.012f)),
        baseRadius = 0.0066f
    ),
    MuscleDef(
        id = "dorsal_interosseous_3",
        name = "3rd Dorsal interosseous",
        region = PLANTAR_LAYER_4,
        sideMode = SideMode.BILATERAL,
        origin = "Adjacent shafts of 3rd and 4th metatarsals",
        insertion = "Lateral base of proximal phalanx of 3rd toe",
        action = "Abducts 3rd toe laterally; flexes MTP, extends IP",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.012f, 0.004f, 0.008f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.011f, 0.004f, 0.012f)),
        baseRadius = 0.0064f
    ),
    MuscleDef(
        id = "dorsal_interosseous_4",
        name = "4th Dorsal interosseous",
        region = PLANTAR_LAYER_4,
        sideMode = SideMode.BILATERAL,
        origin = "Adjacent shafts of 4th and 5th metatarsals",
        insertion = "Lateral base of proximal phalanx of 4th toe",
        action = "Abducts 4th toe laterally; flexes MTP, extends IP",
        architecture = BIPENNATE,
        originAttach = AttachmentPoint(METATARSALS_L, Vec3(0.024f, 0.004f, 0.008f)),
        insertionAttach = AttachmentPoint(TOES_L, Vec3(0.023f, 0.004f, 0.010f)),
        baseRadius = 0.0062f
    )
)
