package com.bamboo_shoot_apps.easy_mine_sweeper

import com.bamboo_shoot_apps.easy_mine_sweeper.game.Board
import com.bamboo_shoot_apps.easy_mine_sweeper.game.CellAction
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ControlScheme
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Difficulty
import com.bamboo_shoot_apps.easy_mine_sweeper.game.GestureTiming
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Outcome
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Phase
import com.bamboo_shoot_apps.easy_mine_sweeper.game.formatSeconds
import com.bamboo_shoot_apps.easy_mine_sweeper.game.formatTime
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** ゲームロジック（Board）のテスト */
class BoardTest {
    private val layout = listOf(
        "......",
        "......",
        "..*...",
        "....*.",
        "*.....",
    )

    @Test
    fun firstOpenIsAlwaysSafeAndMineCountIsExact() {
        repeat(300) { seed ->
            val rnd = Random(seed)
            val d = Difficulty(6 + rnd.nextInt(19), 6 + rnd.nextInt(35), 5 + rnd.nextInt(26), 3)
            val board = Board(d.cols, d.rows, d.mineCount, Random(seed))
            val first = rnd.nextInt(board.size)
            val outcome = board.open(first)
            assertTrue(outcome == Outcome.OPENED || outcome == Outcome.WON)
            assertEquals(0, board.adjacentMines(first))
            assertEquals(board.mineCount, (0 until board.size).count { board.isMine(it) })
        }
    }

    @Test
    fun hintsOnlyOpenSafeCellsAndCanFinishTheGame() {
        repeat(300) { seed ->
            val board = Board(12, 18, 32, Random(seed))
            board.open(Random(seed).nextInt(board.size))
            while (!board.isFinished) {
                val index = board.hint()
                assertTrue(index >= 0)
                assertFalse(board.isMine(index))
                assertTrue(board.isOpen(index))
            }
            assertEquals(Phase.WON, board.phase)
            assertEquals(0, board.remainingMines)
        }
    }

    @Test
    fun doubleTapFlagsWhenOnlyMinesRemain() {
        val board = Board.fromLayout(layout, listOf(0))
        val one = board.indexOf(1, 1)
        assertEquals(1, board.adjacentMines(one))
        assertEquals(Outcome.FLAGGED, board.chord(one))
        assertTrue(board.isFlagged(board.indexOf(2, 2)))
    }

    @Test
    fun doubleTapOpensWhenOnlySafeCellsRemain() {
        val board = Board.fromLayout(layout, listOf(0))
        board.toggleFlag(board.indexOf(2, 2))
        assertEquals(Outcome.OPENED, board.chord(board.indexOf(1, 2)))
        assertTrue(board.isOpen(board.indexOf(2, 3)))
    }

    @Test
    fun canChordOnlyOnOpenNumbersWithHiddenNeighbors() {
        val board = Board.fromLayout(layout, listOf(0))
        val one = board.indexOf(1, 1)
        assertTrue(board.canChord(one))
        // 未開封マス・0 のマス・盤面の外は対象外
        assertFalse(board.canChord(board.indexOf(2, 2)))
        assertFalse(board.canChord(0))
        assertFalse(board.canChord(-1))
        // 周囲の未開封マスがすべて旗になったら対象外
        assertEquals(Outcome.FLAGGED, board.chord(one))
        assertFalse(board.canChord(one))
    }

    @Test
    fun doubleTapRespectsSettingSwitches() {
        // 旗を立てる動きを OFF にすると、爆弾が確定していても何もしない
        val board = Board.fromLayout(layout, listOf(0))
        val one = board.indexOf(1, 1)
        assertEquals(Outcome.NONE, board.chord(one, allowFlag = false))
        assertFalse(board.isFlagged(board.indexOf(2, 2)))
        // 開ける動きだけ OFF でも、旗を立てる動きはできる
        assertEquals(Outcome.FLAGGED, board.chord(one, allowOpen = false))

        // 開ける動きを OFF にすると、安全が確定していても開けない
        val other = Board.fromLayout(layout, listOf(0))
        other.toggleFlag(other.indexOf(2, 2))
        val target = other.indexOf(1, 2)
        assertEquals(Outcome.NONE, other.chord(target, allowOpen = false))
        assertFalse(other.isOpen(other.indexOf(2, 3)))
        assertEquals(Outcome.OPENED, other.chord(target, allowFlag = false))
    }

    @Test
    fun doubleTapWithWrongFlagExplodes() {
        val board = Board.fromLayout(layout, listOf(0))
        val two = board.indexOf(1, 3)
        // 安全も爆弾も確定しないときは UNDETERMINED（盤面は変わらない）
        assertEquals(Outcome.UNDETERMINED, board.chord(two))
        assertFalse(board.isFlagged(board.indexOf(2, 2)))
        board.toggleFlag(board.indexOf(2, 2))
        board.toggleFlag(board.indexOf(1, 4)) // 間違った旗
        assertEquals(Outcome.EXPLODED, board.chord(two))
        assertEquals(Phase.LOST, board.phase)
        assertEquals(Outcome.NONE, board.open(3))
    }

    @Test
    fun flagsToggleAndProtectCells() {
        val board = Board(9, 9, 10, Random(1))
        assertEquals(Outcome.FLAGGED, board.toggleFlag(5))
        assertEquals(9, board.remainingMines)
        assertEquals(Outcome.NONE, board.open(5))
        assertEquals(Outcome.UNFLAGGED, board.toggleFlag(5))
        assertEquals(10, board.remainingMines)
    }

    @Test
    fun openFlaggedRemovesTheFlagAndOpens() {
        // 旗を立てたマス：旗を外して開ける
        val board = Board.fromLayout(layout, listOf(0))
        val safe = board.indexOf(3, 4)
        assertEquals(Outcome.FLAGGED, board.perform(safe, CellAction.FLAG))
        val before = board.remainingMines
        assertEquals(Outcome.OPENED, board.perform(safe, CellAction.OPEN_FLAGGED))
        assertTrue(board.isOpen(safe))
        assertEquals(before + 1, board.remainingMines)

        // 旗のないマス：開けるだけ。爆弾なら爆発する
        val mine = board.indexOf(2, 2)
        assertEquals(Outcome.EXPLODED, board.perform(mine, CellAction.OPEN_FLAGGED))
        assertEquals(Phase.LOST, board.phase)
    }

    @Test
    fun openFlaggedWorksAsTheFirstMove() {
        val board = Board(9, 9, 10, Random(3))
        assertEquals(Outcome.FLAGGED, board.perform(40, CellAction.FLAG))
        val outcome = board.perform(40, CellAction.OPEN_FLAGGED)
        assertTrue(outcome == Outcome.OPENED || outcome == Outcome.WON)
        assertTrue(board.isOpen(40))
        assertEquals(10, board.remainingMines)
    }

    @Test
    fun tapDoubleIsAlwaysTapToFlag() {
        for (reversed in listOf(false, true)) {
            val controls = Controls(ControlScheme.TAP_DOUBLE, reversed)
            assertFalse(controls.canReverse)
            assertEquals(CellAction.FLAG, controls.primary)
            assertEquals(CellAction.OPEN, controls.secondary)
            assertEquals("ダブルタップ", controls.openGesture)
            assertEquals("タップ", controls.flagGesture)
        }
        assertTrue(Controls(ControlScheme.TAP_SWIPE).canReverse)
        assertEquals(CellAction.OPEN, Controls(ControlScheme.TAP_SWIPE).primary)
        assertEquals(CellAction.FLAG, Controls(ControlScheme.TAP_SWIPE, reversed = true).primary)
    }

    @Test
    fun gestureTimingDefaultsAndSnapsToSteps() {
        // 標準はどれも 0.3 秒
        val timing = GestureTiming()
        assertEquals(300, timing.longTapMs)
        assertEquals(300, timing.doubleTapMs)
        assertEquals(300, timing.chordLongTapMs)
        assertEquals(300, timing.chordDoubleTapMs)
        // 0.2〜0.6 秒の範囲に収め、0.05 秒刻みにそろえる
        assertEquals(200, GestureTiming.snap(0))
        assertEquals(600, GestureTiming.snap(5000))
        assertEquals(300, GestureTiming.snap(320))
        assertEquals(350, GestureTiming.snap(330))
        for (ms in 200..600 step 50) assertEquals(ms, GestureTiming.snap(ms))
        assertEquals("0.30 秒", formatSeconds(300))
        assertEquals("0.25 秒", formatSeconds(250))
        assertEquals("0.60 秒", formatSeconds(600))
    }

    @Test
    fun timeIsFormattedAsMinutesSecondsTenths() {
        assertEquals("0:00.0", formatTime(0))
        assertEquals("0:42.3", formatTime(42_349))
        assertEquals("10:05.0", formatTime(605_000))
    }
}
