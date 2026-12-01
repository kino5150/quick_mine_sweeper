package com.bamboo_shoot_apps.easy_mine_sweeper.game

/**
 * 開いている数字だけを手がかりに、未開封マスが「安全確定」か「爆弾確定」かを推理する。
 * Android に依存しない純粋な Kotlin クラス。お助けで開ける場所を選ぶのに使う。
 *
 * 使う理屈は次の 3 つで、新しい確定が出なくなるまで繰り返す（人が普通に解ける範囲）。
 * 1. 数字 1 つで分かるもの：残りの爆弾が 0 個 → 周囲の残りは安全 ／
 *    残りの爆弾の数 = 周囲の残りマス数 → 残りはすべて爆弾（ダブルタップと同じ理屈）
 * 2. 近くの数字 2 つの比較で分かるもの（1-2 パターンなど）
 * 3. 盤面全体の残り爆弾数で分かるもの：残り 0 個 → 残りはすべて安全 ／
 *    残りの爆弾の数 = 残りマス数 → 残りはすべて爆弾
 *
 * プレイヤーの旗は見ない（間違っている可能性があるため）。
 * また [numbers] は開いているマスの分しか読まない（開いていないマスの答えは使わない）。
 */
internal class Solver(
    private val cols: Int,
    private val rows: Int,
    private val mineCount: Int,
    private val numbers: ByteArray,
) {
    private val size = cols * rows
    private val open = BooleanArray(size)
    private val known = ByteArray(size)

    // 調べ直す必要のある数字マスの待ち行列（同じマスは 1 つしか入れない）
    private val queue = IntArray(size)
    private val queued = BooleanArray(size)
    private var head = 0
    private var pending = 0

    // 数字マスの「まだ分からない周囲マス」を入れる作業領域
    private val cellsA = IntArray(8)
    private val cellsB = IntArray(8)
    private var minesLeft = 0

    fun isOpen(index: Int): Boolean = open[index]

    /** 開いているか、推理で安全／爆弾が確定しているか */
    fun isDetermined(index: Int): Boolean = open[index] || known[index] != UNKNOWN

    fun isKnownSafe(index: Int): Boolean = !open[index] && known[index] == SAFE
    fun isKnownMine(index: Int): Boolean = !open[index] && known[index] == MINE

    /** 開いているマスの配置を読み込み、何も確定していない状態から推理する。 */
    fun reset(openCells: BooleanArray) {
        openCells.copyInto(open)
        known.fill(UNKNOWN)
        clearQueue()
        for (i in 0 until size) if (open[i]) enqueue(i)
        propagate()
    }

    /** 今の状態を控える（[restore] で戻す）。 */
    fun snapshot(): Snapshot = Snapshot(open.copyOf(), known.copyOf())

    fun restore(snapshot: Snapshot) {
        snapshot.open.copyInto(open)
        snapshot.known.copyInto(known)
        clearQueue()
    }

    /** 控えた時点では確定していなかったのに、今は確定しているマスがあるか（[except] は数えない）。 */
    fun hasNewlyDetermined(snapshot: Snapshot, except: Int): Boolean {
        for (i in 0 until size) {
            if (i == except) continue
            if (snapshot.open[i] || snapshot.known[i] != UNKNOWN) continue
            if (open[i] || known[i] != UNKNOWN) return true
        }
        return false
    }

    /** マスが開いたことを伝える。続けて [propagate] を呼ぶと推理が進む。 */
    fun reveal(index: Int) {
        if (open[index]) return
        open[index] = true
        enqueue(index)
        forEachNeighbor(index) { n -> if (open[n]) enqueue(n) }
    }

    /** 新しい確定が出なくなるまで推理を進める。 */
    fun propagate() {
        while (true) {
            while (pending > 0) {
                val index = queue[head]
                head = (head + 1) % size
                pending--
                queued[index] = false
                examine(index)
            }
            if (!applyTotalCount()) return
        }
    }

    /** 数字マス 1 つを調べる（理屈 1 と 2）。 */
    private fun examine(a: Int) {
        if (!open[a]) return
        val countA = collect(a, cellsA)
        if (countA == 0) return
        val minesA = minesLeft
        if (minesA == 0) {
            for (k in 0 until countA) mark(cellsA[k], SAFE)
            return
        }
        if (minesA == countA) {
            for (k in 0 until countA) mark(cellsA[k], MINE)
            return
        }

        // 周囲マスを共有できるのは 2 マス以内にある数字だけ
        val col = a % cols
        val row = a / cols
        for (r in maxOf(0, row - 2)..minOf(rows - 1, row + 2)) {
            for (c in maxOf(0, col - 2)..minOf(cols - 1, col + 2)) {
                val b = r * cols + c
                if (b == a || !open[b]) continue
                val countB = collect(b, cellsB)
                if (countB == 0) continue
                val minesB = minesLeft
                var common = 0
                for (k in 0 until countA) if (contains(cellsB, countB, cellsA[k])) common++
                if (common == 0) continue
                val onlyA = countA - common
                val onlyB = countB - common
                if (onlyA + onlyB == 0) continue
                // B だけの周囲マスには少なくとも minesB − minesA 個の爆弾がある。
                // それが B だけのマス数と同じなら、そこはすべて爆弾で、A だけのマスはすべて安全。
                if (minesB - minesA == onlyB) {
                    for (k in 0 until countB) {
                        if (!contains(cellsA, countA, cellsB[k])) mark(cellsB[k], MINE)
                    }
                    for (k in 0 until countA) {
                        if (!contains(cellsB, countB, cellsA[k])) mark(cellsA[k], SAFE)
                    }
                    enqueue(a) // 周囲マスの状況が変わったので、あとで調べ直す
                    return
                }
                if (minesA - minesB == onlyA) {
                    for (k in 0 until countA) {
                        if (!contains(cellsB, countB, cellsA[k])) mark(cellsA[k], MINE)
                    }
                    for (k in 0 until countB) {
                        if (!contains(cellsA, countA, cellsB[k])) mark(cellsB[k], SAFE)
                    }
                    enqueue(a)
                    return
                }
            }
        }
    }

    /** 盤面全体の残り爆弾数で分かるもの（理屈 3）。何か確定したら true。 */
    private fun applyTotalCount(): Boolean {
        var unknown = 0
        var mines = 0
        for (i in 0 until size) {
            if (open[i]) continue
            when (known[i]) {
                UNKNOWN -> unknown++
                MINE -> mines++
            }
        }
        if (unknown == 0) return false
        val left = mineCount - mines
        val value = when (left) {
            0 -> SAFE
            unknown -> MINE
            else -> return false
        }
        for (i in 0 until size) {
            if (!open[i] && known[i] == UNKNOWN) mark(i, value)
        }
        return true
    }

    /**
     * 数字マス [index] の周囲で、まだ分からないマスを [into] に集めて個数を返す。
     * そこに残っている爆弾の数は [minesLeft] に入れる。
     */
    private fun collect(index: Int, into: IntArray): Int {
        var count = 0
        var mines = numbers[index].toInt()
        forEachNeighbor(index) { n ->
            if (!open[n]) {
                when (known[n]) {
                    MINE -> mines--
                    UNKNOWN -> into[count++] = n
                }
            }
        }
        minesLeft = mines
        return count
    }

    private fun contains(cells: IntArray, count: Int, value: Int): Boolean {
        for (k in 0 until count) if (cells[k] == value) return true
        return false
    }

    private fun mark(index: Int, value: Byte) {
        if (open[index] || known[index] != UNKNOWN) return
        known[index] = value
        forEachNeighbor(index) { n -> if (open[n]) enqueue(n) }
    }

    private fun enqueue(index: Int) {
        if (queued[index]) return
        queued[index] = true
        queue[(head + pending) % size] = index
        pending++
    }

    private fun clearQueue() {
        queued.fill(false)
        head = 0
        pending = 0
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

    /** [snapshot] で控えた状態 */
    class Snapshot(val open: BooleanArray, val known: ByteArray)

    private companion object {
        const val UNKNOWN: Byte = 0
        const val SAFE: Byte = 1
        const val MINE: Byte = 2
    }
}
