// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import anki.scheduler.CardAnswer.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModernUiDesignTokensTest {
    @Test
    fun `default design tokens maintain readable spacing and radii`() {
        val tokens = RedesignTokens()
        assertTrue(tokens.cardCornerRadius.value >= 12f)
        assertTrue(tokens.standardPadding.value >= 12f)
        assertEquals(180, RedesignMotion.STANDARD_DURATION_MS)
    }

    @Test
    fun `navigation tabs cover core app destinations`() {
        val labels = RedesignTab.entries.map { it.label }
        assertEquals(listOf("Decks", "Browse", "Stats", "Settings"), labels)
    }

    @Test
    fun `battle hud applies AnkiBattleDragon rating damage and resets on victory`() {
        val start = BattleHudState(playerHp = 100, dragonHp = 14, wins = 0, combo = 2)
        val afterEasy = start.applyAnswer(Rating.EASY)
        assertEquals(1, afterEasy.wins)
        assertEquals(3, afterEasy.combo)
        assertEquals(BattleHudState.DEFAULT_MAX_HP, afterEasy.dragonHp)

        val afterAgain = afterEasy.applyAnswer(Rating.AGAIN)
        assertEquals(88, afterAgain.playerHp)
        assertEquals(0, afterAgain.combo)
    }
}
