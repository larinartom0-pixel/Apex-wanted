package com.example.game.ai

import com.example.game.physics.CarInput
import com.example.game.physics.VehicleState
import com.example.game.world.CityWorld
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class BotBrain {
    var stuckTimer: Float = 0f
    var reverseTimer: Float = 0f
    var reverseSteerDir: Float = 1f
}

/**
 * Smart obstacle-avoiding AI controller with:
 * - 5-ray forward whisker sensors against all city buildings & barriers
 * - Smooth avoidance blending BEFORE colliding with corners/walls
 * - Automatic stuck detection & reverse-and-clear recovery so bots never stall against walls
 * - Dynamic corner braking & handbrake J-turns for aggressive police pursuit
 */
object BotAi {

    fun computeInput(
        bot: VehicleState,
        brain: BotBrain,
        targetX: Float,
        targetZ: Float,
        world: CityWorld,
        dt: Float,
        maxThrottle: Float = 0.96f,
        allowNos: Boolean = false,
        aggressiveTurn: Boolean = false
    ): CarInput {
        if (bot.isFlipped) {
            brain.stuckTimer = 0f
            brain.reverseTimer = 0f
            return CarInput()
        }

        val speed = bot.speedMs
        val vFwd = bot.forwardSpeed()

        // 1. Cast 5 forward whiskers relative to bot heading (right-handed: +angle = LEFT, -angle = RIGHT)
        val probeLen = (18f + speed * 0.65f).coerceIn(18f, 40f)
        val leftFar = castFeeler(bot, world, 0.95f, probeLen * 0.68f)
        val leftMid = castFeeler(bot, world, 0.44f, probeLen * 0.92f)
        val center = castFeeler(bot, world, 0.0f, probeLen)
        val rightMid = castFeeler(bot, world, -0.44f, probeLen * 0.92f)
        val rightFar = castFeeler(bot, world, -0.95f, probeLen * 0.68f)

        // 2. If currently executing reverse-and-clear recovery
        if (brain.reverseTimer > 0f) {
            brain.reverseTimer -= dt
            return CarInput(
                throttle = 0f,
                brake = 0.88f,
                steer = brain.reverseSteerDir,
                handbrake = false,
                nos = false
            )
        }

        // 3. Detect if bot is pinned / stuck against a wall or barrier
        val blockedAhead = center < 7.5f || (leftMid < 5.5f && rightMid < 5.5f)
        if ((speed < 3.2f || (blockedAhead && vFwd < 4.5f))) {
            brain.stuckTimer += dt
            if (brain.stuckTimer >= 0.55f) {
                brain.stuckTimer = 0f
                brain.reverseTimer = 1.15f
                // Steer wheels away from more blocked side while backing up
                val leftOpen = leftFar + leftMid
                val rightOpen = rightFar + rightMid
                // Note: while reversing, +steer turns tail left (nose right)
                brain.reverseSteerDir = if (leftOpen > rightOpen) 0.95f else -0.95f
                return CarInput(throttle = 0f, brake = 0.85f, steer = brain.reverseSteerDir)
            }
        } else {
            brain.stuckTimer = (brain.stuckTimer - dt * 1.8f).coerceAtLeast(0f)
        }

        // 4. Target heading error (+err = target is LEFT, -err = target is RIGHT)
        val desiredYaw = atan2(targetX - bot.x, targetZ - bot.z)
        val err = wrapAngle(desiredYaw - bot.yaw)
        // VehiclePhysics: +steer -> right (-yaw), so targetSteer = -err * k
        var steer = (-err * 2.25f).coerceIn(-1f, 1f)

        // 5. Smooth obstacle avoidance override from whiskers
        val leftRisk = (1f - (leftMid / (probeLen * 0.92f))).coerceIn(0f, 1f) * 1.25f +
            (1f - (leftFar / (probeLen * 0.68f))).coerceIn(0f, 1f) * 0.70f
        val rightRisk = (1f - (rightMid / (probeLen * 0.92f))).coerceIn(0f, 1f) * 1.25f +
            (1f - (rightFar / (probeLen * 0.68f))).coerceIn(0f, 1f) * 0.70f
        val centerRisk = (1f - (center / probeLen)).coerceIn(0f, 1f)

        // Positive risk on left -> push steer RIGHT (+1); risk on right -> push steer LEFT (-1)
        var avoidSteer = (leftRisk - rightRisk) * 1.45f
        if (centerRisk > 0.35f) {
            // Force decisive turn toward whichever side is more open!
            val dir = if ((leftFar + leftMid) >= (rightFar + rightMid)) -1f else 1f
            avoidSteer += dir * centerRisk * 1.4f
        }
        val obstacleBlend = maxOf(centerRisk, maxOf(leftRisk, rightRisk) * 0.55f).coerceIn(0f, 1f)
        steer = (steer * (1f - obstacleBlend * 0.85f) + avoidSteer).coerceIn(-1f, 1f)

        // 6. Throttle / corner braking / handbrake J-turn
        val absErr = abs(err)
        val shouldBrake = (absErr > 1.35f && vFwd > 15f) || (center < 11f && vFwd > 14f)
        val handbrakeTurn = aggressiveTurn && absErr > 1.75f && vFwd > 11f && center > 8f
        val throttle = when {
            shouldBrake -> 0f
            centerRisk > 0.65f -> 0.48f
            absErr > 0.85f -> 0.68f
            else -> maxThrottle
        }

        val useNos = allowNos && centerRisk < 0.25f && absErr < 0.28f && vFwd > 14f
        return CarInput(
            throttle = throttle,
            brake = if (shouldBrake) 0.65f else 0f,
            steer = steer,
            handbrake = handbrakeTurn,
            nos = useNos
        )
    }

    private fun castFeeler(bot: VehicleState, world: CityWorld, relYaw: Float, dist: Float): Float {
        val ang = bot.yaw + relYaw
        val dx = sin(ang)
        val dz = cos(ang)
        return world.raycastWallDist(bot.x, bot.z, dx, dz, dist, margin = 2.15f)
    }

    private fun wrapAngle(a: Float): Float {
        var r = a
        while (r > PI) r -= (2.0 * PI).toFloat()
        while (r < -PI) r += (2.0 * PI).toFloat()
        return r
    }
}
