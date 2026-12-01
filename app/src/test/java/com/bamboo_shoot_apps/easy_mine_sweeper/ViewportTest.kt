package com.bamboo_shoot_apps.easy_mine_sweeper

import com.bamboo_shoot_apps.easy_mine_sweeper.game.Viewport
import org.junit.Assert.assertEquals
import org.junit.Test

/** メイン盤面の見切れ方（スナップ位置）のテスト */
class ViewportTest {
    private val tolerance = 0.001f

    @Test
    fun cornerShowsSixTenthsOfACellOnTheOppositeSide() {
        // 12 マスのうち 7 マスが収まる枠（幅 7.6 マス）
        assertEquals(0f, Viewport.snap(-5f, 12, 7), tolerance)      // 手前の端：右に 0.6 マス見切れる
        assertEquals(4.4f, Viewport.snap(99f, 12, 7), tolerance)    // 奥の端：左に 0.6 マス見切れる
        assertEquals(12f, Viewport.snap(99f, 12, 7) + 7 + Viewport.EXTRA, tolerance)
    }

    @Test
    fun middlePositionsShowThreeTenthsOnBothSides() {
        assertEquals(0.7f, Viewport.snap(0.5f, 12, 7), tolerance)
        assertEquals(2.7f, Viewport.snap(2.9f, 12, 7), tolerance)
        assertEquals(3.7f, Viewport.snap(3.9f, 12, 7), tolerance)
    }

    @Test
    fun wholeBoardVisibleLeavesMarginOnBothSides() {
        assertEquals(-Viewport.EDGE, Viewport.snap(3f, 9, 9), tolerance)
        assertEquals(-Viewport.EDGE, Viewport.snap(0f, 6, 9), tolerance)
    }

    @Test
    fun onlyTheTwoEndsExistWhenOneCellIsHidden() {
        // 8 マスのうち 7 マスが収まる：0 と 0.4 だけ
        assertEquals(0f, Viewport.snap(0.1f, 8, 7), tolerance)
        assertEquals(0.4f, Viewport.snap(0.3f, 8, 7), tolerance)
    }

    @Test
    fun clampKeepsFractionalPositionsWhileDragging() {
        // 12 マスのうち 7.6 マスぶんが映る枠：操作中は 0 〜 4.4 の間のどこにでもいられる
        assertEquals(2.9f, Viewport.clamp(2.9f, 12, 7.6f), tolerance)
        assertEquals(0f, Viewport.clamp(-5f, 12, 7.6f), tolerance)
        assertEquals(4.4f, Viewport.clamp(99f, 12, 7.6f), tolerance)
    }

    @Test
    fun clampCentersABoardThatFitsEntirely() {
        assertEquals(-Viewport.EDGE, Viewport.clamp(3f, 9, 9.6f), tolerance)
        // ピンチの途中（枠が 9.2 マスぶん）でも、左右の余白は同じ幅になる
        assertEquals(-0.1f, Viewport.clamp(3f, 9, 9.2f), tolerance)
    }

    @Test
    fun everySnapPositionIsInsideTheClampRange() {
        for (count in 6..40) {
            for (visible in 3..count) {
                var raw = -1f
                while (raw < count) {
                    val snapped = Viewport.snap(raw, count, visible)
                    assertEquals(snapped, Viewport.clamp(snapped, count, visible + Viewport.EXTRA), tolerance)
                    raw += 0.25f
                }
            }
        }
    }
}
