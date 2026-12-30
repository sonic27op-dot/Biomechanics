package com.example.data

enum class MeshRenderMode {
    PROCEDURAL,
    CUSTOM
}

enum class MeshSlotKind {
    BONE,
    MUSCLE
}

enum class PackAlignmentMode {
    CO_REGISTERED_PACK,
    SINGLE_STANDALONE
}

data class GlobalPackCalibration(
    val scale: Float = 1.0f,
    val offsetY: Float = 0.0f,
    val flipY180: Boolean = false
)

data class Aabb(
    val min: Vec3,
    val max: Vec3
) {
    val center: Vec3 get() = Vec3((min.x + max.x) * 0.5f, (min.y + max.y) * 0.5f, (min.z + max.z) * 0.5f)
    val size: Vec3 get() = Vec3(max.x - min.x, max.y - min.y, max.z - min.z)
    fun expand(other: Aabb): Aabb = Aabb(
        min = Vec3(minOf(min.x, other.min.x), minOf(min.y, other.min.y), minOf(min.z, other.min.z)),
        max = Vec3(maxOf(max.x, other.max.x), maxOf(max.y, other.max.y), maxOf(max.z, other.max.z))
    )
}

data class MeshSlot(
    val id: String,
    val label: String,
    val kind: MeshSlotKind,
    val boneId: BoneId? = null,
    val muscleId: String? = null,
    val fmaAliases: List<String> = emptyList()
)

data class ImportedMeshTransform(
    val scale: Float = 1.0f,
    val offsetY: Float = 0.0f,
    val rotationYDeg: Float = 0.0f
)

data class ParsedMeshGeometry(
    val positions: FloatArray,
    val normals: FloatArray,
    val uvs: FloatArray,
    val vertexCount: Int,
    val bboxMin: Vec3,
    val bboxMax: Vec3,
    val nodeNames: List<String>
)

data class ImportedMeshRecord(
    val id: String,
    val fileName: String,
    val sourceUri: String,
    val nodeNames: List<String>,
    val vertexCount: Int,
    val slotId: String?, // null = unassigned
    val visible: Boolean = true,
    val transform: ImportedMeshTransform = ImportedMeshTransform(),
    val geometry: ParsedMeshGeometry
)

object MeshSlotCatalog {
    val BONE_SLOTS: List<MeshSlot> = listOf(
        MeshSlot("pelvis", "Pelvis (bone)", MeshSlotKind.BONE, boneId = BoneId.PELVIS, fmaAliases = listOf("fma16585", "fma9578", "hipbone", "oscoxae", "innominate", "ilium")),
        MeshSlot("sacrum", "Sacrum & coccyx (bone)", MeshSlotKind.BONE, boneId = BoneId.SACRUM, fmaAliases = listOf("fma16202", "fma20232", "coccyx")),
        MeshSlot("femur_l", "Left femur (bone)", MeshSlotKind.BONE, boneId = BoneId.FEMUR_L, fmaAliases = listOf("fma24474_l", "leftfemur", "femurleft", "fma9611")),
        MeshSlot("femur_r", "Right femur (bone)", MeshSlotKind.BONE, boneId = BoneId.FEMUR_R, fmaAliases = listOf("fma24474_r", "rightfemur", "femurright")),
        MeshSlot("patella_l", "Left patella (bone)", MeshSlotKind.BONE, boneId = BoneId.PATELLA_L, fmaAliases = listOf("leftpatella", "patellaleft", "fma24485")),
        MeshSlot("patella_r", "Right patella (bone)", MeshSlotKind.BONE, boneId = BoneId.PATELLA_R, fmaAliases = listOf("rightpatella", "patellaright")),
        MeshSlot("tibia_l", "Left tibia (bone)", MeshSlotKind.BONE, boneId = BoneId.TIBIA_L, fmaAliases = listOf("lefttibia", "tibialeft", "fma24476")),
        MeshSlot("tibia_r", "Right tibia (bone)", MeshSlotKind.BONE, boneId = BoneId.TIBIA_R, fmaAliases = listOf("righttibia", "tibiaright")),
        MeshSlot("fibula_l", "Left fibula (bone)", MeshSlotKind.BONE, boneId = BoneId.FIBULA_L, fmaAliases = listOf("leftfibula", "fibulaleft", "fma24479")),
        MeshSlot("fibula_r", "Right fibula (bone)", MeshSlotKind.BONE, boneId = BoneId.FIBULA_R, fmaAliases = listOf("rightfibula", "fibularight")),
        MeshSlot("talus_l", "Left talus (bone)", MeshSlotKind.BONE, boneId = BoneId.TALUS_L, fmaAliases = listOf("lefttalus", "talusleft", "fma24497")),
        MeshSlot("talus_r", "Right talus (bone)", MeshSlotKind.BONE, boneId = BoneId.TALUS_R, fmaAliases = listOf("righttalus", "talusright")),
        MeshSlot("calcaneus_l", "Left calcaneus (bone)", MeshSlotKind.BONE, boneId = BoneId.CALCANEUS_L, fmaAliases = listOf("leftcalcaneus", "calcaneusleft", "fma24496")),
        MeshSlot("calcaneus_r", "Right calcaneus (bone)", MeshSlotKind.BONE, boneId = BoneId.CALCANEUS_R, fmaAliases = listOf("rightcalcaneus", "calcaneusright")),
        MeshSlot("midfoot_l", "Left midfoot (bone)", MeshSlotKind.BONE, boneId = BoneId.MIDFOOT_L, fmaAliases = listOf("leftmidfoot", "navicular", "cuboid", "cuneiform", "tarsal")),
        MeshSlot("midfoot_r", "Right midfoot (bone)", MeshSlotKind.BONE, boneId = BoneId.MIDFOOT_R, fmaAliases = listOf("rightmidfoot")),
        MeshSlot("metatarsals_l", "Left metatarsals (bone)", MeshSlotKind.BONE, boneId = BoneId.METATARSALS_L, fmaAliases = listOf("leftmetatarsal", "metatarsal")),
        MeshSlot("metatarsals_r", "Right metatarsals (bone)", MeshSlotKind.BONE, boneId = BoneId.METATARSALS_R, fmaAliases = listOf("rightmetatarsal")),
        MeshSlot("toes_l", "Left toes / phalanges (bone)", MeshSlotKind.BONE, boneId = BoneId.TOES_L, fmaAliases = listOf("lefttoe", "phalangesleft", "hallux")),
        MeshSlot("toes_r", "Right toes / phalanges (bone)", MeshSlotKind.BONE, boneId = BoneId.TOES_R, fmaAliases = listOf("righttoe", "phalangesright"))
    )

    val MUSCLE_SLOTS: List<MeshSlot> = ALL_MUSCLES.map { m ->
        val fma = MUSCLE_FMA_MAP[m.id].orEmpty()
        MeshSlot(
            id = m.id,
            label = "${m.name} (muscle)",
            kind = MeshSlotKind.MUSCLE,
            muscleId = m.id,
            fmaAliases = fma
        )
    }

    val ALL_SLOTS: List<MeshSlot> = BONE_SLOTS + MUSCLE_SLOTS
    val SLOT_BY_ID: Map<String, MeshSlot> = ALL_SLOTS.associateBy { it.id }

    fun matchSlot(fileName: String, nodeNames: List<String>): MeshSlot? {
        val candidates = (listOf(fileName.substringBeforeLast('.')) + nodeNames)
            .map { normalizeToken(it) }
            .filter { it.isNotBlank() }

        // 1. Exact ID or FMA alias match
        for (c in candidates) {
            BONE_SLOTS.firstOrNull { slot ->
                val nid = normalizeToken(slot.id)
                c == nid || slot.fmaAliases.any { c == normalizeToken(it) }
            }?.let { return it }

            MUSCLE_SLOTS.firstOrNull { slot ->
                val nid = normalizeToken(slot.id)
                c == nid || slot.fmaAliases.any { c == normalizeToken(it) }
            }?.let { return it }
        }

        // 2. Fuzzy contains match (prefer longest matching slot token)
        val ranked = ALL_SLOTS.sortedByDescending { normalizeToken(it.id).length }
        for (c in candidates) {
            ranked.firstOrNull { slot ->
                val nid = normalizeToken(slot.id)
                val labelBase = normalizeToken(slot.label.substringBefore(" ("))
                (nid.length >= 4 && c.contains(nid)) ||
                    (labelBase.length >= 5 && c.contains(labelBase)) ||
                    slot.fmaAliases.any { alias ->
                        val na = normalizeToken(alias)
                        na.length >= 5 && c.contains(na)
                    }
            }?.let { return it }
        }

        // 3. Side-aware bone fallback (e.g., "left_femur.glb", "tibia_R.gltf")
        for (c in candidates) {
            val isRight = c.endsWith("r") || c.contains("right")
            val isLeft = c.endsWith("l") || c.contains("left")
            val boneStem = when {
                c.contains("femur") -> if (isRight) "femur_r" else "femur_l"
                c.contains("patella") -> if (isRight) "patella_r" else "patella_l"
                c.contains("tibia") && !c.contains("tibialis") -> if (isRight) "tibia_r" else "tibia_l"
                c.contains("fibula") && !c.contains("fibularis") -> if (isRight) "fibula_r" else "fibula_l"
                c.contains("talus") -> if (isRight) "talus_r" else "talus_l"
                c.contains("calcane") -> if (isRight) "calcaneus_r" else "calcaneus_l"
                c.contains("pelvis") || c.contains("ilium") || c.contains("ischium") -> "pelvis"
                c.contains("sacrum") || c.contains("coccyx") -> "sacrum"
                c.contains("metatars") -> if (isRight) "metatarsals_r" else "metatarsals_l"
                c.contains("phalan") || c.contains("toes") -> if (isRight) "toes_r" else "toes_l"
                c.contains("midfoot") || c.contains("tarsal") -> if (isRight) "midfoot_r" else "midfoot_l"
                else -> null
            }
            if (boneStem != null && (isLeft || isRight || boneStem == "pelvis" || boneStem == "sacrum")) {
                return SLOT_BY_ID[boneStem]
            }
            if (boneStem != null) return SLOT_BY_ID[boneStem]
        }

        return null
    }

    private fun normalizeToken(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9]"), "")
}

private val MUSCLE_FMA_MAP: Map<String, List<String>> = mapOf(
    "puborectalis" to listOf("fma21931"),
    "pubococcygeus" to listOf("fma21930"),
    "iliococcygeus" to listOf("fma21929"),
    "coccygeus" to listOf("fma19725"),
    "psoas_major" to listOf("fma18060"),
    "psoas_minor" to listOf("fma18061"),
    "iliacus" to listOf("fma18059"),
    "gluteus_maximus" to listOf("fma22314"),
    "gluteus_medius" to listOf("fma22315"),
    "gluteus_minimus" to listOf("fma22317"),
    "tensor_fasciae_latae" to listOf("fma22423"),
    "piriformis" to listOf("fma22318"),
    "obturator_internus" to listOf("fma22298"),
    "superior_gemellus" to listOf("fma22319"),
    "inferior_gemellus" to listOf("fma22320"),
    "quadratus_femoris" to listOf("fma22321"),
    "obturator_externus" to listOf("fma22299"),
    "sartorius" to listOf("fma22353"),
    "rectus_femoris" to listOf("fma22430"),
    "vastus_lateralis" to listOf("fma22431"),
    "vastus_medialis" to listOf("fma22432"),
    "vastus_intermedius" to listOf("fma22433"),
    "articularis_genu" to listOf("fma22434"),
    "pectineus" to listOf("fma22440"),
    "adductor_longus" to listOf("fma22441"),
    "adductor_brevis" to listOf("fma22442"),
    "adductor_magnus" to listOf("fma22443"),
    "gracilis" to listOf("fma22444"),
    "biceps_femoris_long" to listOf("fma22356", "bicepsfemoris"),
    "biceps_femoris_short" to listOf("fma22357"),
    "semitendinosus" to listOf("fma22354"),
    "semimembranosus" to listOf("fma22355"),
    "tibialis_anterior" to listOf("fma22532"),
    "extensor_hallucis_longus" to listOf("fma22533"),
    "extensor_digitorum_longus" to listOf("fma22534"),
    "fibularis_tertius" to listOf("fma22535", "peroneustertius"),
    "fibularis_longus" to listOf("fma22538", "peroneuslongus"),
    "fibularis_brevis" to listOf("fma22539", "peroneusbrevis"),
    "gastrocnemius" to listOf("fma22541"),
    "soleus" to listOf("fma22542"),
    "plantaris" to listOf("fma22543"),
    "popliteus" to listOf("fma22544"),
    "flexor_hallucis_longus" to listOf("fma22545"),
    "flexor_digitorum_longus" to listOf("fma22546"),
    "tibialis_posterior" to listOf("fma22547"),
    "extensor_digitorum_brevis" to listOf("fma51048"),
    "extensor_hallucis_brevis" to listOf("fma51050"),
    "abductor_hallucis" to listOf("fma37448"),
    "flexor_digitorum_brevis" to listOf("fma37449"),
    "abductor_digiti_minimi" to listOf("fma37450"),
    "quadratus_plantae" to listOf("fma37451"),
    "lumbrical_1" to listOf("fma37452"),
    "lumbrical_2" to listOf("fma37453"),
    "lumbrical_3" to listOf("fma37454"),
    "lumbrical_4" to listOf("fma37455"),
    "flexor_hallucis_brevis" to listOf("fma37456"),
    "adductor_hallucis" to listOf("fma37457"),
    "flexor_digiti_minimi_brevis" to listOf("fma37458"),
    "opponens_digiti_minimi" to listOf("fma37459"),
    "plantar_interosseous_1" to listOf("fma37460"),
    "plantar_interosseous_2" to listOf("fma37461"),
    "plantar_interosseous_3" to listOf("fma37462"),
    "dorsal_interosseous_1" to listOf("fma37463"),
    "dorsal_interosseous_2" to listOf("fma37464"),
    "dorsal_interosseous_3" to listOf("fma37465"),
    "dorsal_interosseous_4" to listOf("fma37466")
)
