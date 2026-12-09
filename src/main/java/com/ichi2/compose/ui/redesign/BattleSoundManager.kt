// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.ichi2.anki.R
import timber.log.Timber

/**
 * Low-memory SoundPool + optional MediaPlayer wrapper for AnkiBattleDragon's
 * 21 WAV sound effects in `res/raw/`. Safe on 4GB RAM devices.
 */
class BattleSoundManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val soundPool: SoundPool =
        SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()

    private val soundIds = HashMap<String, Int>(24)
    private var musicPlayer: MediaPlayer? = null
    private var released = false

    init {
        val rawMap =
            mapOf(
                "achievement" to R.raw.achievement,
                "battle_boom" to R.raw.battle_boom,
                "battle_charge" to R.raw.battle_charge,
                "battle_charge_e" to R.raw.battle_charge_e,
                "battle_core" to R.raw.battle_core,
                "battle_core_e" to R.raw.battle_core_e,
                "battle_defeat" to R.raw.battle_defeat,
                "battle_evolve" to R.raw.battle_evolve,
                "battle_fade" to R.raw.battle_fade,
                "battle_hurt" to R.raw.battle_hurt,
                "battle_launch" to R.raw.battle_launch,
                "battle_launch_e" to R.raw.battle_launch_e,
                "battle_victory" to R.raw.battle_victory,
                "battle_whoosh" to R.raw.battle_whoosh,
                "battle_whoosh_e" to R.raw.battle_whoosh_e,
                "goal" to R.raw.goal,
                "levelup" to R.raw.levelup,
                "milestone" to R.raw.milestone,
                "timeup" to R.raw.timeup,
                "xp" to R.raw.xp,
            )
        rawMap.forEach { (key, resId) ->
            runCatching {
                soundIds[key] = soundPool.load(appContext, resId, 1)
            }.onFailure { Timber.w(it, "Failed to load sound %s", key) }
        }
    }

    fun play(
        name: String,
        enabled: Boolean,
        volumePercent: Int,
    ) {
        if (released || !enabled) return
        val id = soundIds[name] ?: return
        val vol = (volumePercent.coerceIn(0, 100) / 100f)
        if (vol <= 0f) return
        soundPool.play(id, vol, vol, 1, 0, 1f)
    }

    fun playBattleEvent(
        ev: BattleEvent,
        cfg: BattleDragonConfig,
    ) {
        if (!cfg.battleSound || !cfg.soundEnabled) return
        val vol = ((cfg.battleVolume * cfg.soundVolume) / 100).coerceIn(0, 100)
        if (ev.playerAttacked) {
            play("battle_launch", true, vol)
            play(if (ev.isCrit) "battle_boom" else "battle_core", true, vol)
        } else {
            play("battle_launch_e", true, vol)
            play("battle_hurt", true, vol)
        }
        when (ev.outcome) {
            BattleOutcome.VICTORY -> play("battle_victory", true, vol)
            BattleOutcome.DEFEAT -> play("battle_defeat", true, vol)
            BattleOutcome.NONE -> Unit
        }
    }

    fun syncBattleMusic(cfg: BattleDragonConfig) {
        if (released) return
        val shouldPlay = cfg.battleEnabled && cfg.battleMusic && cfg.battleSound && cfg.soundEnabled
        if (shouldPlay) {
            val vol = ((cfg.battleVolume * cfg.soundVolume) / 10000f).coerceIn(0f, 1f) * 0.45f
            if (musicPlayer == null) {
                runCatching {
                    musicPlayer =
                        MediaPlayer.create(appContext, R.raw.battle_music)?.apply {
                            isLooping = true
                            setVolume(vol, vol)
                            start()
                        }
                }.onFailure { Timber.w(it, "Failed to start battle music") }
            } else {
                musicPlayer?.setVolume(vol, vol)
                if (musicPlayer?.isPlaying == false) {
                    musicPlayer?.start()
                }
            }
        } else {
            stopMusic()
        }
    }

    fun stopMusic() {
        runCatching {
            musicPlayer?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        musicPlayer = null
    }

    fun release() {
        if (released) return
        released = true
        stopMusic()
        soundPool.release()
        soundIds.clear()
    }
}
