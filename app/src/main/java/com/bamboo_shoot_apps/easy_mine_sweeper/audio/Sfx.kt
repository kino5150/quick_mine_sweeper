package com.bamboo_shoot_apps.easy_mine_sweeper.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.bamboo_shoot_apps.easy_mine_sweeper.R

/** 効果音の種類 */
enum class Sound { OPEN, CHORD, FLAG, UNFLAG, BOOM, WIN, HINT, NG }

/** 効果音の再生（res/raw の短い WAV を SoundPool で鳴らす） */
class Sfx(context: Context) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val ids: Map<Sound, Int> = mapOf(
        Sound.OPEN to pool.load(context, R.raw.sfx_open, 1),
        Sound.CHORD to pool.load(context, R.raw.sfx_chord, 1),
        Sound.FLAG to pool.load(context, R.raw.sfx_flag, 1),
        Sound.UNFLAG to pool.load(context, R.raw.sfx_unflag, 1),
        Sound.BOOM to pool.load(context, R.raw.sfx_boom, 1),
        Sound.WIN to pool.load(context, R.raw.sfx_win, 1),
        Sound.HINT to pool.load(context, R.raw.sfx_hint, 1),
        Sound.NG to pool.load(context, R.raw.sfx_ng, 1),
    )

    fun play(sound: Sound) {
        val id = ids[sound] ?: return
        pool.play(id, 0.8f, 0.8f, 1, 0, 1f)
    }

    fun release() {
        pool.release()
    }
}
