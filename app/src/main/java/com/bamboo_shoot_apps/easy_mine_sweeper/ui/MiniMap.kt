package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Phase
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme.LocalMono
import kotlin.math.min

/** 縮小図を領域内のどこに・どの倍率で描くか */
private class MiniLayout(val left: Float, val top: Float, val scale: Float)

private fun miniLayout(width: Float, height: Float, cols: Int, rows: Int, alignEnd: Boolean): MiniLayout {
    val scale = min(width / cols, height / rows)
    val mapWidth = cols * scale
    val mapHeight = rows * scale
    // 縦長で枠の横幅が余るときも、横長で高さが余るときも、枠の中央に置く。
    // （alignEnd は以前の左寄せ／右寄せの名残で、いまは位置に影響しない）
    val left = (width - mapWidth) / 2f
    return MiniLayout(left, (height - mapHeight) / 2f, scale)
}

/**
 * 盤面縮小図。盤面全体を表示し、メイン盤面に映っている範囲を枠で示す。
 * タップすると、その位置がメイン盤面の中央付近に来る（スナップ位置へ移る）。
 * なぞっている間はメイン盤面が指の位置にそのまま付いて動き、指を離した瞬間にスナップする。
 * ここではマスは開けられない。
 *
 * 色は 2 色だけ:
 * - 済んだところ（開けたマス・旗を立てたマス）… 開いたマスの色。旗のマスには旗マークを描く
 * - まだ開けていないところ … 未開封マスの色（済んだところと最も差がつく色）
 * どこがまだ残っているかがひと目で分かるよう、数字の有無などでは色を変えない。
 *
 * 縮小図は与えられた枠の中央（水平・垂直とも）に置く。
 *
 * @param alignEnd 以前の左寄せ／右寄せの指定。いまは位置に影響しない
 */
@Composable
fun MiniMap(
    session: BoardSession,
    alignEnd: Boolean,
    modifier: Modifier = Modifier,
) {
    val mono = LocalMono.current

    Canvas(
        modifier = modifier.pointerInput(session, alignEnd) {
            val slop = viewConfiguration.touchSlop
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                val board = session.board
                val layout = miniLayout(
                    size.width.toFloat(), size.height.toFloat(), board.cols, board.rows, alignEnd
                )
                if (layout.scale > 0f) {
                    // タップした位置（に最も近いスナップ位置）へ移る
                    session.centerOn(
                        (down.position.x - layout.left) / layout.scale,
                        (down.position.y - layout.top) / layout.scale,
                    )
                    var dragging = false
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) break
                            // 指が動き出したら、以後は指の位置にそのまま合わせて動かす
                            if (!dragging && (change.position - down.position).getDistance() > slop) dragging = true
                            if (dragging) {
                                session.followCenter(
                                    (change.position.x - layout.left) / layout.scale,
                                    (change.position.y - layout.top) / layout.scale,
                                )
                            }
                            change.consume()
                        }
                    } finally {
                        // 指が離れた瞬間に、最も近いスナップ位置へ移り始める（なぞっていなければ何もしない）
                        session.settle()
                    }
                }
            }
        }
    ) {
        val tick = session.version
        val board = session.board
        val layout = miniLayout(size.width, size.height, board.cols, board.rows, alignEnd)
        val s = layout.scale
        if (s <= 0f || tick < 0) return@Canvas

        val mapSize = Size(board.cols * s, board.rows * s)
        val origin = Offset(layout.left, layout.top)
        val lost = board.phase == Phase.LOST

        // まず全体を「まだ開けていない」色で塗り、済んだマス（開けた・旗を立てた）を上から塗る
        drawRect(color = mono.tile, topLeft = origin, size = mapSize)
        // 隣のマスとの間にすき間が出ないよう、わずかに大きく塗る
        val cellSize = Size(s + 0.5f, s + 0.5f)
        val dotInset = s * 0.3f
        val dotSize = Size(s - dotInset * 2f, s - dotInset * 2f)
        for (i in 0 until board.size) {
            val x = layout.left + board.colOf(i) * s
            val y = layout.top + board.rowOf(i) * s
            when {
                board.isOpen(i) ->
                    drawRect(
                        color = if (i == board.explodedIndex) mono.accent else mono.open,
                        topLeft = Offset(x, y),
                        size = cellSize,
                    )

                board.isFlagged(i) -> {
                    drawRect(color = mono.open, topLeft = Offset(x, y), size = cellSize)
                    // 小さくても見分けられるよう、メイン盤面より大きめの比率で旗を描く
                    drawFlag(Offset(x + s * 0.54f, y + s * 0.5f), s * 1.45f, mono.ink)
                }

                // 負けたときは、旗を立てていなかった爆弾の位置を点で示す
                lost && board.isMine(i) ->
                    drawRect(color = mono.accent, topLeft = Offset(x + dotInset, y + dotInset), size = dotSize)
            }
        }

        // メイン盤面に映っている範囲を枠で示す。
        // 2 色のどちらの上でも見えるよう、背景色の太い線の上に文字色の細い線を重ねる。
        val left = layout.left + session.viewLeft * s
        val top = layout.top + session.viewTop * s
        val right = layout.left + session.viewRight * s
        val bottom = layout.top + session.viewBottom * s
        if (right > left && bottom > top) {
            val frameTopLeft = Offset(left, top)
            val frameSize = Size(right - left, bottom - top)
            drawRect(color = mono.background, topLeft = frameTopLeft, size = frameSize, style = Stroke(width = 4.dp.toPx()))
            drawRect(color = mono.ink, topLeft = frameTopLeft, size = frameSize, style = Stroke(width = 2.dp.toPx()))
        }

        // 盤面全体の外枠
        drawRect(color = mono.line, topLeft = origin, size = mapSize, style = Stroke(width = 1.dp.toPx()))
    }
}
