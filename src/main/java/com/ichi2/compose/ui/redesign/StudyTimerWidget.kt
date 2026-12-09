// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

val TIMER_PRESETS = listOf(10, 15, 30, 45, 60, 90, 120)

/**
 * Non-intrusive per-card countdown ring for the reviewer left gutter.
 * Pauses automatically while modals are open and plays a gentle chime on 0
 * without flipping, skipping, or answering the card.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyTimerGutterWidget(
    cardResetToken: Long,
    paused: Boolean,
    config: BattleDragonConfig,
    tokens: RedesignTokens,
    onTimeUp: () -> Unit,
    onUpdateTimerConfig: (enabled: Boolean, seconds: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showConfigDialog by remember { mutableStateOf(false) }
    var remaining by remember(cardResetToken, config.timerSeconds) { mutableIntStateOf(config.timerSeconds.coerceIn(3, 3600)) }
    var firedChimeForToken by remember(cardResetToken) { mutableStateOf(false) }

    LaunchedEffect(cardResetToken, paused, showConfigDialog, config.timerEnabled, config.timerSeconds) {
        if (!config.timerEnabled || paused || showConfigDialog) return@LaunchedEffect
        while (remaining > 0) {
            delay(1000L)
            remaining--
        }
        if (remaining == 0 && !firedChimeForToken) {
            firedChimeForToken = true
            onTimeUp()
        }
    }

    val total = config.timerSeconds.coerceAtLeast(1)
    val fraction = (remaining.toFloat() / total).coerceIn(0f, 1f)
    val ringColor =
        when {
            !config.timerEnabled -> MaterialTheme.colorScheme.outline
            remaining == 0 -> Color(0xFFEF4444)
            remaining <= 5 -> Color(0xFFF59E0B)
            else -> tokens.accentPrimary
        }

    Surface(
        modifier =
            modifier
                .size(54.dp)
                .clickable { showConfigDialog = true },
        shape = CircleShape,
        color = Color(0xCC0B142B),
        border = BorderStroke(1.dp, tokens.glassBorder),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(44.dp)) {
                val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                drawArc(
                    color = Color(0x3360A5FA),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = stroke,
                )
                if (config.timerEnabled) {
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = 360f * fraction,
                        useCenter = false,
                        style = stroke,
                    )
                }
            }
            Text(
                text = if (!config.timerEnabled) "OFF" else formatTimerLabel(remaining),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFFE2E8F0),
            )
        }
    }

    if (showConfigDialog) {
        var draftEnabled by remember(config.timerEnabled) { mutableStateOf(config.timerEnabled) }
        var customText by remember(config.timerSeconds) { mutableStateOf(config.timerSeconds.toString()) }

        AlertDialog(
            onDismissRequest = { showConfigDialog = false },
            title = { Text("Per-Card Study Timer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Enable study timer")
                        Switch(checked = draftEnabled, onCheckedChange = { draftEnabled = it })
                    }
                    Text("Presets (seconds)", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TIMER_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = customText.toIntOrNull() == preset,
                                onClick = { customText = preset.toString() },
                                label = { Text("${preset}s") },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customText,
                        onValueChange = { customText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Custom seconds (3–3600)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val secs = (customText.toIntOrNull() ?: config.timerSeconds).coerceIn(3, 3600)
                        onUpdateTimerConfig(draftEnabled, secs)
                        remaining = secs
                        showConfigDialog = false
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfigDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

private fun formatTimerLabel(seconds: Int): String =
    if (seconds >= 60) {
        val m = seconds / 60
        val s = seconds % 60
        "${m}:${s.toString().padStart(2, '0')}"
    } else {
        "${seconds}s"
    }
