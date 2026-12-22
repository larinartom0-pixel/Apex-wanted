package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalPolice
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.EventOutcome
import com.example.game.HudState
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberHero
import com.example.ui.theme.CrimsonHeat
import com.example.ui.theme.EmeraldGo
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun TitleOverlay(
    hud: HudState,
    onFreeRoam: () -> Unit,
    onStartRace: () -> Unit,
    onOpenGarage: () -> Unit,
    onToggleMute: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xD9120F0C),
                        Color(0x70120F0C),
                        Color(0x18120F0C)
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp, vertical = 18.dp)
    ) {
        // Top-right cash, bounty & sound bar
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatChip(label = "БАЛАНС", value = "$${hud.cash}", accent = AmberGlow)
            if (hud.bounty > 0) {
                StatChip(label = "REP", value = "${hud.bounty}", accent = CrimsonHeat)
            }
            if (hud.bestTrapKmh > 0) {
                StatChip(label = "РАДАР", value = "${hud.bestTrapKmh} КМ/Г", accent = NitroCyan)
            }
            Surface(
                color = GlassPanel,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("title_mute_button")
                ) {
                    Icon(
                        imageVector = if (hud.audioMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = "Звук",
                        tint = TextPrimary
                    )
                }
            }
        }

        // Left asymmetric title & hero mode buttons leaving 3D hero car visible on right
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(340.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "ВІДКРИТИЙ СВІТ • ТЮНІНГ • ПОГОНІ",
                style = MaterialTheme.typography.labelSmall,
                color = AmberHero,
                letterSpacing = 1.6.sp
            )
            Text(
                text = "APEX\nWANTED",
                style = MaterialTheme.typography.displayLarge,
                color = TextPrimary,
                lineHeight = 42.sp,
                fontSize = 48.sp
            )
            Text(
                text = hud.carConfig.bodyType.displayName,
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary
            )
            Spacer(Modifier.height(6.dp))

            Button(
                onClick = onFreeRoam,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("free_roam_button"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberHero,
                    contentColor = ObsidianBg
                )
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("ВІЛЬНИЙ ЗАЇЗД", style = MaterialTheme.typography.labelLarge, fontSize = 15.sp)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onStartRace,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("start_race_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, NitroCyan),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0x6612161A),
                        contentColor = NitroCyan
                    )
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ГОНКА", style = MaterialTheme.typography.labelLarge)
                }

                OutlinedButton(
                    onClick = onOpenGarage,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_garage_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.5.dp, AmberHero),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0x661A1510),
                        contentColor = AmberGlow
                    )
                ) {
                    Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ГАРАЖ", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun PauseOverlay(
    hud: HudState,
    onResume: () -> Unit,
    onStartRace: () -> Unit,
    onTriggerPursuit: () -> Unit,
    onRespawn: () -> Unit,
    onOpenGarage: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleTilt: () -> Unit,
    onExitToMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB80E0B09)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = GlassPanel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GlassBorder),
            modifier = Modifier
                .width(420.dp)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("ПАУЗА", style = MaterialTheme.typography.displayMedium, color = AmberHero)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ScreenRotation, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Керування нахилом", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    Switch(
                        checked = hud.tiltSteering,
                        onCheckedChange = { onToggleTilt() },
                        modifier = Modifier.testTag("tilt_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (hud.audioMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Звук двигуна та сирени", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                    Switch(
                        checked = !hud.audioMuted,
                        onCheckedChange = { onToggleMute() },
                        modifier = Modifier.testTag("audio_switch")
                    )
                }

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("resume_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberHero, contentColor = ObsidianBg)
                ) {
                    Text("ПРОДОВЖИТИ", style = MaterialTheme.typography.labelLarge)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onStartRace,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ГОНКА", style = MaterialTheme.typography.labelLarge, fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = onTriggerPursuit,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CrimsonHeat),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonHeat)
                    ) {
                        Icon(Icons.Rounded.LocalPolice, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ПОГОНЯ", style = MaterialTheme.typography.labelLarge, fontSize = 11.sp)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onRespawn,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("НА ДОРОГУ", style = MaterialTheme.typography.labelLarge, fontSize = 10.sp)
                    }
                    OutlinedButton(
                        onClick = onOpenGarage,
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Rounded.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ГАРАЖ", style = MaterialTheme.typography.labelLarge, fontSize = 11.sp)
                    }
                }

                OutlinedButton(
                    onClick = onExitToMenu,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextMuted)
                ) {
                    Text("ВИЙТИ В МЕНЮ", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun OutcomeBanner(
    hud: HudState,
    onContinue: () -> Unit,
    onRetryRace: () -> Unit
) {
    val (title, accent, icon) = when (hud.outcome) {
        EventOutcome.BUSTED -> Triple("ЗАТРИМАНО", CrimsonHeat, Icons.Rounded.LocalPolice)
        EventOutcome.EVADED -> Triple("ПОГОНЮ СКИНУТО", EmeraldGo, Icons.Rounded.LocalPolice)
        EventOutcome.RACE_FINISHED -> Triple("ФІНІШ!", AmberGlow, Icons.Rounded.EmojiEvents)
        EventOutcome.NONE -> return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA60E0B09)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = GlassPanel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, accent),
            modifier = Modifier.width(380.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(44.dp))
                Text(title, style = MaterialTheme.typography.displayMedium, color = accent)
                Text(
                    hud.outcomeSubtitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                if (hud.outcomeReward > 0) {
                    Text(
                        "+$${hud.outcomeReward}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = EmeraldGo
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (hud.outcome == EventOutcome.RACE_FINISHED) {
                        OutlinedButton(
                            onClick = onRetryRace,
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("ЩЕ РАЗ", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Button(
                        onClick = onContinue,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("outcome_continue_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = ObsidianBg)
                    ) {
                        Text("ДАЛІ", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun StatChip(label: String, value: String, accent: Color) {
    Surface(
        color = GlassPanel,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextMuted, fontSize = 9.sp)
            Text(value, style = MaterialTheme.typography.labelLarge, color = accent, fontSize = 14.sp)
        }
    }
}
