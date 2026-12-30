package com.example.engine

import com.example.data.BoneId
import com.example.data.BoneId.*
import com.example.data.MuscleArchitecture
import com.example.data.Vec3
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GpuMesh(
    val vertexBuffer: FloatBuffer,
    val normalBuffer: FloatBuffer,
    val uvBuffer: FloatBuffer,
    val indexBuffer: ShortBuffer,
    val indexCount: Int
)

private class MeshAccumulator {
    val positions = ArrayList<Float>()
    val normals = ArrayList<Float>()
    val uvs = ArrayList<Float>()
    val indices = ArrayList<Short>()

    fun vertexCount(): Int = positions.size / 3

    fun addVertex(p: Vec3, n: Vec3, u: Float = 0f, v: Float = 0f): Short {
        val idx = vertexCount().toShort()
        positions.add(p.x); positions.add(p.y); positions.add(p.z)
        val nn = n.normalized()
        normals.add(nn.x); normals.add(nn.y); normals.add(nn.z)
        uvs.add(u); uvs.add(v)
        return idx
    }

    fun addTri(a: Short, b: Short, c: Short) {
        indices.add(a); indices.add(b); indices.add(c)
    }

    fun addQuad(a: Short, b: Short, c: Short, d: Short) {
        indices.add(a); indices.add(b); indices.add(c)
        indices.add(a); indices.add(c); indices.add(d)
    }

    fun addSphere(center: Vec3, rx: Float, ry: Float, rz: Float, rings: Int = 10, segs: Int = 14) {
        val startIdx = vertexCount()
        for (i in 0..rings) {
            val phi = PI * i / rings
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (j in 0..segs) {
                val theta = 2.0 * PI * j / segs
                val nx = sinP * cos(theta).toFloat()
                val ny = cosP
                val nz = sinP * sin(theta).toFloat()
                addVertex(
                    Vec3(center.x + nx * rx, center.y + ny * ry, center.z + nz * rz),
                    Vec3(nx / rx, ny / ry, nz / rz),
                    j.toFloat() / segs,
                    i.toFloat() / rings
                )
            }
        }
        val row = segs + 1
        for (i in 0 until rings) {
            for (j in 0 until segs) {
                val a = (startIdx + i * row + j).toShort()
                val b = (startIdx + (i + 1) * row + j).toShort()
                val c = (startIdx + (i + 1) * row + j + 1).toShort()
                val d = (startIdx + i * row + j + 1).toShort()
                addQuad(a, b, c, d)
            }
        }
    }

    /** Builds a smooth tapered organic tube along control points with elliptic cross-sections. */
    fun addTube(
        points: List<Vec3>,
        radiiX: List<Float>,
        radiiZ: List<Float>,
        segs: Int = 12,
        capEnds: Boolean = true
    ) {
        val sampledPts = sampleCatmullRom(points, (points.size * 5).coerceAtLeast(10))
        val n = sampledPts.size
        val startIdx = vertexCount()

        var prevUp = Vec3(0f, 0f, 1f)
        for (i in 0 until n) {
            val t = i.toFloat() / (n - 1).coerceAtLeast(1)
            val tangent = when (i) {
                0 -> (sampledPts[1] - sampledPts[0]).normalized()
                n - 1 -> (sampledPts[n - 1] - sampledPts[n - 2]).normalized()
                else -> (sampledPts[i + 1] - sampledPts[i - 1]).normalized()
            }
            if (kotlin.math.abs(tangent.dot(prevUp)) > 0.92f) {
                prevUp = Vec3(1f, 0f, 0f)
            }
            val right = tangent.cross(prevUp).normalized()
            val up = right.cross(tangent).normalized()
            prevUp = up

            val rPos = t * (radiiX.size - 1)
            val r0 = rPos.toInt().coerceIn(0, radiiX.lastIndex)
            val r1 = (r0 + 1).coerceAtMost(radiiX.lastIndex)
            val rf = rPos - r0
            val rx = radiiX[r0] + (radiiX[r1] - radiiX[r0]) * rf
            val rz = radiiZ[r0] + (radiiZ[r1] - radiiZ[r0]) * rf

            for (j in 0..segs) {
                val theta = (2.0 * PI * j / segs).toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                val offset = right * (ct * rx) + up * (st * rz)
                val normal = right * (ct / rx.coerceAtLeast(1e-4f)) + up * (st / rz.coerceAtLeast(1e-4f))
                addVertex(sampledPts[i] + offset, normal, j.toFloat() / segs, t)
            }
        }
        val row = segs + 1
        for (i in 0 until n - 1) {
            for (j in 0 until segs) {
                val a = (startIdx + i * row + j).toShort()
                val b = (startIdx + (i + 1) * row + j).toShort()
                val c = (startIdx + (i + 1) * row + j + 1).toShort()
                val d = (startIdx + i * row + j + 1).toShort()
                addQuad(a, b, c, d)
            }
        }
        if (capEnds) {
            val firstCenter = addVertex(sampledPts.first(), (sampledPts.first() - sampledPts[1]).normalized(), 0.5f, 0f)
            for (j in 0 until segs) {
                addTri(firstCenter, (startIdx + j + 1).toShort(), (startIdx + j).toShort())
            }
            val lastRow = startIdx + (n - 1) * row
            val lastCenter = addVertex(sampledPts.last(), (sampledPts.last() - sampledPts[n - 2]).normalized(), 0.5f, 1f)
            for (j in 0 until segs) {
                addTri(lastCenter, (lastRow + j).toShort(), (lastRow + j + 1).toShort())
            }
        }
    }

    fun toGpuMesh(): GpuMesh {
        val vb = ByteBuffer.allocateDirect(positions.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        positions.forEach { vb.put(it) }; vb.position(0)
        val nb = ByteBuffer.allocateDirect(normals.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        normals.forEach { nb.put(it) }; nb.position(0)
        val ub = ByteBuffer.allocateDirect(uvs.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        uvs.forEach { ub.put(it) }; ub.position(0)
        val ib = ByteBuffer.allocateDirect(indices.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer()
        indices.forEach { ib.put(it) }; ib.position(0)
        return GpuMesh(vb, nb, ub, ib, indices.size)
    }
}

fun sampleCatmullRom(pts: List<Vec3>, totalSamples: Int): List<Vec3> {
    if (pts.size < 2) return pts
    if (pts.size == 2) {
        return List(totalSamples) { i -> pts[0].lerp(pts[1], i.toFloat() / (totalSamples - 1).coerceAtLeast(1)) }
    }
    val out = ArrayList<Vec3>(totalSamples)
    val segCount = pts.size - 1
    for (i in 0 until totalSamples) {
        val u = i.toFloat() / (totalSamples - 1).coerceAtLeast(1) * segCount
        val seg = u.toInt().coerceIn(0, segCount - 1)
        val t = u - seg
        val p0 = pts[(seg - 1).coerceAtLeast(0)]
        val p1 = pts[seg]
        val p2 = pts[seg + 1]
        val p3 = pts[(seg + 2).coerceAtMost(pts.lastIndex)]
        val t2 = t * t
        val t3 = t2 * t
        val x = 0.5f * ((2f * p1.x) + (-p0.x + p2.x) * t + (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 + (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3)
        val y = 0.5f * ((2f * p1.y) + (-p0.y + p2.y) * t + (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 + (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3)
        val z = 0.5f * ((2f * p1.z) + (-p0.z + p2.z) * t + (2f * p0.z - 5f * p1.z + 4f * p2.z - p3.z) * t2 + (-p0.z + 3f * p1.z - 3f * p2.z + p3.z) * t3)
        out.add(Vec3(x, y, z))
    }
    return out
}

object MeshBuilder {

    fun buildBoneMeshes(): Map<BoneId, GpuMesh> = mapOf(
        PELVIS to buildPelvis(),
        SACRUM to buildSacrum(),
        FEMUR_L to buildFemur(1f),
        FEMUR_R to buildFemur(-1f),
        PATELLA_L to buildPatella(),
        PATELLA_R to buildPatella(),
        TIBIA_L to buildTibia(1f),
        TIBIA_R to buildTibia(-1f),
        FIBULA_L to buildFibula(1f),
        FIBULA_R to buildFibula(-1f),
        TALUS_L to buildTalus(),
        TALUS_R to buildTalus(),
        CALCANEUS_L to buildCalcaneus(),
        CALCANEUS_R to buildCalcaneus(),
        MIDFOOT_L to buildMidfoot(1f),
        MIDFOOT_R to buildMidfoot(-1f),
        METATARSALS_L to buildMetatarsals(1f),
        METATARSALS_R to buildMetatarsals(-1f),
        TOES_L to buildToes(1f, 0f),
        TOES_R to buildToes(-1f, 0f)
    )

    fun buildToesMeshForAngle(sideSign: Float, halluxValgusDeg: Float): GpuMesh =
        buildToes(sideSign, halluxValgusDeg)

    private fun buildPelvis(): GpuMesh = MeshAccumulator().apply {
        for (s in listOf(1f, -1f)) {
            // Sweeping iliac wing / crest
            addTube(
                listOf(
                    Vec3(s * 0.048f, 0.040f, -0.068f),
                    Vec3(s * 0.115f, 0.098f, -0.030f),
                    Vec3(s * 0.132f, 0.088f, 0.032f),
                    Vec3(s * 0.118f, 0.060f, 0.068f)
                ),
                listOf(0.022f, 0.020f, 0.017f, 0.016f),
                listOf(0.038f, 0.045f, 0.038f, 0.022f),
                segs = 12
            )
            // Lower iliac body descending to acetabulum
            addTube(
                listOf(
                    Vec3(s * 0.112f, 0.072f, 0.010f),
                    Vec3(s * 0.104f, 0.015f, 0.018f),
                    Vec3(s * 0.096f, -0.024f, 0.002f)
                ),
                listOf(0.032f, 0.028f, 0.030f),
                listOf(0.048f, 0.036f, 0.032f),
                segs = 12
            )
            // Acetabular rim cup
            addSphere(Vec3(s * 0.095f, -0.020f, 0.0f), 0.031f, 0.032f, 0.031f, 8, 12)
            // Superior pubic ramus to symphysis
            addTube(
                listOf(
                    Vec3(s * 0.088f, -0.028f, 0.016f),
                    Vec3(s * 0.056f, -0.048f, 0.056f),
                    Vec3(s * 0.012f, -0.058f, 0.072f)
                ),
                listOf(0.018f, 0.014f, 0.015f),
                listOf(0.020f, 0.016f, 0.019f),
                segs = 10
            )
            // Ischial spine & tuberosity descending around obturator foramen
            addTube(
                listOf(
                    Vec3(s * 0.088f, -0.036f, -0.022f),
                    Vec3(s * 0.076f, -0.074f, -0.044f),
                    Vec3(s * 0.064f, -0.102f, -0.036f),
                    Vec3(s * 0.036f, -0.098f, 0.020f),
                    Vec3(s * 0.014f, -0.078f, 0.064f)
                ),
                listOf(0.018f, 0.018f, 0.021f, 0.012f, 0.013f),
                listOf(0.020f, 0.022f, 0.022f, 0.013f, 0.014f),
                segs = 10
            )
        }
        // Pubic symphysis fibrocartilage disc
        addSphere(Vec3(0f, -0.064f, 0.070f), 0.015f, 0.020f, 0.015f, 8, 10)
    }.toGpuMesh()

    private fun buildSacrum(): GpuMesh = MeshAccumulator().apply {
        addTube(
            listOf(
                Vec3(0f, 0.046f, 0.008f),
                Vec3(0f, 0.010f, -0.012f),
                Vec3(0f, -0.042f, -0.022f),
                Vec3(0f, -0.082f, -0.012f),
                Vec3(0f, -0.108f, 0.004f)
            ),
            listOf(0.056f, 0.046f, 0.032f, 0.018f, 0.009f),
            listOf(0.026f, 0.022f, 0.016f, 0.011f, 0.007f),
            segs = 12
        )
    }.toGpuMesh()

    private fun buildFemur(s: Float): GpuMesh = MeshAccumulator().apply {
        // Femoral head inside acetabulum
        addSphere(Vec3(0f, 0f, 0f), 0.024f, 0.024f, 0.024f, 10, 14)
        // Femoral neck sloping outward & down to greater trochanter
        addTube(
            listOf(Vec3(0f, 0f, 0f), Vec3(s * 0.026f, -0.012f, -0.002f), Vec3(s * 0.044f, -0.026f, -0.006f)),
            listOf(0.015f, 0.013f, 0.019f),
            listOf(0.015f, 0.014f, 0.019f),
            segs = 10
        )
        // Greater trochanter & lesser trochanter
        addSphere(Vec3(s * 0.048f, -0.014f, -0.008f), 0.018f, 0.024f, 0.020f, 8, 12)
        addSphere(Vec3(-s * 0.022f, -0.068f, -0.010f), 0.012f, 0.014f, 0.012f, 7, 10)
        // Bowed femoral shaft sloping slightly medially toward knee center
        addTube(
            listOf(
                Vec3(s * 0.040f, -0.032f, -0.004f),
                Vec3(s * 0.026f, -0.140f, 0.010f),
                Vec3(s * 0.012f, -0.270f, 0.014f),
                Vec3(0f, -0.388f, 0.004f)
            ),
            listOf(0.019f, 0.016f, 0.016f, 0.025f),
            listOf(0.019f, 0.017f, 0.017f, 0.024f),
            segs = 12
        )
        // Medial and lateral femoral condyles
        addSphere(Vec3(-s * 0.021f, -0.415f, -0.004f), 0.020f, 0.024f, 0.028f, 8, 12)
        addSphere(Vec3(s * 0.021f, -0.415f, -0.004f), 0.019f, 0.023f, 0.027f, 8, 12)
    }.toGpuMesh()

    private fun buildPatella(): GpuMesh = MeshAccumulator().apply {
        addSphere(Vec3(0f, 0f, 0f), 0.020f, 0.023f, 0.011f, 8, 12)
    }.toGpuMesh()

    private fun buildTibia(s: Float): GpuMesh = MeshAccumulator().apply {
        // Flared tibial plateau
        addSphere(Vec3(-s * 0.018f, -0.014f, 0f), 0.022f, 0.016f, 0.025f, 8, 12)
        addSphere(Vec3(s * 0.018f, -0.014f, 0f), 0.021f, 0.016f, 0.024f, 8, 12)
        // Tibial tuberosity
        addSphere(Vec3(0f, -0.048f, 0.022f), 0.011f, 0.015f, 0.011f, 6, 10)
        // Sculpted tibial shaft
        addTube(
            listOf(
                Vec3(0f, -0.024f, 0f),
                Vec3(0f, -0.145f, 0.004f),
                Vec3(0f, -0.285f, 0.002f),
                Vec3(0f, -0.378f, 0f)
            ),
            listOf(0.026f, 0.016f, 0.014f, 0.020f),
            listOf(0.024f, 0.019f, 0.016f, 0.020f),
            segs = 12
        )
        // Medial malleolus
        addSphere(Vec3(-s * 0.018f, -0.392f, 0.002f), 0.010f, 0.018f, 0.013f, 7, 10)
    }.toGpuMesh()

    private fun buildFibula(s: Float): GpuMesh = MeshAccumulator().apply {
        addSphere(Vec3(0f, 0.005f, 0f), 0.012f, 0.014f, 0.012f, 7, 10)
        addTube(
            listOf(Vec3(0f, 0f, 0f), Vec3(s * 0.003f, -0.180f, -0.002f), Vec3(s * 0.002f, -0.365f, 0.004f)),
            listOf(0.0075f, 0.006f, 0.008f),
            listOf(0.0075f, 0.006f, 0.010f),
            segs = 8
        )
        // Lateral malleolus sits slightly lower/posterior
        addSphere(Vec3(s * 0.004f, -0.375f, 0.003f), 0.009f, 0.018f, 0.013f, 7, 10)
    }.toGpuMesh()

    private fun buildTalus(): GpuMesh = MeshAccumulator().apply {
        // Trochlear dome
        addSphere(Vec3(0f, -0.008f, 0f), 0.019f, 0.015f, 0.022f, 8, 12)
        // Talar neck & head extending anteriorly
        addTube(
            listOf(Vec3(0f, -0.010f, 0.008f), Vec3(0f, -0.016f, 0.036f)),
            listOf(0.015f, 0.014f),
            listOf(0.014f, 0.013f),
            segs = 10
        )
    }.toGpuMesh()

    private fun buildCalcaneus(): GpuMesh = MeshAccumulator().apply {
        addTube(
            listOf(
                Vec3(0f, -0.008f, -0.040f),
                Vec3(0f, -0.004f, 0.0f),
                Vec3(0f, -0.008f, 0.046f)
            ),
            listOf(0.019f, 0.021f, 0.018f),
            listOf(0.022f, 0.020f, 0.017f),
            segs = 10
        )
    }.toGpuMesh()

    private fun buildMidfoot(s: Float): GpuMesh = MeshAccumulator().apply {
        // Navicular & 3 cuneiforms (medial arch raised)
        addSphere(Vec3(-s * 0.015f, 0.008f, 0.006f), 0.016f, 0.012f, 0.013f, 7, 10)
        addSphere(Vec3(-s * 0.021f, 0.006f, 0.032f), 0.011f, 0.012f, 0.015f, 7, 10)
        addSphere(Vec3(-s * 0.004f, 0.008f, 0.030f), 0.009f, 0.011f, 0.014f, 6, 10)
        addSphere(Vec3(s * 0.011f, 0.005f, 0.028f), 0.009f, 0.010f, 0.014f, 6, 10)
        // Cuboid laterally
        addSphere(Vec3(s * 0.024f, -0.001f, 0.016f), 0.013f, 0.011f, 0.020f, 7, 10)
    }.toGpuMesh()

    private fun buildMetatarsals(s: Float): GpuMesh = MeshAccumulator().apply {
        // 5 distinct metatarsals with clear intermetatarsal spaces for the 4 dorsal interossei
        val xs = listOf(-0.028f, -0.011f, 0.004f, 0.018f, 0.032f)
        val lengths = listOf(0.062f, 0.068f, 0.065f, 0.061f, 0.056f)
        val radii = listOf(0.0068f, 0.0046f, 0.0043f, 0.0042f, 0.0048f)
        val archYs = listOf(0.004f, 0.005f, 0.003f, 0.001f, -0.002f)

        for (i in 0 until 5) {
            val x = s * xs[i]
            val r = radii[i]
            val len = lengths[i]
            addTube(
                listOf(
                    Vec3(x, archYs[i], 0.0f),
                    Vec3(x, archYs[i] - 0.003f, len * 0.55f),
                    Vec3(x, -0.006f, len)
                ),
                listOf(r * 1.25f, r * 0.85f, r * 1.25f),
                listOf(r * 1.35f, r * 0.90f, r * 1.30f),
                segs = 8
            )
        }
    }.toGpuMesh()

    private fun buildToes(s: Float, halluxValgusDeg: Float): GpuMesh = MeshAccumulator().apply {
        val xs = listOf(-0.028f, -0.011f, 0.004f, 0.018f, 0.032f)
        val lens = listOf(0.044f, 0.038f, 0.034f, 0.029f, 0.024f)
        val radii = listOf(0.0074f, 0.0046f, 0.0042f, 0.0039f, 0.0037f)

        for (i in 0 until 5) {
            val base = Vec3(s * xs[i], -0.004f, 0f)
            val rad = if (i == 0) Math.toRadians(halluxValgusDeg.toDouble()).toFloat() else 0f
            val dx = s * sin(rad) * lens[i]
            val dz = cos(rad) * lens[i]
            val tip = Vec3(base.x + dx, -0.005f, dz)
            val mid = base.lerp(tip, 0.55f)
            val r = radii[i]
            addTube(
                listOf(base, mid, tip),
                listOf(r * 1.15f, r * 0.85f, r * 0.95f),
                listOf(r * 1.0f, r * 0.80f, r * 0.85f),
                segs = 8
            )
        }
    }.toGpuMesh()

    /**
     * Generates a procedural muscle mesh dynamically aligned along the given world-space spline.
     * Supports radial contraction thickening, tapered tendinous ends, and bipennate twin-belly contour.
     */
    fun updateDynamicMuscleMesh(
        worldPts: List<Vec3>,
        baseRadius: Float,
        architecture: MuscleArchitecture,
        bulgeFactor: Float
    ): GpuMesh = MeshAccumulator().apply {
        val samples = sampleCatmullRom(worldPts, if (worldPts.size > 2) 14 else 10)
        val n = samples.size
        val segs = if (architecture == MuscleArchitecture.BIPENNATE) 14 else 10
        val startIdx = vertexCount()

        val isBipennate = architecture == MuscleArchitecture.BIPENNATE
        val isStrap = architecture == MuscleArchitecture.STRAP
        val isSling = architecture == MuscleArchitecture.SLING
        val isFan = architecture == MuscleArchitecture.FAN

        var prevUp = Vec3(0f, 1f, 0f)
        for (i in 0 until n) {
            val t = i.toFloat() / (n - 1).coerceAtLeast(1)
            val tangent = when (i) {
                0 -> (samples[1] - samples[0]).normalized()
                n - 1 -> (samples[n - 1] - samples[n - 2]).normalized()
                else -> (samples[i + 1] - samples[i - 1]).normalized()
            }
            if (kotlin.math.abs(tangent.dot(prevUp)) > 0.92f) {
                prevUp = Vec3(1f, 0f, 0f)
            }
            val right = tangent.cross(prevUp).normalized()
            val up = right.cross(tangent).normalized()
            prevUp = up

            // Muscle belly envelope profile along length
            val env = when {
                isSling -> 0.78f + 0.30f * sin(t * PI).toFloat()
                isStrap -> 0.62f + 0.42f * sin(t * PI).toFloat()
                isFan -> 0.55f + 0.85f * (1f - t * 0.55f) * sin(t * PI * 0.88f + 0.15f).toFloat()
                isBipennate -> 0.28f + 0.98f * sin(t * PI).toFloat().let { sqrt(it.coerceAtLeast(0f)) }
                else -> 0.26f + 0.92f * sin(t * PI).toFloat()
            }
            val r = baseRadius * env * bulgeFactor
            val rx = if (isStrap || isFan) r * 1.45f else if (isBipennate) r * 1.30f else r
            val rz = if (isStrap || isFan) r * 0.48f else if (isBipennate) r * 0.78f else r

            for (j in 0..segs) {
                val theta = (2.0 * PI * j / segs).toFloat()
                val ct = cos(theta)
                val st = sin(theta)
                // Slight double-lobe indent along central raphe for bipennate clarity
                val lobe = if (isBipennate) 1f - 0.14f * (1f - kotlin.math.abs(ct)) else 1f
                val offset = right * (ct * rx) + up * (st * rz * lobe)
                val normal = right * (ct / rx.coerceAtLeast(1e-4f)) + up * (st / (rz * lobe).coerceAtLeast(1e-4f))
                addVertex(samples[i] + offset, normal, j.toFloat() / segs, t)
            }
        }
        val row = segs + 1
        for (i in 0 until n - 1) {
            for (j in 0 until segs) {
                val a = (startIdx + i * row + j).toShort()
                val b = (startIdx + (i + 1) * row + j).toShort()
                val c = (startIdx + (i + 1) * row + j + 1).toShort()
                val d = (startIdx + i * row + j + 1).toShort()
                addQuad(a, b, c, d)
            }
        }
    }.toGpuMesh()
}
