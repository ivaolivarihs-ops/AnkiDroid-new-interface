// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ichi2.anki.deckpicker.DisplayDeckNode

@Composable
fun StatPill(
    label: String,
    count: Int,
    accentColor: Color,
    modifier: Modifier = Modifier,
    isActive: Boolean = false,
) {
    val containerAlpha = if (count > 0 || isActive) 0.16f else 0.06f
    val textColor = if (count > 0 || isActive) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accentColor.copy(alpha = containerAlpha),
        border = if (isActive) BorderStroke(1.dp, accentColor.copy(alpha = 0.65f)) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = textColor,
            )
            if (label.isNotEmpty()) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = textColor.copy(alpha = 0.9f),
                )
            }
        }
    }
}

@Composable
fun DailyGoalHeroCard(
    totalCardsDue: Int?,
    studiedTodayCount: Int,
    dailyGoal: Int,
    level: Int,
    xpProgress: Float,
    studiedTodaySummary: String,
    tokens: RedesignTokens,
    onStudyNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val goalFraction = if (dailyGoal > 0) (studiedTodayCount.toFloat() / dailyGoal).coerceIn(0f, 1f) else 0f

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = tokens.glassSurface,
        border = BorderStroke(1.dp, tokens.glassBorder),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Lightweight Compose Canvas Daily Goal Ring (no heavy offscreen blur)
            Box(
                modifier = Modifier.size(76.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(76.dp)) {
                    val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(
                        color = tokens.glassBorder.copy(alpha = 0.25f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke,
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(tokens.accentBlue, tokens.accentViolet, tokens.accentBlue)),
                        startAngle = -90f,
                        sweepAngle = 360f * goalFraction,
                        useCenter = false,
                        style = stroke,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = studiedTodayCount.toString(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = "/$dailyGoal",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "LVL $level",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = tokens.accentBlue,
                    )
                    Text(
                        text = if ((totalCardsDue ?: 0) > 0) "$totalCardsDue due" else "Goal Ready",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface,
                    )
                }

                LinearProgressIndicator(
                    progress = { xpProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = tokens.accentViolet,
                    trackColor = tokens.glassBorder.copy(alpha = 0.25f),
                )

                if (studiedTodaySummary.isNotBlank()) {
                    Text(
                        text = studiedTodaySummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if ((totalCardsDue ?: 0) > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(Brush.linearGradient(listOf(tokens.accentBlue, tokens.accentIndigo)))
                        .clickable(onClick = onStudyNextClick)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Study",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
fun DeckCard(
    deck: DisplayDeckNode,
    tokens: RedesignTokens,
    onDeckClick: () -> Unit,
    onDeckLongClick: () -> Unit,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val indent = (deck.depth.coerceAtMost(4) * 14).dp
    val containerColor = if (deck.isSelected) tokens.glassSurfaceStrong else tokens.glassSurface
    val borderColor = if (deck.isSelected) tokens.glassBorderStrong else tokens.glassBorder

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = indent)
            .clip(RoundedCornerShape(tokens.cardCornerRadius))
            .combinedClickable(
                onClick = onDeckClick,
                onLongClick = onDeckLongClick,
            ),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (deck.canCollapse) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onToggleExpand),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (deck.collapsed) "▸" else "▾",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.accentBlue,
                    )
                }
                Spacer(Modifier.width(6.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deck.lastDeckNameComponent,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (deck.depth == 0) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (deck.filtered) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Filtered deck",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.accentBlue,
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (deck.newCount > 0) {
                    StatPill(label = "", count = deck.newCount, accentColor = tokens.newBadgeColor)
                }
                if (deck.lrnCount > 0) {
                    StatPill(label = "", count = deck.lrnCount, accentColor = tokens.learnBadgeColor)
                }
                if (deck.revCount > 0) {
                    StatPill(label = "", count = deck.revCount, accentColor = tokens.reviewBadgeColor)
                }
            }
        }
    }
}

@Composable
fun EmptyCollectionCard(
    tokens: RedesignTokens,
    onAddNoteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = tokens.glassSurface,
        border = BorderStroke(1.dp, tokens.glassBorder),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Your collection is empty",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = "Add your first note or sync an existing AnkiWeb account to begin your streak.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onAddNoteClick,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = tokens.accentBlue),
            ) {
                Text("Add Note")
            }
        }
    }
}
