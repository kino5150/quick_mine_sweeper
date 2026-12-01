package com.bamboo_shoot_apps.easy_mine_sweeper.game

import kotlin.math.roundToInt

/** マスに対する操作 */
enum class CellAction {
    OPEN,
    FLAG,
    CHORD,

    /** 旗を外して、そのまま開ける（「タップとダブルタップ」方式の 2 回目のタップ） */
    OPEN_FLAGGED,
}

/** 操作方法 */
enum class ControlScheme {
    /** タップとスワイプで仕分け */
    TAP_SWIPE,

    /** タップとロングタップで仕分け */
    TAP_LONG,

    /** マスに触れて、縦（上下）か横（左右）のどちらにスワイプするかで仕分け */
    SWIPE_AXIS,

    /**
     * タップとダブルタップで仕分け。タップした瞬間に旗を立て（旗は取り消せるので待たずに実行できる）、
     * すぐ続けてもう一度タップされたら、その旗を外して開ける。割り当ては逆にできない。
     */
    TAP_DOUBLE,
}

/**
 * 操作方法と「逆にする」設定の組。
 *
 * 標準の割り当て（reversed = false）:
 * - TAP_SWIPE: タップ = 開ける ／ スワイプ = 旗
 * - TAP_LONG : タップ = 開ける ／ ロングタップ = 旗
 * - SWIPE_AXIS: 縦スワイプ（上下どちらでも） = 開ける ／ 横スワイプ（左右どちらでも） = 旗
 *
 * TAP_DOUBLE だけは タップ = 旗 ／ ダブルタップ = 開ける で固定（reversed は無視する）。
 * 「開ける」は取り消せないので、タップ側に置くとダブルタップの判定を待つ遅れが出るため。
 */
data class Controls(
    val scheme: ControlScheme = ControlScheme.TAP_SWIPE,
    val reversed: Boolean = false,
) {
    /** 「割り当てを逆にする」を選べる方式か */
    val canReverse: Boolean get() = scheme != ControlScheme.TAP_DOUBLE

    /** タップ・縦スワイプ側が「旗」になっているか */
    private val flagFirst: Boolean get() = if (canReverse) reversed else true

    /** タップ・縦スワイプ側の操作 */
    val primary: CellAction get() = if (flagFirst) CellAction.FLAG else CellAction.OPEN

    /** スワイプ・ロングタップ・横スワイプ・ダブルタップ側の操作 */
    val secondary: CellAction get() = if (flagFirst) CellAction.OPEN else CellAction.FLAG

    /** 「開ける」のやり方を表す短い説明 */
    val openGesture: String get() = gestureFor(CellAction.OPEN)

    /** 「旗を立てる」のやり方を表す短い説明 */
    val flagGesture: String get() = gestureFor(CellAction.FLAG)

    private fun gestureFor(action: CellAction): String {
        val isPrimary = primary == action
        return when (scheme) {
            ControlScheme.SWIPE_AXIS -> if (isPrimary) "縦スワイプ（上下）" else "横スワイプ（左右）"
            ControlScheme.TAP_SWIPE -> if (isPrimary) "タップ" else "スワイプ"
            ControlScheme.TAP_LONG -> if (isPrimary) "タップ" else "ロングタップ"
            ControlScheme.TAP_DOUBLE -> if (isPrimary) "タップ" else "ダブルタップ"
        }
    }
}

/** 難易度（盤面の広さ・爆弾の割合・お助け回数） */
data class Difficulty(
    val cols: Int = 9,
    val rows: Int = 9,
    val minePercent: Int = 12,
    val hints: Int = 3,
) {
    val mineCount: Int
        get() = (cols * rows * minePercent / 100f).roundToInt().coerceIn(1, maxOf(1, cols * rows - 9))

    /** ベストタイムを保存するときのキー */
    val key: String get() = "${cols}x${rows}_${minePercent}_$hints"

    companion object {
        const val MIN_COLS = 6
        const val MAX_COLS = 24
        const val MIN_ROWS = 6
        const val MAX_ROWS = 40
        const val MIN_PERCENT = 5
        const val MAX_PERCENT = 30
        const val MAX_HINTS = 9

        val EASY = Difficulty(9, 9, 12, 3)
        val NORMAL = Difficulty(12, 18, 15, 3)
        val HARD = Difficulty(16, 30, 20, 3)
    }
}

/**
 * 「数字を使った確定」（開いている数字マスを使って、確定している周りのマスをまとめて処理する。
 * [CellAction.CHORD]）を行う動き。操作方法（[ControlScheme]）とは別に選ぶ。
 */
enum class ChordGesture(
    /** 画面に出す呼び名 */
    val label: String,
) {
    // 並び順は、設定・チュートリアルの選択肢の順（保存は名前で行うので、順を変えても保存値は壊れない）

    /** 開いている数字マスをダブルタップ（標準） */
    DOUBLE_TAP("ダブルタップ"),

    /** 開いている数字マスをロングタップ */
    LONG_TAP("ロングタップ"),

    /** 開いている数字マスをタップ */
    TAP("タップ"),
}

/**
 * 動きの判定時間（ミリ秒）。設定とチュートリアルのスライダーで、動きごとに変えられる。
 * どれも [MIN_MS]〜[MAX_MS] の [STEP_MS] 刻みで、標準は [DEFAULT_MS]。
 */
data class GestureTiming(
    /** 操作方法「タップとロングタップ」で、ロングタップと判定するまでの時間 */
    val longTapMs: Int = DEFAULT_MS,
    /** 操作方法「タップとダブルタップ」で、2 回のタップをダブルタップとみなす間隔 */
    val doubleTapMs: Int = DEFAULT_MS,
    /** 数字を使った確定をロングタップで行うとき、ロングタップと判定するまでの時間 */
    val chordLongTapMs: Int = DEFAULT_MS,
    /** 数字を使った確定をダブルタップで行うとき、2 回のタップをダブルタップとみなす間隔 */
    val chordDoubleTapMs: Int = DEFAULT_MS,
) {
    companion object {
        const val MIN_MS = 200
        const val MAX_MS = 600
        const val STEP_MS = 50
        const val DEFAULT_MS = 300

        /** 範囲に収め、いちばん近い刻みにそろえる（保存値の読み込みとスライダーの位置に使う） */
        fun snap(ms: Int): Int {
            val clamped = ms.coerceIn(MIN_MS, MAX_MS)
            return MIN_MS + (clamped - MIN_MS + STEP_MS / 2) / STEP_MS * STEP_MS
        }
    }
}

/** アプリ全体の設定 */
data class AppSettings(
    val controls: Controls = Controls(),
    val sound: Boolean = true,
    val haptics: Boolean = false,
    /** true のとき、ボタンを左・縮小図を右に置く */
    val swapLayout: Boolean = false,
    /** 数字を使った確定を行う動き（タップ／ダブルタップ／ロングタップ） */
    val chordGesture: ChordGesture = ChordGesture.DOUBLE_TAP,
    /** 数字を使った確定で、爆弾が確定している残りのマスに旗を立てる */
    val chordFlag: Boolean = true,
    /** 数字を使った確定で、安全が確定している残りのマスを開ける */
    val chordOpen: Boolean = true,
    /** ロングタップの判定時間と、ダブルタップのタップ間隔 */
    val timing: GestureTiming = GestureTiming(),
    val difficulty: Difficulty = Difficulty.EASY,
)

/** 判定時間（ミリ秒）を「0.30 秒」の形に整形する */
fun formatSeconds(ms: Int): String = "${ms / 1000}.${(ms % 1000 / 10).toString().padStart(2, '0')} 秒"

/** ミリ秒を「分:秒.1/10秒」に整形する */
fun formatTime(ms: Long): String {
    val tenths = ms / 100
    val minutes = tenths / 600
    val seconds = (tenths / 10) % 60
    val tenth = tenths % 10
    return "$minutes:${seconds.toString().padStart(2, '0')}.$tenth"
}
