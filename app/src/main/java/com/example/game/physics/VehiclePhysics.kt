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
    var yaw: Float = 0f,        // radians; 0 faces +Z, +yaw turns LEFT (CCW from top)
    var yawRate: Float = 0f,
    var steerAngle: Float = 0f, // visual front wheel angle (rad)
    var wheelSpin: Float = 0f,  // rad
    var bodyPitch: Float = 0f,  // squat/dive or end-over-end flip (rad)
    var bodyPitchVel: Float = 0f,
    var bodyRoll: Float = 0f,   // corner roll or full 180° barrel roll! (rad)
    var bodyRollVel: Float = 0f,
    var isFlipped: Boolean = false,
    var flipTimer: Float = 0f,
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
    var collisionIntensity: Float = 0f,
    var lastSurfaceRumble: Float = 0f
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
        steerAngle = 0f
        bodyPitch = 0f; bodyPitchVel = 0f
        bodyRoll = 0f; bodyRollVel = 0f
        isFlipped = false; flipTimer = 0f
        rpmRatio = 0.12f; gear = 1
        isAirborne = false; isDrifting = false; isNosActive = false
        lastGroundHeight = 0f; collisionIntensity = 0f
    }
}

/**
 * 6-DOF arcade-sim vehicle physics engine with:
 * - Combined Friction Ellipse (throttle/braking eats lateral tire grip -> natural high-speed oversteer!)
 * - Real dynamic weight transfer & progressive cornering body roll
 * - True Rollover / Flip physics (hard side impacts, curbs, extreme G-force spins can tip & flip cars!)
 * - Rotational spin impulses on wall & car-to-car PIT collisions
 * - Distinct grip, drag & rumble across Expressway, Cobblestone, Industrial Concrete, Dirt, and Grass
 */
object VehiclePhysics {
    private val gearShiftSpeedKmh = floatArrayOf(0f, 52f, 96f, 145f, 198f, 255f, 390f)

    fun step(
        car: VehicleState,
        input: CarInput,
        world: CityWorld,
        config: CarCustomization,
        upgrades: PerformanceUpgrades,
        dt: Float,
        radius: Float = 2.05f,
        canFlip: Boolean = true
    ) {
        val body = config.bodyType
        val engineMult = 1f + (upgrades.engineLevel - 1) * 0.11f
        val turboMult = 1f + (upgrades.turboLevel - 1) * 0.08f
        val tireMult = 1f + (upgrades.tiresLevel - 1) * 0.10f
        val suspMult = 1f + (upgrades.suspensionLevel - 1) * 0.09f
        val massReduction = 1f - (upgrades.chassisLevel - 1) * 0.045f

        val maxSpeedMs = (body.baseTopSpeedKmh * turboMult) / 3.6f
        val accelBase = (20.5f * body.basePower * engineMult) / massReduction
        val brakeForce = 31.0f * tireMult

        val surf = world.getSurfaceAt(car.x, car.z)
        car.surface = surf
        val surfaceGrip = when (surf) {
            SurfaceType.ASPHALT -> 1.0f
            SurfaceType.INDUSTRIAL -> 0.94f
            SurfaceType.COBBLE -> 0.86f
            SurfaceType.CURB -> 0.82f
            SurfaceType.DIRT -> 0.72f
            SurfaceType.GRASS -> 0.64f
        }
        val surfaceDrag = when (surf) {
            SurfaceType.ASPHALT -> 1.0f
            SurfaceType.INDUSTRIAL -> 1.04f
            SurfaceType.COBBLE -> 1.12f
            SurfaceType.CURB -> 1.24f
            SurfaceType.DIRT -> 1.48f
            SurfaceType.GRASS -> 2.15f
        }

        // Cobble / curb / dirt micro-rumble feedback
        val spd = car.speedMs
        car.lastSurfaceRumble = when (surf) {
            SurfaceType.COBBLE, SurfaceType.CURB -> (spd / 35f).coerceIn(0f, 1f) * 0.018f
            SurfaceType.DIRT, SurfaceType.GRASS -> (spd / 28f).coerceIn(0f, 1f) * 0.025f
            else -> 0f
        }

        // If car is flipped onto its side/roof, slide on roof with sparks & auto-right after ~2.1s!
        if (car.isFlipped) {
            car.flipTimer += dt
            car.isDrifting = false
            car.isNosActive = false
            car.vx *= kotlin.math.exp(-1.55f * dt)
            car.vz *= kotlin.math.exp(-1.55f * dt)
            car.x += car.vx * dt
            car.z += car.vz * dt
            car.yawRate *= kotlin.math.exp(-1.8f * dt)
            car.yaw += car.yawRate * dt

            // Settle upside down near ±PI
            val targetFlipRoll = if (car.bodyRoll >= 0f) PI.toFloat() else -PI.toFloat()
            val rollErr = targetFlipRoll - car.bodyRoll
            car.bodyRollVel += (rollErr * 18f - car.bodyRollVel * 5.2f) * dt
            car.bodyRoll += car.bodyRollVel * dt
            car.bodyPitch += (0f - car.bodyPitch) * (4f * dt).coerceIn(0f, 1f)

            val groundY = world.getGroundHeight(car.x, car.z)
            if (car.y > groundY) {
                car.vy -= 21.5f * dt
                car.y += car.vy * dt
                if (car.y < groundY) {
                    car.y = groundY
                    car.vy = -car.vy * 0.25f
                    if (abs(car.vy) < 1.2f) car.vy = 0f
                }
            } else {
                car.y = groundY
            }

            if (spd > 5f) {
                car.collisionIntensity = maxOf(car.collisionIntensity, 0.22f)
            }
            resolveWorldCollisions(car, world, radius)
            if (car.flipTimer >= 2.1f || (spd < 1.5f && car.flipTimer >= 1.2f)) {
                // Clean self-right bounce back onto wheels!
                car.isFlipped = false
                car.flipTimer = 0f
                car.bodyRoll = 0f
                car.bodyRollVel = 0f
                car.bodyPitch = 0f
                car.bodyPitchVel = 0f
                car.vy = 2.8f
                car.isAirborne = true
            }
            return
        }

        // Speed-sensitive steering lock
        // Right-handed +Y up coords: +input.steer (Right) -> negative yaw rotation (clockwise from top)
        val maxSteerRad = (0.60f - (spd / 78f).coerceIn(0f, 0.29f))
        val targetSteer = -input.steer.coerceIn(-1f, 1f) * maxSteerRad
        val steerResp = (9.0f + 2.6f * suspMult) * dt
        car.steerAngle += (targetSteer - car.steerAngle) * steerResp.coerceIn(0f, 1f)

        val fwdX = car.forwardX(); val fwdZ = car.forwardZ()
        val rgtX = car.rightX(); val rgtZ = car.rightZ()

        var vFwd = car.vx * fwdX + car.vz * fwdZ
        var vLat = car.vx * rgtX + car.vz * rgtZ
        val prevVLat = vLat

        // Nitrous Oxide boost
        val canNos = input.nos && car.nosFuel > 0.03f && input.throttle > 0.1f && !car.isBraking
        car.isNosActive = canNos
        if (canNos) {
            car.nosFuel = (car.nosFuel - dt * (0.27f / (0.85f + upgrades.turboLevel * 0.12f))).coerceAtLeast(0f)
        } else {
            val recharge = 0.045f + (if (car.isDrifting) 0.12f else 0f) + (if (spd > 38f) 0.025f else 0f)
            car.nosFuel = (car.nosFuel + dt * recharge).coerceAtMost(1f)
        }

        var longAccel = 0f
        var longLoad = 0f // 0..1 fraction of tire longitudinal grip used
        car.isBraking = false

        if (!car.isAirborne) {
            if (input.throttle > 0.02f) {
                if (vFwd < -1.2f) {
                    longAccel += brakeForce * input.throttle
                    longLoad = 0.65f * input.throttle
                    car.isBraking = true
                } else {
                    val speedRatio = (vFwd / maxSpeedMs).coerceIn(0f, 1.35f)
                    val powerCurve = (1.18f - 0.78f * speedRatio * speedRatio).coerceAtLeast(0.18f)
                    longAccel += accelBase * input.throttle * powerCurve
                    longLoad = (0.38f * input.throttle)
                    if (canNos) {
                        longAccel += (15.5f * turboMult)
                        longLoad = 0.62f
                    }
                }
            }
            if (input.brake > 0.02f) {
                if (vFwd > 1.5f) {
                    longAccel -= brakeForce * input.brake
                    longLoad = 0.72f * input.brake // trail-braking unloads rear & induces oversteer!
                    car.isBraking = true
                } else {
                    longAccel -= 13.0f * input.brake
                    car.isBraking = true
                }
            }
            if (input.handbrake) {
                longAccel -= vFwd.coerceIn(-1f, 1f) * 9.5f
                longLoad = 0.90f
                car.isBraking = true
            }

            // Aerodynamic drag & rolling resistance
            val aeroDrag = 0.0042f * vFwd * abs(vFwd) * surfaceDrag
            val rollDrag = vFwd * (0.45f * surfaceDrag)
            longAccel -= (aeroDrag + rollDrag)

            vFwd += longAccel * dt
            val effMax = if (canNos) maxSpeedMs * 1.25f else maxSpeedMs
            vFwd = vFwd.coerceIn(-20f, effMax)

            // Combined Friction Ellipse: high speed + hard steering + throttle/brake naturally breaks rear traction!
            val ellipseFactor = sqrt((1f - (longLoad * longLoad * 0.65f)).coerceAtLeast(0.28f))
            val speedOversteer = ((abs(vFwd) - 28f) / 48f).coerceIn(0f, 0.55f) * abs(input.steer)

            val speedFactor = (abs(vFwd) / 6.5f).coerceIn(0f, 1f)
            val turnDir = if (vFwd >= -0.4f) 1f else -1f
            val oversteerBoost = 1.0f + speedOversteer * 0.65f + (if (input.handbrake) 0.62f else 0f)
            val desiredYawRate = (vFwd / body.wheelbase) * sin(car.steerAngle) *
                (1.25f + 0.14f * suspMult) * oversteerBoost * turnDir
            val targetYawRate = (desiredYawRate * speedFactor).coerceIn(-3.1f, 3.1f)

            val yawBlend = if (input.handbrake || speedOversteer > 0.25f) 6.2f else (8.8f * suspMult)
            car.yawRate += (targetYawRate - car.yawRate) * (yawBlend * dt).coerceIn(0f, 1f)
            car.yaw += car.yawRate * dt

            // Lateral Pacejka-inspired grip (actually slides out at high speed or on dirt/cobble!)
            val baseLatGrip = (6.8f * body.baseGrip * tireMult * surfaceGrip) * ellipseFactor
            val slipRatio = (abs(vLat) / 13f).coerceIn(0f, 1f)
            val effectiveLatGrip = when {
                input.handbrake -> 1.35f // Deep smoky drift
                speedOversteer > 0.18f -> baseLatGrip * (1.0f - 0.58f * speedOversteer - 0.28f * slipRatio)
                else -> baseLatGrip * (1.0f - 0.36f * slipRatio)
            }

            // Natural centrifugal tail kick during hard high-speed turns!
            if (abs(vFwd) > 22f && abs(car.steerAngle) > 0.14f) {
                vLat += car.steerAngle * abs(vFwd) * (0.20f + speedOversteer * 0.48f) * dt
            }
            if (input.handbrake && abs(vFwd) > 6f) {
                vLat += car.steerAngle * abs(vFwd) * 0.52f * dt
            }

            vLat *= kotlin.math.exp(-effectiveLatGrip * dt)

            // Reconstruct world velocity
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
            car.isDrifting = abs(vFwd) > 9f && (car.slipAngleDeg > 11.5f || (input.handbrake && abs(vLat) > 2.2f))

            // REAL ROLL PHYSICS (spring-damper + lateral G-force tip torque!)
            val latAccel = (car.yawRate * vFwd) + ((vLat - prevVLat) / dt.coerceAtLeast(0.004f)) * 0.22f
            val curbSpike = if (surf == SurfaceType.CURB && abs(vLat) > 4f) (if (latAccel >= 0f) 1.55f else -1.55f) else 0f
            val rollTorque = (latAccel * 0.055f + curbSpike * (spd / 32f))
            // Soft restoring spring toward 0 + damping
            car.bodyRollVel += (rollTorque - car.bodyRoll * 18.0f - car.bodyRollVel * 5.2f) * dt
            car.bodyRoll += car.bodyRollVel * dt

            // Subtle pitch squat / dive + micro rumble on cobble/dirt
            val targetPitch = (-longAccel * 0.0046f).coerceIn(-0.09f, 0.09f) +
                (sin(car.wheelSpin * 2.1f) * car.lastSurfaceRumble)
            car.bodyPitchVel += ((targetPitch - car.bodyPitch) * 24f - car.bodyPitchVel * 6.5f) * dt
            car.bodyPitch += car.bodyPitchVel * dt

            // TIP & FLIP check: extreme lateral roll past ~34° tips the car into a full rollover!
            if (canFlip && abs(car.bodyRoll) > 0.60f && spd > 18f) {
                car.isFlipped = true
                car.flipTimer = 0f
                car.bodyRollVel = if (car.bodyRoll > 0f) 5.2f else -5.2f
                car.vy = 4.2f
                car.isAirborne = true
                car.collisionIntensity = maxOf(car.collisionIntensity, 0.85f)
            }
        } else {
            // Mid-air physics: preserve spin & slight roll/pitch dynamics
            car.vx *= (1f - 0.10f * dt)
            car.vz *= (1f - 0.10f * dt)
            car.yaw -= input.steer * 0.42f * dt
            car.yaw += car.yawRate * 0.5f * dt
            car.bodyRoll += car.bodyRollVel * dt
            car.bodyPitch += car.bodyPitchVel * dt
            car.bodyPitchVel += (-car.vy * 0.08f - car.bodyPitch * 2.5f) * dt
            car.isDrifting = false
        }

        // Integrate position
        car.x += car.vx * dt
        car.z += car.vz * dt

        // Vertical ramp launch & gravity
        val groundY = world.getGroundHeight(car.x, car.z)
        val groundSlope = (groundY - car.lastGroundHeight) / dt.coerceAtLeast(0.004f)
        if (!car.isAirborne) {
            if (groundY >= car.y - 0.35f) {
                car.y = groundY
                if (groundSlope > 2.5f && spd > 13f) {
                    car.vy = groundSlope.coerceIn(0f, 13.8f)
                } else if (car.lastGroundHeight > 1.0f && groundY < 0.25f && spd > 10f) {
                    car.isAirborne = true
                    car.vy = (spd * 0.32f).coerceIn(5.5f, 13.2f)
                    // Crooked ramp launch adds real dramatic corkscrew roll!
                    if (abs(car.slipAngleDeg) > 10f) {
                        car.bodyRollVel += (if (car.lateralSpeed() > 0f) 2.8f else -2.8f)
                    }
                } else {
                    car.vy = 0f
                }
            } else {
                car.isAirborne = true
                car.vy = groundSlope.coerceAtLeast(1.5f)
            }
        } else {
            car.vy -= 21.5f * dt
            car.y += car.vy * dt
            if (car.y <= groundY) {
                car.y = groundY
                if (car.vy < -5.5f) {
                    car.bodyPitchVel += 1.4f
                    car.collisionIntensity = maxOf(car.collisionIntensity, (-car.vy / 20f).coerceIn(0.18f, 0.7f))
                    // Landing badly tilted flips the car!
                    if (canFlip && abs(car.bodyRoll) > 0.56f) {
                        car.isFlipped = true
                        car.flipTimer = 0f
                        car.bodyRollVel = if (car.bodyRoll > 0f) 4.4f else -4.4f
                    }
                }
                car.vy = 0f
                car.isAirborne = false
            }
        }
        car.lastGroundHeight = groundY

        // Wheel spin
        car.wheelSpin += (vFwd / body.wheelRadius) * dt

        // 6-speed gearbox & RPM curve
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

        car.collisionIntensity = (car.collisionIntensity - dt * 2.4f).coerceAtLeast(0f)
        resolveWorldCollisions(car, world, radius)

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
                    overlap = radius + 0.25f
                }

                car.x += nx * overlap
                car.z += nz * overlap

                val vn = car.vx * nx + car.vz * nz
                if (vn < 0f) {
                    val impact = abs(vn)
                    car.vx -= 1.36f * vn * nx
                    car.vz -= 1.36f * vn * nz
                    car.vx *= 0.85f
                    car.vz *= 0.85f

                    // Add spin & roll impulse on hard glancing wall hits!
                    val sideDot = nx * car.rightX() + nz * car.rightZ()
                    if (impact > 5.0f) {
                        car.yawRate += sideDot * (impact * 0.08f)
                        car.bodyRollVel += -sideDot * (impact * 0.16f)
                        car.collisionIntensity = maxOf(
                            car.collisionIntensity,
                            (impact / 24f).coerceIn(0.18f, 1.0f)
                        )
                        if (impact > 24f && abs(sideDot) > 0.55f && !car.isFlipped) {
                            car.isFlipped = true
                            car.flipTimer = 0f
                            car.bodyRollVel = if (sideDot > 0f) -5.4f else 5.4f
                            car.vy = 3.8f
                            car.isAirborne = true
                        }
                    }
                }
            }
        }
    }

    /**
     * Realistic rigid-body car-to-car collision: exchanges momentum, induces PIT-maneuver spin,
     * and applies roll impulse so hard side hits can actually tip/flip rivals, police, or traffic!
     */
    fun resolveCarToCar(
        a: VehicleState,
        b: VehicleState,
        minDist: Float = 3.2f,
        massRatioA: Float = 0.5f
    ): Float {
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
                val j = -1.42f * vn
                a.vx += j * nx * moveA
                a.vz += j * nz * moveA
                b.vx -= j * nx * moveB
                b.vz -= j * nz * moveB

                val impact = abs(vn)
                // Real PIT spin & lateral roll torque on BOTH cars
                val sideA = nx * a.rightX() + nz * a.rightZ()
                val sideB = -nx * b.rightX() - nz * b.rightZ()
                a.yawRate += sideA * impact * 0.09f * moveA
                b.yawRate += sideB * impact * 0.16f * moveB
                a.bodyRollVel += -sideA * impact * 0.18f * moveA
                b.bodyRollVel += -sideB * impact * 0.28f * moveB

                // High-speed side slam can flip the lighter/hit car!
                if (impact > 18f && !b.isFlipped && abs(sideB) > 0.45f) {
                    b.isFlipped = true
                    b.flipTimer = 0f
                    b.bodyRollVel = if (sideB > 0f) -5.6f else 5.6f
                    b.vy = 4.6f
                    b.isAirborne = true
                }
                return impact
            }
        }
        return 0f
    }
}
