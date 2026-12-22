package com.example.game.world

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

enum class SurfaceType {
    ASPHALT,
    COBBLE,
    INDUSTRIAL,
    DIRT,
    CURB,
    GRASS
}

enum class RoadType {
    EXPRESSWAY,
    COBBLE,
    INDUSTRIAL,
    DIRT
}

data class WorldBox(
    val x: Float,
    val z: Float,
    val w: Float,
    val d: Float,
    val h: Float,
    val style: Int, // 0=glass, 1=brick, 2=industrial, 3=concrete curb/barrier, 4=red/white apex curb, 5=water
    val tintR: Float = 1f,
    val tintG: Float = 1f,
    val tintB: Float = 1f,
    val solid: Boolean = true
) {
    val minX: Float get() = x - w * 0.5f
    val maxX: Float get() = x + w * 0.5f
    val minZ: Float get() = z - d * 0.5f
    val maxZ: Float get() = z + d * 0.5f
}

/**
 * Road segment supporting arbitrary yaw angles (straight avenues, diagonal dirt trails, highway curves).
 * Local space: width along local X, length along local Z.
 */
data class RoadSegment(
    val x: Float,
    val z: Float,
    val width: Float,
    val length: Float,
    val yawDeg: Float,
    val type: RoadType = RoadType.EXPRESSWAY,
    val yOffset: Float = 0.02f
)

data class JumpRamp(
    val x: Float,
    val z: Float,
    val width: Float,
    val length: Float,
    val height: Float,
    val alongX: Boolean,
    val dirSign: Float
)

data class SpeedTrap(
    val id: Int,
    val name: String,
    val x: Float,
    val z: Float,
    val alongX: Boolean,
    var cooldown: Float = 0f
)

data class Checkpoint(
    val x: Float,
    val z: Float,
    val radius: Float = 18f
)

data class WorldProp(
    val x: Float,
    val z: Float,
    val scale: Float,
    val type: Int, // 0=autumn tree, 1=lamp, 2=silo, 3=overhead highway gantry
    val yaw: Float = 0f,
    val tintR: Float = 1f,
    val tintG: Float = 1f,
    val tintB: Float = 1f
)

class CityWorld {
    val halfSize = 420f
    val roadWidth = 26f
    val roadCoords = floatArrayOf(-300f, -150f, 0f, 150f, 300f)

    val roads = ArrayList<RoadSegment>()
    val buildings = ArrayList<WorldBox>()
    val solidColliders = ArrayList<WorldBox>()
    val ramps = ArrayList<JumpRamp>()
    val speedTraps = ArrayList<SpeedTrap>()
    val raceCheckpoints = ArrayList<Checkpoint>()
    val props = ArrayList<WorldProp>()

    val garagePosX = 0f
    val garagePosZ = 0f

    init {
        buildRoads()
        buildCityBlocks()
        buildWaterfrontAndCurbs()
        buildOuterPerimeter()
        buildRamps()
        buildSpeedTraps()
        buildRaceLoop()
        buildProps()
        solidColliders.addAll(buildings.filter { it.solid })
    }

    private fun buildRoads() {
        val span = 660f
        // Outer high-speed Ring Expressway (wide 4-lane asphalt)
        roads.add(RoadSegment(-300f, 0f, 28f, span, 0f, RoadType.EXPRESSWAY, 0.025f))
        roads.add(RoadSegment(300f, 0f, 28f, span, 0f, RoadType.EXPRESSWAY, 0.025f))
        roads.add(RoadSegment(0f, -300f, 28f, span, 90f, RoadType.EXPRESSWAY, 0.022f))
        roads.add(RoadSegment(0f, 300f, 28f, span, 90f, RoadType.EXPRESSWAY, 0.022f))

        // Downtown Central Grand Avenue (asphalt expressway)
        roads.add(RoadSegment(0f, 0f, 28f, span, 0f, RoadType.EXPRESSWAY, 0.029f))

        // Historic Old Town Cobblestone Roads (west & central-west charm!)
        roads.add(RoadSegment(-150f, 0f, 23f, span, 0f, RoadType.COBBLE, 0.032f))
        roads.add(RoadSegment(-150f, 0f, 23f, 320f, 90f, RoadType.COBBLE, 0.031f))
        roads.add(RoadSegment(0f, -150f, 24f, span, 90f, RoadType.COBBLE, 0.028f))

        // Industrial Concrete Docks Roads (east & south-east)
        roads.add(RoadSegment(150f, 0f, 24f, span, 0f, RoadType.INDUSTRIAL, 0.030f))
        roads.add(RoadSegment(150f, 150f, 24f, 320f, 90f, RoadType.INDUSTRIAL, 0.028f))
        roads.add(RoadSegment(-75f, 150f, 24f, 260f, 90f, RoadType.EXPRESSWAY, 0.026f))
        roads.add(RoadSegment(150f, 0f, 24f, 300f, 90f, RoadType.INDUSTRIAL, 0.027f))

        // Autumn Park Diagonal Dirt Shortcut Trail (cut right through (-75, -75) park!)
        roads.add(RoadSegment(-75f, -75f, 16f, 175f, 45f, RoadType.DIRT, 0.036f))
        // Industrial Gravel Back-Alley Connector around Drift Plaza
        roads.add(RoadSegment(225f, 75f, 14f, 170f, -45f, RoadType.DIRT, 0.035f))
    }

    private fun buildCityBlocks() {
        val centers = floatArrayOf(-225f, -75f, 75f, 225f)
        for (bi in centers.indices) {
            for (bj in centers.indices) {
                val bx = centers[bi]
                val bz = centers[bj]

                if (bi == 3 && bj == 3) {
                    buildDriftPlaza(bx, bz)
                    continue
                }
                if (bi == 1 && bj == 1) {
                    buildParkPlaza(bx, bz)
                    continue
                }
                // Scenic Diagonal Dirt Alley Block (3, 2) -> (+225, +75)
                if (bi == 3 && bj == 2) {
                    buildGravelYard(bx, bz)
                    continue
                }

                // Sidewalk base plinth (distinct warm stone for Old Town vs cool slate for Downtown)
                val isOldTown = (bi <= 1 && bj >= 1)
                buildings.add(
                    WorldBox(
                        x = bx, z = bz, w = 114f, d = 114f, h = 0.28f,
                        style = 3,
                        tintR = if (isOldTown) 0.96f else 0.88f,
                        tintG = if (isOldTown) 0.88f else 0.87f,
                        tintB = if (isOldTown) 0.78f else 0.85f,
                        solid = false
                    )
                )

                val seed = (bi * 17 + bj * 31) % 7
                val isDowntown = (bi == 2 && (bj == 1 || bj == 2)) || (bi == 1 && bj == 2)
                val isIndustrial = bi == 3 || bj == 3

                if (isDowntown) {
                    val h1 = 46f + (seed * 9f)
                    val h2 = 34f + ((seed + 3) % 5) * 11f
                    val h3 = 28f + ((seed + 5) % 4) * 10f
                    val h4 = 58f + ((seed + 2) % 4) * 12f
                    buildings.add(WorldBox(bx - 26f, bz - 26f, 44f, 44f, h1, 0, 0.96f, 0.92f, 0.88f))
                    buildings.add(WorldBox(bx + 26f, bz - 26f, 42f, 44f, h2, 1, 1.0f, 0.90f, 0.82f))
                    buildings.add(WorldBox(bx - 26f, bz + 26f, 44f, 42f, h3, 1, 0.92f, 0.84f, 0.78f))
                    buildings.add(WorldBox(bx + 26f, bz + 26f, 44f, 44f, h4, 0, 0.86f, 0.92f, 1.0f))
                } else if (isIndustrial) {
                    buildings.add(WorldBox(bx - 24f, bz - 28f, 52f, 36f, 14f, 2, 0.98f, 0.92f, 0.86f))
                    buildings.add(WorldBox(bx + 28f, bz + 24f, 38f, 50f, 16f, 2, 0.86f, 0.86f, 0.82f))
                    buildings.add(WorldBox(bx - 28f, bz + 24f, 22f, 8f, 5.5f, 2, 0.92f, 0.30f, 0.18f))
                    buildings.add(WorldBox(bx - 28f, bz + 35f, 22f, 8f, 5.5f, 2, 0.18f, 0.48f, 0.78f))
                    props.add(WorldProp(bx + 26f, bz - 26f, 15f, 2, 0f, 0.86f, 0.82f, 0.74f))
                    props.add(WorldProp(bx + 42f, bz - 26f, 20f, 2, 0f, 0.78f, 0.76f, 0.70f))
                } else {
                    // Warm European/Rockport Historic Brick Old Town
                    val hA = 18f + (seed * 4f)
                    val hB = 26f + ((seed + 2) % 5) * 5f
                    val hC = 16f + ((seed + 4) % 4) * 6f
                    buildings.add(WorldBox(bx - 26f, bz - 24f, 44f, 42f, hA, 1, 1.04f, 0.90f, 0.78f))
                    buildings.add(WorldBox(bx + 25f, bz - 24f, 42f, 44f, hB, 1, 0.96f, 0.82f, 0.70f))
                    buildings.add(WorldBox(bx, bz + 28f, 88f, 36f, hC, 1, 0.94f, 0.86f, 0.78f))
                }
            }
        }
    }

    private fun buildDriftPlaza(bx: Float, bz: Float) {
        // Wide open docks drift arena with bold red/blue/amber shipping containers
        buildings.add(WorldBox(bx - 48f, bz, 8f, 64f, 6f, 2, 0.92f, 0.34f, 0.18f))
        buildings.add(WorldBox(bx, bz + 48f, 64f, 8f, 6f, 2, 0.18f, 0.50f, 0.82f))
        buildings.add(WorldBox(bx + 48f, bz - 24f, 8f, 32f, 5.5f, 2, 0.94f, 0.68f, 0.16f))
        props.add(WorldProp(bx, bz, 12f, 2, 0f, 0.92f, 0.68f, 0.26f))
        // Drift ring red/white curb accents
        buildings.add(WorldBox(bx - 20f, bz - 20f, 18f, 2.2f, 0.32f, 4, solid = false))
        buildings.add(WorldBox(bx + 20f, bz + 20f, 18f, 2.2f, 0.32f, 4, solid = false))
    }

    private fun buildGravelYard(bx: Float, bz: Float) {
        // Open industrial shortcut block with small containers flanking the diagonal dirt trail
        buildings.add(WorldBox(bx - 36f, bz - 32f, 22f, 10f, 5.5f, 2, 0.90f, 0.36f, 0.18f))
        buildings.add(WorldBox(bx + 36f, bz + 34f, 22f, 10f, 5.5f, 2, 0.20f, 0.52f, 0.78f))
        props.add(WorldProp(bx - 34f, bz + 28f, 1.3f, 0, 0f, 0.88f, 0.48f, 0.14f))
        props.add(WorldProp(bx + 32f, bz - 28f, 1.25f, 0, 0f, 0.92f, 0.66f, 0.16f))
    }

    private fun buildParkPlaza(bx: Float, bz: Float) {
        // Rich autumn forest flanking the diagonal dirt shortcut!
        val offsets = arrayOf(
            -44f to -40f, -14f to -44f, 38f to -42f, 42f to -14f,
            -44f to 14f, -38f to 42f, 14f to 44f, 42f to 40f,
            -26f to 28f, 26f to -28f, -40f to -18f, 36f to 18f
        )
        for ((ox, oz) in offsets) {
            val autumn = (abs(ox + oz * 2f).toInt() % 4)
            val (r, g, b) = when (autumn) {
                0 -> Triple(0.88f, 0.32f, 0.12f) // fiery crimson maple
                1 -> Triple(0.94f, 0.54f, 0.14f) // blazing amber
                2 -> Triple(0.94f, 0.74f, 0.18f) // golden birch
                else -> Triple(0.50f, 0.48f, 0.20f) // deep olive
            }
            props.add(WorldProp(bx + ox, bz + oz, 1.25f, 0, 0f, r, g, b))
        }
    }

    private fun buildWaterfrontAndCurbs() {
        // Harbor ocean/bay framing the east and north coastline outside the ring highway!
        buildings.add(WorldBox(495f, 0f, 230f, 1100f, 0.1f, 5, 0.92f, 0.96f, 1.0f, solid = false))
        buildings.add(WorldBox(0f, -495f, 1100f, 230f, 0.1f, 5, 0.92f, 0.96f, 1.0f, solid = false))

        // Red & white motorsport apex rumble curbs around major expressway corners!
        val corners = arrayOf(-300f to -300f, 300f to -300f, 300f to 300f, -300f to 300f)
        for ((cx, cz) in corners) {
            val sx = if (cx > 0) 1f else -1f
            val sz = if (cz > 0) 1f else -1f
            buildings.add(WorldBox(cx + sx * 16f, cz, 2.2f, 36f, 0.36f, 4, solid = false))
            buildings.add(WorldBox(cx, cz + sz * 16f, 36f, 2.2f, 0.36f, 4, solid = false))
        }
    }

    private fun buildOuterPerimeter() {
        val edge = 368f
        val wallLen = edge * 2f + 16f
        buildings.add(WorldBox(0f, -edge, wallLen, 10f, 3.8f, 3, 0.84f, 0.78f, 0.68f))
        buildings.add(WorldBox(0f, edge, wallLen, 10f, 3.8f, 3, 0.84f, 0.78f, 0.68f))
        buildings.add(WorldBox(-edge, 0f, 10f, wallLen, 3.8f, 3, 0.84f, 0.78f, 0.68f))
        buildings.add(WorldBox(edge, 0f, 10f, wallLen, 3.8f, 3, 0.84f, 0.78f, 0.68f))
    }

    private fun buildRamps() {
        ramps.add(JumpRamp(225f, 196f, 12f, 18f, 3.6f, alongX = false, dirSign = -1f))
        ramps.add(JumpRamp(-75f, 300f, 10f, 16f, 2.8f, alongX = true, dirSign = 1f))
        ramps.add(JumpRamp(150f, 75f, 9f, 15f, 2.6f, alongX = false, dirSign = 1f))
        ramps.add(JumpRamp(-300f, -75f, 10f, 16f, 2.8f, alongX = false, dirSign = -1f))
    }

    private fun buildSpeedTraps() {
        speedTraps.add(SpeedTrap(0, "ГОЛОВНИЙ ПРОСПЕКТ", 0f, -150f, alongX = true))
        speedTraps.add(SpeedTrap(1, "ПІВНІЧНА ТРАСА", 0f, -300f, alongX = true))
        speedTraps.add(SpeedTrap(2, "СХІДНА МАГІСТРАЛЬ", 300f, 0f, alongX = false))
        speedTraps.add(SpeedTrap(3, "ЗАХІДНИЙ ШОСЕ", -300f, 75f, alongX = false))
    }

    private fun buildRaceLoop() {
        raceCheckpoints.add(Checkpoint(0f, 75f, 20f))
        raceCheckpoints.add(Checkpoint(0f, 225f, 20f))
        raceCheckpoints.add(Checkpoint(75f, 300f, 22f))
        raceCheckpoints.add(Checkpoint(225f, 300f, 22f))
        raceCheckpoints.add(Checkpoint(300f, 225f, 22f))
        raceCheckpoints.add(Checkpoint(300f, 0f, 22f))
        raceCheckpoints.add(Checkpoint(300f, -225f, 22f))
        raceCheckpoints.add(Checkpoint(150f, -300f, 22f))
        raceCheckpoints.add(Checkpoint(-75f, -300f, 22f))
        raceCheckpoints.add(Checkpoint(-300f, -225f, 22f))
        raceCheckpoints.add(Checkpoint(-300f, 0f, 22f))
        raceCheckpoints.add(Checkpoint(-150f, 0f, 22f))
    }

    private fun buildProps() {
        // Overhead steel highway gantries spanning major expressways for speed landmarks!
        props.add(WorldProp(0f, 95f, 1f, 3, 0f, 0.25f, 0.50f, 0.36f))
        props.add(WorldProp(0f, -220f, 1f, 3, 0f, 0.25f, 0.50f, 0.36f))
        props.add(WorldProp(300f, 120f, 1f, 3, 0f, 0.22f, 0.42f, 0.58f))
        props.add(WorldProp(-300f, -180f, 1f, 3, 0f, 0.72f, 0.44f, 0.14f))
        props.add(WorldProp(-180f, 300f, 1f, 3, 90f, 0.25f, 0.50f, 0.36f))
        props.add(WorldProp(180f, -300f, 1f, 3, 90f, 0.72f, 0.44f, 0.14f))

        // Boulevard lampposts
        for (coord in roadCoords) {
            for (pos in -260..260 step 100) {
                if (abs(pos) < 35) continue
                props.add(WorldProp(coord + 15.5f, pos.toFloat(), 1f, 1, -90f))
            }
        }
        // Autumn trees bordering the outer ring expressway
        for (pos in -340..340 step 55) {
            val pick = abs(pos / 55) % 4
            val (r, g, b) = when (pick) {
                0 -> Triple(0.88f, 0.32f, 0.12f)
                1 -> Triple(0.94f, 0.54f, 0.14f)
                2 -> Triple(0.92f, 0.72f, 0.20f)
                else -> Triple(0.50f, 0.46f, 0.20f)
            }
            props.add(WorldProp(pos.toFloat(), -336f, 1.25f, 0, 0f, r, g, b))
            props.add(WorldProp(pos.toFloat(), 336f, 1.25f, 0, 0f, r, g, b))
            props.add(WorldProp(-336f, pos.toFloat(), 1.25f, 0, 0f, r, g, b))
            props.add(WorldProp(336f, pos.toFloat(), 1.25f, 0, 0f, r, g, b))
        }
    }

    fun getSurfaceAt(x: Float, z: Float): SurfaceType {
        // Drift Plaza is smooth high-grip asphalt
        if (x in 168f..282f && z in 168f..282f) return SurfaceType.ASPHALT

        // Check diagonal dirt park/industrial trails first
        for (r in roads) {
            if (r.type != RoadType.DIRT) continue
            val rad = -r.yawDeg * (PI.toFloat() / 180f)
            val dx = x - r.x
            val dz = z - r.z
            val lx = dx * cos(rad) - dz * sin(rad)
            val lz = dx * sin(rad) + dz * cos(rad)
            if (abs(lx) <= r.width * 0.5f && abs(lz) <= r.length * 0.5f) {
                return SurfaceType.DIRT
            }
        }

        // Cobblestone Old Town roads
        if (abs(x - (-150f)) <= 11.5f || (abs(z) <= 11.5f && x in -310f..10f) || abs(z - (-150f)) <= 12f) {
            return SurfaceType.COBBLE
        }
        // Industrial Concrete Dock roads
        if (abs(x - 150f) <= 12f || (abs(z - 150f) <= 12f && x in 0f..310f) || (abs(z) <= 12f && x in 0f..310f)) {
            return SurfaceType.INDUSTRIAL
        }
        // Outer Ring Expressway & Downtown Grand Boulevard
        val halfRoad = 14f
        for (c in roadCoords) {
            if (abs(x - c) <= halfRoad || abs(z - c) <= halfRoad) {
                return SurfaceType.ASPHALT
            }
            if (abs(x - c) <= halfRoad + 2.8f || abs(z - c) <= halfRoad + 2.8f) {
                return SurfaceType.CURB
            }
        }
        return SurfaceType.GRASS
    }

    fun getGroundHeight(x: Float, z: Float): Float {
        for (ramp in ramps) {
            val hw = ramp.width * 0.5f
            val hl = ramp.length * 0.5f
            if (ramp.alongX) {
                if (abs(z - ramp.z) <= hw && abs(x - ramp.x) <= hl) {
                    val t = if (ramp.dirSign > 0f) {
                        (x - (ramp.x - hl)) / ramp.length
                    } else {
                        ((ramp.x + hl) - x) / ramp.length
                    }
                    return t.coerceIn(0f, 1f) * ramp.height
                }
            } else {
                if (abs(x - ramp.x) <= hw && abs(z - ramp.z) <= hl) {
                    val t = if (ramp.dirSign > 0f) {
                        (z - (ramp.z - hl)) / ramp.length
                    } else {
                        ((ramp.z + hl) - z) / ramp.length
                    }
                    return t.coerceIn(0f, 1f) * ramp.height
                }
            }
        }
        return 0f
    }

    /**
     * Fast raycast against solid building/barrier AABBs for AI whisker obstacle avoidance.
     * Returns distance to nearest hit in [0, maxDist], or maxDist if clear.
     */
    fun raycastWallDist(ox: Float, oz: Float, dirX: Float, dirZ: Float, maxDist: Float, margin: Float = 2.0f): Float {
        var best = maxDist
        val invX = if (abs(dirX) > 1e-5f) 1f / dirX else 1e9f
        val invZ = if (abs(dirZ) > 1e-5f) 1f / dirZ else 1e9f

        for (b in solidColliders) {
            val minX = b.minX - margin
            val maxX = b.maxX + margin
            val minZ = b.minZ - margin
            val maxZ = b.maxZ + margin

            val tx1 = (minX - ox) * invX
            val tx2 = (maxX - ox) * invX
            val tminX = minOf(tx1, tx2)
            val tmaxX = maxOf(tx1, tx2)

            val tz1 = (minZ - oz) * invZ
            val tz2 = (maxZ - oz) * invZ
            val tminZ = minOf(tz1, tz2)
            val tmaxZ = maxOf(tz1, tz2)

            val tEnter = maxOf(tminX, tminZ)
            val tExit = minOf(tmaxX, tmaxZ)
            if (tExit >= maxOf(tEnter, 0f) && tEnter < best) {
                if (tEnter > 0f) {
                    best = tEnter
                } else {
                    return 0f // Inside margin!
                }
            }
        }
        return best
    }

    fun isNearBuilding(x: Float, z: Float, margin: Float = 2.5f): Boolean {
        for (b in solidColliders) {
            if (x > b.minX - margin && x < b.maxX + margin &&
                z > b.minZ - margin && z < b.maxZ + margin
            ) return true
        }
        return false
    }
}
