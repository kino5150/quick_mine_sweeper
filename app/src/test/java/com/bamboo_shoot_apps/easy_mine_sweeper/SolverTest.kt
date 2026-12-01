package com.bamboo_shoot_apps.easy_mine_sweeper

import com.bamboo_shoot_apps.easy_mine_sweeper.game.Board
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Solver
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 推理ロジック（Solver）と、それを使ったお助けの選び方のテスト */
class SolverTest {
    /** 開いていないマスの数字。Solver がここを読んでいたら結果が狂うので、わざとでたらめな値にする。 */
    private val unseen: Byte = 99

    private fun solverFor(board: Board): Solver {
        val numbers = ByteArray(board.size) {
            if (board.isOpen(it)) board.adjacentMines(it).toByte() else unseen
        }
        val solver = Solver(board.cols, board.rows, board.mineCount, numbers)
        solver.reset(BooleanArray(board.size) { board.isOpen(it) })
        return solver
    }

    /** 同じ爆弾配置・同じ開き具合の盤面をもう 1 つ作る */
    private fun copyOf(board: Board): Board {
        val layout = (0 until board.rows).map { r ->
            (0 until board.cols).joinToString("") { c ->
                if (board.isMine(board.indexOf(c, r))) "*" else "."
            }
        }
        return Board.fromLayout(layout, (0 until board.size).filter { board.isOpen(it) })
    }

    @Test
    fun singleNumberRule() {
        // 3×3 の中央だけ開いていて数字は 8 → 周囲はすべて爆弾
        val numbers = ByteArray(9) { unseen }
        numbers[4] = 8
        val solver = Solver(3, 3, 8, numbers)
        solver.reset(BooleanArray(9) { it == 4 })
        for (i in 0 until 9) if (i != 4) assertTrue(solver.isKnownMine(i))
    }

    @Test
    fun twoNumberRuleSolvesOneTwoOne() {
        // 横 3 マスの盤面で、いちばん上の段が開いていて 1 2 1、その下は未開封
        // → すぐ下の段は 爆弾・安全・爆弾（数字 1 つずつでは何も確定しない）。
        // 残り爆弾数の理屈が効かないよう、数字に接しない段を下に 2 段置き、爆弾は全部で 4 個とする。
        val numbers = ByteArray(12) { unseen }
        numbers[0] = 1
        numbers[1] = 2
        numbers[2] = 1
        val solver = Solver(3, 4, 4, numbers)
        solver.reset(BooleanArray(12) { it < 3 })
        assertTrue(solver.isKnownMine(3))
        assertTrue(solver.isKnownSafe(4))
        assertTrue(solver.isKnownMine(5))
        for (i in 6 until 12) assertFalse(solver.isDetermined(i))
    }

    @Test
    fun totalMineCountRule() {
        // 角の数字 3 で周囲 3 マスが爆弾確定。爆弾が全部で 3 個なら、残りはすべて安全
        val numbers = ByteArray(9) { unseen }
        numbers[0] = 3
        val open = BooleanArray(9) { it == 0 }
        val allFound = Solver(3, 3, 3, numbers)
        allFound.reset(open)
        for (i in listOf(1, 3, 4)) assertTrue(allFound.isKnownMine(i))
        for (i in listOf(2, 5, 6, 7, 8)) assertTrue(allFound.isKnownSafe(i))

        // 爆弾が全部で 8 個なら、残りもすべて爆弾
        val allMines = Solver(3, 3, 8, numbers)
        allMines.reset(open)
        for (i in 1 until 9) assertTrue(allMines.isKnownMine(i))
    }

    @Test
    fun deductionsAreAlwaysCorrect() {
        repeat(200) { seed ->
            val rnd = Random(seed)
            val cols = 6 + rnd.nextInt(10)
            val rows = 6 + rnd.nextInt(14)
            val mines = (cols * rows * (8 + rnd.nextInt(20)) / 100).coerceAtLeast(1)
            val board = Board(cols, rows, mines, Random(seed))
            board.open(rnd.nextInt(board.size))
            while (!board.isFinished) {
                val solver = solverFor(board)
                for (i in 0 until board.size) {
                    if (solver.isKnownSafe(i)) assertFalse(board.isMine(i))
                    if (solver.isKnownMine(i)) assertTrue(board.isMine(i))
                }
                board.hint()
            }
        }
    }

    @Test
    fun hintOpensACellThatAddsNewKnowledgeWheneverOneExists() {
        var informativeHints = 0
        repeat(30) { seed ->
            val board = Board(12, 18, 32, Random(seed))
            board.open(Random(seed).nextInt(board.size))
            while (!board.isFinished) {
                // お助けの候補：開いたマスに隣接する、未開封の安全マス
                val before = solverFor(board)
                val frontier = (0 until board.size).filter { i ->
                    board.isHidden(i) && !board.isMine(i) && neighbors(board, i).any { board.isOpen(it) }
                }.ifEmpty {
                    // 爆弾に囲まれて孤立した安全マスしか残っていないとき
                    (0 until board.size).filter { board.isHidden(it) && !board.isMine(it) }
                }
                // 候補ごとに、別の盤面で実際に開けてみて、確定マスが増えるかを調べる
                val informative = frontier.filter { candidate ->
                    val trial = copyOf(board)
                    trial.open(candidate)
                    val after = solverFor(trial)
                    (0 until board.size).any {
                        it != candidate && after.isDetermined(it) && !before.isDetermined(it)
                    }
                }
                val pick = board.hint()
                assertTrue(pick in frontier)
                if (informative.isNotEmpty()) {
                    assertTrue(pick in informative)
                    informativeHints++
                }
            }
        }
        assertTrue(informativeHints > 0)
    }

    @Test
    fun hintStillWorksOnTheLargestBoard() {
        val board = Board(24, 40, 288, Random(7))
        board.open(board.indexOf(12, 20))
        var hints = 0
        while (!board.isFinished) {
            val index = board.hint()
            assertTrue(index >= 0)
            assertFalse(board.isMine(index))
            hints++
        }
        assertTrue(hints > 0)
        assertEquals(0, board.remainingMines)
    }

    private fun neighbors(board: Board, index: Int): List<Int> {
        val result = ArrayList<Int>(8)
        val c = board.colOf(index)
        val r = board.rowOf(index)
        for (dr in -1..1) for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val nc = c + dc
            val nr = r + dr
            if (nc in 0 until board.cols && nr in 0 until board.rows) result.add(board.indexOf(nc, nr))
        }
        return result
    }
}
