package com.example

import com.example.data.MUSCLE_BY_ID
import com.example.data.MeshSlotCatalog
import com.example.data.ParsedMeshGeometry
import com.example.data.Side
import com.example.data.Vec3
import com.example.engine.CustomPivotId
import com.example.engine.CustomSkeletonRig
import com.example.engine.GltfMeshLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.zip.ZipEntry
import kotlin.math.sqrt

class ZipMeshLoaderTest {

    @Test
    fun filtersOutFoldersMacosxAndHiddenEntries() {
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry("bones/")))
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry("__MACOSX/bones/._femur_l.glb")))
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry("__MACOSX/femur_l.glb")))
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry(".DS_Store")))
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry("meshes/._sartorius.glb")))
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry(".hidden/femur_l.glb")))
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry("README.md")))
        assertNull(GltfMeshLoader.extractCleanMeshFileName(ZipEntry("textures/bone.png")))
    }

    @Test
    fun extractsCleanBaseFilenamesAndAutoMapsSlots() {
        val femurName = GltfMeshLoader.extractCleanMeshFileName(
            ZipEntry("biomechanics_all_glbs/bones/femur_l.glb")
        )
        assertEquals("femur_l.glb", femurName)
        assertEquals("femur_l", MeshSlotCatalog.matchSlot(femurName!!, emptyList())?.id)

        val sartoriusName = GltfMeshLoader.extractCleanMeshFileName(
            ZipEntry("biomechanics_all_glbs\\muscles\\sartorius.GLTF")
        )
        assertEquals("sartorius.GLTF", sartoriusName)
        assertEquals("sartorius", MeshSlotCatalog.matchSlot(sartoriusName!!, emptyList())?.id)
    }

    @Test
    fun weldAndComputeSmoothNormalsPreservesRawCoordinatesAndSmoothsNormals() {
        // Two triangles sharing an angled seam offset far from the origin (simulating raw CT space)
        val rawPositions = floatArrayOf(
            // Tri 1 (normal +Z)
            10f, 20f, 30f,
            11f, 20f, 30f,
            10f, 21f, 30f,
            // Tri 2 (normal +X, shares edge (10,20,30)-(10,21,30))
            10f, 20f, 30f,
            10f, 21f, 30f,
            10f, 20f, 29f
        )
        val raw = ParsedMeshGeometry(
            positions = rawPositions,
            normals = FloatArray(rawPositions.size),
            uvs = FloatArray(12),
            vertexCount = 6,
            bboxMin = Vec3(0f, 0f, 0f),
            bboxMax = Vec3(0f, 0f, 0f),
            nodeNames = emptyList()
        )

        val welded = GltfMeshLoader.weldAndComputeSmoothNormals(raw)
        // Raw coordinates MUST NOT be centered or rescaled
        assertEquals(10f, welded.positions[0], 1e-6f)
        assertEquals(20f, welded.positions[1], 1e-6f)
        assertEquals(30f, welded.positions[2], 1e-6f)
        assertEquals(10f, welded.bboxMin.x, 1e-6f)
        assertEquals(11f, welded.bboxMax.x, 1e-6f)
        assertEquals(29f, welded.bboxMin.z, 1e-6f)
        assertEquals(30f, welded.bboxMax.z, 1e-6f)

        // Shared seam vertices (index 0 and index 3) must receive identical smoothed unit normals
        val n0x = welded.normals[0]; val n0y = welded.normals[1]; val n0z = welded.normals[2]
        val n3x = welded.normals[9]; val n3y = welded.normals[10]; val n3z = welded.normals[11]
        assertEquals(n0x, n3x, 1e-5f)
        assertEquals(n0y, n3y, 1e-5f)
        assertEquals(n0z, n3z, 1e-5f)
        val len = sqrt(n0x * n0x + n0y * n0y + n0z * n0z)
        assertEquals(1f, len, 1e-5f)
        assertTrue(n0x < -0.5f && n0z > 0.5f)
    }

    @Test
    fun pivotForMuscleDoesNotMisreadLongusOrLateralisAsLeftSide() {
        val vastusLat = MUSCLE_BY_ID.getValue("vastus_lateralis")
        assertEquals(
            CustomPivotId.HIP_R,
            CustomSkeletonRig.pivotForMuscle(vastusLat, Side.RIGHT, "vastus_lateralis.glb")
        )
        assertEquals(
            CustomPivotId.HIP_L,
            CustomSkeletonRig.pivotForMuscle(vastusLat, Side.LEFT, "vastus_lateralis.glb")
        )
        assertEquals(
            CustomPivotId.HIP_R,
            CustomSkeletonRig.pivotForMuscle(vastusLat, Side.LEFT, "vastus_lateralis_r.glb")
        )
    }

    @Test
    fun inferSideFromFileNameAvoidsSubstringFalsePositives() {
        assertEquals(
            Side.LEFT,
            CustomSkeletonRig.inferSideFromFileName("left_rectus_femoris.glb", Side.RIGHT)
        )
        assertEquals(
            Side.LEFT,
            CustomSkeletonRig.inferSideFromFileName("m_rectus_femoris_l.glb", Side.RIGHT)
        )
        assertEquals(
            Side.RIGHT,
            CustomSkeletonRig.inferSideFromFileName("rectus_femoris_r.glb", Side.LEFT)
        )
        assertEquals(
            Side.LEFT,
            CustomSkeletonRig.inferSideFromFileName("vastus_lateralis.glb", Side.LEFT)
        )
        assertEquals(
            Side.RIGHT,
            CustomSkeletonRig.inferSideFromFileName("vastus_lateralis.glb", Side.RIGHT)
        )
    }

    @Test
    fun cacheSizeFormattingAndSlotKindHelpers() {
        assertEquals("0.0 MB", com.example.data.MeshStorageRepository.formatCacheSizeMb(0L))
        assertEquals("0.01 MB", com.example.data.MeshStorageRepository.formatCacheSizeMb(10 * 1024L))
        assertEquals("18.4 MB", com.example.data.MeshStorageRepository.formatCacheSizeMb((18.4 * 1024 * 1024).toLong()))
        assertEquals("bone", com.example.data.MeshStorageRepository.slotKindString("femur_l"))
        assertEquals("muscle", com.example.data.MeshStorageRepository.slotKindString("sartorius"))
        assertEquals("unassigned", com.example.data.MeshStorageRepository.slotKindString(null))
    }
}

