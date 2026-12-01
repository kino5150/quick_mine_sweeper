package com.bamboo_shoot_apps.easy_mine_sweeper.data

import android.content.Context
import android.content.SharedPreferences
import com.bamboo_shoot_apps.easy_mine_sweeper.game.AppSettings
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ChordGesture
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ControlScheme
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Difficulty
import com.bamboo_shoot_apps.easy_mine_sweeper.game.GestureTiming

/** 設定・ベストタイムの保存（SharedPreferences） */
class Prefs(context: Context) {
    private val sp: SharedPreferences =
        context.getSharedPreferences("easy_mine_sweeper", Context.MODE_PRIVATE)

    var tutorialDone: Boolean
        get() = sp.getBoolean(KEY_TUTORIAL_DONE, false)
        set(value) {
            sp.edit().putBoolean(KEY_TUTORIAL_DONE, value).apply()
        }

    fun load(): AppSettings {
        val schemeName = sp.getString(KEY_SCHEME, null)
        // 旧版の「左右スワイプ」「上下スワイプ」は「縦横スワイプ」に統合した。
        // 割り当ての意味が変わるので、その場合は「逆にする」を標準（OFF）に戻す
        val legacySwipe = schemeName == "SWIPE_LR" || schemeName == "SWIPE_UD"
        val scheme = if (legacySwipe) {
            ControlScheme.SWIPE_AXIS
        } else {
            ControlScheme.values().firstOrNull { it.name == schemeName } ?: ControlScheme.TAP_SWIPE
        }
        val reversed = !legacySwipe && sp.getBoolean(KEY_REVERSED, false)
        val chordGestureName = sp.getString(KEY_CHORD_GESTURE, null)
        val chordGesture = ChordGesture.values().firstOrNull { it.name == chordGestureName }
            ?: ChordGesture.DOUBLE_TAP
        val defaults = Difficulty.EASY
        return AppSettings(
            controls = Controls(scheme, reversed),
            sound = sp.getBoolean(KEY_SOUND, true),
            haptics = sp.getBoolean(KEY_HAPTICS, false),
            swapLayout = sp.getBoolean(KEY_SWAP, false),
            chordGesture = chordGesture,
            chordFlag = sp.getBoolean(KEY_CHORD_FLAG, true),
            chordOpen = sp.getBoolean(KEY_CHORD_OPEN, true),
            timing = GestureTiming(
                longTapMs = GestureTiming.snap(sp.getInt(KEY_LONG_TAP_MS, GestureTiming.DEFAULT_MS)),
                doubleTapMs = GestureTiming.snap(sp.getInt(KEY_DOUBLE_TAP_MS, GestureTiming.DEFAULT_MS)),
                chordLongTapMs = GestureTiming.snap(sp.getInt(KEY_CHORD_LONG_TAP_MS, GestureTiming.DEFAULT_MS)),
                chordDoubleTapMs = GestureTiming.snap(sp.getInt(KEY_CHORD_DOUBLE_TAP_MS, GestureTiming.DEFAULT_MS)),
            ),
            difficulty = Difficulty(
                cols = sp.getInt(KEY_COLS, defaults.cols)
                    .coerceIn(Difficulty.MIN_COLS, Difficulty.MAX_COLS),
                rows = sp.getInt(KEY_ROWS, defaults.rows)
                    .coerceIn(Difficulty.MIN_ROWS, Difficulty.MAX_ROWS),
                minePercent = sp.getInt(KEY_PERCENT, defaults.minePercent)
                    .coerceIn(Difficulty.MIN_PERCENT, Difficulty.MAX_PERCENT),
                hints = sp.getInt(KEY_HINTS, defaults.hints)
                    .coerceIn(0, Difficulty.MAX_HINTS),
            ),
        )
    }

    fun save(settings: AppSettings) {
        sp.edit()
            .putString(KEY_SCHEME, settings.controls.scheme.name)
            .putBoolean(KEY_REVERSED, settings.controls.reversed)
            .putBoolean(KEY_SOUND, settings.sound)
            .putBoolean(KEY_HAPTICS, settings.haptics)
            .putBoolean(KEY_SWAP, settings.swapLayout)
            .putString(KEY_CHORD_GESTURE, settings.chordGesture.name)
            .putBoolean(KEY_CHORD_FLAG, settings.chordFlag)
            .putBoolean(KEY_CHORD_OPEN, settings.chordOpen)
            .putInt(KEY_LONG_TAP_MS, settings.timing.longTapMs)
            .putInt(KEY_DOUBLE_TAP_MS, settings.timing.doubleTapMs)
            .putInt(KEY_CHORD_LONG_TAP_MS, settings.timing.chordLongTapMs)
            .putInt(KEY_CHORD_DOUBLE_TAP_MS, settings.timing.chordDoubleTapMs)
            .putInt(KEY_COLS, settings.difficulty.cols)
            .putInt(KEY_ROWS, settings.difficulty.rows)
            .putInt(KEY_PERCENT, settings.difficulty.minePercent)
            .putInt(KEY_HINTS, settings.difficulty.hints)
            .apply()
    }

    /** ベストタイム（ミリ秒）。記録がなければ 0。 */
    fun bestTime(difficultyKey: String): Long = sp.getLong(KEY_BEST_PREFIX + difficultyKey, 0L)

    fun setBestTime(difficultyKey: String, ms: Long) {
        sp.edit().putLong(KEY_BEST_PREFIX + difficultyKey, ms).apply()
    }

    // ---- 中断したゲーム（バックグラウンド・タスクキルからの再開用） ----

    data class SavedGame(
        val difficulty: Difficulty,
        val board: String,
        val elapsedMs: Long,
        val hintsLeft: Int,
    )

    /** 進行中のゲームを保存する。タスクキルに備えて同期で書き込む。 */
    fun saveGame(game: SavedGame) {
        sp.edit()
            .putBoolean(KEY_GAME_SAVED, true)
            .putInt(KEY_GAME_COLS, game.difficulty.cols)
            .putInt(KEY_GAME_ROWS, game.difficulty.rows)
            .putInt(KEY_GAME_PERCENT, game.difficulty.minePercent)
            .putInt(KEY_GAME_HINTS, game.difficulty.hints)
            .putString(KEY_GAME_BOARD, game.board)
            .putLong(KEY_GAME_ELAPSED, game.elapsedMs)
            .putInt(KEY_GAME_HINTS_LEFT, game.hintsLeft)
            .commit()
    }

    fun loadGame(): SavedGame? {
        if (!sp.getBoolean(KEY_GAME_SAVED, false)) return null
        val board = sp.getString(KEY_GAME_BOARD, null) ?: return null
        val d = Difficulty(
            cols = sp.getInt(KEY_GAME_COLS, 0),
            rows = sp.getInt(KEY_GAME_ROWS, 0),
            minePercent = sp.getInt(KEY_GAME_PERCENT, 0),
            hints = sp.getInt(KEY_GAME_HINTS, 0),
        )
        return SavedGame(
            difficulty = d,
            board = board,
            elapsedMs = sp.getLong(KEY_GAME_ELAPSED, 0L).coerceAtLeast(0L),
            hintsLeft = sp.getInt(KEY_GAME_HINTS_LEFT, 0).coerceIn(0, d.hints),
        )
    }

    fun clearGame() {
        sp.edit().putBoolean(KEY_GAME_SAVED, false).remove(KEY_GAME_BOARD).commit()
    }

    private companion object {
        const val KEY_TUTORIAL_DONE = "tutorial_done"
        const val KEY_SCHEME = "control_scheme"
        const val KEY_REVERSED = "control_reversed"
        const val KEY_SOUND = "sound"
        const val KEY_HAPTICS = "haptics"
        const val KEY_SWAP = "swap_layout"
        const val KEY_CHORD_GESTURE = "chord_gesture"
        const val KEY_CHORD_FLAG = "chord_flag"
        const val KEY_CHORD_OPEN = "chord_open"
        const val KEY_LONG_TAP_MS = "long_tap_ms"
        const val KEY_DOUBLE_TAP_MS = "double_tap_ms"
        const val KEY_CHORD_LONG_TAP_MS = "chord_long_tap_ms"
        const val KEY_CHORD_DOUBLE_TAP_MS = "chord_double_tap_ms"
        const val KEY_COLS = "cols"
        const val KEY_ROWS = "rows"
        const val KEY_PERCENT = "mine_percent"
        const val KEY_HINTS = "hints"
        const val KEY_BEST_PREFIX = "best_"
        const val KEY_GAME_SAVED = "game_saved"
        const val KEY_GAME_COLS = "game_cols"
        const val KEY_GAME_ROWS = "game_rows"
        const val KEY_GAME_PERCENT = "game_mine_percent"
        const val KEY_GAME_HINTS = "game_hints"
        const val KEY_GAME_BOARD = "game_board"
        const val KEY_GAME_ELAPSED = "game_elapsed_ms"
        const val KEY_GAME_HINTS_LEFT = "game_hints_left"
    }
}
