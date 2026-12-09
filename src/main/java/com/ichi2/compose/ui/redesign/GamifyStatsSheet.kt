// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Full Gamify Stats & Interactive Yearly Heatmap dialog:
 * - Level (1..1000) & Dragon Evolution stage
 * - 7-day Monday..Sunday bar chart
 * - Interactive 365/366-day yearly study heatmap
 * - 23 unlockable achievements
 */
@Composable
fun GamifyStatsDialog(
    snapshot: GamifySnapshot,
    heatmap: YearHeatmapSnapshot?,
    tokens: RedesignTokens,
    onSelectYear: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedCell by remember(heatmap?.year) { mutableStateOf<HeatmapCell?>(null) }
    val stage = DragonStage.forLevel(snapshot.level)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Progress, Streaks & Heatmap", fontWeight = FontWeight.Bold)
                Text(
                    text = "Level ${snapshot.level} (${stage.displayName}) • ${snapshot.xp} XP • Streak ${snapshot.streak}d (Best ${snapshot.bestStreak}d)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 7-Day Bar Chart
                if (snapshot.week.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.glassSurface,
                        border = BorderStroke(1.dp, tokens.glassBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("This Week (Mon–Sun)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            val maxBar = max(snapshot.goal, snapshot.week.maxOfOrNull { it.cards ?: 0 } ?: 1).coerceAtLeast(1)
                            Row(
                                modifier = Modifier.fillMaxWidth().height(92.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom,
                            ) {
                                snapshot.week.forEach { bar ->
                                    val c = bar.cards ?: 0
                                    val hFrac = (c.toFloat() / maxBar).coerceIn(0.06f, 1f)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Bottom,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Text(
                                            text = if (bar.isFuture) "" else "$c",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                        Box(
                                            modifier =
                                                Modifier
                                                    .width(16.dp)
                                                    .height((52f * hFrac).dp)
                                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                                    .background(
                                                        when {
                                                            bar.isFuture -> Color(0x2294A3B8)
                                                            bar.goalMet -> Color(0xFF22C55E)
                                                            bar.isToday -> tokens.accentPrimary
                                                            else -> Color(0xFF60A5FA)
                                                        },
                                                    ),
                                        )
                                        Text(bar.dayOfWeek, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }
                }

                // Interactive Yearly Heatmap
                if (heatmap != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = tokens.glassSurface,
                        border = BorderStroke(1.dp, tokens.glassBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(
                                    enabled = heatmap.year > heatmap.firstYear,
                                    onClick = { onSelectYear(heatmap.year - 1) },
                                ) { Text("◀") }
                                Text(
                                    text = "${heatmap.year} Heatmap (${heatmap.totalCards} cards • ${heatmap.activeDays}d)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                TextButton(
                                    enabled = heatmap.year < heatmap.lastYear,
                                    onClick = { onSelectYear(heatmap.year + 1) },
                                ) { Text("▶") }
                            }

                            val totalSlots = heatmap.mondayOffset + heatmap.cells.size
                            val weeks = (totalSlots + 6) / 7
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                for (w in 0 until weeks) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        for (d in 0 until 7) {
                                            val idx = w * 7 + d - heatmap.mondayOffset
                                            if (idx < 0 || idx >= heatmap.cells.size) {
                                                Spacer(modifier = Modifier.size(10.dp))
                                            } else {
                                                val cell = heatmap.cells[idx]
                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .size(10.dp)
                                                            .clip(RoundedCornerShape(2.dp))
                                                            .background(heatColor(cell.heatLevel, cell.isFuture))
                                                            .clickable { selectedCell = cell },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            selectedCell?.let { cell ->
                                Text(
                                    text = "${cell.isoDate}: ${cell.cards} cards • ${cell.xp} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accentPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // Achievements
                Text(
                    text = "Achievements (${snapshot.achievements.count { it.isUnlocked }}/${snapshot.achievements.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    snapshot.achievements.forEach { ach ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (ach.isUnlocked) tokens.glassSurfaceElevated else Color(0x1494A3B8),
                            border = BorderStroke(1.dp, if (ach.isUnlocked) tokens.glassBorder else Color(0x3394A3B8)),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(ach.icon, style = MaterialTheme.typography.titleMedium)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ach.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = ach.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = if (ach.isUnlocked) "Unlocked" else "Locked",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ach.isUnlocked) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun ConfettiMilestoneDialog(
    celebration: MilestoneCelebration,
    onDismiss: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(celebration.level) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(durationMillis = 1400, easing = LinearEasing))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${celebration.title} (Lv. ${celebration.level})", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.fillMaxWidth().height(68.dp)) {
                    Canvas(modifier = Modifier.fillMaxWidth().height(68.dp)) {
                        val t = progress.value
                        val colors = listOf(Color(0xFF3B82F6), Color(0xFFFBBF24), Color(0xFF22C55E), Color(0xFFA78BFA), Color(0xFFFB7185))
                        for (i in 0 until 24) {
                            val x = size.width * (((i * 37) % 100) / 100f)
                            val y = size.height * ((t + (i * 0.13f)) % 1f)
                            drawCircle(color = colors[i % colors.size], radius = 4.5f, center = Offset(x, y))
                        }
                    }
                }
                Text(celebration.message)
                val stage = DragonStage.forLevel(celebration.level)
                Text(
                    text = "Dragon Form: ${stage.displayName} (+${stage.bonusHp} HP, ${stage.damageMultiplier}x DMG)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF3B82F6),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Awesome!") }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BattleDragonSettingsDialog(
    initialConfig: BattleDragonConfig,
    onSave: (BattleDragonConfig) -> Unit,
    onDismiss: () -> Unit,
) {
    var cfg by remember(initialConfig) { mutableStateOf(initialConfig) }
    var goalText by remember(initialConfig.dailyGoal) { mutableStateOf(initialConfig.dailyGoal.toString()) }
    var playerHpText by remember(initialConfig.battlePlayerHp) { mutableStateOf(initialConfig.battlePlayerHp.toString()) }
    var enemyHpText by remember(initialConfig.battleEnemyHp) { mutableStateOf(initialConfig.battleEnemyHp.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Battle Dragon & Gamify Settings", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = goalText,
                    onValueChange = { goalText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Daily Card Goal (1–10000)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                SettingSwitchRow("Enable Battle Dragon Arena", cfg.battleEnabled) { cfg = cfg.copy(battleEnabled = it) }
                SettingSwitchRow("Battle Animations", cfg.battleAnimations) { cfg = cfg.copy(battleAnimations = it) }
                SettingSwitchRow("Reduced Effects (4GB RAM saver)", cfg.battleReducedEffects) { cfg = cfg.copy(battleReducedEffects = it) }
                SettingSwitchRow("Dragon Evolution Bonuses", cfg.battleDragonStats) { cfg = cfg.copy(battleDragonStats = it) }
                SettingSwitchRow("Sound Effects", cfg.soundEnabled) { cfg = cfg.copy(soundEnabled = it) }
                SettingSwitchRow("Battle Sound Effects", cfg.battleSound) { cfg = cfg.copy(battleSound = it) }
                SettingSwitchRow("Looping Battle Music", cfg.battleMusic) { cfg = cfg.copy(battleMusic = it) }
                SettingSwitchRow("Study Timer Chime", cfg.timerSound) { cfg = cfg.copy(timerSound = it) }

                Text("Master Sound Volume: ${cfg.soundVolume}%", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = cfg.soundVolume.toFloat(),
                    onValueChange = { cfg = cfg.copy(soundVolume = it.roundToInt()) },
                    valueRange = 0f..100f,
                )

                Text("Arena Size", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ArenaSize.entries.forEach { size ->
                        FilterChip(
                            selected = cfg.battleArenaSize == size,
                            onClick = { cfg = cfg.copy(battleArenaSize = size) },
                            label = { Text(size.label) },
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = playerHpText,
                        onValueChange = { playerHpText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Base Player HP") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = enemyHpText,
                        onValueChange = { enemyHpText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Enemy HP") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val updated =
                        cfg.copy(
                            dailyGoal = (goalText.toIntOrNull() ?: cfg.dailyGoal).coerceIn(1, 10000),
                            battlePlayerHp = (playerHpText.toIntOrNull() ?: cfg.battlePlayerHp).coerceIn(20, 1000),
                            battleEnemyHp = (enemyHpText.toIntOrNull() ?: cfg.battleEnemyHp).coerceIn(20, 1000),
                        )
                    onSave(updated)
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun heatColor(
    level: Int,
    isFuture: Boolean,
): Color =
    when {
        isFuture -> Color(0x1494A3B8)
        level == 0 -> Color(0x2294A3B8)
        level == 1 -> Color(0xFFBFDBFE)
        level == 2 -> Color(0xFF60A5FA)
        level == 3 -> Color(0xFF3B82F6)
        level == 4 -> Color(0xFF2563EB)
        else -> Color(0xFF1D4ED8)
    }
