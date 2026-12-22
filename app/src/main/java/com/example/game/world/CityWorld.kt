package com.example.game.world

import kotlin.math.abs

enum class SurfaceType {
    ASPHALT,
    CURB,
    GRASS
}

data class WorldBox(
    val x: Float,
    val z: Float,
    val w: Float,
    val d: Float,
    val h: Float,
    val style: Int, // 0=glass, 1=brick, 2=industrial, 3=concrete curb/barrier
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

data class RoadSegment(
    val x: Float,
    val z: Float,
    val width: Float,
    val length: Float,
    val alongX: Boolean
)

data class JumpRamp(
    val x: Float,
    val z: Float,
    val width: Float,
    val length: Float,
    val height: Float,
    val alongX: Boolean,
    val dirSign: Float // +1 slopes toward +axis, -1 slopes toward -axis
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
    val type: Int, // 0=autumn tree, 1=lamp, 2=silo
    val yaw: Float = 0f,
    val tintR: Float = 1f,
    val tintG: Float = 1f,
    val tintB: Float = 1f
)

class CityWorld {
    val halfSize = 420f
    val roadWidth = 26f

    // Grid road centers along X and Z (creates grand Rockport-style boulevards + outer ring!)
    val roadCoords = floatArrayOf(-300f, -150f, 0f, 150f, 300f)

    val roads = ArrayList<RoadSegment>()
    val buildings = ArrayList<WorldBox>()
    val solidColliders = ArrayList<WorldBox>()
    val ramps = ArrayList<JumpRamp>()
    val speedTraps = ArrayList<SpeedTrap>()
    val raceCheckpoints = ArrayList<Checkpoint>()
    val props = ArrayList<WorldProp>()

    // Garage turntable showcase position (quiet golden plaza)
    val garagePosX = 0f
    val garagePosZ = 0f

    init {
        buildRoads()
        buildCityBlocks()
        buildOuterPerimeter()
        buildRamps()
        buildSpeedTraps()
        buildRaceLoop()
        buildProps()
        solidColliders.addAll(buildings.filter { it.solid })
    }

    private fun buildRoads() {
        val span = 660f
        for (coord in roadCoords) {
            // North-South avenues (along Z)
            roads.add(RoadSegment(coord, 0f, roadWidth, span, alongX = false))
            // East-West boulevards (along X)
            roads.add(RoadSegment(0f, coord, roadWidth, span, alongX = true))
        }
    }

    private fun buildCityBlocks() {
        // 4x4 city blocks between [-300, -150, 0, 150, 300]
        val centers = floatArrayOf(-225f, -75f, 75f, 225f)
        for (bi in centers.indices) {
            for (bj in centers.indices) {
                val bx = centers[bi]
                val bz = centers[bj]
                // Leave Industrial Drift Arena open in block (3, 3) -> (+225, +225)
                if (bi == 3 && bj == 3) {
                    buildDriftPlaza(bx, bz)
                    continue
                }
                // Autumn Park Plaza in block (1, 1) -> (-75, -75)
                if (bi == 1 && bj == 1) {
                    buildParkPlaza(bx, bz)
                    continue
                }
                // Concrete sidewalk base plinth
                buildings.add(
                    WorldBox(
                        x = bx, z = bz, w = 114f, d = 114f, h = 0.25f,
                        style = 3, tintR = 0.94f, tintG = 0.90f, tintB = 0.84f, solid = false
                    )
                )

                val seed = (bi * 17 + bj * 31) % 7
                val isDowntown = (bi == 1 || bi == 2) && (bj == 1 || bj == 2)
                val isIndustrial = bi == 3 || bj == 3

                if (isDowntown) {
                    // Tall sunlit glass & brick downtown towers
                    val h1 = 42f + (seed * 9f)
                    val h2 = 30f + ((seed + 3) % 5) * 11f
                    val h3 = 26f + ((seed + 5) % 4) * 10f
                    val h4 = 52f + ((seed + 2) % 4) * 12f
                    buildings.add(WorldBox(bx - 26f, bz - 26f, 44f, 44f, h1, 0, 0.96f, 0.92f, 0.88f))
                    buildings.add(WorldBox(bx + 26f, bz - 26f, 42f, 44f, h2, 1, 1.0f, 0.92f, 0.84f))
                    buildings.add(WorldBox(bx - 26f, bz + 26f, 44f, 42f, h3, 1, 0.92f, 0.86f, 0.80f))
                    buildings.add(WorldBox(bx + 26f, bz + 26f, 44f, 44f, h4, 0, 0.90f, 0.94f, 0.98f))
                } else if (isIndustrial) {
                    // Low warehouses, containers & silos
                    buildings.add(WorldBox(bx - 24f, bz - 28f, 54f, 38f, 14f, 2, 0.98f, 0.92f, 0.86f))
                    buildings.add(WorldBox(bx + 28f, bz + 24f, 38f, 52f, 16f, 2, 0.88f, 0.86f, 0.82f))
                    // Shipping containers
                    buildings.add(WorldBox(bx - 28f, bz + 24f, 22f, 8f, 5.5f, 2, 0.88f, 0.34f, 0.22f))
                    buildings.add(WorldBox(bx - 28f, bz + 35f, 22f, 8f, 5.5f, 2, 0.24f, 0.46f, 0.72f))
                    props.add(WorldProp(bx + 26f, bz - 26f, 14f, 2, 0f, 0.84f, 0.80f, 0.74f))
                    props.add(WorldProp(bx + 42f, bz - 26f, 18f, 2, 0f, 0.80f, 0.76f, 0.70f))
                } else {
                    // Mid-rise warm brick city district
                    val hA = 20f + (seed * 5f)
                    val hB = 28f + ((seed + 2) % 5) * 6f
                    val hC = 17f + ((seed + 4) % 4) * 7f
                    buildings.add(WorldBox(bx - 26f, bz - 24f, 44f, 42f, hA, 1, 1.0f, 0.94f, 0.86f))
                    buildings.add(WorldBox(bx + 25f, bz - 24f, 42f, 44f, hB, 0, 0.95f, 0.92f, 0.88f))
                    buildings.add(WorldBox(bx, bz + 28f, 88f, 36f, hC, 1, 0.94f, 0.88f, 0.80f))
                }
            }
        }
    }

    private fun buildDriftPlaza(bx: Float, bz: Float) {
        // Huge open tarmac drift yard with outer containers and central roundabout pillar
        buildings.add(WorldBox(bx - 48f, bz, 8f, 64f, 6f, 2, 0.90f, 0.36f, 0.18f))
        buildings.add(WorldBox(bx, bz + 48f, 64f, 8f, 6f, 2, 0.22f, 0.50f, 0.76f))
        props.add(WorldProp(bx, bz, 12f, 2, 0f, 0.92f, 0.68f, 0.26f))
    }

    private fun buildParkPlaza(bx: Float, bz: Float) {
        // Scenic autumn tree park for cutting across corners!
        val offsets = arrayOf(
            -38f to -38f, 0f to -40f, 38f to -38f,
            -40f to 0f, 40f to 0f,
            -38f to 38f, 0f to 40f, 38f to 38f,
            -18f to -18f, 22f to 16f
        )
        for ((ox, oz) in offsets) {
            val autumn = (abs(ox + oz).toInt() % 3)
            val (r, g, b) = when (autumn) {
                0 -> Triple(0.86f, 0.44f, 0.14f) // fiery amber
                1 -> Triple(0.92f, 0.66f, 0.18f) // golden birch
                else -> Triple(0.56f, 0.48f, 0.22f) // autumn olive
            }
            props.add(WorldProp(bx + ox, bz + oz, 1.15f, 0, 0f, r, g, b))
        }
    }

    private fun buildOuterPerimeter() {
        val edge = 368f
        val wallLen = edge * 2f + 16f
        buildings.add(WorldBox(0f, -edge, wallLen, 10f, 4.5f, 3, 0.84f, 0.78f, 0.68f))
        buildings.add(WorldBox(0f, edge, wallLen, 10f, 4.5f, 3, 0.84f, 0.78f, 0.68f))
        buildings.add(WorldBox(-edge, 0f, 10f, wallLen, 4.5f, 3, 0.84f, 0.78f, 0.68f))
        buildings.add(WorldBox(edge, 0f, 10f, wallLen, 4.5f, 3, 0.84f, 0.78f, 0.68f))
    }

    private fun buildRamps() {
        // Stunt ramp in Drift Plaza
        ramps.add(JumpRamp(225f, 196f, 12f, 18f, 3.6f, alongX = false, dirSign = -1f))
        // Highway jump ramp on South Straight
        ramps.add(JumpRamp(-75f, 300f, 10f, 16f, 2.8f, alongX = true, dirSign = 1f))
        // Downtown east boulevard ramp
        ramps.add(JumpRamp(150f, 75f, 9f, 15f, 2.6f, alongX = false, dirSign = 1f))
        // West straight ramp
        ramps.add(JumpRamp(-300f, -75f, 10f, 16f, 2.8f, alongX = false, dirSign = -1f))
    }

    private fun buildSpeedTraps() {
        speedTraps.add(SpeedTrap(0, "ГОЛОВНИЙ ПРОСПЕКТ", 0f, -150f, alongX = true))
        speedTraps.add(SpeedTrap(1, "ПІВНІЧНА ТРАСА", 0f, -300f, alongX = true))
        speedTraps.add(SpeedTrap(2, "СХІДНА МАГІСТРАЛЬ", 300f, 0f, alongX = false))
        speedTraps.add(SpeedTrap(3, "ЗАХІДНИЙ ШОСЕ", -300f, 75f, alongX = false))
    }

    private fun buildRaceLoop() {
        // Sweeping open-world Rockport circuit mixing fast highway & downtown corners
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
        // Boulevard lampposts and autumn trees lining outer highway
        for (coord in roadCoords) {
            for (pos in -260..260 step 100) {
                if (abs(pos) < 35) continue
                props.add(WorldProp(coord + 15.5f, pos.toFloat(), 1f, 1, -90f))
            }
        }
        // Autumn trees bordering the outer ring expressway
        for (pos in -340..340 step 55) {
            val pick = abs(pos / 55) % 3
            val (r, g, b) = when (pick) {
                0 -> Triple(0.84f, 0.42f, 0.14f)
                1 -> Triple(0.92f, 0.68f, 0.20f)
                else -> Triple(0.54f, 0.46f, 0.20f)
            }
            props.add(WorldProp(pos.toFloat(), -336f, 1.25f, 0, 0f, r, g, b))
            props.add(WorldProp(pos.toFloat(), 336f, 1.25f, 0, 0f, r, g, b))
            props.add(WorldProp(-336f, pos.toFloat(), 1.25f, 0, 0f, r, g, b))
            props.add(WorldProp(336f, pos.toFloat(), 1.25f, 0, 0f, r, g, b))
        }
    }

    fun getSurfaceAt(x: Float, z: Float): SurfaceType {
        // Drift Plaza is smooth asphalt
        if (x in 168f..282f && z in 168f..282f) return SurfaceType.ASPHALT
        val halfRoad = roadWidth * 0.5f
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

    /**
     * Returns terrain/ramp elevation Y and slope pitch bias at (x, z).
     */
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

    fun isNearBuilding(x: Float, z: Float, margin: Float = 2.5f): Boolean {
        for (b in solidColliders) {
            if (x > b.minX - margin && x < b.maxX + margin &&
                z > b.minZ - margin && z < b.maxZ + margin
            ) return true
        }
        return false
    }
}
