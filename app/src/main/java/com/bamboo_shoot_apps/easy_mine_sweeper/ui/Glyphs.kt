package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** アプリ内で使うアイコン。すべて線と面だけで自前で描く。 */
enum class Glyph {
    MINE, FLAG, CLOCK, RESTART, SETTINGS, HELP,

    /** 割り当て表示用：タップ（触れた点と輪） */
    TAP,

    /** 割り当て表示用：ダブルタップ（触れた点と二重の輪） */
    DOUBLE_TAP,

    /** 割り当て表示用：スワイプ（触れた点から斜めの矢印） */
    SWIPE,

    /** 割り当て表示用：縦スワイプ（上下の両矢印） */
    ARROWS_V,

    /** 割り当て表示用：横スワイプ（左右の両矢印） */
    ARROWS_H,

    /** 割り当て表示用：開いたマス（枠だけの四角） */
    CELL,

    /** 割り当ての切り替え（向きの違う 2 本の矢印） */
    SWAP,
}

@Composable
fun GlyphIcon(glyph: Glyph, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val center = Offset(size.width / 2f, size.height / 2f)
        when (glyph) {
            Glyph.MINE -> drawMine(center, s * 0.28f, color)
            Glyph.FLAG -> drawFlag(center, s * 1.5f, color)
            Glyph.CLOCK -> drawClock(center, s, color)
            Glyph.RESTART -> drawRestart(center, s, color)
            Glyph.SETTINGS -> drawSliders(center, s, color)
            Glyph.HELP -> drawSparkle(center, s, color)
            Glyph.TAP -> drawTap(center, s, color)
            Glyph.DOUBLE_TAP -> drawDoubleTap(center, s, color)
            Glyph.SWIPE -> drawSwipe(center, s, color)
            Glyph.ARROWS_V -> drawDoubleArrow(center, s, color, vertical = true)
            Glyph.ARROWS_H -> drawDoubleArrow(center, s, color, vertical = false)
            Glyph.CELL -> drawOpenCell(center, s, color)
            Glyph.SWAP -> drawSwap(center, s, color)
        }
    }
}

/** 爆弾：円と 8 方向のトゲ。bodyRadius は本体の半径。 */
fun DrawScope.drawMine(center: Offset, bodyRadius: Float, color: Color) {
    val spike = bodyRadius * 1.55f
    val stroke = bodyRadius * 0.34f
    for (k in 0 until 4) {
        val angle = k * PI / 4.0
        val dx = (cos(angle) * spike).toFloat()
        val dy = (sin(angle) * spike).toFloat()
        drawLine(
            color = color,
            start = Offset(center.x - dx, center.y - dy),
            end = Offset(center.x + dx, center.y + dy),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
    }
    drawCircle(color = color, radius = bodyRadius, center = center)
}

/** 旗：ポールと三角形。unit はマス 1 辺ぶんの長さ。 */
fun DrawScope.drawFlag(center: Offset, unit: Float, color: Color, alpha: Float = 1f) {
    val poleX = center.x - unit * 0.11f
    val top = center.y - unit * 0.25f
    val bottom = center.y + unit * 0.26f
    drawLine(
        color = color,
        start = Offset(poleX, top),
        end = Offset(poleX, bottom),
        strokeWidth = unit * 0.07f,
        cap = StrokeCap.Round,
        alpha = alpha,
    )
    val pennant = Path().apply {
        moveTo(poleX, top)
        lineTo(center.x + unit * 0.23f, center.y - unit * 0.09f)
        lineTo(poleX, center.y + unit * 0.07f)
        close()
    }
    drawPath(path = pennant, color = color, alpha = alpha)
}

/** バツ印（間違った旗） */
fun DrawScope.drawCross(center: Offset, unit: Float, color: Color) {
    val d = unit * 0.3f
    val stroke = unit * 0.08f
    drawLine(color, Offset(center.x - d, center.y - d), Offset(center.x + d, center.y + d), stroke, StrokeCap.Round)
    drawLine(color, Offset(center.x - d, center.y + d), Offset(center.x + d, center.y - d), stroke, StrokeCap.Round)
}

private fun DrawScope.drawClock(center: Offset, s: Float, color: Color) {
    val stroke = s * 0.1f
    drawCircle(color = color, radius = s * 0.4f, center = center, style = Stroke(width = stroke))
    drawLine(color, center, Offset(center.x, center.y - s * 0.24f), stroke, StrokeCap.Round)
    drawLine(color, center, Offset(center.x + s * 0.17f, center.y), stroke, StrokeCap.Round)
}

private fun DrawScope.drawRestart(center: Offset, s: Float, color: Color) {
    val radius = s * 0.34f
    val stroke = s * 0.1f
    val startAngle = -40f
    val sweep = 290f
    drawArc(
        color = color,
        startAngle = startAngle,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = Offset(center.x - radius, center.y - radius),
        size = Size(radius * 2f, radius * 2f),
        style = Stroke(width = stroke, cap = StrokeCap.Round),
    )
    // 円弧の終点に矢じりを付ける
    val end = (startAngle + sweep) * PI / 180.0
    val px = center.x + (cos(end) * radius).toFloat()
    val py = center.y + (sin(end) * radius).toFloat()
    val tx = (-sin(end)).toFloat()
    val ty = cos(end).toFloat()
    val nx = cos(end).toFloat()
    val ny = sin(end).toFloat()
    val head = s * 0.2f
    val arrow = Path().apply {
        moveTo(px + tx * head, py + ty * head)
        lineTo(px + nx * head * 0.8f, py + ny * head * 0.8f)
        lineTo(px - nx * head * 0.8f, py - ny * head * 0.8f)
        close()
    }
    drawPath(path = arrow, color = color)
}

/** 設定：3 本のスライダー */
private fun DrawScope.drawSliders(center: Offset, s: Float, color: Color) {
    val half = s * 0.38f
    val stroke = s * 0.08f
    val knobs = floatArrayOf(0.16f, -0.18f, 0.04f)
    for (k in 0 until 3) {
        val y = center.y + (k - 1) * s * 0.27f
        drawLine(color, Offset(center.x - half, y), Offset(center.x + half, y), stroke, StrokeCap.Round)
        drawCircle(color = color, radius = s * 0.105f, center = Offset(center.x + knobs[k] * s, y))
    }
}

/** お助け：4 方向のきらめき */
private fun DrawScope.drawSparkle(center: Offset, s: Float, color: Color) {
    val outer = s * 0.45f
    val inner = s * 0.12f
    val star = Path().apply {
        moveTo(center.x, center.y - outer)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + outer, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + outer)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - outer, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = star, color = color)
}

/** from から to へ線を引き、to の側に三角の矢じりを付ける */
private fun DrawScope.drawArrow(from: Offset, to: Offset, stroke: Float, head: Float, color: Color) {
    val dx = to.x - from.x
    val dy = to.y - from.y
    val len = kotlin.math.sqrt(dx * dx + dy * dy)
    if (len <= 0f) return
    val ux = dx / len
    val uy = dy / len
    // 線は矢じりの根元までで止める（先端が丸まらないように）
    val base = Offset(to.x - ux * head, to.y - uy * head)
    drawLine(color, from, base, stroke, StrokeCap.Round)
    val tip = Path().apply {
        moveTo(to.x, to.y)
        lineTo(base.x - uy * head * 0.75f, base.y + ux * head * 0.75f)
        lineTo(base.x + uy * head * 0.75f, base.y - ux * head * 0.75f)
        close()
    }
    drawPath(path = tip, color = color)
}

/** タップ：触れた点と、その周りの輪 */
private fun DrawScope.drawTap(center: Offset, s: Float, color: Color) {
    drawCircle(color = color, radius = s * 0.36f, center = center, style = Stroke(width = s * 0.08f))
    drawCircle(color = color, radius = s * 0.16f, center = center)
}

/** ダブルタップ：触れた点と、その周りの二重の輪 */
private fun DrawScope.drawDoubleTap(center: Offset, s: Float, color: Color) {
    drawCircle(color = color, radius = s * 0.43f, center = center, style = Stroke(width = s * 0.07f))
    drawCircle(color = color, radius = s * 0.28f, center = center, style = Stroke(width = s * 0.07f))
    drawCircle(color = color, radius = s * 0.13f, center = center)
}

/** スワイプ：左下の触れた点から右上への矢印 */
private fun DrawScope.drawSwipe(center: Offset, s: Float, color: Color) {
    val start = Offset(center.x - s * 0.26f, center.y + s * 0.26f)
    drawCircle(color = color, radius = s * 0.13f, center = start)
    drawArrow(
        from = start,
        to = Offset(center.x + s * 0.38f, center.y - s * 0.38f),
        stroke = s * 0.09f,
        head = s * 0.24f,
        color = color,
    )
}

/** 縦・横スワイプ：両矢印 */
private fun DrawScope.drawDoubleArrow(center: Offset, s: Float, color: Color, vertical: Boolean) {
    val half = s * 0.44f
    val a = if (vertical) Offset(center.x, center.y - half) else Offset(center.x - half, center.y)
    val b = if (vertical) Offset(center.x, center.y + half) else Offset(center.x + half, center.y)
    drawArrow(center, a, s * 0.09f, s * 0.24f, color)
    drawArrow(center, b, s * 0.09f, s * 0.24f, color)
}

/** 開いたマス：枠だけの四角 */
private fun DrawScope.drawOpenCell(center: Offset, s: Float, color: Color) {
    val half = s * 0.34f
    val stroke = s * 0.09f
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - half, center.y - half),
        size = Size(half * 2f, half * 2f),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.07f),
        style = Stroke(width = stroke),
    )
}

/** 切り替え：上は右向き、下は左向きの矢印 */
private fun DrawScope.drawSwap(center: Offset, s: Float, color: Color) {
    val half = s * 0.4f
    val stroke = s * 0.09f
    val head = s * 0.22f
    val upper = center.y - s * 0.17f
    val lower = center.y + s * 0.17f
    drawArrow(Offset(center.x - half, upper), Offset(center.x + half, upper), stroke, head, color)
    drawArrow(Offset(center.x + half, lower), Offset(center.x - half, lower), stroke, head, color)
}
