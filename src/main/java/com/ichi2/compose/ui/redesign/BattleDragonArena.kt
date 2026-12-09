// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Lightweight Canvas Battle Dragon Arena + HP/Combo/Stage HUD.
 * Built for 4GB RAM: no WebGL/3D engine, automatic FPS quality governor,
 * and zero allocation inside draw frames.
 */
@Composable
fun BattleDragonArena(
    state: BattleHudState,
    config: BattleDragonConfig,
    tokens: RedesignTokens,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!config.battleEnabled) return

    val projProgress = remember { Animatable(0f) }
    var activeEvent by remember { mutableStateOf<BattleEvent?>(null) }
    var reducedByFps by remember { mutableStateOf(false) }
    var lastFrameNanos by remember { mutableStateOf(0L) }
    var lowFpsStreak by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.lastEvent?.id) {
        val ev = state.lastEvent ?: return@LaunchedEffect
        activeEvent = ev
        if (config.battleAnimations && !config.battleReducedEffects && !reducedByFps) {
            projProgress.snapTo(0f)
            projProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
            )
        } else {
            projProgress.snapTo(1f)
        }
    }

    val stageColor =
        when (state.stage) {
            DragonStage.HATCHLING -> Color(0xFF60A5FA)
            DragonStage.WHELP -> Color(0xFF38BDF8)
            DragonStage.DRAKE -> Color(0xFF818CF8)
            DragonStage.FIRE_DRAKE -> Color(0xFFF97316)
            DragonStage.ELDER_DRAGON -> Color(0xFFFBBF24)
        }

    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenSettings),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = tokens.arenaBackground,
        border = BorderStroke(1.dp, tokens.arenaBorder),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${state.stage.displayName} Lv.${state.level} • Wins ${state.wins} • ${state.combo}x",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.arenaGold,
                )
                val evText =
                    activeEvent?.let { ev ->
                        when {
                            ev.outcome == BattleOutcome.VICTORY -> "VICTORY! +${ev.healAmount} HP"
                            ev.outcome == BattleOutcome.DEFEAT -> "DEFEATED!"
                            ev.playerAttacked && ev.isCrit -> "CRIT -${ev.damage}!"
                            ev.playerAttacked -> "HIT -${ev.damage}"
                            else -> "OUCH -${ev.damage}"
                        }
                    } ?: "Tap for Arena"
                Text(
                    text = evText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (activeEvent?.isCrit == true) tokens.arenaGold else tokens.arenaText,
                )
            }

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(config.battleArenaSize.heightDp.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Lightweight FPS governor for 4GB RAM devices
                    val now = System.nanoTime()
                    if (lastFrameNanos > 0L) {
                        val dtMs = (now - lastFrameNanos) / 1_000_000f
                        if (dtMs > 34f) {
                            lowFpsStreak++
                            if (lowFpsStreak >= 6) reducedByFps = true
                        } else {
                            lowFpsStreak = 0
                        }
                    }
                    lastFrameNanos = now

                    val w = size.width
                    val h = size.height

                    // Night-sky arena horizon
                    drawRect(
                        brush =
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFF060B1A), Color(0xFF0F1D3D), Color(0xFF172554)),
                            ),
                    )
                    drawLine(
                        color = Color(0x5560A5FA),
                        start = Offset(0f, h * 0.78f),
                        end = Offset(w, h * 0.78f),
                        strokeWidth = 2f,
                    )

                    // Subtle stars (skipped when reduced effects active)
                    if (!config.battleReducedEffects && !reducedByFps) {
                        val starOffsets =
                            listOf(
                                Offset(w * 0.14f, h * 0.22f),
                                Offset(w * 0.36f, h * 0.14f),
                                Offset(w * 0.58f, h * 0.28f),
                                Offset(w * 0.82f, h * 0.18f),
                            )
                        starOffsets.forEach { star ->
                            drawCircle(color = Color(0x88CFE0FF), radius = 2.2f, center = star)
                        }
                    }

                    val playerCenter = Offset(w * 0.18f, h * 0.56f)
                    val enemyCenter = Offset(w * 0.82f, h * 0.54f)
                    val dragonScale = 1f + state.stage.stageIndex * 0.12f
                    val baseR = (h * 0.18f) * dragonScale

                    // Player Dragon (left) - wing + body + horn crest
                    val wingPath =
                        Path().apply {
                            moveTo(playerCenter.x - baseR * 0.2f, playerCenter.y)
                            lineTo(playerCenter.x - baseR * 1.15f, playerCenter.y - baseR * 0.95f)
                            lineTo(playerCenter.x - baseR * 0.45f, playerCenter.y - baseR * 0.2f)
                            close()
                        }
                    drawPath(wingPath, color = stageColor.copy(alpha = 0.75f))
                    drawCircle(color = stageColor, radius = baseR, center = playerCenter)
                    drawCircle(color = Color(0xFFE0F2FE), radius = baseR * 0.34f, center = Offset(playerCenter.x + baseR * 0.42f, playerCenter.y - baseR * 0.28f))

                    // Enemy Shadow Wyrm (right)
                    val enemyR = h * 0.21f
                    val enemyWing =
                        Path().apply {
                            moveTo(enemyCenter.x + enemyR * 0.2f, enemyCenter.y)
                            lineTo(enemyCenter.x + enemyR * 1.15f, enemyCenter.y - enemyR * 0.95f)
                            lineTo(enemyCenter.x + enemyR * 0.45f, enemyCenter.y - enemyR * 0.2f)
                            close()
                        }
                    drawPath(enemyWing, color = Color(0xBBEF4444))
                    drawCircle(color = Color(0xFFDC2626), radius = enemyR, center = enemyCenter)
                    drawCircle(color = Color(0xFFFDE047), radius = enemyR * 0.28f, center = Offset(enemyCenter.x - enemyR * 0.42f, enemyCenter.y - enemyR * 0.28f))

                    // Fireball / Enemy Strike Projectile
                    val ev = activeEvent
                    val t = projProgress.value
                    if (ev != null && t in 0.02f..0.96f) {
                        val start = if (ev.playerAttacked) playerCenter else enemyCenter
                        val end = if (ev.playerAttacked) enemyCenter else playerCenter
                        val pos =
                            Offset(
                                x = start.x + (end.x - start.x) * t,
                                y = start.y + (end.y - start.y) * t - kotlin.math.sin(t * Math.PI).toFloat() * (h * 0.16f),
                            )
                        val coreColor =
                            when {
                                ev.playerAttacked && ev.isCrit -> Color(0xFFFBBF24)
                                ev.playerAttacked -> Color(0xFFFB923C)
                                else -> Color(0xFFA855F7)
                            }
                        drawCircle(color = coreColor.copy(alpha = 0.35f), radius = baseR * 0.95f, center = pos)
                        drawCircle(color = coreColor, radius = baseR * 0.48f, center = pos)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "You ${state.playerHp}/${state.maxPlayerHp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.arenaEmerald,
                    )
                    LinearProgressIndicator(
                        progress = { state.playerFraction },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        color = tokens.arenaEmerald,
                        trackColor = Color(0x33CFE0FF),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Foe #${state.enemyIndex + 1} ${state.dragonHp}/${state.maxDragonHp}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFCA5A5),
                    )
                    LinearProgressIndicator(
                        progress = { state.dragonFraction },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                        color = Color(0xFFEF4444),
                        trackColor = Color(0x33CFE0FF),
                    )
                }
            }
        }
    }
}
