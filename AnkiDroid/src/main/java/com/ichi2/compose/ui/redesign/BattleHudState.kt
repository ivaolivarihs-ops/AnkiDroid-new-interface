// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.runtime.Immutable
import anki.scheduler.CardAnswer.Rating

/**
 * Lightweight, immutable RPG Battle HUD state inspired by AnkiBattleDragon.
 * Operates purely in the UI layer; never touches scheduler intervals or revlog.
 */
@Immutable
data class BattleHudState(
    val playerHp: Int = DEFAULT_MAX_HP,
    val maxPlayerHp: Int = DEFAULT_MAX_HP,
    val dragonHp: Int = DEFAULT_MAX_HP,
    val maxDragonHp: Int = DEFAULT_MAX_HP,
    val wins: Int = 0,
    val combo: Int = 0,
) {
    val playerFraction: Float get() = (playerHp.toFloat() / maxPlayerHp).coerceIn(0f, 1f)
    val dragonFraction: Float get() = (dragonHp.toFloat() / maxDragonHp).coerceIn(0f, 1f)

    fun applyAnswer(rating: Rating): BattleHudState =
        when (rating) {
            Rating.AGAIN -> {
                val nextPlayer = (playerHp - DMG_AGAIN).coerceAtLeast(0)
                if (nextPlayer == 0) {
                    copy(playerHp = maxPlayerHp, dragonHp = maxDragonHp, combo = 0)
                } else {
                    copy(playerHp = nextPlayer, combo = 0)
                }
            }
            Rating.HARD, Rating.GOOD, Rating.EASY -> {
                val dmg =
                    when (rating) {
                        Rating.HARD -> DMG_HARD
                        Rating.GOOD -> DMG_GOOD
                        Rating.EASY -> DMG_EASY
                        else -> 0
                    }
                val nextDragon = (dragonHp - dmg).coerceAtLeast(0)
                if (nextDragon == 0) {
                    copy(
                        dragonHp = maxDragonHp,
                        playerHp = (playerHp + 10).coerceAtMost(maxPlayerHp),
                        wins = wins + 1,
                        combo = combo + 1,
                    )
                } else {
                    copy(dragonHp = nextDragon, combo = combo + 1)
                }
            }
            else -> this
        }

    companion object {
        const val DEFAULT_MAX_HP = 100
        const val DMG_AGAIN = 12
        const val DMG_HARD = 7
        const val DMG_GOOD = 10
        const val DMG_EASY = 14
    }
}
