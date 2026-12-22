package com.example.game.physics

import com.example.game.CarCustomization
import com.example.game.PerformanceUpgrades
import com.example.game.world.CityWorld
import com.example.game.world.SurfaceType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

data class CarInput(
    val throttle: Float = 0f,   // 0..1
    val brake: Float = 0f,      // 0..1
    val steer: Float = 0f,      // -1 left .. +1 right
    val handbrake: Boolean = false,
    val nos: Boolean = false
)

class VehicleState(
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yaw: Float = 0f,        // radians; 0 faces +Z, +yaw turns right toward +X? We use sin(yaw)=x, cos(yaw)=z
    var yawRate: Float = 0f,
    var steerAngle: Float = 0f, // visual front wheel angle (rad)
    var wheelSpin: Float = 0f,  // rad
    var bodyPitch: Float = 0f,  // squat/dive (rad)
    var bodyRoll: Float = 0f,   // corner roll (rad)
    var rpmRatio: Float = 0.12f,
    var gear: Int = 1,          // -1 = R, 0 = N, 1..6
    var nosFuel: Float = 1f,    // 0..1
    var isNosActive: Boolean = false,
    var isBraking: Boolean = false,
    var isDrifting: Boolean = false,
    var slipAngleDeg: Float = 0f,
    var isAirborne: Boolean = false,
    var lastGroundHeight: Float = 0f,
    var surface: SurfaceType = SurfaceType.ASPHALT,
    var collisionIntensity: Float = 0f
) {
    val speedMs: Float get() = sqrt(vx * vx + vz * vz)
    val speedKmh: Float get() = speedMs * 3.6f

    fun forwardX(): Float = sin(yaw)
    fun forwardZ(): Float = cos(yaw)
    // In right-handed OpenGL (forward=+Z, up=+Y), screen-right = forward × up = (-cos(yaw), 0, sin(yaw))
    fun rightX(): Float = -cos(yaw)
    fun rightZ(): Float = sin(yaw)

    fun forwardSpeed(): Float = vx * forwardX() + vz * forwardZ()
    fun lateralSpeed(): Float = vx * rightX() + vz * rightZ()

    fun reset(nx: Float, nz: Float, nyaw: Float) {
        x = nx; y = 0f; z = nz
        vx = 0f; vy = 0f; vz = 0f
        yaw = nyaw; yawRate = 0f
        steerAngle = 0f; bodyPitch = 0f; bodyRoll = 0f
        rpmRatio = 0.12f; gear = 1
        isAirborne = false; isDrifting = false; isNosActive = false
        lastGroundHeight = 0f; collisionIntensity = 0f
    }
}

object VehiclePhysics {
    private val gearRatios = floatArrayOf(0f, 3.6f, 2.35f, 1.65f, 1.24f, 0.96f, 0.78f)
    private val gearShiftSpeedKmh = floatArrayOf(0f, 52f, 96f, 145f, 198f, 255f, 390f)

    /**
     * Advances a vehicle by dt seconds using Pacejka-inspired slip, weight transfer,
     * 6-speed gearbox, drift physics, jump ramps, and building collision resolution.
     */
    fun step(
        car: VehicleState,
        input: CarInput,
        world: CityWorld,
        config: CarCustomization,
        upgrades: PerformanceUpgrades,
        dt: Float,
        radius: Float = 2.05f
    ) {
        val body = config.bodyType
        val engineMult = 1f + (upgrades.engineLevel - 1) * 0.11f
        val turboMult = 1f + (upgrades.turboLevel - 1) * 0.08f
        val tireMult = 1f + (upgrades.tiresLevel - 1) * 0.10f
        val suspMult = 1f + (upgrades.suspensionLevel - 1) * 0.09f
        val massReduction = 1f - (upgrades.chassisLevel - 1) * 0.045f

        val maxSpeedMs = (body.baseTopSpeedKmh * turboMult) / 3.6f
        val accelBase = (19.5f * body.basePower * engineMult) / massReduction
        val brakeForce = 30.0f * tireMult

        val surf = world.getSurfaceAt(car.x, car.z)
        car.surface = surf
        val surfaceGrip = when (surf) {
            SurfaceType.ASPHALT -> 1.0f
            SurfaceType.CURB -> 0.92f
            SurfaceType.GRASS -> 0.72f
        }
        val surfaceDrag = when (surf) {
            SurfaceType.ASPHALT -> 1.0f
            SurfaceType.CURB -> 1.15f
            SurfaceType.GRASS -> 2.15f
        }

        // Smooth front wheel steering response with speed-sensitive lock angle
        // In right-handed +Y up coords, +input.steer (Right) -> negative yaw rotation (clockwise from above)
        val speed = car.speedMs
        val maxSteerRad = (0.58f - (speed / 75f).coerceIn(0f, 0.30f))
        val targetSteer = -input.steer.coerceIn(-1f, 1f) * maxSteerRad
        val steerResp = (8.5f + 2.5f * suspMult) * dt
        car.steerAngle += (targetSteer - car.steerAngle) * steerResp.coerceIn(0f, 1f)

        val fwdX = car.forwardX(); val fwdZ = car.forwardZ()
        val rgtX = car.rightX(); val rgtZ = car.rightZ()

        var vFwd = car.vx * fwdX + car.vz * fwdZ
        var vLat = car.vx * rgtX + car.vz * rgtZ

        // Nitrous oxide logic
        val canNos = input.nos && car.nosFuel > 0.03f && input.throttle > 0.1f && !car.isBraking
        car.isNosActive = canNos
        if (canNos) {
            car.nosFuel = (car.nosFuel - dt * (0.28f / (0.85f + upgrades.turboLevel * 0.12f))).coerceAtLeast(0f)
        } else {
            val recharge = 0.045f + (if (car.isDrifting) 0.11f else 0f) + (if (speed > 38f) 0.025f else 0f)
            car.nosFuel = (car.nosFuel + dt * recharge).coerceAtMost(1f)
        }

        // Longitudinal forces (acceleration / braking / reverse)
        var longAccel = 0f
        car.isBraking = false
        if (!car.isAirborne) {
            if (input.throttle > 0.02f) {
                if (vFwd < -1.2f) {
                    longAccel += brakeForce * input.throttle
                    car.isBraking = true
                } else {
                    val speedRatio = (vFwd / maxSpeedMs).coerceIn(0f, 1.35f)
                    val powerCurve = (1.15f - 0.80f * speedRatio * speedRatio).coerceAtLeast(0.18f)
                    longAccel += accelBase * input.throttle * powerCurve
                    if (canNos) {
                        longAccel += (14.5f * turboMult)
                    }
                }
            }
            if (input.brake > 0.02f) {
                if (vFwd > 1.5f) {
                    longAccel -= brakeForce * input.brake
                    car.isBraking = true
                } else {
                    // Smooth reverse gear
                    longAccel -= 12.5f * input.brake
                    car.isBraking = true
                }
            }
            if (input.handbrake) {
                longAccel -= vFwd.coerceIn(-1f, 1f) * 8.5f
                car.isBraking = true
            }

            // Aerodynamic drag & rolling resistance
            val aeroDrag = 0.0044f * vFwd * abs(vFwd) * surfaceDrag
            val rollDrag = vFwd * (0.48f * surfaceDrag)
            longAccel -= (aeroDrag + rollDrag)

            vFwd += longAccel * dt
            val effMax = if (canNos) maxSpeedMs * 1.24f else maxSpeedMs
            vFwd = vFwd.coerceIn(-19f, effMax)

            // Realistic slip-angle & handbrake drift lateral grip
            val speedFactor = (abs(vFwd) / 7f).coerceIn(0f, 1f)
            val turnDir = if (vFwd >= -0.4f) 1f else -1f
            // Notice: input.steer = +1 turns RIGHT (+yaw when forward = +Z? Check: sin(+yaw) = +X = RIGHT!)
            val desiredYawRate = (vFwd / body.wheelbase) * sin(car.steerAngle) * (1.28f + 0.14f * suspMult) * turnDir
            val driftBoost = if (input.handbrake) 1.52f else 1.0f
            val targetYawRate = (desiredYawRate * driftBoost * speedFactor).coerceIn(-2.85f, 2.85f)

            val yawBlend = if (input.handbrake) 6.5f else (9.5f * suspMult)
            car.yawRate += (targetYawRate - car.yawRate) * (yawBlend * dt).coerceIn(0f, 1f)
            car.yaw += car.yawRate * dt

            // Lateral tire friction (Pacejka-like grip drop on handbrake / hard slide)
            val gripFactor = if (input.handbrake) {
                1.65f // Break traction cleanly for controlled drift!
            } else {
                val slipRatio = (abs(vLat) / 14f).coerceIn(0f, 1f)
                (7.8f * body.baseGrip * tireMult * surfaceGrip) * (1.0f - 0.36f * slipRatio)
            }
            val latDecay = kotlin.math.exp(-gripFactor * dt)
            // Add slight tail-out impulse when turning hard with handbrake
            if (input.handbrake && abs(vFwd) > 7f) {
                vLat += car.steerAngle * abs(vFwd) * 0.42f * dt
            }
            vLat *= latDecay

            // Reconstruct world velocity from updated heading
            val nfX = car.forwardX(); val nfZ = car.forwardZ()
            val nrX = car.rightX(); val nrZ = car.rightZ()
            car.vx = nfX * vFwd + nrX * vLat
            car.vz = nfZ * vFwd + nrZ * vLat

            // Slip angle & drift detection
            val velAngle = atan2(car.vx, car.vz)
            var slip = velAngle - car.yaw
            while (slip > PI) slip -= (2.0 * PI).toFloat()
            while (slip < -PI) slip += (2.0 * PI).toFloat()
            car.slipAngleDeg = abs(slip * 180f / PI.toFloat())
            car.isDrifting = abs(vFwd) > 9f && (car.slipAngleDeg > 13f || (input.handbrake && abs(vLat) > 2.6f))
        } else {
            // Slight mid-air drag & control
            car.vx *= (1f - 0.12f * dt)
            car.vz *= (1f - 0.12f * dt)
            car.yaw -= input.steer * 0.45f * dt
            car.isDrifting = false
        }

        // Integrate position
        car.x += car.vx * dt
        car.z += car.vz * dt

        // Vertical jump ramp & gravity simulation
        val groundY = world.getGroundHeight(car.x, car.z)
        val groundSlope = (groundY - car.lastGroundHeight) / dt.coerceAtLeast(0.004f)
        if (!car.isAirborne) {
            if (groundY >= car.y - 0.35f) {
                car.y = groundY
                if (groundSlope > 2.5f && speed > 14f) {
                    car.vy = groundSlope.coerceIn(0f, 13.5f)
                } else if (car.lastGroundHeight > 1.0f && groundY < 0.25f && speed > 10f) {
                    // Launched off top edge of stunt ramp!
                    car.isAirborne = true
                    car.vy = (speed * 0.30f).coerceIn(5.5f, 12.5f)
                } else {
                    car.vy = 0f
                }
            } else {
                car.isAirborne = true
                car.vy = groundSlope.coerceAtLeast(1.5f)
            }
        } else {
            car.vy -= 21.5f * dt // gravity
            car.y += car.vy * dt
            if (car.y <= groundY) {
                car.y = groundY
                if (car.vy < -5f) {
                    car.bodyPitch += 0.08f
                    car.collisionIntensity = maxOf(car.collisionIntensity, (-car.vy / 22f).coerceIn(0f, 0.5f))
                }
                car.vy = 0f
                car.isAirborne = false
            }
        }
        car.lastGroundHeight = groundY

        // Wheel spin animation
        car.wheelSpin += (vFwd / body.wheelRadius) * dt

        // Dynamic chassis weight transfer (squat/dive pitch & cornering roll)
        val targetPitch = if (car.isAirborne) {
            (-car.vy * 0.025f).coerceIn(-0.22f, 0.22f)
        } else {
            (-longAccel * 0.0042f).coerceIn(-0.075f, 0.075f)
        }
        val targetRoll = (car.yawRate * vFwd * 0.0022f).coerceIn(-0.085f, 0.085f)
        car.bodyPitch += (targetPitch - car.bodyPitch) * (8f * dt).coerceIn(0f, 1f)
        car.bodyRoll += (targetRoll - car.bodyRoll) * (9f * dt).coerceIn(0f, 1f)

        // 6-speed automatic gearbox & engine RPM curve
        val kmh = abs(vFwd) * 3.6f
        if (vFwd < -0.6f) {
            car.gear = -1
            car.rpmRatio = (0.20f + (kmh / 65f) * 0.72f).coerceIn(0.18f, 0.98f)
        } else if (kmh < 2.5f && input.throttle < 0.05f) {
            car.gear = 0
            car.rpmRatio += (0.14f - car.rpmRatio) * (8f * dt).coerceIn(0f, 1f)
        } else {
            var g = 1
            while (g < 6 && kmh > gearShiftSpeedKmh[g]) g++
            car.gear = g
            val lo = gearShiftSpeedKmh[g - 1]
            val hi = gearShiftSpeedKmh[g]
            val band = ((kmh - lo) / (hi - lo).coerceAtLeast(1f)).coerceIn(0f, 1f)
            val targetRpm = (0.34f + band * 0.62f + if (canNos) 0.06f else 0f).coerceIn(0.18f, 1.0f)
            car.rpmRatio += (targetRpm - car.rpmRatio) * (11f * dt).coerceIn(0f, 1f)
        }

        // Decay collision shake
        car.collisionIntensity = (car.collisionIntensity - dt * 2.4f).coerceAtLeast(0f)

        // Resolve collisions against city buildings & perimeter barriers
        resolveWorldCollisions(car, world, radius)

        // Safety clamp inside outer world bounds
        val bound = world.halfSize - 55f
        car.x = car.x.coerceIn(-bound, bound)
        car.z = car.z.coerceIn(-bound, bound)
    }

    private fun resolveWorldCollisions(car: VehicleState, world: CityWorld, radius: Float) {
        for (box in world.solidColliders) {
            if (car.y > box.h + 0.5f) continue
            val closestX = car.x.coerceIn(box.minX, box.maxX)
            val closestZ = car.z.coerceIn(box.minZ, box.maxZ)
            val dx = car.x - closestX
            val dz = car.z - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                val dist = sqrt(distSq)
                val nx: Float
                val nz: Float
                val overlap: Float
                if (dist > 0.001f) {
                    nx = dx / dist
                    nz = dz / dist
                    overlap = radius - dist
                } else {
                    // Fallback push out toward nearest edge
                    val dMinX = abs(car.x - box.minX)
                    val dMaxX = abs(box.maxX - car.x)
                    val dMinZ = abs(car.z - box.minZ)
                    val dMaxZ = abs(box.maxZ - car.z)
                    val m = min(min(dMinX, dMaxX), min(dMinZ, dMaxZ))
                    when (m) {
                        dMinX -> { nx = -1f; nz = 0f }
                        dMaxX -> { nx = 1f; nz = 0f }
                        dMinZ -> { nx = 0f; nz = -1f }
                        else -> { nx = 0f; nz = 1f }
                    }
                    overlap = radius + 0.2f
                }

                car.x += nx * overlap
                car.z += nz * overlap

                val vn = car.vx * nx + car.vz * nz
                if (vn < 0f) {
                    val impact = abs(vn)
                    // Elastic bounce + preserve sliding momentum along wall!
                    car.vx -= 1.32f * vn * nx
                    car.vz -= 1.32f * vn * nz
                    car.vx *= 0.88f
                    car.vz *= 0.88f
                    if (impact > 4.5f) {
                        car.collisionIntensity = maxOf(
                            car.collisionIntensity,
                            (impact / 26f).coerceIn(0.15f, 1.0f)
                        )
                    }
                }
            }
        }
    }

    fun resolveCarToCar(a: VehicleState, b: VehicleState, minDist: Float = 3.2f, massRatioA: Float = 0.5f): Float {
        val dx = a.x - b.x
        val dz = a.z - b.z
        val distSq = dx * dx + dz * dz
        if (distSq < minDist * minDist && distSq > 0.0001f) {
            val dist = sqrt(distSq)
            val nx = dx / dist
            val nz = dz / dist
            val overlap = minDist - dist
            val moveA = 1f - massRatioA
            val moveB = massRatioA
            a.x += nx * overlap * moveA
            a.z += nz * overlap * moveA
            b.x -= nx * overlap * moveB
            b.z -= nz * overlap * moveB

            val rvx = a.vx - b.vx
            val rvz = a.vz - b.vz
            val vn = rvx * nx + rvz * nz
            if (vn < 0f) {
                val j = -1.35f * vn
                a.vx += j * nx * moveA
                a.vz += j * nz * moveA
                b.vx -= j * nx * moveB
                b.vz -= j * nz * moveB
                return abs(vn)
            }
        }
        return 0f
    }
}
