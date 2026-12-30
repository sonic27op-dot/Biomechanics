package com.example.data

import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun dot(o: Vec3) = x * o.x + y * o.y + z * o.z
    fun lerp(to: Vec3, t: Float) = Vec3(
        x + (to.x - x) * t,
        y + (to.y - y) * t,
        z + (to.z - z) * t
    )
}

enum class Side { LEFT, RIGHT }

enum class SideMode { BILATERAL, LEFT }

enum class BoneId {
    PELVIS,
    SACRUM,
    FEMUR_L, FEMUR_R,
    PATELLA_L, PATELLA_R,
    TIBIA_L, TIBIA_R,
    FIBULA_L, FIBULA_R,
    TALUS_L, TALUS_R,
    CALCANEUS_L, CALCANEUS_R,
    MIDFOOT_L, MIDFOOT_R,
    METATARSALS_L, METATARSALS_R,
    TOES_L, TOES_R
}

enum class MuscleRegion(val label: String) {
    PELVIC_FLOOR("Pelvic Floor"),
    ILIOPSOAS("Iliopsoas"),
    GLUTEAL_ROTATORS("Gluteal & Deep Lateral Rotators"),
    ANTERIOR_THIGH("Anterior Thigh"),
    MEDIAL_THIGH("Medial Thigh"),
    POSTERIOR_THIGH("Posterior Thigh"),
    ANTERIOR_LEG("Anterior Leg"),
    LATERAL_LEG("Lateral Leg"),
    SUPERFICIAL_POSTERIOR_LEG("Superficial Posterior Leg"),
    DEEP_POSTERIOR_LEG("Deep Posterior Leg"),
    DORSAL_FOOT("Dorsal Foot"),
    PLANTAR_LAYER_1("Plantar Foot Layer 1"),
    PLANTAR_LAYER_2("Plantar Foot Layer 2"),
    PLANTAR_LAYER_3("Plantar Foot Layer 3"),
    PLANTAR_LAYER_4("Plantar Foot Layer 4")
}

enum class MuscleArchitecture(val label: String) {
    SLING("U-shaped sling"),
    FAN("Fan / sheet"),
    STRAP("Strap / parallel"),
    FUSIFORM("Fusiform"),
    UNIPENNATE("Unipennate"),
    BIPENNATE("Bipennate"),
    MULTIPENNATE("Multipennate")
}

enum class MuscleStateType(val label: String) {
    CONTRACTING("contracting"),
    LENGTHENING("lengthening"),
    WEAK("weak"),
    UNDER_TENSION("under tension"),
    UNDER_COMPRESSION("under compression")
}

data class AttachmentPoint(
    val bone: BoneId,
    val offset: Vec3
)

data class MuscleDef(
    val id: String,
    val name: String,
    val region: MuscleRegion,
    val sideMode: SideMode,
    val origin: String,
    val insertion: String,
    val action: String,
    val architecture: MuscleArchitecture,
    val originAttach: AttachmentPoint,
    val insertionAttach: AttachmentPoint,
    /** Optional intermediate point(s) in bone-local space (PELVIS for sling, or origin/insertion bone). */
    val midOffsets: List<AttachmentPoint> = emptyList(),
    val baseRadius: Float = 0.022f,
    /** Optional right-side override for asymmetric/midline muscles (otherwise X is mirrored automatically). */
    val mirrorX: Boolean = true
)

enum class JointRegion(
    val id: String,
    val title: String,
    val subtitle: String,
    val cameraPreset: CameraPreset
) {
    PELVIC_FLOOR(
        id = "pelvic_floor",
        title = "Pelvic floor",
        subtitle = "Levator ani and coccygeus · support and continence",
        cameraPreset = CameraPreset(target = Vec3(0f, 0.90f, 0.02f), distance = 1.18f, yawDeg = 22f, pitchDeg = -34f)
    ),
    HIP(
        id = "hip",
        title = "Hip joint",
        subtitle = "Ball-and-socket · pelvis and femur",
        cameraPreset = CameraPreset(target = Vec3(0f, 0.80f, 0.0f), distance = 1.85f, yawDeg = 24f, pitchDeg = 10f)
    ),
    KNEE(
        id = "knee",
        title = "Knee joint",
        subtitle = "Modified hinge · femur, patella, tibia",
        cameraPreset = CameraPreset(target = Vec3(0f, 0.44f, 0.02f), distance = 1.65f, yawDeg = 14f, pitchDeg = 8f)
    ),
    ANKLE(
        id = "ankle",
        title = "Ankle joint",
        subtitle = "Hinge · tibia, fibula and talus",
        cameraPreset = CameraPreset(target = Vec3(0f, 0.14f, 0.04f), distance = 1.15f, yawDeg = 42f, pitchDeg = 12f)
    ),
    SUBTALAR(
        id = "subtalar",
        title = "Subtalar joint",
        subtitle = "Talus on calcaneus · inversion and eversion",
        cameraPreset = CameraPreset(target = Vec3(0f, 0.08f, 0.02f), distance = 0.96f, yawDeg = 158f, pitchDeg = 12f)
    ),
    MIDFOOT(
        id = "midfoot",
        title = "Midfoot joints",
        subtitle = "Midtarsal and tarsometatarsal joints",
        cameraPreset = CameraPreset(target = Vec3(0.09f, 0.06f, 0.09f), distance = 0.82f, yawDeg = 68f, pitchDeg = 18f)
    ),
    TOES(
        id = "toes",
        title = "Toe joints",
        subtitle = "Metatarsophalangeal and interphalangeal joints",
        cameraPreset = CameraPreset(target = Vec3(0.09f, 0.04f, 0.15f), distance = 0.72f, yawDeg = 46f, pitchDeg = 32f)
    )
}

enum class MovementMode(val label: String) {
    KINEMATICS("Kinematics"),
    PATHOKINEMATICS("Pathokinematics")
}

data class CameraPreset(
    val target: Vec3,
    val distance: Float,
    val yawDeg: Float,
    val pitchDeg: Float
)

data class StructureInvolvement(
    val id: String,
    val muscleId: String?,
    val displayName: String,
    val state: MuscleStateType,
    val detail: String,
    val isPrimary: Boolean = false,
    val side: Side? = null,
    val namedOnly: Boolean = false,
    val labelAnchorBone: BoneId? = null,
    val labelAnchorOffset: Vec3? = null
)

/** Joint pose parameters in degrees (plus pelvic floor vertical lift in scene meters). */
data class JointPose(
    val pelvisTiltX: Float = 0f,
    val pelvisObliquityZ: Float = 0f,
    val pelvisDropY: Float = 0f,
    val pelvicFloorLiftY: Float = 0f,
    val hipFlexL: Float = 0f,
    val hipFlexR: Float = 0f,
    val hipAbdL: Float = 0f,
    val hipAbdR: Float = 0f,
    val hipRotL: Float = 0f,
    val hipRotR: Float = 0f,
    val kneeFlexL: Float = 0f,
    val kneeFlexR: Float = 0f,
    val kneeVarusL: Float = 0f,
    val kneeVarusR: Float = 0f,
    val ankleDorsiL: Float = 0f,
    val ankleDorsiR: Float = 0f,
    val subtalarInvL: Float = 0f,
    val subtalarInvR: Float = 0f,
    val midfootFlattenL: Float = 0f,
    val midfootFlattenR: Float = 0f,
    val mtpExtL: Float = 0f,
    val mtpExtR: Float = 0f,
    val halluxValgusDegL: Float = 0f,
    val halluxValgusDegR: Float = 0f
)

data class MovementDef(
    val id: String,
    val region: JointRegion,
    val mode: MovementMode,
    val title: String,
    val subtitle: String,
    val description: String,
    val romText: String,
    val camera: CameraPreset,
    val startPose: JointPose,
    val peakPose: JointPose,
    val structures: List<StructureInvolvement>,
    val showGhostNormal: Boolean = false,
    val ghostPose: JointPose = JointPose(),
    val showOnlyMuscleIds: Set<String>? = null
)

data class AuditResult(
    val totalCount: Int,
    val uniqueCount: Int,
    val expectedCount: Int,
    val missingCount: Int,
    val duplicateIds: List<String>,
    val byRegion: Map<MuscleRegion, List<MuscleDef>>
)

sealed interface AppScreen {
    data object Home : AppScreen
    data class RegionHub(val region: JointRegion) : AppScreen
    data class MovementList(val region: JointRegion, val mode: MovementMode) : AppScreen
    data class Simulation(val movement: MovementDef) : AppScreen
    data object PreviewDorsalInterossei : AppScreen
    data object PreviewSartorius : AppScreen
}

enum class SheetSnap(val fraction: Float) {
    COLLAPSED(0.22f),
    BALANCED(0.48f),
    EXPANDED(0.78f)
}
