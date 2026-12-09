// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Blue-glass & Battle Dragon visual tokens inspired by AnkiBattleDragon,
 * layered atop [com.ichi2.compose.theme.AnkiDroidTheme] for full light/dark/black parity.
 */
@Immutable
data class RedesignTokens(
    val cardCornerRadius: Dp = 14.dp,
    val pillCornerRadius: Dp = 999.dp,
    val deckIndentStep: Dp = 14.dp,
    val standardPadding: Dp = 16.dp,
    val glassSurface: Color = Color(0x1A3B82F6),
    val glassSurfaceStrong: Color = Color(0x2E3B82F6),
    val glassBorder: Color = Color(0x4D60A5FA),
    val glassBorderStrong: Color = Color(0x9960A5FA),
    val accentBlue: Color = Color(0xFF3B82F6),
    val accentIndigo: Color = Color(0xFF6366F1),
    val accentViolet: Color = Color(0xFFA78BFA),
    val arenaBackground: Color = Color(0xFF060B1A),
    val arenaBorder: Color = Color(0x3878A0FF),
    val arenaText: Color = Color(0xFFCFE0FF),
    val arenaGold: Color = Color(0xFFFFD27A),
    val arenaEmerald: Color = Color(0xFF8FE3A4),
    val timerAmber: Color = Color(0xFFF59E0B),
    val newBadgeColor: Color = Color(0xFF60A5FA),
    val learnBadgeColor: Color = Color(0xFFF59E0B),
    val reviewBadgeColor: Color = Color(0xFF34D399),
)

object RedesignMotion {
    const val STANDARD_DURATION_MS = 180

    fun <T> standardTween() = tween<T>(
        durationMillis = STANDARD_DURATION_MS,
        easing = FastOutSlowInEasing,
    )
}

@Composable
@ReadOnlyComposable
fun rememberRedesignTokens(): RedesignTokens {
    val scheme = MaterialTheme.colorScheme
    return RedesignTokens(
        newBadgeColor = scheme.primary,
        learnBadgeColor = Color(0xFFF59E0B),
        reviewBadgeColor = Color(0xFF10B981),
    )
}
