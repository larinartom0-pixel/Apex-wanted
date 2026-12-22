package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.HudState
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberHero
import com.example.ui.theme.CrimsonHeat
import com.example.ui.theme.EmeraldGo
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun RacingHud(
    hud: HudState,
    onLeft: (Boolean) -> Unit,
    onRight: (Boolean) -> Unit,
    onThrottle: (Boolean) -> Unit,
    onBrake: (Boolean) -> Unit,
    onHandbrake: (Boolean) -> Unit,
    onNos: (Boolean) -> Unit,
    onCamera: () -> Unit,
    onPause: () -> Unit,
    onMute: () -> Unit,
    onGarage: () -> Unit,
    onPursuit: () -> Unit,
    onRace: () -> Unit,
    onRespawn: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // TOP-LEFT: Open-world Minimap Radar
        MinimapRadar(
            hud = hud,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(116.dp)
        )

        // TOP-CENTER: Pursuit bar / Race HUD / Drift badge / Toasts
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hud.heatLevel > 0) {
                PursuitBar(hud)
            } else if (hud.raceActive) {
                RaceBar(hud)
            }

            if (hud.driftScore >= 80) {
                Surface(
                    color = Color(0xD92A1E08),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, AmberHero)
                ) {
                    Text(
                        text = "ДРІФТ ${hud.driftScore}  x${hud.driftMultiplier}",
                        style = MaterialTheme.typography.labelLarge,
                        color = AmberGlow,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = hud.toastMessage != null,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                val accent = when (hud.toastAccent) {
                    1 -> NitroCyan
                    2 -> CrimsonHeat
                    3 -> EmeraldGo
                    else -> AmberHero
                }
                Surface(
                    color = Color(0xE616120F),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, accent)
                ) {
                    Text(
                        text = hud.toastMessage.orEmpty(),
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // TOP-RIGHT: Balance + quick actions (all 48dp accessible touch targets!)
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatChip(label = "БАЛАНС", value = "$${hud.cash}", accent = AmberGlow)
                HudIconBtn(Icons.Rounded.Cameraswitch, "Камера", "camera_button", onClick = onCamera)
                HudIconBtn(
                    if (hud.audioMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    "Звук",
                    "mute_button",
                    onClick = onMute
                )
                HudIconBtn(Icons.Rounded.Build, "Гараж", "hud_garage_button", tint = AmberHero, onClick = onGarage)
                HudIconBtn(Icons.Rounded.Pause, "Пауза", "pause_button", onClick = onPause)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!hud.raceActive && hud.heatLevel == 0) {
                    HudMiniAction(Icons.Rounded.Flag, "ГОНКА", NitroCyan, "hud_race_button", onRace)
                    HudMiniAction(Icons.Rounded.LocalPolice, "ПОГОНЯ", CrimsonHeat, "hud_pursuit_button", onPursuit)
                }
                HudMiniAction(Icons.Rounded.Refresh, "СКИД", TextPrimary, "hud_respawn_button", onRespawn)
            }
        }

        // BOTTOM-LEFT: Ergonomic Steering Pads
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HoldPadButton(
                size = 76.dp,
                label = "Вліво",
                testTag = "steer_left_button",
                onPressChanged = onLeft
            ) { pressed ->
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Вліво",
                    tint = if (pressed) AmberGlow else TextPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
            HoldPadButton(
                size = 76.dp,
                label = "Вправо",
                testTag = "steer_right_button",
                onPressChanged = onRight
            ) { pressed ->
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Вправо",
                    tint = if (pressed) AmberGlow else TextPrimary,
                    modifier = Modifier.size(36.dp)
                )
            }
        }

        // BOTTOM-RIGHT: Tachometer + Gas / Brake / Drift / NOS
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(bottom = 4.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left cluster of right thumb: NOS + DRIFT stacked nicely
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NosBoostButton(
                    ratio = hud.nosRatio,
                    active = hud.isNosActive,
                    onPressChanged = onNos
                )
                HoldPillButton(
                    width = 76.dp,
                    height = 48.dp,
                    text = "ДРІФТ",
                    activeColor = AmberHero,
                    testTag = "handbrake_button",
                    onPressChanged = onHandbrake
                )
            }

            // Brake/Reverse pedal
            HoldPillButton(
                width = 62.dp,
                height = 96.dp,
                text = "ГАЛЬМО",
                activeColor = CrimsonHeat,
                testTag = "brake_button",
                onPressChanged = onBrake
            )

            // Tall Gas pedal
            HoldPillButton(
                width = 72.dp,
                height = 122.dp,
                text = "ГАЗ",
                activeColor = EmeraldGo,
                testTag = "throttle_button",
                onPressChanged = onThrottle
            )

            // Sleek Analog/Digital Tachometer Dial
            TachometerDial(
                speedKmh = hud.speedKmh,
                rpmRatio = hud.rpmRatio,
                gearLabel = hud.gearLabel,
                nosRatio = hud.nosRatio,
                modifier = Modifier.size(116.dp)
            )
        }
    }
}

@Composable
private fun PursuitBar(hud: HudState) {
    Surface(
        color = Color(0xE01A0F11),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, CrimsonHeat)
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .width(230.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.LocalPolice, contentDescription = null, tint = PoliceBlue, modifier = Modifier.size(16.dp))
                Text(
                    if (hud.isEvading) "ВІДРИВ..." else "ПОГОНЯ  x${hud.copsChasing}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (hud.isEvading) EmeraldGo else CrimsonHeat,
                    fontSize = 12.sp
                )
                Spacer(Modifier.width(6.dp))
                repeat(hud.heatLevel.coerceIn(1, 5)) {
                    Icon(
                        Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = AmberHero,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            val progress = if (hud.bustProgress > 0.02f) hud.bustProgress else hud.evadeProgress
            val barColor = if (hud.bustProgress > 0.02f) CrimsonHeat else if (hud.isEvading) EmeraldGo else AmberHero
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = barColor,
                trackColor = Color(0x44FFFFFF)
            )
        }
    }
}

@Composable
private fun RaceBar(hud: HudState) {
    Surface(
        color = Color(0xE010181D),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.2.dp, NitroCyan)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${hud.racePosition}/${hud.raceTotalCars}",
                style = MaterialTheme.typography.headlineMedium,
                color = AmberGlow
            )
            Column {
                Text("КОЛО ${hud.raceLap}/${hud.raceTotalLaps}", style = MaterialTheme.typography.labelLarge, color = NitroCyan, fontSize = 11.sp)
                Text("ТОЧКА ${hud.raceCheckpoint}/${hud.raceTotalCheckpoints}", style = MaterialTheme.typography.labelSmall, color = TextPrimary, fontSize = 10.sp)
            }
            val mins = (hud.raceTimeSec / 60f).toInt()
            val secs = (hud.raceTimeSec % 60f).toInt()
            Text(
                "%d:%02d".format(mins, secs),
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun MinimapRadar(hud: HudState, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Color(0xCC14110E),
        shape = CircleShape,
        border = BorderStroke(1.5.dp, if (hud.heatLevel > 0) CrimsonHeat else GlassBorder)
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.5f
            val radarRange = 220f
            val scale = (size.minDimension * 0.46f) / radarRange

            // Draw city road grid relative to player heading-up
            val roadCoords = floatArrayOf(-300f, -150f, 0f, 150f, 300f)
            val cosY = cos(hud.playerYaw)
            val sinY = sin(hud.playerYaw)

            fun worldToMap(wx: Float, wz: Float): Offset {
                val dx = wx - hud.playerX
                val dz = wz - hud.playerZ
                // Right-handed OpenGL: forward=(sinY, cosY), right=(-cosY, sinY)
                val rx = -dx * cosY + dz * sinY
                val rz = dx * sinY + dz * cosY
                return Offset(cx + rx * scale, cy - rz * scale)
            }

            // Road grid lines
            for (c in roadCoords) {
                val a1 = worldToMap(c, -330f)
                val b1 = worldToMap(c, 330f)
                drawLine(Color(0x55C2B7A8), a1, b1, strokeWidth = 4.5f)
                val a2 = worldToMap(-330f, c)
                val b2 = worldToMap(330f, c)
                drawLine(Color(0x55C2B7A8), a2, b2, strokeWidth = 4.5f)
            }

            // Entities (police, rivals, checkpoints, speed traps)
            for (e in hud.minimapEntities) {
                val pt = worldToMap(e.x, e.z)
                val d = (pt - Offset(cx, cy)).getDistance()
                val clamped = if (d > size.minDimension * 0.44f) {
                    val f = (size.minDimension * 0.44f) / d
                    Offset(cx + (pt.x - cx) * f, cy + (pt.y - cy) * f)
                } else pt

                when (e.type) {
                    0 -> drawCircle(CrimsonHeat, radius = 5.5f, center = clamped)
                    1 -> drawCircle(EmeraldGo, radius = 5f, center = clamped)
                    2 -> drawCircle(NitroCyan, radius = 7f, center = clamped, style = Stroke(width = 3f))
                    3 -> drawCircle(AmberHero, radius = 4f, center = clamped)
                }
            }

            // Player directional chevron at center
            val arrow = Path().apply {
                moveTo(cx, cy - 8f)
                lineTo(cx + 6f, cy + 6f)
                lineTo(cx, cy + 3f)
                lineTo(cx - 6f, cy + 6f)
                close()
            }
            drawPath(arrow, color = AmberGlow)
        }
    }
}

@Composable
private fun TachometerDial(
    speedKmh: Int,
    rpmRatio: Float,
    gearLabel: String,
    nosRatio: Float,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0xCC120F0C),
        shape = CircleShape,
        border = BorderStroke(1.5.dp, GlassBorder)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
                val strokeW = 9f
                // Track arc
                drawArc(
                    color = Color(0x33FFFFFF),
                    startAngle = 140f,
                    sweepAngle = 240f,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Active RPM sweep
                val sweep = 240f * rpmRatio.coerceIn(0f, 1f)
                val rpmColor = when {
                    rpmRatio > 0.86f -> CrimsonHeat
                    rpmRatio > 0.65f -> AmberHero
                    else -> AmberGlow
                }
                drawArc(
                    color = rpmColor,
                    startAngle = 140f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
                // Mini NOS bottom arc
                drawArc(
                    color = NitroCyan,
                    startAngle = 45f,
                    sweepAngle = 90f * nosRatio.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(14f, 14f),
                    size = Size(size.width - 28f, size.height - 28f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = speedKmh.toString(),
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary,
                    fontSize = 32.sp,
                    lineHeight = 32.sp
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("КМ/Г", style = MaterialTheme.typography.labelSmall, color = TextMuted, fontSize = 9.sp)
                    Surface(
                        color = if (gearLabel == "R") CrimsonHeat else AmberHero,
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            gearLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color(0xFF120F0C),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldPadButton(
    size: Dp,
    label: String,
    testTag: String,
    onPressChanged: (Boolean) -> Unit,
    content: @Composable (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) Color(0xB8F5A623) else Color(0x9E1C1814))
            .border(1.5.dp, if (pressed) AmberGlow else GlassBorder, CircleShape)
            .testTag(testTag)
            .semantics { contentDescription = label }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content(pressed)
    }
}

@Composable
private fun HoldPillButton(
    width: Dp,
    height: Dp,
    text: String,
    activeColor: Color,
    testTag: String,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(if (pressed) activeColor.copy(alpha = 0.72f) else Color(0xA61A1613))
            .border(1.5.dp, if (pressed) activeColor else Color(0x55FFFFFF), RoundedCornerShape(14.dp))
            .testTag(testTag)
            .semantics { contentDescription = text }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (pressed) Color(0xFF120F0C) else TextPrimary,
            fontSize = 11.sp
        )
    }
}

@Composable
private fun NosBoostButton(
    ratio: Float,
    active: Boolean,
    onPressChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(60.dp)
            .clip(CircleShape)
            .background(if (active || pressed) NitroCyan.copy(alpha = 0.45f) else Color(0xA6101B22))
            .testTag("nos_button")
            .semantics { contentDescription = "Нітро" }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressChanged(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            drawArc(
                color = Color(0x33FFFFFF),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 5f)
            )
            drawArc(
                color = NitroCyan,
                startAngle = -90f,
                sweepAngle = 360f * ratio.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 5f, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Rounded.Bolt, contentDescription = null, tint = NitroCyan, modifier = Modifier.size(20.dp))
            Text("NOS", style = MaterialTheme.typography.labelSmall, color = NitroCyan, fontSize = 9.sp)
        }
    }
}

@Composable
private fun HudIconBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tag: String,
    tint: Color = TextPrimary,
    onClick: () -> Unit
) {
    Surface(
        color = GlassPanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(tag)
        ) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun HudMiniAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = GlassPanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.65f)),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = accent, fontSize = 10.sp)
        }
    }
}
