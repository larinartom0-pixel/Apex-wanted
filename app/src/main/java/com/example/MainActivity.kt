package com.example

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.game.EventOutcome
import com.example.game.GameScreen
import com.example.game.RacingViewModel
import com.example.game.gl.RacingRenderer
import com.example.ui.GarageScreen
import com.example.ui.OutcomeBanner
import com.example.ui.PauseOverlay
import com.example.ui.RacingHud
import com.example.ui.TitleOverlay
import com.example.ui.theme.ApexWantedTheme

class MainActivity : ComponentActivity(), SensorEventListener {
    private val viewModel: RacingViewModel by viewModels()
    private var glView: GLSurfaceView? = null
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        setContent {
            ApexWantedTheme {
                val hud by viewModel.hudState.collectAsState()

                BackHandler(enabled = hud.screen != GameScreen.TITLE) {
                    when (hud.screen) {
                        GameScreen.PLAYING -> viewModel.pauseGame()
                        GameScreen.PAUSED -> viewModel.resumeGame()
                        GameScreen.GARAGE -> viewModel.closeGarageToPrevious()
                        GameScreen.TITLE -> {}
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    // Fullscreen OpenGL ES 3.0 3D Viewport
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            GLSurfaceView(ctx).apply {
                                setEGLContextClientVersion(3)
                                setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                                preserveEGLContextOnPause = true
                                setRenderer(RacingRenderer(viewModel.engine))
                                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                                glView = this
                            }
                        }
                    )

                    // Stateful Compose Overlays
                    when (hud.screen) {
                        GameScreen.TITLE -> TitleOverlay(
                            hud = hud,
                            onFreeRoam = { viewModel.startFreeRoam() },
                            onStartRace = { viewModel.startRace() },
                            onOpenGarage = { viewModel.openGarage() },
                            onToggleMute = { viewModel.toggleMute() }
                        )

                        GameScreen.PLAYING -> {
                            RacingHud(
                                hud = hud,
                                onLeft = { viewModel.setLeft(it) },
                                onRight = { viewModel.setRight(it) },
                                onThrottle = { viewModel.setThrottle(it) },
                                onBrake = { viewModel.setBrake(it) },
                                onHandbrake = { viewModel.setHandbrake(it) },
                                onNos = { viewModel.setNos(it) },
                                onCamera = { viewModel.cycleCamera() },
                                onPause = { viewModel.pauseGame() },
                                onMute = { viewModel.toggleMute() },
                                onGarage = { viewModel.openGarage() },
                                onPursuit = { viewModel.triggerPursuit() },
                                onRace = { viewModel.startRace() },
                                onRespawn = { viewModel.respawnCar() }
                            )
                            if (hud.outcome != EventOutcome.NONE) {
                                OutcomeBanner(
                                    hud = hud,
                                    onContinue = { viewModel.dismissOutcome() },
                                    onRetryRace = { viewModel.startRace() }
                                )
                            }
                        }

                        GameScreen.GARAGE -> GarageScreen(
                            hud = hud,
                            viewModel = viewModel,
                            onDrive = { viewModel.startFreeRoam() },
                            onBack = { viewModel.closeGarageToPrevious() }
                        )

                        GameScreen.PAUSED -> PauseOverlay(
                            hud = hud,
                            onResume = { viewModel.resumeGame() },
                            onStartRace = { viewModel.startRace() },
                            onTriggerPursuit = { viewModel.triggerPursuit(); viewModel.resumeGame() },
                            onRespawn = { viewModel.respawnCar(); viewModel.resumeGame() },
                            onOpenGarage = { viewModel.openGarage() },
                            onToggleMute = { viewModel.toggleMute() },
                            onToggleTilt = { viewModel.toggleTiltSteering() },
                            onExitToMenu = { viewModel.exitToTitle() }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        glView?.onResume()
        viewModel.onResumeLifecycle()
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
        viewModel.onPauseLifecycle()
        glView?.onPause()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        val dm = getSystemService(DisplayManager::class.java)
        val rotation = dm?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation ?: Surface.ROTATION_0
        val tiltAxis = when (rotation) {
            Surface.ROTATION_90 -> event.values[1]
            Surface.ROTATION_270 -> -event.values[1]
            else -> -event.values[0]
        }
        // Smooth deadzone around center for steady highway driving
        val deadzone = 0.7f
        val norm = if (kotlin.math.abs(tiltAxis) < deadzone) 0f else {
            ((tiltAxis - kotlin.math.sign(tiltAxis) * deadzone) / 4.2f).coerceIn(-1f, 1f)
        }
        viewModel.setTiltSteer(norm)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun hideSystemBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}
