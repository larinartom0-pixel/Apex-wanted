package com.example.game

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.example.game.audio.EngineAudio
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class RacingViewModel(application: Application) : AndroidViewModel(application) {
    private val storage = GameStorage(application)
    val audio = EngineAudio()

    private val _hudState = MutableStateFlow(HudState())
    val hudState: StateFlow<HudState> = _hudState.asStateFlow()

    val engine = GameEngine(storage, audio) { snapshot ->
        _hudState.value = snapshot
    }

    init {
        engine.pushHudSnapshot()
    }

    fun startFreeRoam() = engine.startFreeRoam()
    fun startRace() = engine.startRace()
    fun triggerPursuit() = engine.triggerPursuit()

    fun openGarage() {
        clearInputs()
        engine.screen = GameScreen.GARAGE
        engine.pushHudSnapshot()
    }

    fun closeGarageToPrevious() {
        engine.screen = GameScreen.PLAYING
        engine.pushHudSnapshot()
    }

    fun pauseGame() {
        clearInputs()
        if (engine.screen == GameScreen.PLAYING) {
            engine.screen = GameScreen.PAUSED
            engine.pushHudSnapshot()
        }
    }

    fun resumeGame() {
        engine.screen = GameScreen.PLAYING
        engine.pushHudSnapshot()
    }

    fun exitToTitle() {
        clearInputs()
        engine.screen = GameScreen.TITLE
        engine.pushHudSnapshot()
    }

    fun respawnCar() = engine.respawnCar()
    fun cycleCamera() = engine.cycleCamera()
    fun toggleMute() = engine.toggleMute()
    fun toggleTiltSteering() = engine.toggleTiltSteering()
    fun dismissOutcome() = engine.dismissOutcomeAndResume()

    fun setLeft(pressed: Boolean) { engine.inputLeft = pressed }
    fun setRight(pressed: Boolean) { engine.inputRight = pressed }
    fun setThrottle(pressed: Boolean) { engine.inputThrottle = pressed }
    fun setBrake(pressed: Boolean) { engine.inputBrake = pressed }
    fun setHandbrake(pressed: Boolean) { engine.inputHandbrake = pressed }
    fun setNos(pressed: Boolean) { engine.inputNos = pressed }
    fun setTiltSteer(value: Float) { engine.tiltSteerValue = value.coerceIn(-1f, 1f) }

    fun orbitGarage(dx: Float, dy: Float) {
        engine.garageYaw -= dx * 0.0085f
        engine.garagePitch = (engine.garagePitch + dy * 0.0055f).coerceIn(0.08f, 0.72f)
    }

    // Garage customization actions
    fun selectOrBuyCar(body: CarBodyType) {
        if (engine.ownedCars.contains(body)) {
            engine.setCarConfigAndSave(engine.carConfig.copy(bodyType = body))
        } else if (engine.cash >= body.basePrice) {
            engine.addCash(-body.basePrice)
            engine.setOwnedCarsAndSave(engine.ownedCars + body)
            engine.setCarConfigAndSave(engine.carConfig.copy(bodyType = body))
            engine.showToast("КУПЛЕНО: ${body.displayName}", 3, 2.0f)
        }
    }

    fun selectOrBuySpoiler(spoiler: SpoilerStyle) {
        if (engine.unlockedSpoilers.contains(spoiler)) {
            engine.setCarConfigAndSave(engine.carConfig.copy(spoiler = spoiler))
        } else if (engine.cash >= spoiler.price) {
            engine.addCash(-spoiler.price)
            engine.setUnlockedSpoilersAndSave(engine.unlockedSpoilers + spoiler)
            engine.setCarConfigAndSave(engine.carConfig.copy(spoiler = spoiler))
        }
    }

    fun updatePaint(index: Int) = engine.setCarConfigAndSave(engine.carConfig.copy(paintIndex = index))
    fun updateAccent(index: Int) = engine.setCarConfigAndSave(engine.carConfig.copy(accentIndex = index))
    fun updateFinish(finish: PaintFinish) = engine.setCarConfigAndSave(engine.carConfig.copy(paintFinish = finish))
    fun updateLivery(livery: LiveryStyle) = engine.setCarConfigAndSave(engine.carConfig.copy(livery = livery))
    fun updateRimStyle(style: RimStyle) = engine.setCarConfigAndSave(engine.carConfig.copy(rimStyle = style))
    fun updateRimColor(index: Int) = engine.setCarConfigAndSave(engine.carConfig.copy(rimColorIndex = index))
    fun updateCaliper(index: Int) = engine.setCarConfigAndSave(engine.carConfig.copy(caliperIndex = index))
    fun updateNeon(index: Int) = engine.setCarConfigAndSave(engine.carConfig.copy(neonIndex = index))
    fun updateTint(level: Int) = engine.setCarConfigAndSave(engine.carConfig.copy(tintLevel = level.coerceIn(0, 2)))

    fun buyUpgrade(slot: Int) {
        val u = engine.upgrades
        val currentLevel = when (slot) {
            0 -> u.engineLevel
            1 -> u.turboLevel
            2 -> u.tiresLevel
            3 -> u.suspensionLevel
            else -> u.chassisLevel
        }
        if (currentLevel >= 5) return
        val cost = u.upgradeCost(currentLevel)
        if (engine.cash < cost) return
        engine.addCash(-cost)
        val next = when (slot) {
            0 -> u.copy(engineLevel = currentLevel + 1)
            1 -> u.copy(turboLevel = currentLevel + 1)
            2 -> u.copy(tiresLevel = currentLevel + 1)
            3 -> u.copy(suspensionLevel = currentLevel + 1)
            else -> u.copy(chassisLevel = currentLevel + 1)
        }
        engine.setUpgradesAndSave(next)
    }

    private fun clearInputs() {
        engine.inputLeft = false
        engine.inputRight = false
        engine.inputThrottle = false
        engine.inputBrake = false
        engine.inputHandbrake = false
        engine.inputNos = false
    }

    fun onPauseLifecycle() {
        audio.stop()
    }

    fun onResumeLifecycle() {
        audio.start()
    }

    override fun onCleared() {
        super.onCleared()
        audio.stop()
    }
}
