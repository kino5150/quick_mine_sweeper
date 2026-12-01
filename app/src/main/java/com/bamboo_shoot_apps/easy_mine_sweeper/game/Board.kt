package com.bamboo_shoot_apps.easy_mine_sweeper.game

import kotlin.random.Random

/** ゲームの進行状態 */
enum class Phase { READY, PLAYING, WON, LOST }

/** 1回の操作の結果（効果音や振動の出し分けに使う） */
/**
 * 操作の結果。
 * UNDETERMINED：数字を使った確定（数字マスのタップ／ダブルタップ／ロングタップ）で、安全マスも爆弾（旗）も確定しなかった（盤面は変わらない）
 */
enum class Outcome { NONE, OPENED, FLAGGED, UNFLAGGED, EXPLODED, WON, UNDETERMINED }

/**
 * マインスイーパーの盤面とルール。Android に依存しない純粋な Kotlin クラス。
 *
 * - 爆弾は最初にマスを開けた瞬間に配置する（最初の1手とその周囲は必ず安全）
 * - マスは index = row * cols + col で表す
 */
class Board(
    val cols: Int,
    val rows: Int,
    mines: Int,
    private val random: Random = Random.Default,
) {
    val size: Int = cols * rows

    /** 爆弾の数。最初の1手の周囲 9 マスを空けられる範囲に丸める。 */
    val mineCount: Int = mines.coerceIn(1, maxOf(1, size - 9))

    private val mine = BooleanArray(size)
    private val adjacent = ByteArray(size)
    private val state = ByteArray(size)

    var phase: Phase = Phase.READY
        private set
    var generated: Boolean = false
        private set
    var openedCount: Int = 0
        private set
    var flagCount: Int = 0
        private set

    /** 踏んでしまった爆弾の位置（なければ -1） */
    var explodedIndex: Int = -1
        private set

    val remainingMines: Int get() = mineCount - flagCount
    val isFinished: Boolean get() = phase == Phase.WON || phase == Phase.LOST

    fun indexOf(col: Int, row: Int): Int = row * cols + col
    fun colOf(index: Int): Int = index % cols
    fun rowOf(index: Int): Int = index / cols

    fun isOpen(index: Int): Boolean = state[index] == OPEN
    fun isFlagged(index: Int): Boolean = state[index] == FLAG

    /** 未開封かつ旗も立っていない */
    fun isHidden(index: Int): Boolean = state[index] == HIDDEN
    fun isMine(index: Int): Boolean = mine[index]
    fun adjacentMines(index: Int): Int = adjacent[index].toInt()

    /**
     * 数字を使った確定（[chord]）の対象になるマスか。
     * 開いている数字マスで、周囲に未開封（旗なし）のマスが残っているもの。
     */
    fun canChord(index: Int): Boolean {
        if (index !in 0 until size || state[index] != OPEN || adjacent[index].toInt() == 0) return false
        var hidden = 0
        forEachNeighbor(index) { n -> if (state[n] == HIDDEN) hidden++ }
        return hidden > 0
    }

    private inline fun forEachNeighbor(index: Int, action: (Int) -> Unit) {
        val c = index % cols
        val r = index / cols
        for (dr in -1..1) {
            val nr = r + dr
            if (nr < 0 || nr >= rows) continue
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nc = c + dc
                if (nc < 0 || nc >= cols) continue
                action(nr * cols + nc)
            }
        }
    }

    /** マスを開ける */
    fun open(index: Int): Outcome {
        if (index !in 0 until size || isFinished) return Outcome.NONE
        if (state[index] != HIDDEN) return Outcome.NONE
        if (!generated) placeMines(index)
        phase = Phase.PLAYING
        if (mine[index]) {
            explode(index)
            return Outcome.EXPLODED
        }
        floodOpen(index)
        return if (checkWin()) Outcome.WON else Outcome.OPENED
    }

    /**
     * 旗を外して、そのまま開ける（「タップとダブルタップ」方式の 2 回目のタップ）。
     * 旗が立っていなければ、開けるだけ。
     */
    fun openFlagged(index: Int): Outcome {
        if (index !in 0 until size || isFinished) return Outcome.NONE
        if (state[index] == FLAG) {
            state[index] = HIDDEN
            flagCount--
        }
        return open(index)
    }

    /** 旗を立てる／外す */
    fun toggleFlag(index: Int): Outcome {
        if (index !in 0 until size || isFinished) return Outcome.NONE
        return when (state[index]) {
            HIDDEN -> {
                state[index] = FLAG
                flagCount++
                Outcome.FLAGGED
            }
            FLAG -> {
                state[index] = HIDDEN
                flagCount--
                Outcome.UNFLAGGED
            }
            else -> Outcome.NONE
        }
    }

    /**
     * 数字を使った確定（開いている数字マスへのタップ／ダブルタップ／ロングタップ。動きは設定で選ぶ）。
     * - 周囲の旗の数 == 数字 → 残りの未開封マスをすべて開ける
     * - 周囲の未開封マス（旗含む）の数 == 数字 → 残りすべてに旗を立てる
     * allowOpen / allowFlag が false の動きは行わない（設定で個別に OFF にできる。結果は NONE）。
     * どちらも確定しないときは UNDETERMINED を返す（盤面は変えない。NG の効果音用）。
     */
    fun chord(index: Int, allowOpen: Boolean = true, allowFlag: Boolean = true): Outcome {
        if (index !in 0 until size || phase != Phase.PLAYING) return Outcome.NONE
        if (state[index] != OPEN) return Outcome.NONE
        val number = adjacent[index].toInt()
        if (number == 0) return Outcome.NONE

        var flags = 0
        var hidden = 0
        forEachNeighbor(index) { n ->
            when (state[n]) {
                FLAG -> flags++
                HIDDEN -> hidden++
            }
        }
        if (hidden == 0) return Outcome.NONE

        if (flags == number) {
            if (!allowOpen) return Outcome.NONE
            // 安全マスのみが確定 → 残りを開ける（旗が間違っていれば爆発する）
            var hitMine = -1
            forEachNeighbor(index) { n ->
                if (state[n] == HIDDEN && mine[n] && hitMine < 0) hitMine = n
            }
            if (hitMine >= 0) {
                explode(hitMine)
                return Outcome.EXPLODED
            }
            forEachNeighbor(index) { n ->
                if (state[n] == HIDDEN) floodOpen(n)
            }
            return if (checkWin()) Outcome.WON else Outcome.OPENED
        }

        if (flags + hidden == number) {
            if (!allowFlag) return Outcome.NONE
            // 爆弾のみが確定 → 残りに旗を立てる
            forEachNeighbor(index) { n ->
                if (state[n] == HIDDEN) {
                    state[n] = FLAG
                    flagCount++
                }
            }
            return Outcome.FLAGGED
        }
        return Outcome.UNDETERMINED
    }

    /** 操作を適用する */
    fun perform(
        index: Int,
        action: CellAction,
        chordOpen: Boolean = true,
        chordFlag: Boolean = true,
    ): Outcome = when (action) {
        CellAction.OPEN -> open(index)
        CellAction.FLAG -> toggleFlag(index)
        CellAction.CHORD -> chord(index, allowOpen = chordOpen, allowFlag = chordFlag)
        CellAction.OPEN_FLAGGED -> openFlagged(index)
    }

    /**
     * お助け：フロンティア（開いたマスに隣接する未開封マス）の安全なマスのうち、
     * 「開けると、推理で確定できるマスが新しく増える」ものからランダムに 1 つ開ける。
     * そういうマスがなければ、フロンティアの安全なマスからランダムに 1 つ開ける。
     * 開けたマスの index を返す（開けられなければ -1）。
     */
    fun hint(): Int {
        if (isFinished) return -1
        if (!generated) {
            // まだ始まっていない場合は、最初の1手を代わりに打つ
            val candidates = (0 until size).filter { state[it] == HIDDEN }
            if (candidates.isEmpty()) return -1
            val pick = candidates[random.nextInt(candidates.size)]
            open(pick)
            return pick
        }

        val frontier = ArrayList<Int>()
        val frontierFlagged = ArrayList<Int>()
        val anySafe = ArrayList<Int>()
        for (i in 0 until size) {
            if (state[i] == OPEN || mine[i]) continue
            anySafe.add(i)
            var touchesOpen = false
            forEachNeighbor(i) { n -> if (state[n] == OPEN) touchesOpen = true }
            if (!touchesOpen) continue
            if (state[i] == HIDDEN) frontier.add(i) else frontierFlagged.add(i)
        }
        val pool = when {
            frontier.isNotEmpty() -> frontier
            frontierFlagged.isNotEmpty() -> frontierFlagged
            else -> anySafe
        }
        if (pool.isEmpty()) return -1
        val informative = informativeCells(pool)
        val choices = if (informative.isNotEmpty()) informative else pool
        val pick = choices[random.nextInt(choices.size)]
        if (state[pick] == FLAG) {
            // 間違って旗が立っている安全マスは旗を外してから開ける
            state[pick] = HIDDEN
            flagCount--
        }
        open(pick)
        return pick
    }

    /**
     * [candidates]（安全なマス）のうち、開けると「推理で確定できるマス」が新しく増えるものを返す。
     *
     * 確定とは、開いている数字だけから安全／爆弾が言い切れること（[Solver]）。旗は見ない。
     * 開けたマス自身は数えず、0 を開けて連鎖で開くマスは「新しく確定したマス」に数える。
     * すでに安全と確定しているマスも候補から外さない。
     */
    private fun informativeCells(candidates: List<Int>): List<Int> {
        val solver = Solver(cols, rows, mineCount, adjacent)
        solver.reset(BooleanArray(size) { state[it] == OPEN })
        val before = solver.snapshot()
        val stack = IntArray(size)
        val result = ArrayList<Int>()
        for (candidate in candidates) {
            solver.restore(before)
            // 実際に開けたときと同じ範囲を、推理用の盤面の上でだけ開ける
            var top = 0
            solver.reveal(candidate)
            stack[top++] = candidate
            while (top > 0) {
                val current = stack[--top]
                if (adjacent[current].toInt() != 0) continue
                forEachNeighbor(current) { n ->
                    if (state[n] == HIDDEN && !mine[n] && !solver.isOpen(n)) {
                        solver.reveal(n)
                        stack[top++] = n
                    }
                }
            }
            solver.propagate()
            if (solver.hasNewlyDetermined(before, except = candidate)) result.add(candidate)
        }
        return result
    }

    private fun placeMines(safeIndex: Int) {
        val excluded = BooleanArray(size)
        excluded[safeIndex] = true
        forEachNeighbor(safeIndex) { excluded[it] = true }

        val candidates = IntArray(size)
        var count = 0
        for (i in 0 until size) if (!excluded[i]) candidates[count++] = i

        // 部分的な Fisher–Yates シャッフルで mineCount 個を選ぶ
        val toPlace = minOf(mineCount, count)
        for (k in 0 until toPlace) {
            val j = k + random.nextInt(count - k)
            val tmp = candidates[k]
            candidates[k] = candidates[j]
            candidates[j] = tmp
            mine[candidates[k]] = true
        }
        computeAdjacency()
        generated = true
    }

    private fun computeAdjacency() {
        for (i in 0 until size) {
            var n = 0
            forEachNeighbor(i) { if (mine[it]) n++ }
            adjacent[i] = n.toByte()
        }
    }

    private fun floodOpen(start: Int) {
        if (state[start] != HIDDEN || mine[start]) return
        val stack = IntArray(size)
        var top = 0
        state[start] = OPEN
        openedCount++
        stack[top++] = start
        while (top > 0) {
            val current = stack[--top]
            if (adjacent[current].toInt() != 0) continue
            forEachNeighbor(current) { n ->
                if (state[n] == HIDDEN && !mine[n]) {
                    state[n] = OPEN
                    openedCount++
                    stack[top++] = n
                }
            }
        }
    }

    private fun explode(index: Int) {
        state[index] = OPEN
        explodedIndex = index
        phase = Phase.LOST
    }

    private fun checkWin(): Boolean {
        if (openedCount < size - mineCount) return false
        phase = Phase.WON
        // クリア時は残りの爆弾すべてに旗を立てる
        for (i in 0 until size) {
            if (mine[i] && state[i] != FLAG) state[i] = FLAG
        }
        flagCount = mineCount
        return true
    }

    /**
     * 中断からの再開用に、盤面を 1 行の文字列にする。
     * 形式："1;横;縦;爆弾数;phase;爆弾位置(0/1);マスの状態(0/1/2);踏んだ位置"
     */
    fun serialize(): String {
        val mines = CharArray(size) { if (mine[it]) '1' else '0' }
        val states = CharArray(size) { ('0' + state[it].toInt()) }
        return listOf(
            "1", cols, rows, mineCount, phase.name,
            String(mines), String(states), explodedIndex,
        ).joinToString(";")
    }

    companion object {
        private const val HIDDEN: Byte = 0
        private const val OPEN: Byte = 1
        private const val FLAG: Byte = 2

        /**
         * 決め打ちの盤面を作る（チュートリアルの練習用）。
         * layout は 1 行 1 文字列で、'*' が爆弾、それ以外は安全マス。
         */
        /** [serialize] の文字列から盤面を復元する。形式が合わなければ null。 */
        fun restore(text: String): Board? = runCatching {
            val p = text.split(";")
            if (p.size != 8 || p[0] != "1") return null
            val cols = p[1].toInt()
            val rows = p[2].toInt()
            val board = Board(cols, rows, p[3].toInt())
            if (board.mineCount != p[3].toInt()) return null
            val mines = p[5]
            val states = p[6]
            if (mines.length != board.size || states.length != board.size) return null
            for (i in 0 until board.size) {
                board.mine[i] = mines[i] == '1'
                val s = (states[i] - '0').toByte()
                if (s != HIDDEN && s != OPEN && s != FLAG) return null
                board.state[i] = s
                if (s == OPEN && !board.mine[i]) board.openedCount++
                if (s == FLAG) board.flagCount++
            }
            board.phase = Phase.valueOf(p[4])
            board.generated = board.phase != Phase.READY
            if (board.generated) board.computeAdjacency()
            board.explodedIndex = p[7].toInt()
            board
        }.getOrNull()

        fun fromLayout(layout: List<String>, openAt: List<Int> = emptyList()): Board {
            val rows = layout.size
            val cols = layout[0].length
            val mineTotal = layout.sumOf { line -> line.count { it == '*' } }
            val board = Board(cols, rows, mineTotal)
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    if (layout[r][c] == '*') board.mine[r * cols + c] = true
                }
            }
            board.computeAdjacency()
            board.generated = true
            board.phase = Phase.PLAYING
            for (i in openAt) board.open(i)
            return board
        }
    }
}
