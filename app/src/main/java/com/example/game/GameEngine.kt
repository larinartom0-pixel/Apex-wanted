package com.example.game

import com.example.game.ai.BotAi
import com.example.game.ai.BotBrain
import com.example.game.audio.EngineAudio
import com.example.game.physics.CarInput
import com.example.game.physics.VehiclePhysics
import com.example.game.physics.VehicleState
import com.example.game.world.CityWorld
import com.example.game.world.SurfaceType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class PoliceUnit(
    val state: VehicleState,
    val brain: BotBrain = BotBrain(),
    var active: Boolean = false
)

class RivalUnit(
    val state: VehicleState,
    val config: CarCustomization,
    val brain: BotBrain = BotBrain(),
    var checkpointIdx: Int = 0,
    var lap: Int = 1,
    val basePace: Float = 0.92f
)

class TrafficUnit(
    val state: VehicleState,
    var cruiseSpeed: Float,
    val alongX: Boolean,
    val dir: Float,
    val laneCoord: Float,
    val r: Float,
    val g: Float,
    val b: Float,
    var knockedTimer: Float = 0f,
    var nearMissCooldown: Float = 0f
)

class FxParticle(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var life: Float = 0f,
    var maxLife: Float = 1f,
    var size: Float = 1f,
    var grow: Float = 1f,
    var r: Float = 1f,
    var g: Float = 1f,
    var b: Float = 1f,
    var a: Float = 0.6f
)

class SkidMark(
    var active: Boolean = false,
    var x: Float = 0f,
    var z: Float = 0f,
    var yaw: Float = 0f,
    var alpha: Float = 0.45f
)

class GameEngine(
    val storage: GameStorage,
    val audio: EngineAudio,
    private val onHudUpdate: (HudState) -> Unit
) {
    val world = CityWorld()
    val player = VehicleState(x = 0f, z = -30f, yaw = 0f)

    @Volatile var screen: GameScreen = GameScreen.TITLE
    @Volatile var cameraMode: CameraMode = CameraMode.CHASE
    @Volatile var garageYaw: Float = 0.65f
    @Volatile var garagePitch: Float = 0.24f

    @Volatile var carConfig: CarCustomization = storage.loadCarConfig()
    @Volatile var upgrades: PerformanceUpgrades = storage.loadUpgrades()
    @Volatile var ownedCars: Set<CarBodyType> = storage.loadOwnedCars()
    @Volatile var unlockedSpoilers: Set<SpoilerStyle> = storage.loadUnlockedSpoilers()
    @Volatile var cash: Int = storage.loadCash()
    @Volatile var bounty: Int = storage.loadBounty()
    @Volatile var bestTrapKmh: Int = storage.loadBestTrapKmh()
    @Volatile var audioMuted: Boolean = storage.loadAudioMuted()
    @Volatile var tiltSteering: Boolean = storage.loadTiltSteering()

    // Live inputs (written from UI thread)
    @Volatile var inputLeft: Boolean = false
    @Volatile var inputRight: Boolean = false
    @Volatile var inputThrottle: Boolean = false
    @Volatile var inputBrake: Boolean = false
    @Volatile var inputHandbrake: Boolean = false
    @Volatile var inputNos: Boolean = false
    @Volatile var tiltSteerValue: Float = 0f

    val police = ArrayList<PoliceUnit>()
    val rivals = ArrayList<RivalUnit>()
    val traffic = ArrayList<TrafficUnit>()
    val particles = Array(120) { FxParticle() }
    val skidMarks = Array(180) { SkidMark() }
    private var particleCursor = 0
    private var skidCursor = 0
    private var skidTimer = 0f
    private var smokeTimer = 0f

    var heatLevel = 0
    var pursuitTimer = 0f
    var bustProgress = 0f
    var evadeProgress = 0f
    var isEvading = false
    var sirenFlashTime = 0f

    var raceActive = false
    var raceCheckpointIdx = 0
    var raceLap = 1
    val raceTotalLaps = 2
    var raceTimeSec = 0f
    var racePosition = 1

    private var activeDriftScore = 0f
    private var driftEndGrace = 0f
    private var airTime = 0f
    private var wasFlipped = false
    private var hudPushTimer = 0f
    var titleOrbitAngle = 0f
    private var toastText: String? = null
    private var toastAccent = 0
    private var toastTimer = 0f
    var currentOutcome = EventOutcome.NONE
    var outcomeReward = 0
    var outcomeSubtitle = ""

    @Volatile var camX = 0f
    @Volatile var camY = 3.2f
    @Volatile var camZ = -38f
    @Volatile var camLookX = 0f
    @Volatile var camLookY = 1.0f
    @Volatile var camLookZ = -30f
    @Volatile var camFov = 62f

    private val trafficCfg = CarCustomization(bodyType = CarBodyType.COUPE_GTR)
    private val trafficUpg = PerformanceUpgrades(1, 1, 1, 1, 1)
    private val rng = Random(2026)

    init {
        audio.setMuted(audioMuted)
        spawnPolicePatrol()
        spawnTraffic()
        player.reset(0f, -20f, 0f)
    }

    private fun spawnPolicePatrol() {
        police.clear()
        police.add(PoliceUnit(VehicleState(x = 150f, z = -150f, yaw = 0f)))
        police.add(PoliceUnit(VehicleState(x = -150f, z = 150f, yaw = PI.toFloat())))
        police.add(PoliceUnit(VehicleState(x = 0f, z = -300f, yaw = (PI / 2).toFloat())))
        police.add(PoliceUnit(VehicleState(x = 300f, z = 0f, yaw = PI.toFloat())))
    }

    private fun spawnTraffic() {
        traffic.clear()
        val palette = listOf(
            Triple(0.76f, 0.74f, 0.70f),
            Triple(0.24f, 0.30f, 0.42f),
            Triple(0.58f, 0.24f, 0.20f),
            Triple(0.32f, 0.42f, 0.34f),
            Triple(0.84f, 0.68f, 0.32f),
            Triple(0.18f, 0.19f, 0.22f)
        )
        val lanes = listOf(
            Triple(true, 1f, -150f), Triple(true, -1f, 150f),
            Triple(true, 1f, -300f), Triple(true, -1f, 300f),
            Triple(false, 1f, 150f), Triple(false, -1f, -150f),
            Triple(false, 1f, 300f), Triple(false, -1f, -300f)
        )
        lanes.forEachIndexed { idx, (alongX, dir, coord) ->
            val col = palette[idx % palette.size]
            val p = -220f + idx * 60f
            val offset = dir * 6.5f
            val x = if (alongX) p else coord + offset
            val z = if (alongX) coord - offset else p
            val yaw = if (alongX) (if (dir > 0) (PI / 2).toFloat() else (-PI / 2).toFloat())
            else (if (dir > 0) 0f else PI.toFloat())
            val st = VehicleState(x = x, z = z, yaw = yaw)
            val spd = rng.nextFloat() * 6f + 13f
            st.vx = sin(yaw) * spd
            st.vz = cos(yaw) * spd
            traffic.add(TrafficUnit(st, spd, alongX, dir, coord, col.first, col.second, col.third))
        }
    }

    fun startFreeRoam() {
        currentOutcome = EventOutcome.NONE
        raceActive = false
        rivals.clear()
        screen = GameScreen.PLAYING
        showToast("ВІЛЬНИЙ ЗАЇЗД — СПРОБУЙ ГРУНТОВУ ЗРІЗКУ ТА ПОРТ", 0, 3.0f)
        pushHudSnapshot()
    }

    fun startRace() {
        currentOutcome = EventOutcome.NONE
        heatLevel = 0
        bustProgress = 0f
        evadeProgress = 0f
        isEvading = false
        police.forEach { it.active = false }

        player.reset(0f, 18f, 0f)
        player.nosFuel = 1f
        raceActive = true
        raceCheckpointIdx = 0
        raceLap = 1
        raceTimeSec = 0f
        racePosition = 4

        rivals.clear()
        val rivalPresets = listOf(
            Triple(CarBodyType.COUPE_GTR, 2, 0.90f),
            Triple(CarBodyType.V8_MUSCLE, 1, 0.96f),
            Triple(CarBodyType.APEX_HYPER, 3, 1.03f)
        )
        rivalPresets.forEachIndexed { i, (body, paintIdx, pace) ->
            val colOffset = if (i % 2 == 0) -4.2f else 4.2f
            val zOffset = 25f + i * 5f
            val cfg = CarCustomization(
                bodyType = body,
                paintIndex = paintIdx,
                accentIndex = (i + 1) % CarCatalog.accentColors.size,
                livery = LiveryStyle.STRIPES,
                spoiler = SpoilerStyle.GT_WING,
                rimColorIndex = 1
            )
            rivals.add(RivalUnit(VehicleState(x = colOffset, z = zOffset, yaw = 0f), cfg, BotBrain(), 0, 1, pace))
        }
        screen = GameScreen.PLAYING
        showToast("СТАРТ ГОНКИ! 2 КОЛА ПО МІСТУ", 1, 3.0f)
        pushHudSnapshot()
    }

    fun triggerPursuit() {
        if (heatLevel == 0) {
            heatLevel = 2
            pursuitTimer = 0f
            bustProgress = 0f
            evadeProgress = 0f
            isEvading = false
            activatePoliceNearPlayer(2)
            showToast("УВАГА! РОЗШУК РІВЕНЬ 2", 2, 3.0f)
        } else {
            heatLevel = (heatLevel + 1).coerceAtMost(5)
            activatePoliceNearPlayer(heatLevel.coerceAtMost(4))
            showToast("РІВЕНЬ РОЗШУКУ: $heatLevel", 2, 2.5f)
        }
        pushHudSnapshot()
    }

    private fun activatePoliceNearPlayer(count: Int) {
        for (i in 0 until count.coerceAtMost(police.size)) {
            val p = police[i]
            if (!p.active) {
                p.active = true
                p.brain.stuckTimer = 0f
                p.brain.reverseTimer = 0f
                val ang = player.yaw + PI.toFloat() + (i - 0.5f) * 0.55f
                val dist = 62f + i * 24f
                val sx = (player.x + sin(ang) * dist).coerceIn(-330f, 330f)
                val sz = (player.z + cos(ang) * dist).coerceIn(-330f, 330f)
                if (!world.isNearBuilding(sx, sz, 4f)) {
                    p.state.reset(sx, sz, atan2(player.x - sx, player.z - sz))
                } else {
                    p.state.reset(player.x - player.forwardX() * 45f, player.z - player.forwardZ() * 45f, player.yaw)
                }
            }
        }
    }

    fun respawnCar() {
        val snapX = world.roadCoords.minByOrNull { kotlin.math.abs(it - player.x) } ?: 0f
        val snapZ = world.roadCoords.minByOrNull { kotlin.math.abs(it - player.z) } ?: 0f
        val dx = kotlin.math.abs(player.x - snapX)
        val dz = kotlin.math.abs(player.z - snapZ)
        if (dx < dz) {
            player.reset(snapX, player.z, 0f)
        } else {
            player.reset(player.x, snapZ, (PI / 2).toFloat())
        }
        showToast("АВТО ПОВЕРНУТО НА ДОРОГУ", 0, 1.8f)
    }

    fun dismissOutcomeAndResume() {
        currentOutcome = EventOutcome.NONE
        if (heatLevel > 0) {
            heatLevel = 0
            bustProgress = 0f
            evadeProgress = 0f
            isEvading = false
            police.forEach { it.active = false }
        }
        pushHudSnapshot()
    }

    fun cycleCamera() {
        cameraMode = when (cameraMode) {
            CameraMode.CHASE -> CameraMode.CLOSE
            CameraMode.CLOSE -> CameraMode.HOOD
            CameraMode.HOOD -> CameraMode.CHASE
        }
        showToast(cameraMode.label, 0, 1.2f)
        pushHudSnapshot()
    }

    fun toggleMute() {
        audioMuted = !audioMuted
        audio.setMuted(audioMuted)
        storage.saveAudioMuted(audioMuted)
        pushHudSnapshot()
    }

    fun toggleTiltSteering() {
        tiltSteering = !tiltSteering
        storage.saveTiltSteering(tiltSteering)
        pushHudSnapshot()
    }

    fun showToast(msg: String, accent: Int = 0, duration: Float = 2.2f) {
        toastText = msg
        toastAccent = accent
        toastTimer = duration
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        sirenFlashTime += dt

        if (toastTimer > 0f) {
            toastTimer -= dt
            if (toastTimer <= 0f) toastText = null
        }

        when (screen) {
            GameScreen.TITLE -> {
                titleOrbitAngle += dt * 0.22f
                updateTitleCamera()
                audio.update(0.14f, 0f, 0f, false, 0f)
            }
            GameScreen.GARAGE -> {
                garageYaw += dt * 0.14f
                updateGarageCamera()
                audio.update(0.12f, 0f, 0f, false, 0f)
            }
            GameScreen.PAUSED -> {
                audio.update(0.12f, 0f, 0f, false, 0f)
            }
            GameScreen.PLAYING -> {
                stepSimulation(dt)
            }
        }

        hudPushTimer += dt
        if (hudPushTimer >= 0.05f) {
            hudPushTimer = 0f
            pushHudSnapshot()
        }
    }

    private fun stepSimulation(dt: Float) {
        if (currentOutcome != EventOutcome.NONE) {
            audio.update(0.12f, 0f, 0f, false, 0f)
            updatePlayCamera(dt)
            return
        }

        val buttonSteer = (if (inputRight) 1f else 0f) - (if (inputLeft) 1f else 0f)
        val steer = if (buttonSteer != 0f) buttonSteer else if (tiltSteering) tiltSteerValue else 0f
        val carInput = CarInput(
            throttle = if (inputThrottle) 1f else 0f,
            brake = if (inputBrake) 1f else 0f,
            steer = steer,
            handbrake = inputHandbrake,
            nos = inputNos
        )

        VehiclePhysics.step(player, carInput, world, carConfig, upgrades, dt, canFlip = true)

        // Flip feedback toast & scraping sparks
        if (player.isFlipped && !wasFlipped) {
            showToast("ПЕРЕВОРОТ!", 2, 1.6f)
        }
        wasFlipped = player.isFlipped
        if (player.isFlipped && player.speedKmh > 12f) {
            emitSpark(player.x, player.y + 0.5f, player.z)
        }

        // Drift score, skid marks & multi-surface smoke/dust FX
        val isOffroad = player.surface == SurfaceType.GRASS || player.surface == SurfaceType.DIRT
        if (player.isDrifting && !player.isAirborne && !player.isFlipped) {
            driftEndGrace = 0.85f
            activeDriftScore += player.speedKmh * dt * 1.45f
            skidTimer += dt
            smokeTimer += dt
            if (skidTimer >= 0.032f) {
                skidTimer = 0f
                emitWheelSkid(player, -0.82f, -1.32f)
                emitWheelSkid(player, 0.82f, -1.32f)
            }
            if (smokeTimer >= 0.036f) {
                smokeTimer = 0f
                emitTireSmoke(player, isOffroad)
            }
        } else {
            if (isOffroad && player.speedKmh > 20f && !player.isAirborne) {
                smokeTimer += dt
                if (smokeTimer >= 0.055f) {
                    smokeTimer = 0f
                    emitTireSmoke(player, isDust = true)
                }
            }
            if (driftEndGrace > 0f) {
                driftEndGrace -= dt
                if (driftEndGrace <= 0f && activeDriftScore >= 180f) {
                    val earned = (activeDriftScore * 0.25f).toInt().coerceAtLeast(35)
                    addCash(earned)
                    showToast("ДРІФТ +$$earned", 0, 1.8f)
                    activeDriftScore = 0f
                } else if (driftEndGrace <= 0f) {
                    activeDriftScore = 0f
                }
            }
        }

        // Big-air stunt detection
        if (player.isAirborne) {
            airTime += dt
        } else if (airTime > 0.65f) {
            val bonus = (airTime * 220f).toInt().coerceAtLeast(100)
            addCash(bonus)
            showToast("СТРИБОК! +$$bonus", 1, 2.1f)
            airTime = 0f
        } else {
            airTime = 0f
        }

        // Wall collision spark burst
        if (player.collisionIntensity > 0.3f) {
            repeat(4) { emitSpark(player.x, player.y + 0.6f, player.z) }
        }

        // Speed traps
        for (trap in world.speedTraps) {
            if (trap.cooldown > 0f) trap.cooldown -= dt
            val dx = player.x - trap.x
            val dz = player.z - trap.z
            if (trap.cooldown <= 0f && (dx * dx + dz * dz) < 16f * 16f && player.speedKmh > 120f) {
                trap.cooldown = 12f
                val kmh = player.speedKmh.toInt()
                val reward = (kmh * 2.2f).toInt()
                addCash(reward)
                addBounty(kmh * 3)
                if (kmh > bestTrapKmh) {
                    bestTrapKmh = kmh
                    storage.saveBestTrapKmh(kmh)
                    showToast("НОВИЙ РЕКОРД! $kmh КМ/Г (+$$reward)", 1, 2.8f)
                } else {
                    showToast("РАДАР: $kmh КМ/Г (+$$reward)", 0, 2.3f)
                }
                if (kmh > 195 && heatLevel == 0 && !raceActive) {
                    triggerPursuit()
                }
            }
        }

        updateTraffic(dt)
        if (raceActive) updateRace(dt)
        val policeProx = updatePolice(dt)
        updateFx(dt)
        updatePlayCamera(dt)

        val driftAudio = if (player.isDrifting) (player.slipAngleDeg / 38f).coerceIn(0.25f, 1f) else 0f
        audio.update(
            rpm = player.rpmRatio,
            thr = carInput.throttle,
            drift = driftAudio,
            nos = player.isNosActive,
            policeProx = if (heatLevel > 0) policeProx else 0f
        )
    }

    private fun updateTraffic(dt: Float) {
        for (t in traffic) {
            val st = t.state
            if (t.nearMissCooldown > 0f) t.nearMissCooldown -= dt

            if (t.knockedTimer > 0f) {
                // Knocked off course! Run full dynamic rigid-body physics (spins, rolls, flips, bounces!)
                t.knockedTimer -= dt
                VehiclePhysics.step(st, CarInput(), world, trafficCfg, trafficUpg, dt, canFlip = true)
                if (st.isFlipped && st.speedKmh > 8f) {
                    emitSpark(st.x, st.y + 0.5f, st.z)
                }
                if (t.knockedTimer <= 0f) {
                    // Cleanly respawn back into its lane far enough from player
                    val offset = t.dir * 6.5f
                    val yaw = if (t.alongX) (if (t.dir > 0) (PI / 2).toFloat() else (-PI / 2).toFloat())
                    else (if (t.dir > 0) 0f else PI.toFloat())
                    val nx = if (t.alongX) -315f * t.dir else t.laneCoord + offset
                    val nz = if (t.alongX) t.laneCoord - offset else -315f * t.dir
                    st.reset(nx, nz, yaw)
                    st.vx = sin(yaw) * t.cruiseSpeed
                    st.vz = cos(yaw) * t.cruiseSpeed
                }
            } else {
                // Smooth cruising in lane (still real velocity so wheel spin & hits transfer momentum!)
                if (t.alongX) {
                    st.x += t.dir * t.cruiseSpeed * dt
                    st.vx = t.dir * t.cruiseSpeed
                    st.vz = 0f
                    if (st.x > 335f) st.x = -335f
                    if (st.x < -335f) st.x = 335f
                } else {
                    st.z += t.dir * t.cruiseSpeed * dt
                    st.vx = 0f
                    st.vz = t.dir * t.cruiseSpeed
                    if (st.z > 335f) st.z = -335f
                    if (st.z < -335f) st.z = 335f
                }
                st.wheelSpin += (t.cruiseSpeed / 0.36f) * dt
            }

            // Real dynamic collision against player (traffic flies sideways, spins, flips!)
            val impact = VehiclePhysics.resolveCarToCar(player, st, 3.25f, massRatioA = 0.42f)
            if (impact > 0.5f) {
                t.knockedTimer = 4.2f
                player.collisionIntensity = maxOf(player.collisionIntensity, (impact / 22f).coerceIn(0.22f, 0.95f))
                repeat(3) { emitSpark((player.x + st.x) * 0.5f, 0.7f, (player.z + st.z) * 0.5f) }
                if (heatLevel == 0 && !raceActive && player.speedKmh > 65f) {
                    triggerPursuit()
                }
            } else {
                val dx = player.x - st.x
                val dz = player.z - st.z
                if (dx * dx + dz * dz < 6.8f * 6.8f && player.speedKmh > 95f && t.nearMissCooldown <= 0f) {
                    t.nearMissCooldown = 3.5f
                    val bonus = 50 + (player.speedKmh / 5f).toInt()
                    addCash(bonus)
                    player.nosFuel = (player.nosFuel + 0.08f).coerceAtMost(1f)
                    showToast("БЛИЗЬКИЙ РОЗ'ЇЗД +$$bonus", 3, 1.5f)
                }
            }
        }
    }

    private fun updateRace(dt: Float) {
        raceTimeSec += dt
        val cps = world.raceCheckpoints
        val targetCp = cps[raceCheckpointIdx]
        val dx = player.x - targetCp.x
        val dz = player.z - targetCp.z
        if (dx * dx + dz * dz <= (targetCp.radius + 3.5f) * (targetCp.radius + 3.5f)) {
            raceCheckpointIdx++
            if (raceCheckpointIdx >= cps.size) {
                raceCheckpointIdx = 0
                raceLap++
                if (raceLap > raceTotalLaps) {
                    raceActive = false
                    val prize = when (racePosition) {
                        1 -> 4500
                        2 -> 2400
                        3 -> 1200
                        else -> 500
                    }
                    addCash(prize)
                    addBounty(prize)
                    currentOutcome = EventOutcome.RACE_FINISHED
                    outcomeReward = prize
                    outcomeSubtitle = "$racePosition-ШЕ МІСЦЕ  •  ${formatTime(raceTimeSec)}"
                    pushHudSnapshot()
                    return
                } else {
                    showToast("КОЛО $raceLap / $raceTotalLaps", 1, 2.2f)
                }
            }
        }

        // Smart whisker-guided Rival AI driving checkpoint loop
        for (i in rivals.indices) {
            val rv = rivals[i]
            val cp = cps[rv.checkpointIdx]
            val rdx = cp.x - rv.state.x
            val rdz = cp.z - rv.state.z
            val d = sqrt(rdx * rdx + rdz * rdz)
            if (d < cp.radius + 5f) {
                rv.checkpointIdx++
                if (rv.checkpointIdx >= cps.size) {
                    rv.checkpointIdx = 0
                    rv.lap++
                }
            }
            val nextCp = cps[rv.checkpointIdx]
            val botInput = BotAi.computeInput(
                bot = rv.state,
                brain = rv.brain,
                targetX = nextCp.x,
                targetZ = nextCp.z,
                world = world,
                dt = dt,
                maxThrottle = (0.94f * rv.basePace).coerceAtMost(1f),
                allowNos = d > 65f,
                aggressiveTurn = false
            )
            VehiclePhysics.step(
                rv.state, botInput, world, rv.config,
                PerformanceUpgrades(engineLevel = 2, turboLevel = 2, tiresLevel = 2, suspensionLevel = 2, chassisLevel = 1),
                dt, canFlip = true
            )
            if (rv.state.isDrifting) {
                emitTireSmoke(rv.state, rv.state.surface == SurfaceType.DIRT || rv.state.surface == SurfaceType.GRASS)
            }

            // Player vs Rival real rigid-body collision
            val impact = VehiclePhysics.resolveCarToCar(player, rv.state, 3.25f, 0.5f)
            if (impact > 4f) {
                player.collisionIntensity = maxOf(player.collisionIntensity, (impact / 22f).coerceIn(0.2f, 0.9f))
                emitSpark((player.x + rv.state.x) * 0.5f, 0.7f, (player.z + rv.state.z) * 0.5f)
            }
            // Rival vs Rival jostling
            for (j in i + 1 until rivals.size) {
                VehiclePhysics.resolveCarToCar(rv.state, rivals[j].state, 3.25f, 0.5f)
            }
        }

        // Compute race position
        val playerScore = (raceLap * 10000f) + (raceCheckpointIdx * 500f) - sqrt(dx * dx + dz * dz)
        var ahead = 0
        for (rv in rivals) {
            val rcp = cps[rv.checkpointIdx]
            val rdist = sqrt((rcp.x - rv.state.x) * (rcp.x - rv.state.x) + (rcp.z - rv.state.z) * (rcp.z - rv.state.z))
            val rScore = (rv.lap * 10000f) + (rv.checkpointIdx * 500f) - rdist
            if (rScore > playerScore) ahead++
        }
        racePosition = ahead + 1
    }

    private fun updatePolice(dt: Float): Float {
        if (heatLevel <= 0) return 0f
        pursuitTimer += dt

        var closestDist = 999f
        var activeCount = 0
        val targetCount = heatLevel.coerceIn(1, 4)

        for (i in police.indices) {
            val unit = police[i]
            if (!unit.active && activeCount < targetCount && pursuitTimer > i * 7f) {
                activatePoliceNearPlayer(targetCount)
            }
            if (!unit.active) continue
            activeCount++

            val dx = player.x - unit.state.x
            val dz = player.z - unit.state.z
            val dist = sqrt(dx * dx + dz * dz)
            if (dist < closestDist) closestDist = dist

            // Predictive intercept with slight flanking offset so multiple cruisers box you in!
            val leadT = (dist / 40f).coerceIn(0f, 1.15f)
            val flankSign = if (i % 2 == 0) 1f else -1f
            val flankDist = if (dist < 28f) 0f else (i * 2.2f * flankSign)
            val aimX = player.x + player.vx * leadT + player.rightX() * flankDist
            val aimZ = player.z + player.vz * leadT + player.rightZ() * flankDist

            val botInput = BotAi.computeInput(
                bot = unit.state,
                brain = unit.brain,
                targetX = aimX,
                targetZ = aimZ,
                world = world,
                dt = dt,
                maxThrottle = (0.84f + heatLevel * 0.05f).coerceAtMost(1f),
                allowNos = dist > 55f && heatLevel >= 3,
                aggressiveTurn = true
            )
            val aiCfg = CarCustomization(bodyType = CarBodyType.COUPE_GTR)
            val aiUpg = PerformanceUpgrades(
                engineLevel = (heatLevel + 1).coerceAtMost(5),
                turboLevel = heatLevel.coerceAtMost(5),
                tiresLevel = 3, suspensionLevel = 3, chassisLevel = 3
            )
            VehiclePhysics.step(unit.state, botInput, world, aiCfg, aiUpg, dt, canFlip = true)
            if (unit.state.isFlipped && unit.state.speedKmh > 8f) {
                emitSpark(unit.state.x, unit.state.y + 0.5f, unit.state.z)
            }

            // Police vs Player real PIT / ramming physics
            val impact = VehiclePhysics.resolveCarToCar(player, unit.state, 3.25f, 0.52f)
            if (impact > 3.5f) {
                player.collisionIntensity = maxOf(player.collisionIntensity, (impact / 20f).coerceIn(0.25f, 1f))
                repeat(3) { emitSpark((player.x + unit.state.x) * 0.5f, 0.7f, (player.z + unit.state.z) * 0.5f) }
                if (impact > 11f) addBounty(150)
                if (unit.state.isFlipped) {
                    addBounty(500)
                    showToast("ПОЛІЦІЮ ПЕРЕКИНУТО! +500 REP", 1, 2.0f)
                }
            }
            // Police vs Police & Traffic knock physics
            for (j in i + 1 until police.size) {
                if (police[j].active) VehiclePhysics.resolveCarToCar(unit.state, police[j].state, 3.25f, 0.5f)
            }
            for (t in traffic) {
                val ti = VehiclePhysics.resolveCarToCar(unit.state, t.state, 3.25f, 0.48f)
                if (ti > 1.5f) t.knockedTimer = 3.8f
            }

            if (dist > 260f) {
                val sx = (player.x + player.forwardX() * 110f).coerceIn(-330f, 330f)
                val sz = (player.z + player.forwardZ() * 110f).coerceIn(-330f, 330f)
                unit.state.reset(sx, sz, atan2(player.x - sx, player.z - sz))
                unit.brain.stuckTimer = 0f
                unit.brain.reverseTimer = 0f
            }
        }

        if (pursuitTimer > 35f && heatLevel == 1) { heatLevel = 2; showToast("РОЗШУК РІВЕНЬ 2", 2, 2.2f) }
        if (pursuitTimer > 75f && heatLevel == 2) { heatLevel = 3; showToast("РОЗШУК РІВЕНЬ 3", 2, 2.2f) }
        if (pursuitTimer > 120f && heatLevel == 3) { heatLevel = 4; showToast("РОЗШУК РІВЕНЬ 4", 2, 2.2f) }

        if (closestDist < 13.5f && player.speedKmh < 20f) {
            isEvading = false
            evadeProgress = (evadeProgress - dt * 0.4f).coerceAtLeast(0f)
            bustProgress = (bustProgress + dt * 0.30f).coerceAtMost(1f)
            if (bustProgress >= 1f) {
                val fine = (cash * 0.12f).toInt().coerceIn(0, 1200)
                cash = (cash - fine).coerceAtLeast(0)
                storage.saveCash(cash)
                currentOutcome = EventOutcome.BUSTED
                outcomeReward = -fine
                outcomeSubtitle = if (fine > 0) "ШТРАФ: $$fine" else "УСІХ ШТРАФІВ УНИКНУТО"
                pushHudSnapshot()
            }
        } else if (closestDist > 88f) {
            isEvading = true
            bustProgress = (bustProgress - dt * 0.5f).coerceAtLeast(0f)
            evadeProgress = (evadeProgress + dt * 0.16f).coerceAtMost(1f)
            if (evadeProgress >= 1f) {
                val reward = 600 + heatLevel * 750 + (pursuitTimer * 12f).toInt()
                addCash(reward)
                addBounty(reward * 2)
                currentOutcome = EventOutcome.EVADED
                outcomeReward = reward
                outcomeSubtitle = "НАГОРОДА ЗА ПОГОНЮ: +$$reward"
                pushHudSnapshot()
            }
        } else {
            isEvading = false
            bustProgress = (bustProgress - dt * 0.45f).coerceAtLeast(0f)
            evadeProgress = (evadeProgress - dt * 0.25f).coerceAtLeast(0f)
        }

        return (1f - (closestDist / 130f)).coerceIn(0f, 1f)
    }

    private fun updateFx(dt: Float) {
        for (p in particles) {
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.size += p.grow * dt
        }
        for (s in skidMarks) {
            if (!s.active) continue
            s.alpha -= dt * 0.045f
            if (s.alpha <= 0.02f) s.active = false
        }
    }

    private fun emitWheelSkid(car: VehicleState, localX: Float, localZ: Float) {
        val wx = car.x + car.rightX() * localX + car.forwardX() * localZ
        val wz = car.z + car.rightZ() * localX + car.forwardZ() * localZ
        val s = skidMarks[skidCursor]
        skidCursor = (skidCursor + 1) % skidMarks.size
        s.active = true
        s.x = wx
        s.z = wz
        s.yaw = car.yaw
        s.alpha = 0.52f
    }

    private fun emitTireSmoke(car: VehicleState, isDust: Boolean) {
        val side = if (rng.nextBoolean()) -0.82f else 0.82f
        val wx = car.x + car.rightX() * side - car.forwardX() * 1.45f
        val wz = car.z + car.rightZ() * side - car.forwardZ() * 1.45f
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % particles.size
        p.active = true
        p.x = wx; p.y = car.y + 0.35f; p.z = wz
        p.vx = (rng.nextFloat() - 0.5f) * 2.2f
        p.vy = rng.nextFloat() * 1.4f + 0.8f
        p.vz = (rng.nextFloat() - 0.5f) * 2.2f
        p.life = 0f; p.maxLife = if (isDust) 0.9f else 1.15f
        p.size = 0.85f; p.grow = 2.6f
        if (isDust) {
            p.r = 0.72f; p.g = 0.54f; p.b = 0.32f; p.a = 0.45f
        } else {
            p.r = 0.92f; p.g = 0.88f; p.b = 0.82f; p.a = 0.42f
        }
    }

    private fun emitSpark(x: Float, y: Float, z: Float) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % particles.size
        p.active = true
        p.x = x; p.y = y; p.z = z
        p.vx = (rng.nextFloat() - 0.5f) * 14f
        p.vy = rng.nextFloat() * 6f + 2f
        p.vz = (rng.nextFloat() - 0.5f) * 14f
        p.life = 0f; p.maxLife = 0.32f
        p.size = 0.32f; p.grow = -0.3f
        p.r = 1.0f; p.g = 0.78f; p.b = 0.28f; p.a = 0.95f
    }

    private fun updateTitleCamera() {
        val dist = 6.8f
        camX = player.x + sin(titleOrbitAngle) * dist
        camZ = player.z + cos(titleOrbitAngle) * dist
        camY = player.y + 2.0f + sin(titleOrbitAngle * 0.5f) * 0.25f
        camLookX = player.x
        camLookY = player.y + 0.75f
        camLookZ = player.z
        camFov = 54f
    }

    private fun updateGarageCamera() {
        val dist = 6.4f
        val gx = world.garagePosX
        val gz = world.garagePosZ
        camX = gx + sin(garageYaw) * cos(garagePitch) * dist
        camZ = gz + cos(garageYaw) * cos(garagePitch) * dist
        camY = 0.9f + sin(garagePitch) * dist
        val rightDirX = cos(garageYaw)
        val rightDirZ = -sin(garageYaw)
        camLookX = gx + rightDirX * 1.15f
        camLookY = 0.72f
        camLookZ = gz + rightDirZ * 1.15f
        camFov = 48f
    }

    private fun updatePlayCamera(dt: Float) {
        val shake = player.collisionIntensity * 0.28f + (if (player.isNosActive) 0.045f else 0f) + player.lastSurfaceRumble * 1.8f
        val sx = (rng.nextFloat() - 0.5f) * shake
        val sy = (rng.nextFloat() - 0.5f) * shake

        val fx = player.forwardX(); val fz = player.forwardZ()
        val speedNorm = (player.speedKmh / 290f).coerceIn(0f, 1.2f)

        val targetX: Float
        val targetY: Float
        val targetZ: Float
        val lookX: Float
        val lookY: Float
        val lookZ: Float
        val targetFov: Float

        when (cameraMode) {
            CameraMode.CHASE -> {
                val dist = 6.7f + speedNorm * 1.3f + (if (player.isNosActive) 0.9f else 0f)
                targetX = player.x - fx * dist
                targetZ = player.z - fz * dist
                targetY = player.y + 2.75f + speedNorm * 0.35f
                lookX = player.x + fx * 6.0f
                lookY = player.y + 0.95f
                lookZ = player.z + fz * 6.0f
                targetFov = 60f + speedNorm * 15f + (if (player.isNosActive) 8f else 0f)
            }
            CameraMode.CLOSE -> {
                val dist = 4.9f + speedNorm * 0.6f
                targetX = player.x - fx * dist
                targetZ = player.z - fz * dist
                targetY = player.y + 1.85f
                lookX = player.x + fx * 7.5f
                lookY = player.y + 0.85f
                lookZ = player.z + fz * 7.5f
                targetFov = 64f + speedNorm * 14f + (if (player.isNosActive) 9f else 0f)
            }
            CameraMode.HOOD -> {
                targetX = player.x + fx * 0.72f
                targetZ = player.z + fz * 0.72f
                targetY = player.y + 1.22f
                lookX = player.x + fx * 22.0f
                lookY = player.y + 0.95f
                lookZ = player.z + fz * 22.0f
                targetFov = 70f + speedNorm * 12f + (if (player.isNosActive) 7f else 0f)
            }
        }

        val blend = if (cameraMode == CameraMode.HOOD) 1f else (10.5f * dt).coerceIn(0f, 1f)
        camX += (targetX - camX) * blend + sx
        camY += (targetY - camY) * blend + sy
        camZ += (targetZ - camZ) * blend
        camLookX += (lookX - camLookX) * (14f * dt).coerceIn(0f, 1f)
        camLookY += (lookY - camLookY) * (14f * dt).coerceIn(0f, 1f)
        camLookZ += (lookZ - camLookZ) * (14f * dt).coerceIn(0f, 1f)
        camFov += (targetFov - camFov) * (6.5f * dt).coerceIn(0f, 1f)
    }

    fun addCash(delta: Int) {
        cash = (cash + delta).coerceAtLeast(0)
        storage.saveCash(cash)
    }

    fun addBounty(delta: Int) {
        bounty = (bounty + delta).coerceAtLeast(0)
        storage.saveBounty(bounty)
    }

    fun setCarConfigAndSave(newConfig: CarCustomization) {
        carConfig = newConfig
        storage.saveCarConfig(newConfig)
        pushHudSnapshot()
    }

    fun setOwnedCarsAndSave(set: Set<CarBodyType>) {
        ownedCars = set
        storage.saveOwnedCars(set)
    }

    fun setUnlockedSpoilersAndSave(set: Set<SpoilerStyle>) {
        unlockedSpoilers = set
        storage.saveUnlockedSpoilers(set)
    }

    fun setUpgradesAndSave(newUpgrades: PerformanceUpgrades) {
        upgrades = newUpgrades
        storage.saveUpgrades(newUpgrades)
        pushHudSnapshot()
    }

    private fun formatTime(sec: Float): String {
        val m = (sec / 60f).toInt()
        val s = (sec % 60f).toInt()
        val t = ((sec * 10f) % 10f).toInt()
        return "%d:%02d.%d".format(m, s, t)
    }

    fun pushHudSnapshot() {
        val entities = ArrayList<MinimapEntity>(24)
        for (p in police) {
            if (p.active) entities.add(MinimapEntity(p.state.x, p.state.z, p.state.yaw, 0))
        }
        for (rv in rivals) {
            entities.add(MinimapEntity(rv.state.x, rv.state.z, rv.state.yaw, 1))
        }
        if (raceActive) {
            val cp = world.raceCheckpoints[raceCheckpointIdx]
            entities.add(MinimapEntity(cp.x, cp.z, 0f, 2))
        }
        for (st in world.speedTraps) {
            entities.add(MinimapEntity(st.x, st.z, 0f, 3))
        }

        val gearLabel = when (player.gear) {
            -1 -> "R"
            0 -> "N"
            else -> player.gear.toString()
        }

        onHudUpdate(
            HudState(
                screen = screen,
                speedKmh = player.speedKmh.toInt(),
                rpmRatio = player.rpmRatio,
                gearLabel = gearLabel,
                nosRatio = player.nosFuel,
                isNosActive = player.isNosActive,
                isDrifting = player.isDrifting,
                driftScore = activeDriftScore.toInt(),
                driftMultiplier = if (activeDriftScore > 900f) 3 else if (activeDriftScore > 400f) 2 else 1,
                cash = cash,
                bounty = bounty,
                bestTrapKmh = bestTrapKmh,
                heatLevel = heatLevel,
                copsChasing = police.count { it.active },
                pursuitTimeSec = pursuitTimer.toInt(),
                bustProgress = bustProgress,
                evadeProgress = evadeProgress,
                isEvading = isEvading,
                raceActive = raceActive,
                racePosition = racePosition,
                raceTotalCars = rivals.size + 1,
                raceCheckpoint = raceCheckpointIdx + 1,
                raceTotalCheckpoints = world.raceCheckpoints.size,
                raceTimeSec = raceTimeSec,
                raceLap = raceLap.coerceAtMost(raceTotalLaps),
                raceTotalLaps = raceTotalLaps,
                toastMessage = toastText,
                toastAccent = toastAccent,
                cameraMode = cameraMode,
                audioMuted = audioMuted,
                tiltSteering = tiltSteering,
                playerX = player.x,
                playerZ = player.z,
                playerYaw = player.yaw,
                minimapEntities = entities,
                outcome = currentOutcome,
                outcomeReward = outcomeReward,
                outcomeSubtitle = outcomeSubtitle,
                isAirborne = player.isAirborne,
                carConfig = carConfig,
                upgrades = upgrades,
                ownedCars = ownedCars,
                unlockedSpoilers = unlockedSpoilers
            )
        )
    }
}
