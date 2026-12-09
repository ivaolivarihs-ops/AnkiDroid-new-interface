// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.runtime.Immutable
import anki.scheduler.CardAnswer.Rating
import com.ichi2.anki.libanki.Collection
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

enum class DragonStage(
    val stageIndex: Int,
    val minLevel: Int,
    val displayName: String,
    val damageMultiplier: Float,
    val bonusHp: Int,
) {
    HATCHLING(0, 1, "Hatchling", 1.0f, 0),
    WHELP(1, 5, "Whelp", 1.1f, 10),
    DRAKE(2, 15, "Drake", 1.2f, 20),
    FIRE_DRAKE(3, 30, "Fire Drake", 1.35f, 35),
    ELDER_DRAGON(4, 60, "Elder Dragon", 1.5f, 50),
    ;

    companion object {
        fun forLevel(level: Int): DragonStage {
            var match = HATCHLING
            for (stage in entries) {
                if (level >= stage.minLevel) match = stage
            }
            return match
        }
    }
}

enum class BattleOutcome {
    NONE,
    VICTORY,
    DEFEAT,
}

@Immutable
data class BattleEvent(
    val id: Long,
    val playerAttacked: Boolean,
    val damage: Int,
    val isCrit: Boolean,
    val outcome: BattleOutcome,
    val healAmount: Int,
)

/**
 * Full AnkiBattleDragon combat state persisted in `col.config["dcBattle"]`.
 * Reads card ratings without ever altering card ratings or scheduling.
 */
@Immutable
data class BattleHudState(
    val playerHp: Int = DEFAULT_MAX_HP,
    val maxPlayerHp: Int = DEFAULT_MAX_HP,
    val dragonHp: Int = DEFAULT_MAX_HP,
    val maxDragonHp: Int = DEFAULT_MAX_HP,
    val enemyIndex: Int = 0,
    val wins: Int = 0,
    val defeats: Int = 0,
    val combo: Int = 0,
    val level: Int = 1,
    val stage: DragonStage = DragonStage.HATCHLING,
    val lastEvent: BattleEvent? = null,
) {
    val playerFraction: Float
        get() = (playerHp.toFloat() / maxPlayerHp.coerceAtLeast(1)).coerceIn(0f, 1f)

    val dragonFraction: Float
        get() = (dragonHp.toFloat() / maxDragonHp.coerceAtLeast(1)).coerceIn(0f, 1f)

    fun withConfigAndLevel(
        cfg: BattleDragonConfig,
        newLevel: Int,
    ): BattleHudState {
        val newStage = DragonStage.forLevel(newLevel)
        val bonusHp = if (cfg.battleDragonStats) newStage.bonusHp else 0
        val newPMax = (cfg.battlePlayerHp.coerceIn(MIN_HP, MAX_HP) + bonusHp).coerceIn(MIN_HP, MAX_TOTAL_HP)
        val newEMax = cfg.battleEnemyHp.coerceIn(MIN_HP, MAX_HP)
        if (newPMax == maxPlayerHp && newEMax == maxDragonHp && newLevel == level && newStage == stage) {
            return this
        }
        val migratedPhp = ((playerHp.toFloat() / maxPlayerHp.coerceAtLeast(1)) * newPMax).roundToInt().coerceIn(1, newPMax)
        val migratedEhp = ((dragonHp.toFloat() / maxDragonHp.coerceAtLeast(1)) * newEMax).roundToInt().coerceIn(1, newEMax)
        return copy(
            playerHp = migratedPhp,
            maxPlayerHp = newPMax,
            dragonHp = migratedEhp,
            maxDragonHp = newEMax,
            level = newLevel,
            stage = newStage,
        )
    }

    fun applyAnswer(
        rating: Rating,
        cfg: BattleDragonConfig = BattleDragonConfig(),
        rng: Random = Random.Default,
        eventId: Long = System.nanoTime(),
    ): BattleHudState =
        when (rating) {
            Rating.AGAIN -> {
                val baseDmg = cfg.battleDmgAgain.coerceIn(1, 100)
                val dmg = spread(baseDmg, rng)
                val nextPhp = max(0, playerHp - dmg)
                if (nextPhp == 0) {
                    val ev = BattleEvent(eventId, playerAttacked = false, damage = dmg, isCrit = false, outcome = BattleOutcome.DEFEAT, healAmount = 0)
                    copy(
                        playerHp = maxPlayerHp,
                        dragonHp = maxDragonHp,
                        defeats = defeats + 1,
                        combo = 0,
                        lastEvent = ev,
                    )
                } else {
                    val ev = BattleEvent(eventId, playerAttacked = false, damage = dmg, isCrit = false, outcome = BattleOutcome.NONE, healAmount = 0)
                    copy(playerHp = nextPhp, combo = 0, lastEvent = ev)
                }
            }
            Rating.HARD, Rating.GOOD, Rating.EASY, Rating.UNRECOGNIZED -> {
                val rawBase =
                    when (rating) {
                        Rating.HARD -> cfg.battleDmgHard
                        Rating.EASY -> cfg.battleDmgEasy
                        else -> cfg.battleDmgGood
                    }.coerceIn(1, 100)
                val scaledBase =
                    if (cfg.battleDragonStats) {
                        (rawBase * stage.damageMultiplier).roundToInt().coerceAtLeast(1)
                    } else {
                        rawBase
                    }
                var dmg = spread(scaledBase, rng)
                val canCrit = rating == Rating.GOOD || rating == Rating.EASY
                val isCrit = canCrit && rng.nextFloat() < CRIT_CHANCE
                if (isCrit) {
                    dmg = (dmg * CRIT_MULT).roundToInt().coerceAtLeast(1)
                }
                val nextEhp = max(0, dragonHp - dmg)
                if (nextEhp == 0) {
                    val heal = min(HEAL_ON_WIN, maxPlayerHp - playerHp)
                    val ev = BattleEvent(eventId, playerAttacked = true, damage = dmg, isCrit = isCrit, outcome = BattleOutcome.VICTORY, healAmount = heal)
                    copy(
                        playerHp = (playerHp + heal).coerceAtMost(maxPlayerHp),
                        dragonHp = maxDragonHp,
                        enemyIndex = enemyIndex + 1,
                        wins = wins + 1,
                        combo = combo + 1,
                        lastEvent = ev,
                    )
                } else {
                    val ev = BattleEvent(eventId, playerAttacked = true, damage = dmg, isCrit = isCrit, outcome = BattleOutcome.NONE, healAmount = 0)
                    copy(
                        dragonHp = nextEhp,
                        combo = combo + 1,
                        lastEvent = ev,
                    )
                }
            }
        }

    fun toJson(): JSONObject =
        JSONObject().apply {
            put("php", playerHp)
            put("pmax", maxPlayerHp)
            put("ehp", dragonHp)
            put("emax", maxDragonHp)
            put("enemy", enemyIndex)
            put("wins", wins)
            put("defeats", defeats)
            put("combo", combo)
        }

    companion object {
        const val CONFIG_KEY = "dcBattle"
        const val DEFAULT_MAX_HP = 100
        const val MIN_HP = 20
        const val MAX_HP = 1000
        const val MAX_TOTAL_HP = 1100
        const val HEAL_ON_WIN = 20
        const val CRIT_CHANCE = 0.10f
        const val CRIT_MULT = 1.5f
        const val DMG_AGAIN = 12
        const val DMG_HARD = 7
        const val DMG_GOOD = 10
        const val DMG_EASY = 14

        private fun spread(
            base: Int,
            rng: Random,
        ): Int {
            val delta = max(1, (base * 0.15f).roundToInt())
            return max(1, base + rng.nextInt(-delta, delta + 1))
        }

        fun load(
            col: Collection,
            cfg: BattleDragonConfig,
            level: Int,
        ): BattleHudState {
            val obj = col.config.getObject(CONFIG_KEY, JSONObject())
            val stage = DragonStage.forLevel(level)
            val bonusHp = if (cfg.battleDragonStats) stage.bonusHp else 0
            val pmax = (cfg.battlePlayerHp.coerceIn(MIN_HP, MAX_HP) + bonusHp).coerceIn(MIN_HP, MAX_TOTAL_HP)
            val emax = cfg.battleEnemyHp.coerceIn(MIN_HP, MAX_HP)
            val savedPmax = obj.optInt("pmax", pmax).coerceIn(MIN_HP, MAX_TOTAL_HP)
            val savedEmax = obj.optInt("emax", emax).coerceIn(MIN_HP, MAX_TOTAL_HP)
            val savedPhp = obj.optInt("php", savedPmax).coerceIn(1, savedPmax)
            val savedEhp = obj.optInt("ehp", savedEmax).coerceIn(1, savedEmax)
            return BattleHudState(
                playerHp = savedPhp,
                maxPlayerHp = savedPmax,
                dragonHp = savedEhp,
                maxDragonHp = savedEmax,
                enemyIndex = obj.optInt("enemy", 0).coerceAtLeast(0),
                wins = obj.optInt("wins", 0).coerceAtLeast(0),
                defeats = obj.optInt("defeats", 0).coerceAtLeast(0),
                combo = obj.optInt("combo", 0).coerceAtLeast(0),
                level = level,
                stage = stage,
            ).withConfigAndLevel(cfg, level)
        }

        fun save(
            col: Collection,
            state: BattleHudState,
        ) {
            col.config.set(CONFIG_KEY, state.toJson())
        }
    }
}
