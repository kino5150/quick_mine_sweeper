package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Board
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Phase
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Viewport
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * メイン盤面の映し方のひと組（マスの大きさ・枠の大きさ・表示位置）。
 * スナップ位置へなめらかに移るときの、出発点と行き先に使う。
 */
class ViewState(
    val cellPx: Float,
    val viewW: Float,
    val viewH: Float,
    val scrollX: Float,
    val scrollY: Float,
)

/**
 * 1 つの盤面と、それをメイン盤面にどう映すか（表示位置・拡大率）をまとめた状態。
 *
 * Board 自体は Compose の状態ではないので、盤面を変更したら [sync] を呼んで再描画させる。
 *
 * 表示が止まっているとき、メイン盤面の大きさは必ず (N + 0.6) × (M + 0.6) マスで、表示位置は
 * [Viewport.snap] の位置にある（見切れ方のルールは [Viewport] を参照）。
 * スクロールやピンチの操作中は指の動きにそのまま合わせて動かし（端数の位置・大きさも通る）、
 * 指を離したとき（[settle]）に最も近いスナップ位置・拡大の段階へなめらかに移る（[glide]）。
 * 表示位置は「メイン盤面の左上が盤面の何マス目にあるか」（マス単位）で持つ。
 */
class BoardSession(initial: Board) {
    var board: Board by mutableStateOf(initial)
        private set

    /** 盤面が変わるたびに増える。描画側はこれを読んで再描画する。 */
    var version: Int by mutableIntStateOf(0)
        private set
    var phase: Phase by mutableStateOf(initial.phase)
        private set

    /** メイン盤面での 1 マスの大きさ（px）。レイアウト前は 0。ピンチ操作中は連続的に変わる。 */
    var cellPx: Float by mutableFloatStateOf(0f)
        private set

    /**
     * メイン盤面の大きさ（px）。止まっているときは (visibleCols + 0.6) × (visibleRows + 0.6) マスぶん。
     * ピンチ操作中は、前後の段階の大きさのあいだを連続的に変わる。
     */
    var viewW: Float by mutableFloatStateOf(0f)
        private set
    var viewH: Float by mutableFloatStateOf(0f)
        private set

    /** 止まっているときに、メイン盤面に欠けずに収まるマス数（N と M） */
    var visibleCols: Int by mutableIntStateOf(0)
        private set
    var visibleRows: Int by mutableIntStateOf(0)
        private set

    /**
     * メイン盤面の左上が盤面の何マス目にあるか。いま画面に映している位置で、
     * 止まっているときはスナップ位置、操作中とスナップ位置へ移る途中は端数の位置になる。
     */
    var scrollX: Float by mutableFloatStateOf(0f)
        private set
    var scrollY: Float by mutableFloatStateOf(0f)
        private set

    /**
     * なめらかに移っている途中の行き先（スナップ済みの表示）。移っていなければ null。
     * 実際に動かすのは描画側（[MainBoard]）で、[currentView] から [applyGlide] で少しずつ近づける。
     */
    var glide: ViewState? by mutableStateOf(null)
        private set

    /** 強調表示するマス（お助けで開けたマスなど）。なければ -1。 */
    var highlight: Int by mutableIntStateOf(-1)

    // メイン盤面に使える領域（px）
    private var availW = 0
    private var availH = 0
    private var density = 1f

    /**
     * 拡大率。「使える横幅にマスが何個と 0.6 個ぶん入るか」の整数部分で持つ
     * （マスの大きさ = 横幅 ÷ (zoomCols + 0.6)）。ピンチ操作を終えるたびに最も近い段階にそろえる。
     */
    private var zoomCols = 0

    /** 止まっているとき（拡大率 zoomCols）の枠 */
    private var rest = Frame(0f, 0, 0)

    /** スクロールやピンチの操作中（指を離したら [settle] でスナップさせる必要がある） */
    private var manipulating = false
    private var fittedFor = ""

    /** メイン盤面に映っている範囲（マス単位）。縮小図の枠に使う。 */
    val viewLeft: Float get() = scrollX.coerceIn(0f, board.cols.toFloat())
    val viewTop: Float get() = scrollY.coerceIn(0f, board.rows.toFloat())
    val viewRight: Float
        get() = if (cellPx > 0f) (scrollX + viewW / cellPx).coerceIn(0f, board.cols.toFloat()) else board.cols.toFloat()
    val viewBottom: Float
        get() = if (cellPx > 0f) (scrollY + viewH / cellPx).coerceIn(0f, board.rows.toFloat()) else board.rows.toFloat()

    /** 新しい盤面に差し替える */
    fun reset(newBoard: Board) {
        board = newBoard
        highlight = -1
        layout()
        showTopRight()
        sync()
    }

    /** 盤面を変更したあとに呼ぶ */
    fun sync() {
        version++
        phase = board.phase
    }

    /** メイン盤面に使える領域の大きさが決まった（変わった）ときに呼ぶ */
    fun onAvailableSize(width: Int, height: Int, density: Float) {
        if (width == availW && height == availH && density == this.density) return
        availW = width
        availH = height
        this.density = density
        if (layout()) {
            // 最初の表示、または拡大率を決め直したときは盤面の右上の角を映す
            showTopRight()
        } else {
            jumpTo(glide?.scrollX ?: scrollX, glide?.scrollY ?: scrollY)
        }
    }

    /** メイン盤面上の位置（px）からマスの index を求める。盤面の外なら -1。 */
    fun cellAt(position: Offset): Int {
        if (cellPx <= 0f) return -1
        val col = floor(position.x / cellPx + scrollX).toInt()
        val row = floor(position.y / cellPx + scrollY).toInt()
        if (col < 0 || col >= board.cols || row < 0 || row >= board.rows) return -1
        return board.indexOf(col, row)
    }

    /**
     * 指の動き（px）ぶんスクロールする。スナップはせず、指の動きにそのまま合わせる。
     * 指を離したら [settle] を呼ぶこと。
     */
    fun panByPx(dx: Float, dy: Float) {
        if (cellPx <= 0f) return
        takeOver()
        moveTo(scrollX - dx / cellPx, scrollY - dy / cellPx)
    }

    /**
     * ピンチ操作による拡大・縮小。操作中はマスの大きさを指の動きにそのまま合わせて変える
     * （いちばん拡大した段階〜いちばん縮小した段階の範囲内）。指を離したら [settle] を呼ぶこと。
     *
     * 止まっているときの拡大率は「横幅に入るマス数」が 1 つずつ違う段階式で、どの段階でも枠は
     * (N + 0.6) × (M + 0.6) マスになる。操作中の枠の大きさは、前後の段階の枠のあいだを
     * なめらかにつなぐ（段階ちょうどの大きさでは、その段階の枠と一致する）。
     */
    fun zoomBy(factor: Float, focus: Offset) {
        if (cellPx <= 0f || availW <= 0 || availH <= 0) return
        val lo = minZoomCols()
        val hi = maxZoomCols(lo)
        val newCell = (cellPx * factor).coerceIn(frameFor(hi).cell, frameFor(lo).cell)
        if (newCell == cellPx) return
        takeOver()

        // newCell をはさむ前後の段階（larger のほうがマスが大きい）
        var larger = frameFor(lo)
        var smaller = larger
        for (zoom in lo + 1..hi) {
            smaller = frameFor(zoom)
            if (smaller.cell <= newCell) break
            larger = smaller
        }
        val t = if (larger.cell > smaller.cell) {
            ((larger.cell - newCell) / (larger.cell - smaller.cell)).coerceIn(0f, 1f)
        } else {
            0f
        }
        val newW = larger.viewW + (smaller.viewW - larger.viewW) * t
        val newH = larger.viewH + (smaller.viewH - larger.viewH) * t

        // 指の下にあるマスがなるべく動かないようにする。
        // 枠は使える領域の中央に置かれるので、枠の大きさが変わるぶん枠の左上も動く。
        val boardX = scrollX + focus.x / cellPx
        val boardY = scrollY + focus.y / cellPx
        val focusX = focus.x + (newW - viewW) / 2f
        val focusY = focus.y + (newH - viewH) / 2f
        cellPx = newCell
        viewW = newW
        viewH = newH
        moveTo(boardX - focusX / newCell, boardY - focusY / newCell)
    }

    /**
     * スクロールやピンチの指が離れたら呼ぶ。最も近い拡大の段階・スナップ位置へなめらかに移る。
     * 操作していなければ何もしない。
     */
    fun settle() {
        if (!manipulating) return
        if (cellPx == rest.cell) {
            glideTo(scrollX, scrollY)
            return
        }
        // ピンチで変えた大きさに最も近い段階にそろえる。枠の中央に映っている場所は動かさない。
        val centerX = scrollX + viewW / cellPx / 2f
        val centerY = scrollY + viewH / cellPx / 2f
        val lo = minZoomCols()
        val hi = maxZoomCols(lo)
        var nearest = lo
        var nearestGap = Float.MAX_VALUE
        for (zoom in lo..hi) {
            // 「横幅に入るマス数」の差で比べる
            val gap = abs(1f / frameFor(zoom).cell - 1f / cellPx)
            if (gap < nearestGap) {
                nearest = zoom
                nearestGap = gap
            }
        }
        zoomCols = nearest
        useRestFrame()
        glideTo(centerX - rest.viewW / rest.cell / 2f, centerY - rest.viewH / rest.cell / 2f)
    }

    /** いま画面に映している表示。[applyGlide] の出発点に使う。 */
    fun currentView(): ViewState = ViewState(cellPx, viewW, viewH, scrollX, scrollY)

    /**
     * [from] から [target] へ移る途中（fraction は 0 〜 1）の表示にする。1 で移り終える。
     * target がもう [glide] の行き先でなければ（別の操作が始まったなど）何もしない。
     */
    fun applyGlide(from: ViewState, target: ViewState, fraction: Float) {
        if (glide !== target) return
        if (fraction >= 1f) {
            show(target)
            glide = null
            return
        }
        cellPx = from.cellPx + (target.cellPx - from.cellPx) * fraction
        viewW = from.viewW + (target.viewW - from.viewW) * fraction
        viewH = from.viewH + (target.viewH - from.viewH) * fraction
        // 拡大率も変わる途中では、盤面の外を余分に映さないよう範囲に収める
        moveTo(
            from.scrollX + (target.scrollX - from.scrollX) * fraction,
            from.scrollY + (target.scrollY - from.scrollY) * fraction,
        )
    }

    /** 指定した盤面上の座標（マス単位）がメイン盤面の中央付近に来るよう、スナップ位置へなめらかに移る */
    fun centerOn(col: Float, row: Float) {
        if (rest.cell <= 0f) return
        glideTo(col - rest.viewW / rest.cell / 2f, row - rest.viewH / rest.cell / 2f)
    }

    /**
     * 指定した盤面上の座標（マス単位）がメイン盤面の中央に来るよう、スナップせずにそのまま動かす。
     * 縮小図をなぞっている間に使う。指を離したら [settle] を呼ぶこと。
     */
    fun followCenter(col: Float, row: Float) {
        if (cellPx <= 0f) return
        takeOver()
        moveTo(col - viewW / cellPx / 2f, row - viewH / cellPx / 2f)
    }

    /**
     * 盤面の右上の角を映す（新しい盤面を始めたときの表示位置）。
     * 右端・上端がメイン盤面の枠ぴったりに収まり、左と下に 0.6 マスが見切れる。
     * その方向に盤面全体が収まるときは全体表示のまま。
     */
    fun showTopRight() {
        if (rest.cell <= 0f) return
        jumpTo(board.cols.toFloat(), 0f) // 右端のスナップ位置に収まる
    }

    /** マスが欠けずに見えていなければ、そのマスが中央付近に来るよう移動する */
    fun ensureVisible(index: Int) {
        if (index < 0 || cellPx <= 0f) return
        val col = board.colOf(index)
        val row = board.rowOf(index)
        // なめらかに移っている途中なら、行き先の表示で判断する
        val view = glide ?: currentView()
        val inside = col >= view.scrollX - EPSILON && col + 1 <= view.scrollX + view.viewW / view.cellPx + EPSILON &&
            row >= view.scrollY - EPSILON && row + 1 <= view.scrollY + view.viewH / view.cellPx + EPSILON
        if (!inside) centerOn(col + 0.5f, row + 0.5f)
    }

    /** 指の操作が表示を直接動かし始める。なめらかに移っている途中なら、その場で引き継ぐ。 */
    private fun takeOver() {
        glide = null
        manipulating = true
    }

    /** 操作中の表示位置。盤面の外を映さない範囲で、端数の位置にもそのまま止める。 */
    private fun moveTo(rawX: Float, rawY: Float) {
        scrollX = Viewport.clamp(rawX, board.cols, viewW / cellPx)
        scrollY = Viewport.clamp(rawY, board.rows, viewH / cellPx)
    }

    /** 止まっているときの表示（rawX, rawY に最も近いスナップ位置） */
    private fun restView(rawX: Float, rawY: Float): ViewState = ViewState(
        rest.cell,
        rest.viewW,
        rest.viewH,
        Viewport.snap(rawX, board.cols, rest.cols),
        Viewport.snap(rawY, board.rows, rest.rows),
    )

    /** rawX, rawY に最も近いスナップ位置を、すぐに（アニメーションなしで）映す */
    private fun jumpTo(rawX: Float, rawY: Float) {
        manipulating = false
        glide = null
        show(restView(rawX, rawY))
    }

    /** rawX, rawY に最も近いスナップ位置へ、なめらかに移る */
    private fun glideTo(rawX: Float, rawY: Float) {
        manipulating = false
        val target = restView(rawX, rawY)
        val arrived = target.cellPx == cellPx && target.viewW == viewW && target.viewH == viewH &&
            target.scrollX == scrollX && target.scrollY == scrollY
        glide = if (arrived) null else target
    }

    private fun show(view: ViewState) {
        cellPx = view.cellPx
        viewW = view.viewW
        viewH = view.viewH
        scrollX = view.scrollX
        scrollY = view.scrollY
    }

    private fun minZoomCols(): Int =
        max(MIN_VISIBLE, ceil(availW / (MAX_CELL_DP * density) - Viewport.EXTRA).toInt())

    /**
     * いちばん縮小した段階。
     *
     * 1. マスが小さくなりすぎない範囲で盤面全体（縦も横も）が収まる段階があれば、そこまで。
     * 2. 全体は収まらない（縦に長い盤面など）ときは、横がちょうどすべて映る段階まで。
     *    このとき枠の幅は (横マス数 + 0.6) マスで、使える横幅いっぱいになり、
     *    盤面の左右には 0.3 マスずつの余白ができる。これより先へは縮小しない
     *    （縮小しても枠が細くなって外側の余白が増えるだけなので）。
     *    横に広い盤面ではマスがかなり小さくなるが、横全体を見渡せることを優先する。
     */
    private fun maxZoomCols(lo: Int): Int {
        val comfortable = max(lo, floor(availW / (MIN_CELL_DP * density) - Viewport.EXTRA).toInt())
        for (n in lo..comfortable) {
            val cell = availW / (n + Viewport.EXTRA)
            val rowsThatFit = floor(availH / cell - Viewport.EXTRA + EPSILON).toInt()
            if (n >= board.cols && rowsThatFit >= board.rows) return n
        }
        val smallest = max(lo, floor(availW / (SMALLEST_CELL_DP * density) - Viewport.EXTRA).toInt())
        return max(lo, min(board.cols, smallest))
    }

    /**
     * 盤面の広さと使える領域から、拡大率と止まっているときの枠を決める。
     * いま映している表示は変えないので、呼んだあとに [jumpTo] などで映し直すこと。
     * 拡大率を決め直した（盤面の広さか領域が変わった）ときは true を返す。
     */
    private fun layout(): Boolean {
        if (availW <= 0 || availH <= 0) return false
        val lo = minZoomCols()
        val hi = maxZoomCols(lo)

        val key = "${board.cols}x${board.rows}@${availW}x$availH"
        val refit = key != fittedFor
        if (refit) {
            // 盤面の広さか領域が変わったら、拡大率を決め直す
            fittedFor = key
            val fitsWidth = availW / (board.cols + Viewport.EXTRA) >= COMFORT_CELL_DP * density
            zoomCols = if (fitsWidth) {
                // 横幅がすべて無理なく収まるなら、横は全体を表示する
                board.cols
            } else {
                (availW / (DEFAULT_CELL_DP * density) - Viewport.EXTRA).roundToInt()
            }
        }
        zoomCols = zoomCols.coerceIn(lo, hi)
        useRestFrame()
        return refit
    }

    private fun useRestFrame() {
        rest = frameFor(zoomCols)
        visibleCols = rest.cols
        visibleRows = rest.rows
    }

    /** 拡大率が zoom の段階の、止まっているときの枠 */
    private fun frameFor(zoom: Int): Frame {
        var cell = availW / (zoom + Viewport.EXTRA)
        // 高さが極端に足りないときは、縦に最低限のマス数が入る大きさまで縮める
        val minRows = min(board.rows, MIN_VISIBLE)
        if ((minRows + Viewport.EXTRA) * cell > availH) cell = availH / (minRows + Viewport.EXTRA)

        val n = min(board.cols, floor(availW / cell - Viewport.EXTRA + EPSILON).toInt())
        val m = min(board.rows, floor(availH / cell - Viewport.EXTRA + EPSILON).toInt())
        return Frame(cell, n, m)
    }

    /** 止まっているときの枠：マスの大きさ（px）と、欠けずに収まるマス数 */
    private class Frame(val cell: Float, val cols: Int, val rows: Int) {
        val viewW: Float get() = (cols + Viewport.EXTRA) * cell
        val viewH: Float get() = (rows + Viewport.EXTRA) * cell
    }

    private companion object {
        const val DEFAULT_CELL_DP = 42f
        const val COMFORT_CELL_DP = 34f

        /** 盤面全体を収めるために縮小するときの、マスの大きさの下限 */
        const val MIN_CELL_DP = 24f

        /** 横をすべて映すために縮小するときの、マスの大きさの下限（これより小さくはしない） */
        const val SMALLEST_CELL_DP = 12f
        const val MAX_CELL_DP = 72f

        /** 縦横それぞれ、最低限これだけのマスは欠けずに表示する */
        const val MIN_VISIBLE = 3
        const val EPSILON = 0.02f
    }
}
