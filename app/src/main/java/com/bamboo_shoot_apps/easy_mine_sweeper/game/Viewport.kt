package com.bamboo_shoot_apps.easy_mine_sweeper.game

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * メイン盤面（拡大図）の見切れ方のルール。
 *
 * メイン盤面の大きさは必ず「(N + 0.6) × (M + 0.6) マス」にする。
 * 余った 0.6 マスぶんは、盤面に続きがある側のマスをわざと見切れさせるために使う。
 *
 * - 盤面の端を表示しているとき：端の側はマスがぴったり収まり、反対側に 0.6 マスが見切れて見える
 * - 端以外を表示しているとき　：両側に 0.3 マスずつ見切れて見える
 * - 盤面全体が収まるとき　　　：両側に 0.3 マスぶんの余白を空ける
 *
 * こうすると「マスが枠ぴったりで終わっている側 = 盤面の本当の端」と見分けられる。
 *
 * この見切れ方になるのは、表示が止まっているとき。スクロールやピンチの操作中は
 * 指の動きに合わせて途中の位置も通り（[clamp]）、指を離したときに [snap] の位置へそろえる。
 */
object Viewport {
    /** 端以外を表示しているときに、片側に見切れて見えるマスの割合 */
    const val EDGE = 0.3f

    /** メイン盤面の幅（高さ）のうち、整数マスからはみ出す分（= EDGE × 2） */
    const val EXTRA = 0.6f

    /**
     * 1 方向ぶんの表示位置（メイン盤面の左端／上端が盤面の何マス目にあるか）を、
     * 許される位置のうち最も近いものにそろえる。
     *
     * 許される位置は、マス数 count・表示できる整数マス数 visible に対して
     * - 0（手前の端を表示）
     * - k - 0.3（k = 1 .. count - visible - 1。両側が 0.3 マスずつ見切れる）
     * - count - visible - 0.6（奥の端を表示）
     * 盤面全体が収まる（count <= visible）ときは常に -0.3（両側に 0.3 マスの余白）。
     */
    fun snap(raw: Float, count: Int, visible: Int): Float {
        if (count <= visible) return -EDGE
        val last = maxScroll(count, visible)
        val x = raw.coerceIn(0f, last)
        var best = if (x <= last - x) 0f else last
        val innerSteps = count - visible - 1
        if (innerSteps >= 1) {
            val k = (x + EDGE).roundToInt().coerceIn(1, innerSteps)
            val candidate = k - EDGE
            if (abs(candidate - x) < abs(best - x)) best = candidate
        }
        return best
    }

    /**
     * 操作中（スナップ前）の表示位置を、盤面の外を映さない範囲に収める。
     *
     * viewCells は枠の幅（高さ）がマス何個ぶんか。操作中は整数 + 0.6 とは限らない。
     * - 枠より盤面が広い：0 〜 count - viewCells（どちらの端も枠の外へは出ない）
     * - 盤面全体が収まる：中央に置く（両側に同じだけ余白）
     *
     * 止まっているとき（viewCells = visible + 0.6）の [snap] の位置は、すべてこの範囲に入る。
     */
    fun clamp(raw: Float, count: Int, viewCells: Float): Float =
        if (viewCells >= count) (count - viewCells) / 2f else raw.coerceIn(0f, count - viewCells)

    /** 奥の端を表示しているときの表示位置 */
    fun maxScroll(count: Int, visible: Int): Float =
        if (count <= visible) -EDGE else count - visible - EXTRA
}
