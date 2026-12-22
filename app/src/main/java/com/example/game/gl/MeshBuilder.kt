package com.example.game.gl

import android.opengl.GLES30
import com.example.game.CarBodyType
import com.example.game.RimStyle
import com.example.game.SpoilerStyle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class GpuMesh(vertices: FloatArray, indices: ShortArray) {
    val vao: Int
    val vbo: Int
    val ibo: Int
    val indexCount: Int = indices.size

    init {
        val vaoArr = IntArray(1)
        val bufArr = IntArray(2)
        GLES30.glGenVertexArrays(1, vaoArr, 0)
        GLES30.glGenBuffers(2, bufArr, 0)
        vao = vaoArr[0]
        vbo = bufArr[0]
        ibo = bufArr[1]

        val fb: FloatBuffer = ByteBuffer.allocateDirect(vertices.size * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(vertices)
                position(0)
            }
        val sb: ShortBuffer = ByteBuffer.allocateDirect(indices.size * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                put(indices)
                position(0)
            }

        GLES30.glBindVertexArray(vao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vertices.size * 4, fb, GLES30.GL_STATIC_DRAW)

        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, ibo)
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, indices.size * 2, sb, GLES30.GL_STATIC_DRAW)

        val stride = 8 * 4 // pos(3) + normal(3) + uv(2)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 3 * 4)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 2, GLES30.GL_FLOAT, false, stride, 6 * 4)

        GLES30.glBindVertexArray(0)
    }

    fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, indexCount, GLES30.GL_UNSIGNED_SHORT, 0)
        GLES30.glBindVertexArray(0)
    }

    fun release() {
        GLES30.glDeleteBuffers(2, intArrayOf(vbo, ibo), 0)
        GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
    }
}

class MeshDataBuilder {
    private val verts = ArrayList<Float>(1024)
    private val inds = ArrayList<Short>(1024)

    fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Short {
        val idx = (verts.size / 8).toShort()
        verts.add(x); verts.add(y); verts.add(z)
        verts.add(nx); verts.add(ny); verts.add(nz)
        verts.add(u); verts.add(v)
        return idx
    }

    fun addQuad(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        uScale: Float = 1f, vScale: Float = 1f
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len

        val i0 = addVertex(x0, y0, z0, nx, ny, nz, 0f, vScale)
        val i1 = addVertex(x1, y1, z1, nx, ny, nz, uScale, vScale)
        val i2 = addVertex(x2, y2, z2, nx, ny, nz, uScale, 0f)
        val i3 = addVertex(x3, y3, z3, nx, ny, nz, 0f, 0f)
        inds.add(i0); inds.add(i1); inds.add(i2)
        inds.add(i0); inds.add(i2); inds.add(i3)
    }

    fun addTri(
        x0: Float, y0: Float, z0: Float,
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float
    ) {
        val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
        val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
        nx /= len; ny /= len; nz /= len

        val i0 = addVertex(x0, y0, z0, nx, ny, nz, 0f, 0f)
        val i1 = addVertex(x1, y1, z1, nx, ny, nz, 1f, 0f)
        val i2 = addVertex(x2, y2, z2, nx, ny, nz, 0.5f, 1f)
        inds.add(i0); inds.add(i1); inds.add(i2)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, uvTile: Float = 1f) {
        val x0 = cx - sx * 0.5f; val x1 = cx + sx * 0.5f
        val y0 = cy - sy * 0.5f; val y1 = cy + sy * 0.5f
        val z0 = cz - sz * 0.5f; val z1 = cz + sz * 0.5f
        // Front (+Z)
        addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, sx * uvTile, sy * uvTile)
        // Back (-Z)
        addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, sx * uvTile, sy * uvTile)
        // Left (-X)
        addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, sz * uvTile, sy * uvTile)
        // Right (+X)
        addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, sz * uvTile, sy * uvTile)
        // Top (+Y)
        addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, sx * uvTile, sz * uvTile)
        // Bottom (-Y)
        addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, sx * uvTile, sz * uvTile)
    }

    /**
     * Sculpted box with independent bottom/top widths, front/back Z slopes, and Y offset
     * ideal for automotive fenders, hoods, cabins, splitters, diffusers!
     */
    fun addSculptedBox(
        cx: Float, cy: Float, cz: Float,
        sxBot: Float, sxTop: Float,
        szBot: Float, szTop: Float,
        sy: Float,
        topZOffset: Float = 0f
    ) {
        val xb0 = cx - sxBot * 0.5f; val xb1 = cx + sxBot * 0.5f
        val xt0 = cx - sxTop * 0.5f; val xt1 = cx + sxTop * 0.5f
        val y0 = cy - sy * 0.5f; val y1 = cy + sy * 0.5f
        val zb0 = cz - szBot * 0.5f; val zb1 = cz + szBot * 0.5f
        val zt0 = cz + topZOffset - szTop * 0.5f; val zt1 = cz + topZOffset + szTop * 0.5f

        addQuad(xb0, y0, zb1, xb1, y0, zb1, xt1, y1, zt1, xt0, y1, zt1) // Front
        addQuad(xb1, y0, zb0, xb0, y0, zb0, xt0, y1, zt0, xt1, y1, zt0) // Back
        addQuad(xb0, y0, zb0, xb0, y0, zb1, xt0, y1, zt1, xt0, y1, zt0) // Left
        addQuad(xb1, y0, zb1, xb1, y0, zb0, xt1, y1, zt0, xt1, y1, zt1) // Right
        addQuad(xt0, y1, zt1, xt1, y1, zt1, xt1, y1, zt0, xt0, y1, zt0) // Top
        addQuad(xb0, y0, zb0, xb1, y0, zb0, xb1, y0, zb1, xb0, y0, zb1) // Bottom
    }

    fun addCylinderX(cx: Float, cy: Float, cz: Float, radius: Float, width: Float, segs: Int = 20) {
        val x0 = cx - width * 0.5f
        val x1 = cx + width * 0.5f
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs) * (2f * PI.toFloat())
            val y0 = cy + cos(a0) * radius; val z0 = cz + sin(a0) * radius
            val y1 = cy + cos(a1) * radius; val z1 = cz + sin(a1) * radius
            val ny0 = cos(a0); val nz0 = sin(a0)
            val ny1 = cos(a1); val nz1 = sin(a1)
            val v0 = addVertex(x0, y0, z0, 0f, ny0, nz0, i.toFloat() / segs, 0f)
            val v1 = addVertex(x1, y0, z0, 0f, ny0, nz0, i.toFloat() / segs, 1f)
            val v2 = addVertex(x1, y1, z1, 0f, ny1, nz1, (i + 1f) / segs, 1f)
            val v3 = addVertex(x0, y1, z1, 0f, ny1, nz1, (i + 1f) / segs, 0f)
            inds.add(v0); inds.add(v2); inds.add(v1)
            inds.add(v0); inds.add(v3); inds.add(v2)

            // Side caps
            val cL = addVertex(x0, cy, cz, -1f, 0f, 0f, 0.5f, 0.5f)
            val l0 = addVertex(x0, y0, z0, -1f, 0f, 0f, 0f, 0f)
            val l1 = addVertex(x0, y1, z1, -1f, 0f, 0f, 1f, 0f)
            inds.add(cL); inds.add(l0); inds.add(l1)

            val cR = addVertex(x1, cy, cz, 1f, 0f, 0f, 0.5f, 0.5f)
            val r0 = addVertex(x1, y0, z0, 1f, 0f, 0f, 0f, 0f)
            val r1 = addVertex(x1, y1, z1, 1f, 0f, 0f, 1f, 0f)
            inds.add(cR); inds.add(r1); inds.add(r0)
        }
    }

    fun addCylinderY(cx: Float, y0: Float, y1: Float, cz: Float, rBot: Float, rTop: Float, segs: Int = 14) {
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs) * (2f * PI.toFloat())
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            addQuad(
                cx + c0 * rBot, y0, cz + s0 * rBot,
                cx + c1 * rBot, y0, cz + s1 * rBot,
                cx + c1 * rTop, y1, cz + s1 * rTop,
                cx + c0 * rTop, y1, cz + s0 * rTop
            )
            if (rTop > 0.01f) {
                addTri(cx, y1, cz, cx + c1 * rTop, y1, cz + s1 * rTop, cx + c0 * rTop, y1, cz + s0 * rTop)
            }
        }
    }

    fun addConeZ(baseZ: Float, tipZ: Float, radius: Float, segs: Int = 12) {
        for (i in 0 until segs) {
            val a0 = (i.toFloat() / segs) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segs) * (2f * PI.toFloat())
            addTri(
                cos(a0) * radius, sin(a0) * radius, baseZ,
                cos(a1) * radius, sin(a1) * radius, baseZ,
                0f, 0f, tipZ
            )
        }
    }

    fun build(): GpuMesh = GpuMesh(verts.toFloatArray(), inds.toShortArray())
}

class CarMeshPack(
    val body: GpuMesh,
    val glass: GpuMesh,
    val trim: GpuMesh,
    val headlights: GpuMesh,
    val taillights: GpuMesh
) {
    fun release() {
        body.release(); glass.release(); trim.release()
        headlights.release(); taillights.release()
    }
}

class MeshBundle {
    val unitBox: GpuMesh = MeshDataBuilder().apply { addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 1f) }.build()
    val unitBoxTile: GpuMesh = MeshDataBuilder().apply { addBox(0f, 0.5f, 0f, 1f, 1f, 1f, 0.065f) }.build()
    val unitQuad: GpuMesh = MeshDataBuilder().apply {
        addQuad(-0.5f, 0f, 0.5f, 0.5f, 0f, 0.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, -0.5f)
    }.build()
    val rampMesh: GpuMesh = buildRamp()
    val skyCube: GpuMesh = buildSkyCube()
    val tire: GpuMesh = MeshDataBuilder().apply { addCylinderX(0f, 0f, 0f, 0.36f, 0.28f, 20) }.build()
    val brakeDisc: GpuMesh = MeshDataBuilder().apply { addCylinderX(0f, 0f, 0f, 0.23f, 0.14f, 14) }.build()
    val caliper: GpuMesh = MeshDataBuilder().apply { addBox(0f, 0.10f, -0.10f, 0.18f, 0.12f, 0.12f) }.build()
    val nosFlame: GpuMesh = MeshDataBuilder().apply { addConeZ(0f, -1.65f, 0.14f, 12) }.build()
    val treeTrunk: GpuMesh = MeshDataBuilder().apply { addCylinderY(0f, 0f, 4.2f, 0f, 0.32f, 0.22f, 8) }.build()
    val treeCanopy: GpuMesh = MeshDataBuilder().apply {
        addCylinderY(0f, 3.2f, 7.2f, 0f, 2.3f, 0.5f, 9)
        addCylinderY(0f, 5.4f, 9.0f, 0f, 1.55f, 0.08f, 9)
    }.build()
    val lampPost: GpuMesh = MeshDataBuilder().apply {
        addCylinderY(0f, 0f, 8.2f, 0f, 0.12f, 0.08f, 8)
        addBox(0f, 8.2f, 0.9f, 0.14f, 0.14f, 1.9f)
    }.build()
    val silo: GpuMesh = MeshDataBuilder().apply { addCylinderY(0f, 0f, 1f, 0f, 0.5f, 0.5f, 16) }.build()
    val lightbarBase: GpuMesh = MeshDataBuilder().apply { addBox(0f, 0f, 0f, 1.15f, 0.07f, 0.22f) }.build()
    val lightbarHalf: GpuMesh = MeshDataBuilder().apply { addBox(0f, 0.04f, 0f, 0.46f, 0.09f, 0.20f) }.build()

    val cars: Map<CarBodyType, CarMeshPack> = mapOf(
        CarBodyType.COUPE_GTR to buildCarPack(CarBodyType.COUPE_GTR),
        CarBodyType.V8_MUSCLE to buildCarPack(CarBodyType.V8_MUSCLE),
        CarBodyType.APEX_HYPER to buildCarPack(CarBodyType.APEX_HYPER)
    )

    val spoilers: Map<SpoilerStyle, GpuMesh> = mapOf(
        SpoilerStyle.LIP to buildLipSpoiler(),
        SpoilerStyle.GT_WING to buildGtWingSpoiler(),
        SpoilerStyle.CARBON_PRO to buildCarbonProSpoiler()
    )

    val rims: Map<RimStyle, GpuMesh> = mapOf(
        RimStyle.FIVE_SPOKE to buildRim(RimStyle.FIVE_SPOKE),
        RimStyle.MESH to buildRim(RimStyle.MESH),
        RimStyle.TURBINE to buildRim(RimStyle.TURBINE),
        RimStyle.STAR to buildRim(RimStyle.STAR)
    )

    fun release() {
        unitBox.release(); unitBoxTile.release(); unitQuad.release(); rampMesh.release()
        skyCube.release(); tire.release(); brakeDisc.release(); caliper.release()
        nosFlame.release(); treeTrunk.release(); treeCanopy.release(); lampPost.release()
        silo.release(); lightbarBase.release(); lightbarHalf.release()
        cars.values.forEach { it.release() }
        spoilers.values.forEach { it.release() }
        rims.values.forEach { it.release() }
    }

    private fun buildRamp(): GpuMesh = MeshDataBuilder().apply {
        // Slopes up along +Z (x: -0.5..0.5, z: -0.5..0.5, y: 0..1)
        addQuad(-0.5f, 0f, -0.5f, 0.5f, 0f, -0.5f, 0.5f, 1f, 0.5f, -0.5f, 1f, 0.5f) // Slope
        addQuad(0.5f, 0f, 0.5f, -0.5f, 0f, 0.5f, -0.5f, 1f, 0.5f, 0.5f, 1f, 0.5f) // Back face
        addTri(-0.5f, 0f, -0.5f, -0.5f, 1f, 0.5f, -0.5f, 0f, 0.5f) // Left
        addTri(0.5f, 0f, -0.5f, 0.5f, 0f, 0.5f, 0.5f, 1f, 0.5f) // Right
    }.build()

    private fun buildSkyCube(): GpuMesh = MeshDataBuilder().apply {
        val s = 60f
        // Inward facing cube around origin
        addQuad(-s, -s, s, -s, s, s, s, s, s, s, -s, s)
        addQuad(s, -s, -s, s, s, -s, -s, s, -s, -s, -s, -s)
        addQuad(-s, -s, -s, -s, s, -s, -s, s, s, -s, -s, s)
        addQuad(s, -s, s, s, s, s, s, s, -s, s, -s, -s)
        addQuad(-s, s, s, -s, s, -s, s, s, -s, s, s, s)
        addQuad(-s, -s, -s, -s, -s, s, s, -s, s, s, -s, -s)
    }.build()

    private fun buildCarPack(type: CarBodyType): CarMeshPack {
        val body = MeshDataBuilder()
        val glass = MeshDataBuilder()
        val trim = MeshDataBuilder()
        val head = MeshDataBuilder()
        val tail = MeshDataBuilder()

        when (type) {
            CarBodyType.COUPE_GTR -> {
                // Wide aggressive German/JDM coupe silhouette (forward = +Z)
                body.addSculptedBox(0f, 0.44f, 0f, 1.94f, 1.88f, 4.35f, 4.18f, 0.40f) // Lower body shell
                body.addSculptedBox(0f, 0.67f, 1.05f, 1.86f, 1.66f, 2.02f, 1.68f, 0.22f, -0.08f) // Sculpted hood
                body.addSculptedBox(0f, 0.70f, -1.28f, 1.94f, 1.74f, 1.62f, 1.40f, 0.26f, 0.04f) // Muscular rear haunches
                body.addSculptedBox(0f, 0.56f, 0.0f, 2.02f, 1.94f, 2.25f, 2.15f, 0.30f) // Side skirt flares
                // Front fender blisters
                body.addSculptedBox(-0.84f, 0.64f, 1.32f, 0.34f, 0.26f, 1.02f, 0.76f, 0.22f)
                body.addSculptedBox(0.84f, 0.64f, 1.32f, 0.34f, 0.26f, 1.02f, 0.76f, 0.22f)
                // Fastback roof pillar shell
                body.addSculptedBox(0f, 1.04f, -0.22f, 1.62f, 1.32f, 2.12f, 1.18f, 0.42f, -0.10f)
                // Side mirrors
                body.addBox(-1.02f, 0.88f, 0.52f, 0.19f, 0.09f, 0.16f)
                body.addBox(1.02f, 0.88f, 0.52f, 0.19f, 0.09f, 0.16f)

                // Dark tinted cabin glass wrap
                glass.addSculptedBox(0f, 1.02f, -0.20f, 1.54f, 1.24f, 2.00f, 1.06f, 0.34f, -0.10f)
                // Black aero splitter, grille, rear diffuser, quad exhausts, side intakes
                trim.addBox(0f, 0.22f, 2.12f, 1.92f, 0.07f, 0.30f) // Front splitter
                trim.addBox(0f, 0.38f, 2.16f, 1.18f, 0.22f, 0.08f) // Kidney/wide grille
                trim.addBox(0f, 0.24f, -2.14f, 1.72f, 0.16f, 0.22f) // Rear diffuser
                trim.addBox(-0.62f, 0.27f, -2.24f, 0.11f, 0.10f, 0.16f) // Quad exhaust L
                trim.addBox(-0.46f, 0.27f, -2.24f, 0.11f, 0.10f, 0.16f)
                trim.addBox(0.46f, 0.27f, -2.24f, 0.11f, 0.10f, 0.16f) // Quad exhaust R
                trim.addBox(0.62f, 0.27f, -2.24f, 0.11f, 0.10f, 0.16f)
                trim.addBox(-0.98f, 0.44f, -0.20f, 0.06f, 0.10f, 1.80f) // Side skirt aero
                trim.addBox(0.98f, 0.44f, -0.20f, 0.06f, 0.10f, 1.80f)
                // Wheel well dark recesses
                trim.addBox(-0.84f, 0.40f, 1.32f, 0.30f, 0.50f, 0.80f)
                trim.addBox(0.84f, 0.40f, 1.32f, 0.30f, 0.50f, 0.80f)
                trim.addBox(-0.84f, 0.40f, -1.32f, 0.30f, 0.50f, 0.80f)
                trim.addBox(0.84f, 0.40f, -1.32f, 0.30f, 0.50f, 0.80f)

                // Crisp angular headlights & wide rear tail lights
                head.addBox(-0.68f, 0.56f, 2.13f, 0.38f, 0.11f, 0.10f)
                head.addBox(0.68f, 0.56f, 2.13f, 0.38f, 0.11f, 0.10f)
                tail.addBox(-0.66f, 0.65f, -2.12f, 0.46f, 0.12f, 0.08f)
                tail.addBox(0.66f, 0.65f, -2.12f, 0.46f, 0.12f, 0.08f)
            }

            CarBodyType.V8_MUSCLE -> {
                // Broad shouldered American muscle silhouette with hood scoop
                body.addSculptedBox(0f, 0.48f, 0f, 2.02f, 1.98f, 4.62f, 4.46f, 0.46f)
                body.addSculptedBox(0f, 0.74f, 1.18f, 1.96f, 1.84f, 2.18f, 1.95f, 0.22f, -0.04f) // Long flat hood
                body.addSculptedBox(0f, 0.90f, 1.12f, 0.72f, 0.58f, 1.25f, 1.00f, 0.14f) // Power bulge scoop
                body.addSculptedBox(0f, 0.75f, -1.36f, 2.06f, 1.92f, 1.66f, 1.50f, 0.26f) // Wide rear fenders
                body.addSculptedBox(0f, 1.08f, -0.40f, 1.68f, 1.42f, 1.95f, 1.18f, 0.42f, -0.08f) // Cabin
                body.addBox(-1.06f, 0.92f, 0.38f, 0.18f, 0.10f, 0.16f)
                body.addBox(1.06f, 0.92f, 0.38f, 0.18f, 0.10f, 0.16f)

                glass.addSculptedBox(0f, 1.06f, -0.38f, 1.60f, 1.34f, 1.84f, 1.06f, 0.34f, -0.08f)
                trim.addBox(0f, 0.26f, 2.28f, 1.98f, 0.10f, 0.24f) // Chin spoiler
                trim.addBox(0f, 0.52f, 2.30f, 1.36f, 0.26f, 0.10f) // Deep muscle grille
                trim.addBox(0f, 0.89f, 1.72f, 0.48f, 0.08f, 0.08f) // Scoop intake
                trim.addBox(0f, 0.26f, -2.28f, 1.90f, 0.18f, 0.20f)
                trim.addBox(-0.66f, 0.26f, -2.36f, 0.14f, 0.10f, 0.16f) // Dual fat pipes
                trim.addBox(0.66f, 0.26f, -2.36f, 0.14f, 0.10f, 0.16f)
                trim.addBox(-0.90f, 0.42f, 1.38f, 0.32f, 0.54f, 0.82f)
                trim.addBox(0.90f, 0.42f, 1.38f, 0.32f, 0.54f, 0.82f)
                trim.addBox(-0.90f, 0.42f, -1.36f, 0.32f, 0.54f, 0.82f)
                trim.addBox(0.90f, 0.42f, -1.36f, 0.32f, 0.54f, 0.82f)

                head.addBox(-0.74f, 0.58f, 2.27f, 0.28f, 0.14f, 0.08f)
                head.addBox(0.74f, 0.58f, 2.27f, 0.28f, 0.14f, 0.08f)
                tail.addBox(-0.68f, 0.68f, -2.26f, 0.52f, 0.13f, 0.08f)
                tail.addBox(0.68f, 0.68f, -2.26f, 0.52f, 0.13f, 0.08f)
            }

            CarBodyType.APEX_HYPER -> {
                // Low-slung wedge exotic hypercar silhouette
                body.addSculptedBox(0f, 0.37f, 0f, 2.08f, 2.00f, 4.52f, 4.26f, 0.32f)
                body.addSculptedBox(0f, 0.56f, 1.18f, 2.02f, 1.72f, 2.05f, 1.48f, 0.20f, -0.22f) // Steep wedge nose
                body.addSculptedBox(0f, 0.64f, -1.24f, 2.12f, 1.88f, 1.82f, 1.56f, 0.28f, 0.08f) // Wide engine deck
                body.addSculptedBox(0f, 0.90f, 0.05f, 1.62f, 1.24f, 2.22f, 1.05f, 0.34f, -0.18f) // Teardrop canopy
                body.addBox(-1.08f, 0.78f, 0.58f, 0.18f, 0.07f, 0.18f)
                body.addBox(1.08f, 0.78f, 0.58f, 0.18f, 0.07f, 0.18f)

                glass.addSculptedBox(0f, 0.88f, 0.08f, 1.50f, 1.16f, 2.06f, 0.92f, 0.28f, -0.16f)
                trim.addBox(0f, 0.19f, 2.20f, 2.04f, 0.06f, 0.36f) // Long carbon splitter
                trim.addBox(0f, 0.34f, 2.16f, 1.55f, 0.18f, 0.14f) // Aero intakes
                trim.addBox(0f, 0.22f, -2.20f, 1.92f, 0.18f, 0.28f) // Massive rear diffuser
                trim.addBox(-0.24f, 0.42f, -2.26f, 0.14f, 0.12f, 0.16f) // Center dual titanium exhaust
                trim.addBox(0.24f, 0.42f, -2.26f, 0.14f, 0.12f, 0.16f)
                // Side vent blades
                trim.addBox(-1.05f, 0.48f, -0.45f, 0.08f, 0.24f, 1.10f)
                trim.addBox(1.05f, 0.48f, -0.45f, 0.08f, 0.24f, 1.10f)
                // Engine louvers
                trim.addBox(0f, 0.78f, -1.25f, 0.96f, 0.06f, 1.18f)
                trim.addBox(-0.92f, 0.38f, 1.36f, 0.32f, 0.48f, 0.80f)
                trim.addBox(0.92f, 0.38f, 1.36f, 0.32f, 0.48f, 0.80f)
                trim.addBox(-0.94f, 0.38f, -1.36f, 0.34f, 0.50f, 0.82f)
                trim.addBox(0.94f, 0.38f, -1.36f, 0.34f, 0.50f, 0.82f)

                head.addBox(-0.74f, 0.48f, 2.15f, 0.44f, 0.08f, 0.14f)
                head.addBox(0.74f, 0.48f, 2.15f, 0.44f, 0.08f, 0.14f)
                // Full-width cyber tail light bar
                tail.addBox(0f, 0.60f, -2.18f, 1.72f, 0.09f, 0.08f)
            }
        }

        return CarMeshPack(body.build(), glass.build(), trim.build(), head.build(), tail.build())
    }

    private fun buildLipSpoiler(): GpuMesh = MeshDataBuilder().apply {
        addBox(0f, 0.05f, 0f, 1.54f, 0.07f, 0.20f)
    }.build()

    private fun buildGtWingSpoiler(): GpuMesh = MeshDataBuilder().apply {
        // Twin uprights
        addBox(-0.56f, 0.16f, 0f, 0.06f, 0.34f, 0.24f)
        addBox(0.56f, 0.16f, 0f, 0.06f, 0.34f, 0.24f)
        // Wide airfoil blade
        addBox(0f, 0.34f, -0.05f, 1.78f, 0.05f, 0.32f)
        // Side endplates
        addBox(-0.90f, 0.34f, -0.05f, 0.04f, 0.18f, 0.40f)
        addBox(0.90f, 0.34f, -0.05f, 0.04f, 0.18f, 0.40f)
    }.build()

    private fun buildCarbonProSpoiler(): GpuMesh = MeshDataBuilder().apply {
        addBox(-0.48f, 0.24f, 0.04f, 0.06f, 0.50f, 0.30f)
        addBox(0.48f, 0.24f, 0.04f, 0.06f, 0.50f, 0.30f)
        addBox(0f, 0.50f, -0.06f, 1.98f, 0.06f, 0.38f)
        addBox(-0.99f, 0.48f, -0.06f, 0.05f, 0.28f, 0.52f)
        addBox(0.99f, 0.48f, -0.06f, 0.05f, 0.28f, 0.52f)
    }.build()

    private fun buildRim(style: RimStyle): GpuMesh = MeshDataBuilder().apply {
        // Outer barrel ring & hub
        addCylinderX(0f, 0f, 0f, 0.10f, 0.30f, 12)
        val spokeCount = when (style) {
            RimStyle.FIVE_SPOKE -> 5
            RimStyle.MESH -> 10
            RimStyle.TURBINE -> 8
            RimStyle.STAR -> 6
        }
        val spokeW = when (style) {
            RimStyle.FIVE_SPOKE -> 0.065f
            RimStyle.MESH -> 0.032f
            RimStyle.TURBINE -> 0.050f
            RimStyle.STAR -> 0.055f
        }
        for (i in 0 until spokeCount) {
            val ang = (i.toFloat() / spokeCount) * (2f * PI.toFloat())
            val ny = cos(ang)
            val nz = sin(ang)
            val slant = if (style == RimStyle.TURBINE) 0.08f else 0f
            val r = 0.21f
            // Build spokes on both outer faces (left/right side of wheel)
            val py = ny * r * 0.65f - nz * slant
            val pz = nz * r * 0.65f + ny * slant
            addBox(0.142f, py, pz, 0.032f, spokeW + kotlin.math.abs(ny) * 0.14f, spokeW + kotlin.math.abs(nz) * 0.14f)
            addBox(-0.142f, py, pz, 0.032f, spokeW + kotlin.math.abs(ny) * 0.14f, spokeW + kotlin.math.abs(nz) * 0.14f)
        }
        // Subtle outer lip segments
        val segs = 16
        for (i in 0 until segs) {
            val a = (i.toFloat() / segs) * (2f * PI.toFloat())
            val r = 0.265f
            addBox(0.135f, cos(a) * r, sin(a) * r, 0.045f, 0.045f, 0.045f)
            addBox(-0.135f, cos(a) * r, sin(a) * r, 0.045f, 0.045f, 0.045f)
        }
    }.build()
}
