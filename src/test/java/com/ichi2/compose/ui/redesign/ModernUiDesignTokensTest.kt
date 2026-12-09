// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import anki.scheduler.CardAnswer.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ModernUiDesignTokensTest {
    @Test
    fun `dragon evolution stages match level thresholds and bonuses`() {
        assertEquals(DragonStage.HATCHLING, DragonStage.forLevel(1))
        assertEquals(DragonStage.WHELP, DragonStage.forLevel(5))
        assertEquals(DragonStage.DRAKE, DragonStage.forLevel(15))
        assertEquals(DragonStage.FIRE_DRAKE, DragonStage.forLevel(30))
        assertEquals(DragonStage.ELDER_DRAGON, DragonStage.forLevel(60))
        assertEquals(1.5f, DragonStage.ELDER_DRAGON.damageMultiplier, 0.001f)
        assertEquals(50, DragonStage.ELDER_DRAGON.bonusHp)
    }

    @Test
    fun `battle hud applies rating driven combat without altering scheduling`() {
        val rng = Random(42)
        val initial = BattleHudState(playerHp = 100, maxPlayerHp = 100, dragonHp = 100, maxDragonHp = 100)
        val afterGood = initial.applyAnswer(Rating.GOOD, rng = rng)
        assertTrue(afterGood.dragonHp < 100)
        assertEquals(100, afterGood.playerHp)
        assertEquals(1, afterGood.combo)

        val afterAgain = afterGood.applyAnswer(Rating.AGAIN, rng = rng)
        assertTrue(afterAgain.playerHp < 100)
        assertEquals(0, afterAgain.combo)
    }

    @Test
    fun `battle victory heals player and increments wins`() {
        val lowEnemy = BattleHudState(playerHp = 60, maxPlayerHp = 100, dragonHp = 1, maxDragonHp = 100)
        val afterWin = lowEnemy.applyAnswer(Rating.EASY, rng = Random(1))
        assertEquals(1, afterWin.wins)
        assertEquals(1, afterWin.enemyIndex)
        assertEquals(80, afterWin.playerHp)
        assertEquals(100, afterWin.dragonHp)
    }

    @Test
    fun `gamify engine level progression and heat levels are consistent`() {
        assertEquals(1, GamifyEngine.levelForXp(0))
        val (lv1, into1, need1) = GamifyEngine.levelProgress(0)
        assertEquals(1, lv1)
        assertEquals(0, into1)
        assertTrue(need1 >= 110)
        assertTrue(GamifyEngine.levelForXp(50_000) > 10)

        assertEquals(0, GamifyEngine.heatLevel(0))
        assertEquals(1, GamifyEngine.heatLevel(5))
        assertEquals(5, GamifyEngine.heatLevel(120))
    }

    @Test
    fun `battle dragon config round trips through json`() {
        val original =
            BattleDragonConfig(
                dailyGoal = 300,
                timerSeconds = 45,
                battleArenaSize = ArenaSize.LARGE,
                deckSortMode = DeckSortMode.DUE,
                battleMusic = true,
            )
        val restored = BattleDragonConfig.fromJson(original.toJson())
        assertEquals(original, restored)
        assertFalse(restored.battleReducedEffects)
    }
}
