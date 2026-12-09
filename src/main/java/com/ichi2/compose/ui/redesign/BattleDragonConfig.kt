// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.runtime.Immutable
import com.ichi2.anki.libanki.Collection
import org.json.JSONObject

enum class ArenaSize(val key: String, val heightDp: Int, val label: String) {
    COMPACT("compact", 76, "Compact"),
    NORMAL("normal", 104, "Normal"),
    LARGE("large", 136, "Large"),
    ;

    companion object {
        fun fromKey(key: String?): ArenaSize = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

enum class DeckSortMode(val key: String, val label: String) {
    DEFAULT("default", "Default"),
    NAME("name", "Name"),
    DUE("due", "Most Due"),
    SIZE("size", "Total Due"),
    ;

    companion object {
        fun fromKey(key: String?): DeckSortMode = entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}

@Immutable
data class BattleDragonConfig(
    val dailyGoal: Int = 250,
    val soundEnabled: Boolean = true,
    val soundVolume: Int = 60,
    val modalEveryLevel: Boolean = false,
    val timerEnabled: Boolean = true,
    val timerSeconds: Int = 30,
    val timerSound: Boolean = true,
    val battleEnabled: Boolean = true,
    val battleAnimations: Boolean = true,
    val battleReducedEffects: Boolean = false,
    val battleSound: Boolean = true,
    val battleMusic: Boolean = false,
    val battlePlayerHp: Int = 100,
    val battleEnemyHp: Int = 100,
    val battleArenaSize: ArenaSize = ArenaSize.NORMAL,
    val battleVolume: Int = 100,
    val battleDmgAgain: Int = 12,
    val battleDmgHard: Int = 7,
    val battleDmgGood: Int = 10,
    val battleDmgEasy: Int = 14,
    val battleDragonStats: Boolean = true,
    val deckSortMode: DeckSortMode = DeckSortMode.DEFAULT,
) {
    fun toJson(): JSONObject =
        JSONObject().apply {
            put("daily_goal", dailyGoal.coerceIn(1, 10000))
            put("sound_enabled", soundEnabled)
            put("sound_volume", soundVolume.coerceIn(0, 100))
            put("modal_every_level", modalEveryLevel)
            put("timer_enabled", timerEnabled)
            put("timer_seconds", timerSeconds.coerceIn(3, 3600))
            put("timer_sound", timerSound)
            put("battle_enabled", battleEnabled)
            put("battle_animations", battleAnimations)
            put("battle_reduced_effects", battleReducedEffects)
            put("battle_sound", battleSound)
            put("battle_music", battleMusic)
            put("battle_player_hp", battlePlayerHp.coerceIn(20, 1000))
            put("battle_enemy_hp", battleEnemyHp.coerceIn(20, 1000))
            put("battle_arena_size", battleArenaSize.key)
            put("battle_volume", battleVolume.coerceIn(0, 100))
            put("battle_dmg_again", battleDmgAgain.coerceIn(1, 100))
            put("battle_dmg_hard", battleDmgHard.coerceIn(1, 100))
            put("battle_dmg_good", battleDmgGood.coerceIn(1, 100))
            put("battle_dmg_easy", battleDmgEasy.coerceIn(1, 100))
            put("battle_dragon_stats", battleDragonStats)
            put("deck_sort_mode", deckSortMode.key)
        }

    companion object {
        const val CONFIG_KEY = "dcConfig"

        fun fromJson(obj: JSONObject?): BattleDragonConfig {
            if (obj == null) return BattleDragonConfig()
            return BattleDragonConfig(
                dailyGoal = obj.optInt("daily_goal", 250).coerceIn(1, 10000),
                soundEnabled = obj.optBoolean("sound_enabled", true),
                soundVolume = obj.optInt("sound_volume", 60).coerceIn(0, 100),
                modalEveryLevel = obj.optBoolean("modal_every_level", false),
                timerEnabled = obj.optBoolean("timer_enabled", true),
                timerSeconds = obj.optInt("timer_seconds", 30).coerceIn(3, 3600),
                timerSound = obj.optBoolean("timer_sound", true),
                battleEnabled = obj.optBoolean("battle_enabled", true),
                battleAnimations = obj.optBoolean("battle_animations", true),
                battleReducedEffects = obj.optBoolean("battle_reduced_effects", false),
                battleSound = obj.optBoolean("battle_sound", true),
                battleMusic = obj.optBoolean("battle_music", false),
                battlePlayerHp = obj.optInt("battle_player_hp", 100).coerceIn(20, 1000),
                battleEnemyHp = obj.optInt("battle_enemy_hp", 100).coerceIn(20, 1000),
                battleArenaSize = ArenaSize.fromKey(obj.optString("battle_arena_size", "normal")),
                battleVolume = obj.optInt("battle_volume", 100).coerceIn(0, 100),
                battleDmgAgain = obj.optInt("battle_dmg_again", 12).coerceIn(1, 100),
                battleDmgHard = obj.optInt("battle_dmg_hard", 7).coerceIn(1, 100),
                battleDmgGood = obj.optInt("battle_dmg_good", 10).coerceIn(1, 100),
                battleDmgEasy = obj.optInt("battle_dmg_easy", 14).coerceIn(1, 100),
                battleDragonStats = obj.optBoolean("battle_dragon_stats", true),
                deckSortMode = DeckSortMode.fromKey(obj.optString("deck_sort_mode", "default")),
            )
        }

        fun load(col: Collection): BattleDragonConfig =
            fromJson(col.config.getObject(CONFIG_KEY, JSONObject()))

        fun save(
            col: Collection,
            cfg: BattleDragonConfig,
        ) {
            col.config.set(CONFIG_KEY, cfg.toJson())
        }
    }
}
