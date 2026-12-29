package com.example.engine

import com.example.game.CampfireSpot
import com.example.game.InteractableKind
import com.example.game.WorldData
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Interleaved vertex format: pos(3) + normal(3) + color/matTag(4) = 10 floats per vertex
const val FLOATS_PER_VERTEX = 10
const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4

// Material tags stored in alpha channel of vertex color
const val MAT_ROCK = 0.05f
const val MAT_SNOW = 0.25f
const val MAT_ICE = 0.50f
const val MAT_ORGANIC = 0.75f
const val MAT_EMISSIVE = 0.98f

class MeshBuilder(initialCapacityFloats: Int = 65536) {
    private var data = FloatArray(initialCapacityFloats)
    var floatCount: Int = 0
        private set

    val vertexCount: Int get() = floatCount / FLOATS_PER_VERTEX

    private fun ensureCapacity(extra: Int) {
        if (floatCount + extra > data.size) {
            data = data.copyOf(maxOf(data.size * 2, floatCount + extra))
        }
    }

    fun toFloatArray(): FloatArray = data.copyOf(floatCount)

    fun addVertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, matTag: Float
    ) {
        ensureCapacity(FLOATS_PER_VERTEX)
        var i = floatCount
        data[i++] = x
        data[i++] = y
        data[i++] = z
        data[i++] = nx
        data[i++] = ny
        data[i++] = nz
        data[i++] = r
        data[i++] = g
        data[i++] = b
        data[i++] = matTag
        floatCount = i
    }

    fun addTriangle(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        r: Float, g: Float, b: Float, matTag: Float
    ) {
        val ux = x2 - x1; val uy = y2 - y1; val uz = z2 - z1
        val vx = x3 - x1; val vy = y3 - y1; val vz = z3 - z1
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
        nx /= len; ny /= len; nz /= len
        addVertex(x1, y1, z1, nx, ny, nz, r, g, b, matTag)
        addVertex(x2, y2, z2, nx, ny, nz, r, g, b, matTag)
        addVertex(x3, y3, z3, nx, ny, nz, r, g, b, matTag)
    }

    fun addQuad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        r: Float, g: Float, b: Float, matTag: Float
    ) {
        addTriangle(x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, matTag)
        addTriangle(x1, y1, z1, x3, y3, z3, x4, y4, z4, r, g, b, matTag)
    }

    fun addBox(
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float,
        r: Float, g: Float, b: Float, matTag: Float
    ) {
        // Front (+Z)
        addQuad(minX, minY, maxZ, maxX, minY, maxZ, maxX, maxY, maxZ, minX, maxY, maxZ, r, g, b, matTag)
        // Back (-Z)
        addQuad(maxX, minY, minZ, minX, minY, minZ, minX, maxY, minZ, maxX, maxY, minZ, r, g, b, matTag)
        // Left (-X)
        addQuad(minX, minY, minZ, minX, minY, maxZ, minX, maxY, maxZ, minX, maxY, minZ, r * 0.92f, g * 0.92f, b * 0.94f, matTag)
        // Right (+X)
        addQuad(maxX, minY, maxZ, maxX, minY, minZ, maxX, maxY, minZ, maxX, maxY, maxZ, r * 0.92f, g * 0.92f, b * 0.94f, matTag)
        // Top (+Y)
        addQuad(minX, maxY, maxZ, maxX, maxY, maxZ, maxX, maxY, minZ, minX, maxY, minZ, (r * 1.08f).coerceAtMost(1f), (g * 1.08f).coerceAtMost(1f), (b * 1.08f).coerceAtMost(1f), matTag)
        // Bottom (-Y)
        addQuad(minX, minY, minZ, maxX, minY, minZ, maxX, minY, maxZ, minX, minY, maxZ, r * 0.72f, g * 0.72f, b * 0.75f, matTag)
    }

    fun addCenteredBox(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, matTag: Float
    ) {
        addBox(cx - sx * 0.5f, cy - sy * 0.5f, cz - sz * 0.5f, cx + sx * 0.5f, cy + sy * 0.5f, cz + sz * 0.5f, r, g, b, matTag)
    }

    fun addCone(
        cx: Float, baseY: Float, cz: Float,
        radius: Float, height: Float, segments: Int,
        r: Float, g: Float, b: Float, matTag: Float,
        inverted: Boolean = false
    ) {
        val tipY = if (inverted) baseY - height else baseY + height
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val x0 = cx + cos(a0) * radius
            val z0 = cz + sin(a0) * radius
            val x1 = cx + cos(a1) * radius
            val z1 = cz + sin(a1) * radius
            if (inverted) {
                addTriangle(x0, baseY, z0, x1, baseY, z1, cx, tipY, cz, r, g, b, matTag)
            } else {
                addTriangle(x1, baseY, z1, x0, baseY, z0, cx, tipY, cz, r, g, b, matTag)
            }
        }
    }

    fun addCylinder(
        cx: Float, baseY: Float, cz: Float,
        bottomRadius: Float, topRadius: Float, height: Float, segments: Int,
        r: Float, g: Float, b: Float, matTag: Float
    ) {
        val topY = baseY + height
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val bx0 = cx + cos(a0) * bottomRadius; val bz0 = cz + sin(a0) * bottomRadius
            val bx1 = cx + cos(a1) * bottomRadius; val bz1 = cz + sin(a1) * bottomRadius
            val tx0 = cx + cos(a0) * topRadius; val tz0 = cz + sin(a0) * topRadius
            val tx1 = cx + cos(a1) * topRadius; val tz1 = cz + sin(a1) * topRadius
            addQuad(bx1, baseY, bz1, bx0, baseY, bz0, tx0, topY, tz0, tx1, topY, tz1, r, g, b, matTag)
        }
    }

    fun addPineTree(x: Float, y: Float, z: Float, scale: Float) {
        // Trunk
        addCylinder(x, y, z, 0.28f * scale, 0.18f * scale, 2.0f * scale, 5, 0.25f, 0.18f, 0.13f, MAT_ORGANIC)
        // Three layered snow-dusted pine tiers
        addCone(x, y + 1.5f * scale, z, 2.1f * scale, 2.8f * scale, 6, 0.14f, 0.26f, 0.23f, MAT_ORGANIC)
        addCone(x, y + 3.0f * scale, z, 1.7f * scale, 2.5f * scale, 6, 0.20f, 0.34f, 0.34f, MAT_SNOW)
        addCone(x, y + 4.4f * scale, z, 1.2f * scale, 2.1f * scale, 6, 0.72f, 0.80f, 0.88f, MAT_SNOW)
    }

    fun addChortenShrine(x: Float, y: Float, z: Float) {
        // Iconic Himalayan stone stupa/chorten landmark with golden finial & prayer banner
        addBox(x - 1.35f, y, z - 1.35f, x + 1.35f, y + 0.75f, z + 1.35f, 0.52f, 0.54f, 0.58f, MAT_ROCK)
        addBox(x - 1.05f, y + 0.75f, z - 1.05f, x + 1.05f, y + 1.35f, z + 1.05f, 0.86f, 0.88f, 0.92f, MAT_SNOW)
        addCylinder(x, y + 1.35f, z, 0.82f, 0.72f, 1.15f, 8, 0.90f, 0.91f, 0.94f, MAT_SNOW)
        // Red-gold harmika eye box & spire
        addBox(x - 0.36f, y + 2.50f, z - 0.36f, x + 0.36f, y + 2.95f, z + 0.36f, 0.92f, 0.68f, 0.20f, MAT_EMISSIVE)
        addCone(x, y + 2.95f, z, 0.30f, 1.15f, 6, 0.96f, 0.76f, 0.24f, MAT_EMISSIVE)
    }

    fun addTent(cx: Float, y: Float, cz: Float, width: Float, depth: Float, height: Float, r: Float, g: Float, b: Float) {
        val hw = width * 0.5f; val hd = depth * 0.5f
        // Two sloped A-frame sides
        addQuad(cx - hw, y, cz + hd, cx - hw, y, cz - hd, cx, y + height, cz - hd, cx, y + height, cz + hd, r, g, b, MAT_ORGANIC)
        addQuad(cx + hw, y, cz - hd, cx + hw, y, cz + hd, cx, y + height, cz + hd, cx, y + height, cz - hd, r * 0.88f, g * 0.88f, b * 0.9f, MAT_ORGANIC)
        // Back gable
        addTriangle(cx - hw, y, cz - hd, cx + hw, y, cz - hd, cx, y + height, cz - hd, r * 0.72f, g * 0.72f, b * 0.75f, MAT_ORGANIC)
    }

    fun addChamberShell(
        minX: Float, maxX: Float,
        minZ: Float, maxZ: Float,
        floorY: Float, ceilY: Float,
        floorR: Float, floorG: Float, floorB: Float, floorMat: Float,
        wallR: Float, wallG: Float, wallB: Float, wallMat: Float,
        openNorth: Boolean = true,
        openSouth: Boolean = true,
        openWestRange: Pair<Float, Float>? = null,
        hasCeiling: Boolean = true
    ) {
        // Floor
        addQuad(minX, floorY, maxZ, maxX, floorY, maxZ, maxX, floorY, minZ, minX, floorY, minZ, floorR, floorG, floorB, floorMat)
        // Ceiling
        if (hasCeiling) {
            addQuad(minX, ceilY, minZ, maxX, ceilY, minZ, maxX, ceilY, maxZ, minX, ceilY, maxZ, wallR * 0.72f, wallG * 0.74f, wallB * 0.82f, wallMat)
            // Angled cave shoulder bevels for organic cavern silhouette
            val bevel = 1.6f
            addQuad(minX, ceilY - bevel, minZ, minX + bevel, ceilY, minZ, minX + bevel, ceilY, maxZ, minX, ceilY - bevel, maxZ, wallR * 0.82f, wallG * 0.84f, wallB * 0.90f, wallMat)
            addQuad(maxX, ceilY - bevel, maxZ, maxX - bevel, ceilY, maxZ, maxX - bevel, ceilY, minZ, maxX, ceilY - bevel, minZ, wallR * 0.82f, wallG * 0.84f, wallB * 0.90f, wallMat)
        }
        // West Wall (-X)
        if (openWestRange == null) {
            addQuad(minX, floorY, minZ, minX, floorY, maxZ, minX, ceilY, maxZ, minX, ceilY, minZ, wallR, wallG, wallB, wallMat)
        } else {
            // Split West wall around hidden secret chamber doorway
            addQuad(minX, floorY, minZ, minX, floorY, openWestRange.first, minX, ceilY, openWestRange.first, minX, ceilY, minZ, wallR, wallG, wallB, wallMat)
            addQuad(minX, floorY, openWestRange.second, minX, floorY, maxZ, minX, ceilY, maxZ, minX, ceilY, openWestRange.second, wallR, wallG, wallB, wallMat)
            addQuad(minX, floorY + 3.6f, openWestRange.first, minX, floorY + 3.6f, openWestRange.second, minX, ceilY, openWestRange.second, minX, ceilY, openWestRange.first, wallR * 0.85f, wallG * 0.85f, wallB * 0.9f, wallMat)
        }
        // East Wall (+X)
        addQuad(maxX, floorY, maxZ, maxX, floorY, minZ, maxX, ceilY, minZ, maxX, ceilY, maxZ, wallR * 0.94f, wallG * 0.95f, wallB * 0.98f, wallMat)
        // North Wall (-Z)
        if (!openNorth) {
            addQuad(minX, floorY, minZ, maxX, floorY, minZ, maxX, ceilY, minZ, minX, ceilY, minZ, wallR * 0.88f, wallG * 0.9f, wallB * 0.95f, wallMat)
        }
        // South Wall (+Z)
        if (!openSouth) {
            addQuad(maxX, floorY, maxZ, minX, floorY, maxZ, minX, ceilY, maxZ, maxX, ceilY, maxZ, wallR * 0.88f, wallG * 0.9f, wallB * 0.95f, wallMat)
        }
    }

    fun addWallSegment(
        x1: Float, z1: Float, x2: Float, z2: Float,
        floorY: Float, ceilY: Float,
        r: Float, g: Float, b: Float, matTag: Float
    ) {
        addQuad(x1, floorY, z1, x2, floorY, z2, x2, ceilY, z2, x1, ceilY, z1, r, g, b, matTag)
        addQuad(x2, floorY, z2, x1, floorY, z1, x1, ceilY, z1, x2, ceilY, z2, r, g, b, matTag)
    }
}

object WorldGeometryBuilder {

    fun buildStaticWorld(): FloatArray {
        val m = MeshBuilder(140_000)

        // ============================================================
        // AREA 1 & 2: HIMALAYAN MOUNTAIN TRAIL & SNOWSTORM ZONE
        // ============================================================
        // Snow trail ground
        m.addQuad(-22f, 16f, 20f, 22f, 16f, 20f, 22f, 16f, -14f, -22f, 16f, -14f, 0.80f, 0.87f, 0.96f, MAT_SNOW)
        // Packed snow footpath leading straight north so the route is unmistakably clear!
        m.addQuad(-2.2f, 16.03f, 12f, 2.2f, 16.03f, 12f, 2.2f, 16.03f, -14f, -2.2f, 16.03f, -14f, 0.50f, 0.58f, 0.68f, MAT_SNOW)
        m.addQuad(-2.2f, 16.03f, -14f, 2.2f, 16.03f, -14f, 2.2f, 15.03f, -38f, -2.2f, 15.03f, -38f, 0.48f, 0.56f, 0.66f, MAT_SNOW)
        // Sloped Snowstorm zone down to 15m
        m.addQuad(-24f, 16f, -14f, 24f, 16f, -14f, 24f, 15f, -38f, -24f, 15f, -38f, 0.74f, 0.82f, 0.93f, MAT_SNOW)
        // Frozen river strip on the east trail edge
        m.addQuad(9.2f, 16.05f, 14f, 14.5f, 16.05f, 14f, 14.5f, 15.1f, -36f, 9.2f, 15.1f, -36f, 0.40f, 0.72f, 0.92f, MAT_ICE)

        // Himalayan Trailhead Wooden Prayer Arch directly ahead of spawn (Z = 2.0) for instant landmark depth!
        m.addCylinder(-3.6f, 16f, 2.0f, 0.22f, 0.20f, 4.4f, 6, 0.44f, 0.28f, 0.16f, MAT_ORGANIC)
        m.addCylinder(3.6f, 16f, 2.0f, 0.22f, 0.20f, 4.4f, 6, 0.44f, 0.28f, 0.16f, MAT_ORGANIC)
        m.addBox(-4.2f, 20.0f, 1.75f, 4.2f, 20.55f, 2.25f, 0.48f, 0.30f, 0.18f, MAT_ORGANIC)
        // Colorful Himalayan prayer flags strung across the arch
        val flagColors = listOf(
            Triple(0.22f, 0.62f, 0.98f), Triple(0.95f, 0.95f, 0.98f),
            Triple(0.94f, 0.28f, 0.22f), Triple(0.24f, 0.82f, 0.48f), Triple(0.98f, 0.78f, 0.18f)
        )
        for (fi in 0 until 5) {
            val fx = -2.6f + fi * 1.3f
            val fc = flagColors[fi]
            m.addBox(fx - 0.42f, 19.15f, 1.96f, fx + 0.42f, 19.95f, 2.04f, fc.first, fc.second, fc.third, MAT_EMISSIVE)
        }

        // Towering jagged Himalayan Mountain Peaks ringing the horizon!
        val peaks = listOf(
            Triple(-38f, 14f, -10f) to Pair(26f, 44f),
            Triple(36f, 14f, -6f) to Pair(24f, 42f),
            Triple(-44f, 13f, -45f) to Pair(30f, 54f),
            Triple(42f, 13f, -42f) to Pair(28f, 52f),
            Triple(-26f, 12f, -75f) to Pair(28f, 58f),
            Triple(26f, 12f, -75f) to Pair(28f, 56f),
            Triple(0f, 11f, -92f) to Pair(38f, 68f),
            Triple(-30f, 14f, 32f) to Pair(24f, 38f),
            Triple(30f, 14f, 32f) to Pair(26f, 40f),
            // Peaks visible from Area 9 Hidden Mountain Exit!
            Triple(-36f, 2f, -322f) to Pair(28f, 52f),
            Triple(34f, 2f, -318f) to Pair(26f, 50f),
            Triple(0f, 0f, -345f) to Pair(42f, 68f)
        )
        for ((pos, size) in peaks) {
            m.addCone(pos.first, pos.second, pos.third, size.first, size.second, 5, 0.34f, 0.42f, 0.54f, MAT_ROCK)
            m.addCone(pos.first, pos.second + size.second * 0.52f, pos.third, size.first * 0.48f, size.second * 0.49f, 5, 0.84f, 0.90f, 0.98f, MAT_SNOW)
        }

        // Himalayan Pine Forest flanking Area 1 & 2
        val treeCoords = listOf(
            Triple(-13f, 16f, 11f), Triple(-15f, 16f, 3f), Triple(-13.5f, 16f, -7f),
            Triple(-16f, 15.7f, -18f), Triple(-14.5f, 15.3f, -30f),
            Triple(13.5f, 16f, 9f), Triple(15f, 16f, -1f), Triple(14f, 15.8f, -16f),
            Triple(16f, 15.4f, -26f), Triple(13.5f, 15.1f, -35f),
            Triple(-8.2f, 16f, 5f), Triple(8.4f, 16f, -4f)
        )
        for ((tx, ty, tz) in treeCoords) {
            m.addPineTree(tx, ty, tz, 1.15f)
        }

        // Himalayan Chorten Stupa Shrines & Second Prayer-Flag Arch along the mountain ridge
        m.addChortenShrine(-5.8f, 16f, -4.5f)
        m.addChortenShrine(6.4f, 15.3f, -24.0f)
        // Second prayer flag line crossing at Z = -20
        m.addCylinder(-4.2f, 15.7f, -20.0f, 0.18f, 0.15f, 4.0f, 5, 0.44f, 0.28f, 0.16f, MAT_ORGANIC)
        m.addCylinder(4.2f, 15.7f, -20.0f, 0.18f, 0.15f, 4.0f, 5, 0.44f, 0.28f, 0.16f, MAT_ORGANIC)
        for (fi in 0 until 5) {
            val fx = -2.8f + fi * 1.4f
            val fc = flagColors[fi]
            m.addBox(fx - 0.42f, 18.8f, -20.04f, fx + 0.42f, 19.55f, -19.96f, fc.first, fc.second, fc.third, MAT_EMISSIVE)
        }

        // Expedition Lantern Cairn & Trail Markers guiding the player north every ~10m
        for (zMark in listOf(4f, -6f, -16f, -26f, -36f)) {
            val my = if (zMark > -14f) 16f else (16f - ((-14f - zMark) / 24f).coerceIn(0f, 1f))
            val mx = if (zMark == -16f || zMark == -36f) -3.4f else 3.6f
            m.addBox(mx - 0.55f, my, zMark - 0.55f, mx + 0.55f, my + 1.1f, zMark + 0.55f, 0.38f, 0.42f, 0.48f, MAT_ROCK)
            m.addCylinder(mx, my + 1.0f, zMark, 0.08f, 0.06f, 2.0f, 5, 0.45f, 0.32f, 0.22f, MAT_ORGANIC)
            // Glowing expedition orange lantern & flag
            m.addBox(mx - 0.2f, my + 2.45f, zMark - 0.2f, mx + 0.2f, my + 2.95f, zMark + 0.2f, 1.0f, 0.65f, 0.18f, MAT_EMISSIVE)
            m.addBox(mx, my + 2.0f, zMark - 0.05f, mx + 0.90f, my + 2.45f, zMark + 0.05f, 0.96f, 0.40f, 0.14f, MAT_EMISSIVE)
        }

        // ============================================================
        // AREA 3: COLLAPSED CAVE ENTRANCE (ARCHWAY & SINKHOLE)
        // ============================================================
        m.addQuad(-9.5f, 15f, -38f, 9.5f, 15f, -38f, 9.5f, 15f, -52.5f, -9.5f, 15f, -52.5f, 0.62f, 0.72f, 0.85f, MAT_SNOW)
        // Massive dark cave mouth pillars & overhanging cliff roof
        m.addBox(-15f, 14f, -55f, -7.8f, 28f, -38f, 0.22f, 0.26f, 0.33f, MAT_ROCK)
        m.addBox(7.8f, 14f, -55f, 15f, 28f, -38f, 0.22f, 0.26f, 0.33f, MAT_ROCK)
        m.addBox(-15f, 22.5f, -55f, 15f, 31f, -40f, 0.25f, 0.30f, 0.38f, MAT_ROCK)
        // Glowing glacial ice spires flanking cave entrance landmark
        m.addCone(-7.2f, 15f, -38.5f, 1.15f, 4.6f, 5, 0.42f, 0.82f, 0.98f, MAT_ICE)
        m.addCone(7.2f, 15f, -38.5f, 1.15f, 4.6f, 5, 0.42f, 0.82f, 0.98f, MAT_ICE)
        // Hanging ice stalactites across cave mouth
        for (ix in listOf(-6.2f, -3.4f, 0.5f, 3.8f, 6.0f)) {
            m.addCone(ix, 22.5f, -41.5f, 0.75f, 3.2f, 5, 0.55f, 0.82f, 0.96f, MAT_ICE, inverted = true)
        }
        // Dark sinkhole fracture warning patch on snow bridge
        m.addQuad(-4.5f, 15.04f, -45f, 4.5f, 15.04f, -45f, 3.8f, 15.04f, -50.5f, -3.8f, 15.04f, -50.5f, 0.16f, 0.24f, 0.34f, MAT_ICE)

        // ============================================================
        // AREA 4: UNDERGROUND ICE TUNNEL (Z: -54 to -96)
        // ============================================================
        m.addChamberShell(
            minX = -6.8f, maxX = 6.8f, minZ = -96.5f, maxZ = -53.8f,
            floorY = 0f, ceilY = 5.6f,
            floorR = 0.24f, floorG = 0.30f, floorB = 0.38f, floorMat = MAT_ICE,
            wallR = 0.19f, wallG = 0.25f, wallB = 0.34f, wallMat = MAT_ROCK,
            openNorth = true, openSouth = false
        )
        // Fallen snow mound under collapse shaft
        m.addCone(0f, 0f, -56.5f, 4.4f, 2.2f, 7, 0.72f, 0.80f, 0.90f, MAT_SNOW)
        // Ice stalactites & stalagmites
        for (sz in listOf(-61f, -70f, -79f, -89f)) {
            m.addCone(-5.2f, 5.6f, sz, 0.55f, 2.1f, 5, 0.50f, 0.78f, 0.94f, MAT_ICE, inverted = true)
            m.addCone(5.0f, 5.6f, sz - 3f, 0.65f, 2.3f, 5, 0.52f, 0.80f, 0.96f, MAT_ICE, inverted = true)
            m.addCone(5.4f, 0f, sz + 1.5f, 0.6f, 1.5f, 5, 0.45f, 0.72f, 0.88f, MAT_ICE)
        }
        // Enormous Yeti footprints pressed into cave frost at Z = -84!
        for (i in 0..3) {
            val fz = -82.5f - i * 2.1f
            val fx = if (i % 2 == 0) -0.8f else 0.9f
            m.addBox(fx - 0.38f, 0.02f, fz - 0.55f, fx + 0.38f, 0.08f, fz + 0.55f, 0.08f, 0.12f, 0.18f, MAT_ROCK)
            // Claw indentations
            m.addBox(fx - 0.28f, 0.03f, fz - 0.75f, fx - 0.12f, 0.09f, fz - 0.55f, 0.12f, 0.22f, 0.32f, MAT_ICE)
            m.addBox(fx + 0.12f, 0.03f, fz - 0.75f, fx + 0.28f, 0.09f, fz - 0.55f, 0.12f, 0.22f, 0.32f, MAT_ICE)
        }

        // ============================================================
        // AREA 5: ABANDONED EXPLORER CAMP (Z: -96 to -132)
        // ============================================================
        m.addChamberShell(
            minX = -17.5f, maxX = 17.5f, minZ = -132.5f, maxZ = -96.0f,
            floorY = 0f, ceilY = 9.0f,
            floorR = 0.26f, floorG = 0.29f, floorB = 0.35f, floorMat = MAT_ROCK,
            wallR = 0.18f, wallG = 0.22f, wallB = 0.28f, wallMat = MAT_ROCK,
            openNorth = true, openSouth = true
        )
        // Corridor frame walls connecting tunnel (-6.8..6.8) to wide cavern (-17.5..17.5)
        m.addWallSegment(-17.5f, -96.0f, -6.8f, -96.0f, 0f, 9.0f, 0.17f, 0.21f, 0.27f, MAT_ROCK)
        m.addWallSegment(6.8f, -96.0f, 17.5f, -96.0f, 0f, 9.0f, 0.17f, 0.21f, 0.27f, MAT_ROCK)

        // Abandoned Expedition Tents matching solid colliders
        m.addTent(-11f, 0f, -107.25f, 4.6f, 5.2f, 2.7f, 0.76f, 0.34f, 0.15f)
        m.addTent(11f, 0f, -111.25f, 4.6f, 5.2f, 2.7f, 0.74f, 0.54f, 0.18f)
        m.addTent(-10f, 0f, -122.5f, 4.6f, 4.8f, 2.5f, 0.28f, 0.44f, 0.54f)

        // Wooden supply crates & stone campfire ring
        m.addBox(-9.8f, 0f, -117.8f, -8.2f, 1.15f, -116.2f, 0.46f, 0.33f, 0.20f, MAT_ORGANIC)
        m.addBox(8.7f, 0f, -119.8f, 10.3f, 1.15f, -118.2f, 0.44f, 0.31f, 0.19f, MAT_ORGANIC)
        addCampfireStones(m, WorldData.campfires[0])

        // ============================================================
        // AREA 6: UNDERGROUND LAKE (Z: -132 to -172)
        // ============================================================
        m.addChamberShell(
            minX = -22f, maxX = 22f, minZ = -172.5f, maxZ = -132.0f,
            floorY = -0.55f, ceilY = 11.5f,
            floorR = 0.06f, floorG = 0.16f, floorB = 0.26f, floorMat = MAT_ICE,
            wallR = 0.16f, wallG = 0.24f, wallB = 0.35f, wallMat = MAT_ROCK,
            openNorth = true, openSouth = true
        )
        // Reflective glacial water plane
        m.addQuad(-21.5f, -0.32f, -140f, 21.5f, -0.32f, -140f, 21.5f, -0.32f, -165f, -21.5f, -0.32f, -165f, 0.08f, 0.26f, 0.40f, MAT_ICE)
        // South shore, North shore, Central Natural Rock Bridge, West Cliff Ledge
        m.addBox(-17.5f, -0.6f, -140.5f, 17.5f, 0f, -131.5f, 0.25f, 0.29f, 0.36f, MAT_ROCK)
        m.addBox(-17.5f, -0.6f, -173f, 17.5f, 0f, -164.5f, 0.25f, 0.29f, 0.36f, MAT_ROCK)
        m.addBox(-4.8f, -0.6f, -172.5f, 4.8f, 0f, -139.5f, 0.30f, 0.34f, 0.40f, MAT_ROCK)
        m.addBox(-16.5f, -0.6f, -166.5f, -9.0f, 0f, -139.5f, 0.27f, 0.31f, 0.38f, MAT_ROCK)
        // Frozen Waterfall Columns & Bioluminescent Cyan Ice Crystals
        m.addCylinder(17.5f, -0.4f, -152f, 3.2f, 2.6f, 11.8f, 7, 0.44f, 0.78f, 0.95f, MAT_ICE)
        m.addCone(14.5f, 0f, -152f, 1.1f, 3.2f, 5, 0.28f, 0.85f, 1.0f, MAT_EMISSIVE)
        m.addCone(-16.5f, 0f, -152f, 0.9f, 2.8f, 5, 0.28f, 0.85f, 1.0f, MAT_EMISSIVE)

        // ============================================================
        // AREA 7: ANCIENT CAVE TEMPLE + HIDDEN WEST CHAMBER (Z: -172 to -208)
        // ============================================================
        m.addChamberShell(
            minX = -18.5f, maxX = 18.5f, minZ = -208.5f, maxZ = -172.0f,
            floorY = 0f, ceilY = 12.0f,
            floorR = 0.22f, floorG = 0.21f, floorB = 0.24f, floorMat = MAT_ROCK,
            wallR = 0.20f, wallG = 0.19f, wallB = 0.22f, wallMat = MAT_ROCK,
            openNorth = true, openSouth = true,
            openWestRange = Pair(-192.5f, -185.5f)
        )
        // Hidden Secret West Chamber (X: -27.5 to -18.5, Z: -196.5 to -181.5)
        m.addChamberShell(
            minX = -27.5f, maxX = -18.2f, minZ = -196.5f, maxZ = -181.5f,
            floorY = 0f, ceilY = 7.2f,
            floorR = 0.18f, floorG = 0.22f, floorB = 0.28f, floorMat = MAT_ROCK,
            wallR = 0.16f, wallG = 0.20f, wallB = 0.27f, wallMat = MAT_ROCK,
            openNorth = false, openSouth = false
        )
        // Secret Guardian Pedestal & Glowing Cyan-Gold Tablet Altar
        m.addBox(-25.0f, 0f, -190.5f, -22.2f, 1.4f, -187.5f, 0.34f, 0.30f, 0.26f, MAT_ROCK)
        m.addBox(-24.2f, 1.4f, -189.6f, -23.0f, 2.3f, -188.4f, 0.45f, 0.92f, 1.0f, MAT_EMISSIVE)

        // Temple Campfire Brazier
        addCampfireStones(m, WorldData.campfires[1])

        // Ancient Crimson-Ochre Carved Guardian Mural on East Temple Wall
        m.addBox(17.9f, 1.2f, -195f, 18.4f, 6.2f, -187f, 0.52f, 0.18f, 0.12f, MAT_ROCK)
        // Glowing Ochre Sacred Glyphs
        m.addBox(17.75f, 3.2f, -193.5f, 17.95f, 4.9f, -192.8f, 0.95f, 0.48f, 0.16f, MAT_EMISSIVE)
        m.addBox(17.75f, 2.4f, -191.4f, 17.95f, 5.4f, -190.6f, 0.95f, 0.48f, 0.16f, MAT_EMISSIVE)
        m.addBox(17.75f, 3.2f, -189.2f, 17.95f, 4.9f, -188.5f, 0.95f, 0.48f, 0.16f, MAT_EMISSIVE)

        // ============================================================
        // AREA 8: YETI TERRITORY (Z: -208 to -250)
        // ============================================================
        m.addChamberShell(
            minX = -18.5f, maxX = 18.5f, minZ = -250.5f, maxZ = -208.0f,
            floorY = 0f, ceilY = 10.5f,
            floorR = 0.20f, floorG = 0.20f, floorB = 0.24f, floorMat = MAT_ROCK,
            wallR = 0.15f, wallG = 0.15f, wallB = 0.19f, wallMat = MAT_ROCK,
            openNorth = true, openSouth = true
        )
        // Giant Pale Bone Arches framing the Yeti's lair
        for (bz in listOf(-216f, -229f, -242f)) {
            m.addCylinder(-13.5f, 0f, bz, 0.65f, 0.45f, 6.8f, 6, 0.78f, 0.76f, 0.70f, MAT_ORGANIC)
            m.addCylinder(13.5f, 0f, bz, 0.65f, 0.45f, 6.8f, 6, 0.78f, 0.76f, 0.70f, MAT_ORGANIC)
            m.addBox(-13.5f, 6.4f, bz - 0.45f, 13.5f, 7.2f, bz + 0.45f, 0.75f, 0.72f, 0.66f, MAT_ORGANIC)
        }
        // Wrecked Expedition Sled near Satellite Antenna (-11, 0, -233)
        m.addBox(-12.6f, 0f, -234.5f, -9.6f, 0.9f, -231.5f, 0.58f, 0.22f, 0.16f, MAT_ORGANIC)
        // Massive Claw Marks etched on central rock
        for (cx in listOf(-1.2f, 0f, 1.2f)) {
            m.addBox(cx - 0.14f, 0.8f, -229.9f, cx + 0.14f, 2.7f, -229.8f, 0.62f, 0.16f, 0.16f, MAT_EMISSIVE)
        }

        // ============================================================
        // AREA 9: HIDDEN MOUNTAIN EXIT (Z: -250 to -292)
        // ============================================================
        // Lower exit vestibule
        m.addChamberShell(
            minX = -8.5f, maxX = 8.5f, minZ = -263f, maxZ = -250f,
            floorY = 0f, ceilY = 12.0f,
            floorR = 0.24f, floorG = 0.29f, floorB = 0.36f, floorMat = MAT_ICE,
            wallR = 0.18f, wallG = 0.24f, wallB = 0.32f, wallMat = MAT_ROCK,
            openNorth = true, openSouth = true, hasCeiling = false
        )
        // Side transitions from Yeti Territory (-18.5..18.5) to Exit Gate (-8.5..8.5)
        m.addWallSegment(-18.5f, -250.5f, -8.5f, -250.5f, 0f, 10.5f, 0.16f, 0.17f, 0.22f, MAT_ROCK)
        m.addWallSegment(8.5f, -250.5f, 18.5f, -250.5f, 0f, 10.5f, 0.16f, 0.17f, 0.22f, MAT_ROCK)

        // Climbable Ice Cliff face at Z = -262.5 (from Y = 0 up to Y = 6.5)
        m.addBox(-10.5f, 0f, -264f, 10.5f, 6.5f, -262.2f, 0.42f, 0.68f, 0.86f, MAT_ICE)
        // Hanging climb guide rope anchor visual
        m.addCylinder(0f, 0.2f, -262.0f, 0.08f, 0.08f, 6.6f, 5, 0.88f, 0.72f, 0.32f, MAT_ORGANIC)

        // Upper Snow-covered Rescue Overlook (Z: -262.5 to -293, slopes 6.5 -> 8.0)
        m.addQuad(-11f, 6.5f, -262.5f, 11f, 6.5f, -262.5f, 11f, 8.0f, -293f, -11f, 8.0f, -293f, 0.80f, 0.87f, 0.96f, MAT_SNOW)
        // Emergency Radio Relay Tower at (0, 7.1, -274)
        m.addBox(-0.6f, 7.0f, -274.6f, 0.6f, 11.8f, -273.4f, 0.45f, 0.50f, 0.58f, MAT_ROCK)
        m.addBox(-0.35f, 11.8f, -274.35f, 0.35f, 12.6f, -273.65f, 0.96f, 0.25f, 0.22f, MAT_EMISSIVE)
        // Mountain Rescue Helipad Beacon & Flare Marker at (0, 8.0, -288.5)
        m.addBox(-3.5f, 7.95f, -291.5f, 3.5f, 8.12f, -285.5f, 0.26f, 0.32f, 0.40f, MAT_ROCK)
        m.addCylinder(0f, 8.1f, -288.5f, 0.35f, 0.25f, 1.4f, 6, 0.98f, 0.32f, 0.14f, MAT_EMISSIVE)

        // ============================================================
        // ALL SOLID OBSTACLES (matching collision AABBs exactly!)
        // ============================================================
        for (obs in WorldData.solidObstacles) {
            if (obs.isGate) continue // Gate is rendered dynamically so it opens!
            val baseY = when {
                obs.minZ > -14f -> 16f
                obs.minZ > -38f -> 15.3f
                else -> 0f
            }
            if (obs.id.startsWith("tent_")) continue // Already rendered as sloped A-frame tents
            if (obs.id.startsWith("ice_pillar")) {
                m.addBox(obs.minX, baseY, obs.minZ, obs.maxX, baseY + obs.height, obs.maxZ, 0.46f, 0.74f, 0.92f, MAT_ICE)
            } else if (obs.id.startsWith("temple_")) {
                m.addBox(obs.minX, baseY, obs.minZ, obs.maxX, baseY + obs.height, obs.maxZ, 0.34f, 0.30f, 0.28f, MAT_ROCK)
                // Ochre carved band on temple monoliths
                if (obs.height > 4f) {
                    m.addBox(obs.minX - 0.08f, 2.2f, obs.minZ - 0.08f, obs.maxX + 0.08f, 3.2f, obs.maxZ + 0.08f, 0.85f, 0.40f, 0.14f, MAT_EMISSIVE)
                }
            } else if (obs.id.startsWith("yeti_pillar")) {
                m.addBox(obs.minX, baseY, obs.minZ, obs.maxX, baseY + obs.height, obs.maxZ, 0.24f, 0.24f, 0.28f, MAT_ROCK)
            } else {
                // Mountain or cave boulder
                val isSnowy = baseY > 10f
                m.addBox(
                    obs.minX, baseY, obs.minZ, obs.maxX, baseY + obs.height * 0.78f, obs.maxZ,
                    if (isSnowy) 0.36f else 0.24f, if (isSnowy) 0.42f else 0.27f, if (isSnowy) 0.50f else 0.33f, MAT_ROCK
                )
                if (isSnowy) {
                    m.addBox(obs.minX + 0.25f, baseY + obs.height * 0.75f, obs.minZ + 0.25f, obs.maxX - 0.25f, baseY + obs.height, obs.maxZ - 0.25f, 0.82f, 0.88f, 0.96f, MAT_SNOW)
                }
            }
        }

        // Sheer Climbable Glacial Ice Wall Markers (Ice Axe handholds & glowing fractured ice veins)
        addClimbableIceWall(m, -10.2f, 0f, -140.2f)
        addClimbableIceWall(m, 14.5f, 0f, -214.5f)

        return m.toFloatArray()
    }

    private fun addClimbableIceWall(m: MeshBuilder, x: Float, y: Float, z: Float) {
        // Steep shimmering glacial sheet with climbable ice-axe piton ribs
        m.addBox(x - 1.5f, y, z - 0.45f, x + 1.5f, y + 5.6f, z + 0.45f, 0.42f, 0.76f, 0.95f, MAT_ICE)
        for (h in 1..4) {
            val hy = y + h * 1.15f
            val side = if (h % 2 == 0) -0.45f else 0.45f
            m.addCenteredBox(x + side, hy, z + 0.50f, 0.65f, 0.14f, 0.16f, 0.68f, 0.94f, 1.0f, MAT_EMISSIVE)
        }
    }

    private fun addCampfireStones(m: MeshBuilder, spot: CampfireSpot) {
        for (i in 0 until 8) {
            val a = (i / 8f) * (2f * PI.toFloat())
            val sx = spot.x + cos(a) * 0.95f
            val sz = spot.z + sin(a) * 0.95f
            m.addCenteredBox(sx, spot.y + 0.18f, sz, 0.42f, 0.36f, 0.42f, 0.34f, 0.34f, 0.38f, MAT_ROCK)
        }
        // Charred logs inside ring
        m.addCenteredBox(spot.x, spot.y + 0.15f, spot.z, 1.1f, 0.22f, 0.26f, 0.26f, 0.18f, 0.12f, MAT_ORGANIC)
        m.addCenteredBox(spot.x, spot.y + 0.18f, spot.z, 0.26f, 0.22f, 1.1f, 0.24f, 0.16f, 0.10f, MAT_ORGANIC)
    }

    fun buildUnitCube(r: Float, g: Float, b: Float, matTag: Float): FloatArray {
        val m = MeshBuilder(360)
        m.addCenteredBox(0f, 0f, 0f, 1f, 1f, 1f, r, g, b, matTag)
        return m.toFloatArray()
    }

    fun buildPickupMarkerMesh(): FloatArray {
        val m = MeshBuilder(640)
        // Small glowing expedition beacon / supply box silhouette
        m.addCenteredBox(0f, 0.25f, 0f, 0.52f, 0.38f, 0.42f, 0.24f, 0.62f, 0.85f, MAT_ORGANIC)
        m.addCenteredBox(0f, 0.56f, 0f, 0.22f, 0.22f, 0.22f, 0.45f, 0.90f, 1.0f, MAT_EMISSIVE)
        return m.toFloatArray()
    }

    fun buildCampfireFlameMesh(): FloatArray {
        val m = MeshBuilder(600)
        m.addCone(0f, 0.12f, 0f, 0.55f, 1.35f, 6, 1.0f, 0.52f, 0.12f, MAT_EMISSIVE)
        m.addCone(0.15f, 0.15f, -0.1f, 0.32f, 0.95f, 5, 1.0f, 0.86f, 0.28f, MAT_EMISSIVE)
        return m.toFloatArray()
    }

    fun buildCaveGateMesh(): FloatArray {
        val m = MeshBuilder(1200)
        // Heavy iron-and-ice barrier bars across X in [-8, 8], Y in [0, 6]
        for (bx in -7..7 step 2) {
            m.addBox(bx - 0.18f, 0f, -0.25f, bx + 0.18f, 6.0f, 0.25f, 0.32f, 0.36f, 0.42f, MAT_ROCK)
        }
        m.addBox(-8f, 2.6f, -0.32f, 8f, 3.2f, 0.32f, 0.38f, 0.34f, 0.30f, MAT_ROCK)
        m.addBox(-0.6f, 2.3f, -0.45f, 0.6f, 3.5f, 0.45f, 0.92f, 0.58f, 0.18f, MAT_EMISSIVE)
        return m.toFloatArray()
    }

    // Articulated Yeti body parts (rendered with hierarchical transforms in YetiGlRenderer)
    fun buildYetiTorsoMesh(): FloatArray {
        val m = MeshBuilder(1200)
        // Massive muscular hunched white-grey furry upper chest & back ridge
        m.addCenteredBox(0f, 0.15f, 0f, 1.35f, 1.25f, 0.82f, 0.74f, 0.79f, 0.84f, MAT_ORGANIC)
        // Broad layered fur shoulders
        m.addCenteredBox(0f, 0.65f, -0.05f, 1.65f, 0.55f, 0.92f, 0.82f, 0.86f, 0.91f, MAT_SNOW)
        // Lower waist / abdomen
        m.addCenteredBox(0f, -0.60f, 0.04f, 1.02f, 0.52f, 0.68f, 0.58f, 0.63f, 0.69f, MAT_ORGANIC)
        return m.toFloatArray()
    }

    fun buildYetiHeadMesh(): FloatArray {
        val m = MeshBuilder(1400)
        // Heavy brow cranium
        m.addCenteredBox(0f, 0.22f, 0f, 0.64f, 0.62f, 0.66f, 0.72f, 0.77f, 0.82f, MAT_ORGANIC)
        // Darker weathered snout / jaw
        m.addCenteredBox(0f, -0.04f, -0.22f, 0.46f, 0.34f, 0.34f, 0.32f, 0.34f, 0.38f, MAT_ORGANIC)
        // Deep-set eerie pale ice-glowing predator eyes!
        m.addCenteredBox(-0.14f, 0.24f, -0.34f, 0.11f, 0.07f, 0.06f, 0.75f, 0.96f, 1.0f, MAT_EMISSIVE)
        m.addCenteredBox(0.14f, 0.24f, -0.34f, 0.11f, 0.07f, 0.06f, 0.75f, 0.96f, 1.0f, MAT_EMISSIVE)
        // Fangs inside dark mouth
        m.addCenteredBox(-0.10f, -0.10f, -0.38f, 0.06f, 0.12f, 0.06f, 0.94f, 0.94f, 0.90f, MAT_SNOW)
        m.addCenteredBox(0.10f, -0.10f, -0.38f, 0.06f, 0.12f, 0.06f, 0.94f, 0.94f, 0.90f, MAT_SNOW)
        return m.toFloatArray()
    }

    fun buildYetiArmMesh(): FloatArray {
        val m = MeshBuilder(900)
        // Long powerful limb pivoting from shoulder (origin = shoulder joint)
        m.addCenteredBox(0f, -0.58f, 0f, 0.44f, 1.25f, 0.44f, 0.70f, 0.75f, 0.81f, MAT_ORGANIC)
        m.addCenteredBox(0f, -1.25f, -0.08f, 0.38f, 0.42f, 0.36f, 0.34f, 0.36f, 0.40f, MAT_ORGANIC)
        // Three long dark claws
        for (cx in listOf(-0.12f, 0f, 0.12f)) {
            m.addCone(cx, -1.44f, -0.14f, 0.045f, 0.26f, 4, 0.18f, 0.16f, 0.18f, MAT_ROCK, inverted = true)
        }
        return m.toFloatArray()
    }

    fun buildYetiLegMesh(): FloatArray {
        val m = MeshBuilder(700)
        // Powerful leg pivoting from hip (origin = hip joint)
        m.addCenteredBox(0f, -0.58f, 0f, 0.50f, 1.18f, 0.52f, 0.64f, 0.69f, 0.75f, MAT_ORGANIC)
        // Giant broad foot
        m.addCenteredBox(0f, -1.22f, -0.14f, 0.54f, 0.24f, 0.82f, 0.46f, 0.50f, 0.56f, MAT_ORGANIC)
        return m.toFloatArray()
    }

    // First-Person ViewModel: Gloved explorer hand holding expedition flashlight!
    fun buildFirstPersonFlashlightMesh(): FloatArray {
        val m = MeshBuilder(800)
        // Insulated winter glove & jacket cuff
        m.addCenteredBox(0.02f, -0.10f, 0.18f, 0.14f, 0.14f, 0.32f, 0.76f, 0.28f, 0.14f, MAT_ORGANIC)
        m.addCenteredBox(0.0f, -0.02f, 0.02f, 0.12f, 0.12f, 0.16f, 0.16f, 0.18f, 0.22f, MAT_ORGANIC)
        // Cylindrical dark metal flashlight body
        m.addCenteredBox(0.0f, 0.02f, -0.08f, 0.075f, 0.075f, 0.30f, 0.24f, 0.28f, 0.34f, MAT_ROCK)
        // Bezel & glowing glass lens
        m.addCenteredBox(0.0f, 0.02f, -0.24f, 0.095f, 0.095f, 0.04f, 0.90f, 0.96f, 1.0f, MAT_EMISSIVE)
        return m.toFloatArray()
    }

    // 3D Objective Waypoint Beacon (floating glowing diamond + vertical beam)
    fun buildWaypointBeaconMesh(): FloatArray {
        val m = MeshBuilder(900)
        m.addCone(0f, 1.85f, 0f, 0.42f, 0.62f, 4, 1.0f, 0.72f, 0.20f, MAT_EMISSIVE)
        m.addCone(0f, 1.85f, 0f, 0.42f, 0.62f, 4, 0.35f, 0.88f, 1.0f, MAT_EMISSIVE, inverted = true)
        // Vertical slender guide beacon beam
        m.addCylinder(0f, 0.0f, 0f, 0.08f, 0.04f, 6.5f, 5, 0.40f, 0.86f, 1.0f, MAT_EMISSIVE)
        return m.toFloatArray()
    }

    // Glowing Ground Breadcrumb Chevron pointing toward -Z
    fun buildTrailChevronMesh(): FloatArray {
        val m = MeshBuilder(420)
        // Sleek flat glowing chevron arrow resting just above snow/floor
        m.addQuad(-0.42f, 0.08f, 0.22f, -0.22f, 0.08f, 0.32f, 0.0f, 0.08f, -0.18f, 0.0f, 0.08f, -0.36f, 0.38f, 0.92f, 1.0f, MAT_EMISSIVE)
        m.addQuad(0.0f, 0.08f, -0.36f, 0.0f, 0.08f, -0.18f, 0.22f, 0.08f, 0.32f, 0.42f, 0.08f, 0.22f, 0.38f, 0.92f, 1.0f, MAT_EMISSIVE)
        // Central golden-cyan guide diamond
        m.addCone(0f, 0.14f, -0.05f, 0.14f, 0.18f, 4, 1.0f, 0.78f, 0.28f, MAT_EMISSIVE)
        return m.toFloatArray()
    }

    // Cold Himalayan breath frost puff for hiker character
    fun buildBreathPuffMesh(): FloatArray {
        val m = MeshBuilder(240)
        m.addCone(0f, 0f, 0f, 0.075f, 0.09f, 5, 0.86f, 0.94f, 1.0f, MAT_SNOW)
        m.addCone(0f, 0f, 0f, 0.075f, 0.09f, 5, 0.86f, 0.94f, 1.0f, MAT_SNOW, inverted = true)
        return m.toFloatArray()
    }

    // ============================================================
    // ARTICULATED 3D HIMALAYAN HIKER CHARACTER (Visible in Back & Face Views!)
    // ============================================================
    fun buildHikerTorsoMesh(): FloatArray {
        val m = MeshBuilder(1800)
        // High-visibility Himalayan alpine expedition parka (crimson-orange + charcoal chest trim)
        m.addCenteredBox(0f, 0.12f, 0f, 0.56f, 0.68f, 0.34f, 0.86f, 0.30f, 0.14f, MAT_ORGANIC)
        m.addCenteredBox(0f, 0.36f, -0.01f, 0.60f, 0.18f, 0.36f, 0.16f, 0.20f, 0.26f, MAT_ORGANIC)
        // Warm insulated neck scarf
        m.addCenteredBox(0f, 0.49f, 0f, 0.32f, 0.12f, 0.28f, 0.22f, 0.38f, 0.54f, MAT_ORGANIC)
        // Expedition backpack on the back (+Z) with coiled yellow climbing rope
        m.addCenteredBox(0f, 0.16f, 0.26f, 0.44f, 0.58f, 0.22f, 0.18f, 0.26f, 0.34f, MAT_ORGANIC)
        m.addCenteredBox(0f, 0.47f, 0.26f, 0.38f, 0.10f, 0.16f, 0.92f, 0.72f, 0.20f, MAT_ORGANIC)
        // Reflective safety strip on backpack
        m.addCenteredBox(0f, 0.12f, 0.38f, 0.34f, 0.06f, 0.02f, 0.65f, 0.92f, 1.0f, MAT_EMISSIVE)
        // Belt / hip harness
        m.addCenteredBox(0f, -0.24f, 0f, 0.52f, 0.12f, 0.32f, 0.16f, 0.18f, 0.22f, MAT_ROCK)
        return m.toFloatArray()
    }

    fun buildHikerHeadMesh(): FloatArray {
        val m = MeshBuilder(2200)
        // Human head / face facing -Z (forward)
        m.addCenteredBox(0f, 0.16f, 0f, 0.30f, 0.32f, 0.30f, 0.88f, 0.72f, 0.60f, MAT_ORGANIC)
        // Knit mountain winter beanie / helmet on top & back
        m.addCenteredBox(0f, 0.31f, 0.02f, 0.33f, 0.15f, 0.34f, 0.14f, 0.20f, 0.28f, MAT_ORGANIC)
        // Glowing LED Expedition Headlamp on forehead (-Z)
        m.addCenteredBox(0f, 0.29f, -0.17f, 0.14f, 0.07f, 0.06f, 0.20f, 0.22f, 0.26f, MAT_ROCK)
        m.addCenteredBox(0f, 0.29f, -0.205f, 0.09f, 0.045f, 0.02f, 0.95f, 0.98f, 1.0f, MAT_EMISSIVE)
        // Distinct visible facial features on front (-Z): eyebrows, eyes, nose, warm mouth/beard shadow
        // Eyebrows
        m.addCenteredBox(-0.07f, 0.22f, -0.155f, 0.07f, 0.022f, 0.02f, 0.18f, 0.13f, 0.10f, MAT_ORGANIC)
        m.addCenteredBox(0.07f, 0.22f, -0.155f, 0.07f, 0.022f, 0.02f, 0.18f, 0.13f, 0.10f, MAT_ORGANIC)
        // Eyes (whites + dark pupils)
        m.addCenteredBox(-0.07f, 0.18f, -0.154f, 0.06f, 0.036f, 0.018f, 0.96f, 0.96f, 0.98f, MAT_SNOW)
        m.addCenteredBox(0.07f, 0.18f, -0.154f, 0.06f, 0.036f, 0.018f, 0.96f, 0.96f, 0.98f, MAT_SNOW)
        m.addCenteredBox(-0.07f, 0.18f, -0.165f, 0.028f, 0.028f, 0.012f, 0.10f, 0.12f, 0.18f, MAT_ROCK)
        m.addCenteredBox(0.07f, 0.18f, -0.165f, 0.028f, 0.028f, 0.012f, 0.10f, 0.12f, 0.18f, MAT_ROCK)
        // Nose bridge
        m.addCenteredBox(0f, 0.13f, -0.165f, 0.045f, 0.065f, 0.04f, 0.84f, 0.66f, 0.54f, MAT_ORGANIC)
        // Mouth / chin detail
        m.addCenteredBox(0f, 0.065f, -0.156f, 0.09f, 0.024f, 0.016f, 0.56f, 0.34f, 0.30f, MAT_ORGANIC)
        // Ears on sides
        m.addCenteredBox(-0.16f, 0.16f, 0f, 0.04f, 0.08f, 0.06f, 0.84f, 0.67f, 0.55f, MAT_ORGANIC)
        m.addCenteredBox(0.16f, 0.16f, 0f, 0.04f, 0.08f, 0.06f, 0.84f, 0.67f, 0.55f, MAT_ORGANIC)
        return m.toFloatArray()
    }

    fun buildHikerArmMesh(withFlashlight: Boolean): FloatArray {
        val m = MeshBuilder(900)
        // Sleeve pivoting from shoulder origin
        m.addCenteredBox(0f, -0.28f, 0f, 0.16f, 0.56f, 0.16f, 0.82f, 0.28f, 0.14f, MAT_ORGANIC)
        // Dark insulated climbing glove
        m.addCenteredBox(0f, -0.60f, -0.02f, 0.14f, 0.14f, 0.15f, 0.14f, 0.16f, 0.20f, MAT_ORGANIC)
        if (withFlashlight) {
            m.addCenteredBox(0f, -0.60f, -0.16f, 0.07f, 0.07f, 0.24f, 0.26f, 0.30f, 0.36f, MAT_ROCK)
            m.addCenteredBox(0f, -0.60f, -0.29f, 0.08f, 0.08f, 0.03f, 0.96f, 0.98f, 1.0f, MAT_EMISSIVE)
        }
        return m.toFloatArray()
    }

    fun buildHikerLegMesh(): FloatArray {
        val m = MeshBuilder(700)
        // Thermal expedition trouser pivoting from hip origin
        m.addCenteredBox(0f, -0.34f, 0f, 0.20f, 0.68f, 0.20f, 0.18f, 0.22f, 0.28f, MAT_ORGANIC)
        // Heavy Himalayan snow boot
        m.addCenteredBox(0f, -0.72f, -0.06f, 0.22f, 0.16f, 0.34f, 0.24f, 0.18f, 0.14f, MAT_ROCK)
        return m.toFloatArray()
    }

    // Realistic Sculpted Snow Deformation Footprint: deep shadowed boot cavity + raised displaced snow rim
    fun buildSnowFootprintMesh(): FloatArray {
        val m = MeshBuilder(1100)
        // Deep compressed glacial-shadow boot sole & heel cavity (facing -Z forward)
        m.addBox(-0.11f, 0.008f, -0.22f, 0.11f, 0.022f, 0.04f, 0.30f, 0.43f, 0.60f, MAT_ICE)
        m.addBox(-0.095f, 0.008f, 0.05f, 0.095f, 0.022f, 0.20f, 0.26f, 0.38f, 0.55f, MAT_ICE)
        // Tread grooves inside compressed sole for tactile depth
        m.addBox(-0.09f, 0.020f, -0.15f, 0.09f, 0.030f, -0.12f, 0.20f, 0.30f, 0.45f, MAT_ROCK)
        m.addBox(-0.09f, 0.020f, -0.06f, 0.09f, 0.030f, -0.03f, 0.20f, 0.30f, 0.45f, MAT_ROCK)
        // Raised displaced snow rims pushed outward around the boot cavity
        m.addBox(-0.17f, 0.006f, -0.25f, -0.11f, 0.072f, 0.22f, 0.88f, 0.93f, 0.98f, MAT_SNOW)
        m.addBox(0.11f, 0.006f, -0.25f, 0.17f, 0.072f, 0.22f, 0.88f, 0.93f, 0.98f, MAT_SNOW)
        m.addBox(-0.15f, 0.006f, -0.29f, 0.15f, 0.076f, -0.22f, 0.90f, 0.95f, 1.0f, MAT_SNOW)
        m.addBox(-0.14f, 0.006f, 0.20f, 0.14f, 0.066f, 0.26f, 0.84f, 0.90f, 0.97f, MAT_SNOW)
        return m.toFloatArray()
    }

    // Forged Alpine Mountaineering Ice Axe (used for 3D world pickup, 3rd-person held & 1st-person parry swing!)
    fun buildIceAxeMesh(): FloatArray {
        val m = MeshBuilder(960)
        // Textured rubber grip handle (origin = climber's hand grip)
        m.addCenteredBox(0f, 0.02f, 0f, 0.048f, 0.22f, 0.048f, 0.14f, 0.16f, 0.20f, MAT_ORGANIC)
        // High-visibility anodized alpine orange-steel shaft extending upward + bottom spike
        m.addCenteredBox(0f, 0.34f, 0f, 0.040f, 0.46f, 0.046f, 0.90f, 0.42f, 0.14f, MAT_ROCK)
        m.addCone(0f, -0.10f, 0f, 0.028f, 0.12f, 4, 0.72f, 0.78f, 0.86f, MAT_ICE, inverted = true)
        // Forged steel axe head collar
        m.addCenteredBox(0f, 0.58f, 0f, 0.068f, 0.085f, 0.10f, 0.52f, 0.58f, 0.66f, MAT_ROCK)
        // Forward curved serrated steel pick blade (-Z) with glacial glint tip
        m.addCenteredBox(0f, 0.57f, -0.13f, 0.026f, 0.055f, 0.22f, 0.76f, 0.84f, 0.92f, MAT_ICE)
        m.addCenteredBox(0f, 0.54f, -0.25f, 0.020f, 0.038f, 0.09f, 0.68f, 0.94f, 1.0f, MAT_EMISSIVE)
        // Rear adze scoop (+Z)
        m.addCenteredBox(0f, 0.58f, 0.10f, 0.085f, 0.034f, 0.13f, 0.62f, 0.68f, 0.76f, MAT_ROCK)
        return m.toFloatArray()
    }

    // Emergency Alpine Bivouac Shelter Tent (high-visibility orange-red thermal shell + glowing interior lantern)
    fun buildBivouacTentMesh(): FloatArray {
        val m = MeshBuilder(1600)
        // Insulated waterproof groundsheet mat
        m.addBox(-1.25f, 0.02f, -1.50f, 1.25f, 0.09f, 1.50f, 0.14f, 0.18f, 0.24f, MAT_ROCK)
        // Left sloped A-frame thermal canvas wall
        m.addQuad(
            -1.25f, 0.08f, -1.50f,
            -1.25f, 0.08f, 1.50f,
            0.0f, 1.62f, 1.45f,
            0.0f, 1.62f, -1.45f,
            0.94f, 0.42f, 0.12f, MAT_ORGANIC
        )
        // Right sloped A-frame thermal canvas wall
        m.addQuad(
            0.0f, 1.62f, -1.45f,
            0.0f, 1.62f, 1.45f,
            1.25f, 0.08f, 1.50f,
            1.25f, 0.08f, -1.50f,
            0.88f, 0.36f, 0.10f, MAT_ORGANIC
        )
        // Back closed triangular wind-shield wall (-Z)
        m.addTriangle(
            -1.25f, 0.08f, -1.50f,
            1.25f, 0.08f, -1.50f,
            0.0f, 1.62f, -1.45f,
            0.78f, 0.30f, 0.10f, MAT_ORGANIC
        )
        // Front vestibule entry flaps (open doorway on +Z so player can walk inside!)
        m.addTriangle(
            -1.25f, 0.08f, 1.50f,
            -0.55f, 0.08f, 1.50f,
            0.0f, 1.62f, 1.45f,
            0.92f, 0.46f, 0.16f, MAT_ORGANIC
        )
        m.addTriangle(
            0.55f, 0.08f, 1.50f,
            1.25f, 0.08f, 1.50f,
            0.0f, 1.62f, 1.45f,
            0.92f, 0.46f, 0.16f, MAT_ORGANIC
        )
        // Reflective glacial-cyan storm ridge pole & corner snow stakes
        m.addBox(-0.06f, 1.58f, -1.48f, 0.06f, 1.68f, 1.48f, 0.60f, 0.94f, 1.0f, MAT_EMISSIVE)
        m.addBox(-1.32f, 0.0f, -1.52f, -1.20f, 0.24f, -1.40f, 0.72f, 0.78f, 0.86f, MAT_ROCK)
        m.addBox(1.20f, 0.0f, -1.52f, 1.32f, 0.24f, -1.40f, 0.72f, 0.78f, 0.86f, MAT_ROCK)
        m.addBox(-1.32f, 0.0f, 1.40f, -1.20f, 0.24f, 1.52f, 0.72f, 0.78f, 0.86f, MAT_ROCK)
        m.addBox(1.20f, 0.0f, 1.40f, 1.32f, 0.24f, 1.52f, 0.72f, 0.78f, 0.86f, MAT_ROCK)
        // Warm glowing thermal lantern hanging from top ridge pole
        m.addCenteredBox(0f, 1.32f, -0.15f, 0.20f, 0.24f, 0.20f, 1.0f, 0.78f, 0.34f, MAT_EMISSIVE)
        // Thermal sleeping pad & tea flask inside
        m.addBox(-0.55f, 0.09f, -1.15f, 0.55f, 0.16f, 0.55f, 0.22f, 0.38f, 0.56f, MAT_ORGANIC)
        return m.toFloatArray()
    }

    // Tumbling Avalanche Snow-and-Glacial-Ice Block
    fun buildAvalancheBoulderMesh(): FloatArray {
        val m = MeshBuilder(640)
        m.addCenteredBox(0f, 0f, 0f, 1.65f, 1.15f, 1.55f, 0.88f, 0.94f, 1.0f, MAT_SNOW)
        m.addCenteredBox(0.45f, 0.35f, -0.25f, 1.05f, 0.82f, 1.05f, 0.76f, 0.88f, 0.98f, MAT_ICE)
        m.addCenteredBox(-0.48f, -0.22f, 0.32f, 0.95f, 0.72f, 0.95f, 0.82f, 0.90f, 0.97f, MAT_SNOW)
        return m.toFloatArray()
    }

    // Branching Thin-Ice Fracture Lines on the Frozen Underground Lake
    fun buildThinIceCrackMesh(): FloatArray {
        val m = MeshBuilder(720)
        // Radiating cyan-white glacial stress fissures flat on the lake ice surface
        m.addBox(-1.45f, 0.02f, -0.04f, 1.45f, 0.055f, 0.04f, 0.62f, 0.95f, 1.0f, MAT_EMISSIVE)
        m.addBox(-0.04f, 0.02f, -1.45f, 0.04f, 0.055f, 1.45f, 0.62f, 0.95f, 1.0f, MAT_EMISSIVE)
        m.addBox(-0.98f, 0.02f, -0.98f, 0.98f, 0.050f, -0.90f, 0.44f, 0.86f, 1.0f, MAT_ICE)
        m.addBox(-0.98f, 0.02f, 0.90f, 0.98f, 0.050f, 0.98f, 0.44f, 0.86f, 1.0f, MAT_ICE)
        m.addBox(-0.45f, 0.022f, -0.45f, 0.45f, 0.062f, 0.45f, 0.14f, 0.28f, 0.44f, MAT_ICE)
        return m.toFloatArray()
    }
}
