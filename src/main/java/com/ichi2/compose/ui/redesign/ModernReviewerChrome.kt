// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ichi2.anki.libanki.sched.Counts
import com.ichi2.anki.ui.windows.reviewer.StudyCounts

/**
 * Reviewer top bar + compact Battle Dragon HUD inspired by AnkiBattleDragon's
 * `#060B1A` arena strip, designed for 4GB RAM without WebGL/3D overhead.
 */
@Composable
fun ModernReviewerTopBar(
    deckTitle: String,
    counts: StudyCounts,
    battleHud: BattleHudState,
    undoLabel: String?,
    onBackClick: () -> Unit,
    onUndoClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = rememberRedesignTokens()
    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onBackClick) {
                    Text("Back")
                }

                Text(
                    text = deckTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 6.dp),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    StatPill(
                        label = "",
                        count = counts.new.toIntOrNull() ?: 0,
                        accentColor = tokens.newBadgeColor,
                        isActive = counts.activeQueue == Counts.Queue.NEW,
                    )
                    StatPill(
                        label = "",
                        count = counts.learn.toIntOrNull() ?: 0,
                        accentColor = tokens.learnBadgeColor,
                        isActive = counts.activeQueue == Counts.Queue.LRN,
                    )
                    StatPill(
                        label = "",
                        count = counts.review.toIntOrNull() ?: 0,
                        accentColor = tokens.reviewBadgeColor,
                        isActive = counts.activeQueue == Counts.Queue.REV,
                    )
                }

                if (!undoLabel.isNullOrBlank()) {
                    TextButton(onClick = onUndoClick) {
                        Text("Undo")
                    }
                }
                TextButton(onClick = onMoreClick) {
                    Text("More")
                }
            }
        }

        BattleDragonHudStrip(
            state = battleHud,
            tokens = tokens,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
fun BattleDragonHudStrip(
    state: BattleHudState,
    tokens: RedesignTokens,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = tokens.arenaBackground,
        border = BorderStroke(1.dp, tokens.arenaBorder),
    ) {
        Column(
            modifier = Modifier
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
                    text = "Wins ${state.wins}  •  Combo ${state.combo}x",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = tokens.arenaGold,
                )
                Text(
                    text = "HP ${state.playerHp}/${state.maxPlayerHp}  vs  Dragon ${state.dragonHp}/${state.maxDragonHp}",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.arenaText,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LinearProgressIndicator(
                    progress = { state.playerFraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = tokens.arenaEmerald,
                    trackColor = Color(0x33CFE0FF),
                )
                LinearProgressIndicator(
                    progress = { state.dragonFraction },
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = Color(0xFFEF4444),
                    trackColor = Color(0x33CFE0FF),
                )
            }
        }
    }
}
