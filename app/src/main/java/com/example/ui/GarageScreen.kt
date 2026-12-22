package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CarBodyType
import com.example.game.CarCatalog
import com.example.game.GarageTab
import com.example.game.HudState
import com.example.game.LiveryStyle
import com.example.game.PaintFinish
import com.example.game.PaintSwatch
import com.example.game.RacingViewModel
import com.example.game.RimStyle
import com.example.game.SpoilerStyle
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberHero
import com.example.ui.theme.EmeraldGo
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanel
import com.example.ui.theme.NitroCyan
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun GarageScreen(
    hud: HudState,
    viewModel: RacingViewModel,
    onDrive: () -> Unit,
    onBack: () -> Unit
) {
    var activeTab by remember { mutableStateOf(GarageTab.PAINT) }
    val cfg = hud.carConfig
    val upg = hud.upgrades

    Row(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        // LEFT 60%: Open live 3D drag-to-orbit car showcase!
        Box(
            modifier = Modifier
                .weight(0.60f)
                .fillMaxHeight()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        viewModel.orbitGarage(dragAmount.x, dragAmount.y)
                    }
                }
                .padding(16.dp)
        ) {
            // Top bar: Back + Car Name
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = GlassPanel,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, GlassBorder)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("garage_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Назад", tint = TextPrimary)
                    }
                }
                Column {
                    Text(
                        cfg.bodyType.displayName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        "ГАРАЖ І ТЮНІНГ",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberHero
                    )
                }
            }

            // Bottom-left compact live stats bar + drag hint
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .width(260.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.TouchApp, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    Text("Обертайте авто пальцем", style = MaterialTheme.typography.labelSmall, color = TextSecondary, fontSize = 10.sp)
                }
                Surface(
                    color = GlassPanel,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        val spdStat = ((cfg.bodyType.baseTopSpeedKmh * (1f + (upg.turboLevel - 1) * 0.08f)) / 420f).coerceIn(0f, 1f)
                        val accStat = (cfg.bodyType.basePower * (1f + (upg.engineLevel - 1) * 0.11f) / 2.1f).coerceIn(0f, 1f)
                        val gripStat = (cfg.bodyType.baseGrip * (1f + (upg.tiresLevel - 1) * 0.10f) / 1.85f).coerceIn(0f, 1f)
                        MiniStatRow("ШВИДКІСТЬ", spdStat, AmberHero)
                        MiniStatRow("РОЗГІН", accStat, EmeraldGo)
                        MiniStatRow("ЗЧЕПЛЕННЯ", gripStat, NitroCyan)
                    }
                }
            }
        }

        // RIGHT 40%: Sleek dark obsidian customization drawer
        Surface(
            modifier = Modifier
                .weight(0.40f)
                .fillMaxHeight()
                .padding(top = 10.dp, bottom = 10.dp, end = 12.dp),
            color = GlassPanel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header: Balance + Tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ТЮНІНГ", style = MaterialTheme.typography.headlineMedium, color = AmberHero, fontSize = 18.sp)
                    Text("$${hud.cash}", style = MaterialTheme.typography.labelLarge, color = EmeraldGo, fontSize = 16.sp)
                }

                // Category tabs
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(GarageTab.entries) { tab ->
                        val selected = tab == activeTab
                        Surface(
                            onClick = { activeTab = tab },
                            color = if (selected) AmberHero else Color(0x40FFFFFF),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("garage_tab_${tab.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) ObsidianBg else TextPrimary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Tab Content
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    when (activeTab) {
                        GarageTab.CARS -> {
                            items(CarBodyType.entries) { body ->
                                val owned = hud.ownedCars.contains(body)
                                val selected = cfg.bodyType == body
                                Surface(
                                    onClick = { viewModel.selectOrBuyCar(body) },
                                    color = if (selected) Color(0x40F5A623) else Color(0x28FFFFFF),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) AmberHero else SubtleBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(body.displayName, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                            Text(
                                                "МАКС ${body.baseTopSpeedKmh.toInt()} КМ/Г • ${body.baseMassKg.toInt()} КГ",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                fontSize = 10.sp
                                            )
                                        }
                                        if (selected) {
                                            Icon(Icons.Rounded.Check, contentDescription = null, tint = AmberGlow)
                                        } else if (owned) {
                                            Text("ОБРАТИ", style = MaterialTheme.typography.labelSmall, color = AmberHero)
                                        } else {
                                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(Icons.Rounded.Lock, contentDescription = null, tint = if (hud.cash >= body.basePrice) EmeraldGo else TextMuted, modifier = Modifier.size(14.dp))
                                                Text(
                                                    "$${body.basePrice}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (hud.cash >= body.basePrice) EmeraldGo else TextMuted,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        GarageTab.BODY -> {
                            item {
                                Text("СПОЙЛЕР", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SpoilerStyle.entries.forEach { sp ->
                                        val owned = hud.unlockedSpoilers.contains(sp)
                                        val sel = cfg.spoiler == sp
                                        OptionChip(
                                            label = if (owned) sp.label else "${sp.label}\n$${sp.price}",
                                            selected = sel,
                                            modifier = Modifier.weight(1f),
                                            onClick = { viewModel.selectOrBuySpoiler(sp) }
                                        )
                                    }
                                }
                            }
                            item {
                                Text("ТОНУВАННЯ СКЛА", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                val labels = listOf("СВІТЛЕ", "СЕРЕДНЄ", "ЧОРНЕ")
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    labels.forEachIndexed { idx, lbl ->
                                        OptionChip(lbl, cfg.tintLevel == idx, Modifier.weight(1f)) {
                                            viewModel.updateTint(idx)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("ПІДСВІТКА НЕОН", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                SwatchGrid(CarCatalog.neonColors, cfg.neonIndex) { viewModel.updateNeon(it) }
                            }
                        }

                        GarageTab.PAINT -> {
                            item {
                                Text("КОЛІР КУЗОВА", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                SwatchGrid(CarCatalog.bodyColors, cfg.paintIndex) { viewModel.updatePaint(it) }
                            }
                            item {
                                Text("ПОКРИТТЯ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PaintFinish.entries.forEach { fin ->
                                        OptionChip(fin.label, cfg.paintFinish == fin, Modifier.weight(1f)) {
                                            viewModel.updateFinish(fin)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("ВІНІЛ / ЛІВРЕЯ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    LiveryStyle.entries.forEach { liv ->
                                        OptionChip(liv.label, cfg.livery == liv, Modifier.weight(1f)) {
                                            viewModel.updateLivery(liv)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("КОЛІР ВІНІЛУ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                SwatchGrid(CarCatalog.accentColors, cfg.accentIndex) { viewModel.updateAccent(it) }
                            }
                        }

                        GarageTab.WHEELS -> {
                            item {
                                Text("СТИЛЬ ДИСКІВ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    RimStyle.entries.forEach { rim ->
                                        OptionChip(rim.label, cfg.rimStyle == rim, Modifier.weight(1f)) {
                                            viewModel.updateRimStyle(rim)
                                        }
                                    }
                                }
                            }
                            item {
                                Text("КОЛІР ДИСКІВ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                SwatchGrid(CarCatalog.rimColors, cfg.rimColorIndex) { viewModel.updateRimColor(it) }
                            }
                            item {
                                Text("СУПОРТИ ГАЛЬМ", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Spacer(Modifier.height(6.dp))
                                SwatchGrid(CarCatalog.caliperColors, cfg.caliperIndex) { viewModel.updateCaliper(it) }
                            }
                        }

                        GarageTab.TUNE -> {
                            val specs = listOf(
                                Triple(0, "ДВИГУН", upg.engineLevel),
                                Triple(1, "ТУРБО / NOS", upg.turboLevel),
                                Triple(2, "ШИНИ ТА ГАЛЬМА", upg.tiresLevel),
                                Triple(3, "ПІДВІСКА", upg.suspensionLevel),
                                Triple(4, "ПОЛЕГШЕНИЙ КУЗОВ", upg.chassisLevel)
                            )
                            items(specs) { (slot, title, level) ->
                                val cost = upg.upgradeCost(level)
                                val maxed = level >= 5
                                Surface(
                                    onClick = { viewModel.buyUpgrade(slot) },
                                    color = Color(0x28FFFFFF),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SubtleBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary, fontSize = 11.sp)
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                for (i in 1..5) {
                                                    Box(
                                                        modifier = Modifier
                                                            .width(22.dp)
                                                            .height(6.dp)
                                                            .clip(RoundedCornerShape(3.dp))
                                                            .background(if (i <= level) AmberHero else Color(0x33FFFFFF))
                                                    )
                                                }
                                            }
                                        }
                                        if (maxed) {
                                            Text("MAX", style = MaterialTheme.typography.labelLarge, color = EmeraldGo, fontSize = 12.sp)
                                        } else {
                                            Text(
                                                "$$cost",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (hud.cash >= cost) AmberGlow else TextMuted,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom CTA: Drive out!
                Button(
                    onClick = onDrive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .height(48.dp)
                        .testTag("garage_drive_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberHero, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("ВИЇХАТИ В МІСТО", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun MiniStatRow(label: String, value: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, fontSize = 9.sp, modifier = Modifier.width(68.dp))
        LinearProgressIndicator(
            progress = { value },
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = color,
            trackColor = Color(0x33FFFFFF)
        )
    }
}

@Composable
private fun OptionChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = if (selected) AmberHero else Color(0x28FFFFFF),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, if (selected) AmberGlow else SubtleBorder),
        modifier = modifier.height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ObsidianBg else TextPrimary,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun SwatchGrid(swatches: List<PaintSwatch>, selectedIndex: Int, onPick: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        swatches.take(6).forEach { sw ->
            val sel = sw.id == selectedIndex
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clickable { onPick(sw.id) },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (sel) 34.dp else 28.dp)
                        .clip(CircleShape)
                        .background(if (sw.id == 0 && sw.r == 0f) Color(0xFF282522) else sw.toColor())
                        .border(if (sel) 2.5.dp else 1.dp, if (sel) AmberGlow else Color(0x66FFFFFF), CircleShape)
                )
            }
        }
    }
    if (swatches.size > 6) {
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            swatches.drop(6).forEach { sw ->
                val sel = sw.id == selectedIndex
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable { onPick(sw.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (sel) 34.dp else 28.dp)
                            .clip(CircleShape)
                            .background(sw.toColor())
                            .border(if (sel) 2.5.dp else 1.dp, if (sel) AmberGlow else Color(0x66FFFFFF), CircleShape)
                    )
                }
            }
        }
    }
}
