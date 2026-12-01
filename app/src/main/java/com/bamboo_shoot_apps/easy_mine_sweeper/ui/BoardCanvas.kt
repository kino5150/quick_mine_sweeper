package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import android.graphics.Paint
import android.graphics.Typeface
import android.os.SystemClock
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.bamboo_shoot_apps.easy_mine_sweeper.game.CellAction
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ChordGesture
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ControlScheme
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.GestureTiming
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Phase
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme.LocalMono
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max

/**
 * 数字を使った確定を「タップ」で行う設定のとき、マスを開けたタップからこの時間以内の、同じマスへの
 * タップは確定の操作にしない（うっかりの 2 回目で確定が走らないようにする）。
 *
 * ロングタップと判定するまでの時間と、ダブルタップとみなす 2 回のタップの間隔は、定数ではなく
 * 設定（[GestureTiming]）で決まる。
 */
private const val CHORD_TAP_GUARD_MS = 320L

private val DIGITS = arrayOf("", "1", "2", "3", "4", "5", "6", "7", "8")

/**
 * 2 本指の間隔がこの割合を超えて変わったら、ピンチ（拡大・縮小）とみなす。
 * 2 本指でスクロールしているだけのときに、わずかな間隔の変化で拡大率が変わらないようにする。
 */
private const val PINCH_START_RATIO = 1.12f

/** 指を離したあと（や縮小図のタップで）、スナップ位置へ移るときのアニメーション時間 */
private const val SNAP_ANIMATION_MS = 140

/**
 * メイン盤面（拡大図）の枠。与えられた領域の中で、大きさがちょうど
 * (N + 0.6) × (M + 0.6) マスになる枠を中央に置き、その中に盤面を描く。
 * 余った 0.6 マスぶんでマスをわざと見切れさせ、盤面に続きがあることを示す
 * （ルールは [com.bamboo_shoot_apps.easy_mine_sweeper.game.Viewport] を参照）。
 *
 * スクロールやピンチの操作中は指の動きにそのまま合わせて動き、指を離した瞬間に
 * 最も近いスナップ位置・拡大の段階へ短いアニメーションで移る（[BoardSession.glide]）。
 *
 * @param chordGesture 開いている数字マスで「数字を使った確定」（CellAction.CHORD）を行う動き
 * @param timing ロングタップの判定時間と、ダブルタップのタップ間隔
 * @param overlay 枠の中に重ねて表示するもの（結果表示など）
 */
@Composable
fun MainBoard(
    session: BoardSession,
    controls: Controls,
    enabled: Boolean,
    onAction: (index: Int, action: CellAction) -> Unit,
    modifier: Modifier = Modifier,
    chordGesture: ChordGesture = ChordGesture.DOUBLE_TAP,
    timing: GestureTiming = GestureTiming(),
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val mono = LocalMono.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(6.dp)

    // スナップ位置への移動。行き先が変わる・取り消される（次の操作が始まる）と、ここも打ち切られる
    val glide = session.glide
    LaunchedEffect(session, glide) {
        if (glide != null) {
            val from = session.currentView()
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(SNAP_ANIMATION_MS, easing = LinearOutSlowInEasing),
            ) { fraction, _ ->
                session.applyGlide(from, glide, fraction)
            }
            session.applyGlide(from, glide, 1f)
        }
    }

    Box(
        modifier = modifier.onSizeChanged { session.onAvailableSize(it.width, it.height, density.density) },
        contentAlignment = Alignment.Center,
    ) {
        val frameWidth = with(density) { session.viewW.toDp() }
        val frameHeight = with(density) { session.viewH.toDp() }
        if (session.cellPx > 0f) {
            Box(
                modifier = Modifier
                    .size(frameWidth, frameHeight)
                    .clip(shape)
                    .border(1.dp, mono.line, shape),
            ) {
                BoardCanvas(
                    session = session,
                    controls = controls,
                    chordGesture = chordGesture,
                    timing = timing,
                    enabled = enabled,
                    onAction = onAction,
                    modifier = Modifier.fillMaxSize(),
                )
                overlay()
            }
        }
    }
}

/**
 * メイン盤面の中身。盤面の描画と、マスへの操作の判定を行う。
 * 大きさは [MainBoard] が決めるので、単体では使わない。
 *
 * 操作:
 * - マスへの操作は [controls] の方式に従って [onAction] で通知する
 * - 開いている数字マスへの [chordGesture] の動き（タップ／ダブルタップ／ロングタップ）は CellAction.CHORD。
 *   ロングタップは、確定の対象になる数字マス（[com.bamboo_shoot_apps.easy_mine_sweeper.game.Board.canChord]）
 *   でだけ待つ。それ以外の開いたマスは、押したままにしてからでもスクロールできる
 * - 「タップとダブルタップ」方式は、未開封マスのタップで待たずに旗を立てる／外す（CellAction.FLAG）。
 *   旗を立てたタップのすぐあと（[GestureTiming.doubleTapMs] 以内）に同じマスをもう一度タップすると、
 *   その旗を外して開ける（CellAction.OPEN_FLAGGED）。
 *   旗を外したタップのすぐあとのタップは、旗を立て直すだけで開けない
 *   （もとから旗のあったマスは、すばやく何度タップしても開かない）。
 *
 * スクロール（どの操作方法でも共通）:
 * - すでに開いているマスを 1 本指でドラッグする
 * - 2 本以上の指でドラッグする
 *
 * - 盤面の外の余白や、ゲーム終了後の盤面はどこをドラッグしてもスクロールする
 *
 * 拡大・縮小（どの操作方法でも共通）:
 * - 2 本指でつまむ／広げる（回転はしない）
 *
 * スクロールも拡大・縮小も、操作中は指の動きにそのまま合わせ、指を離したときに
 * [BoardSession.settle] で最も近いスナップ位置・拡大の段階（マス数が 1 つずつ違う）にそろえる。
 */
@Composable
private fun BoardCanvas(
    session: BoardSession,
    controls: Controls,
    chordGesture: ChordGesture,
    timing: GestureTiming,
    enabled: Boolean,
    onAction: (index: Int, action: CellAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mono = LocalMono.current
    val currentOnAction by rememberUpdatedState(onAction)

    var pressedCell by remember { mutableIntStateOf(-1) }
    var pendingAction by remember { mutableStateOf<CellAction?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }

    val paint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }

    Canvas(
        modifier = modifier
            .clipToBounds()
            .pointerInput(session, controls, chordGesture, timing, enabled) {
                val slop = viewConfiguration.touchSlop
                var lastTapCell = -1
                var lastTapTime = 0L
                // 直前に未開封マスをタップしたマスと時刻。数字を使った確定を「タップ」で行う設定のとき、
                // マスを開けたタップの続き（うっかりの 2 回目）を確定の操作にしないために使う
                var hiddenTapCell = -1
                var hiddenTapTime = 0L
                // 「タップとダブルタップ」方式：直前のタップ（ひと続きの 1 回目）のマス・時刻と、
                // 続けてタップしたら開けるか（1 回目が旗を立てたタップなら開ける）
                var quickCell = -1
                var quickTime = 0L
                var quickOpens = false

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()

                    val downCell = if (enabled) session.cellAt(down.position) else -1
                    val downTime = SystemClock.uptimeMillis()
                    val threshold = max(slop * 1.5f, session.cellPx * 0.3f)
                    val dragLimit = session.cellPx * 0.28f
                    // 開いているマス（と盤面の外・ゲーム終了後）から始めたドラッグはスクロールにする
                    val canPan = downCell < 0 || session.board.isOpen(downCell)
                    // 数字を使った確定をロングタップで行う設定で、押したまま待つ対象の数字マスか
                    val chordHold = downCell >= 0 && chordGesture == ChordGesture.LONG_TAP &&
                        session.board.canChord(downCell)

                    var multiTouch = false
                    var panning = false
                    var longPressFired = false
                    var total = Offset.Zero
                    var pinchTotal = 1f
                    var pinching = false

                    pressedCell = downCell
                    pendingAction = null
                    dragOffset = Offset.Zero

                    try {
                        while (true) {
                            // ロングタップを待つのは、「タップとロングタップ」方式の未開封マスと、
                            // 数字を使った確定をロングタップで行う設定の数字マス（スクロールを始める前だけ）
                            val holdOnHidden = enabled && downCell >= 0 && !canPan &&
                                controls.scheme == ControlScheme.TAP_LONG
                            val waitForLongPress = (holdOnHidden || (chordHold && !panning)) &&
                                !multiTouch && !longPressFired

                            val event: PointerEvent? = if (waitForLongPress) {
                                // ロングタップと判定するまでの時間（数字マスと未開封マスで別々に設定できる）
                                val holdMs = if (chordHold) timing.chordLongTapMs else timing.longTapMs
                                val remaining = holdMs - (SystemClock.uptimeMillis() - downTime)
                                if (remaining <= 0L) null else withTimeoutOrNull(remaining) { awaitPointerEvent() }
                            } else {
                                awaitPointerEvent()
                            }

                            if (event == null) {
                                // 指を置いたまま一定時間が過ぎた → ロングタップ
                                longPressFired = true
                                pressedCell = -1
                                currentOnAction(downCell, if (chordHold) CellAction.CHORD else controls.secondary)
                                continue
                            }

                            val pressedCount = event.changes.count { it.pressed }
                            if (pressedCount == 0) {
                                event.changes.forEach { it.consume() }
                                break
                            }

                            if (pressedCount >= 2 && !multiTouch) {
                                // 2 本目の指が触れたら、マスへの操作は取り消してスクロールに切り替える
                                multiTouch = true
                                pressedCell = -1
                                pendingAction = null
                                dragOffset = Offset.Zero
                            }
                            if (multiTouch) {
                                if (pressedCount >= 2) {
                                    val zoom = event.calculateZoom()
                                    if (pinching) {
                                        session.zoomBy(zoom, event.calculateCentroid(useCurrent = false))
                                    } else {
                                        pinchTotal *= zoom
                                        if (pinchTotal > PINCH_START_RATIO || pinchTotal < 1f / PINCH_START_RATIO) {
                                            // 以後はピンチとして扱う。ここまでの変化ぶんは反映しない
                                            // （まとめて反映すると、その瞬間に大きさが飛んで見えるため）
                                            pinching = true
                                        }
                                    }
                                }
                                // スクロールは指全体の重心の動きで行う（回転は使わない）
                                val pan = event.calculatePan()
                                session.panByPx(pan.x, pan.y)
                                event.changes.forEach { it.consume() }
                                continue
                            }

                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) continue
                            total = change.position - down.position

                            if (panning) {
                                val delta = change.positionChange()
                                session.panByPx(delta.x, delta.y)
                            } else if (longPressFired) {
                                // ロングタップで操作を済ませたあとは、指を離すまで何もしない
                                // （数字マスのロングタップのあと、そのままスクロールが始まらないようにする）
                            } else if (canPan) {
                                if (total.getDistance() > slop) {
                                    panning = true
                                    pressedCell = -1
                                }
                            } else {
                                pendingAction = swipeAction(controls, total, threshold)
                                dragOffset = constrainDrag(controls.scheme, total, dragLimit)
                            }
                            change.consume()
                        }
                    } finally {
                        // 指が離れた（または操作が打ち切られた）瞬間に、スクロールやピンチを
                        // していた場合は最も近いスナップ位置・拡大の段階へ移り始める
                        session.settle()
                    }

                    // 指が離れた：タップかスワイプかを判定する
                    if (enabled && downCell >= 0 && !multiTouch && !panning && !longPressFired) {
                        val swipe = swipeAction(controls, total, threshold)
                        if (swipe != null) {
                            lastTapCell = -1
                            currentOnAction(downCell, swipe)
                        } else if (total.getDistance() < threshold) {
                            val now = SystemClock.uptimeMillis()
                            if (session.board.isOpen(downCell)) {
                                // 開いているマスのタップ：数字を使った確定（動きは設定で選ぶ）
                                when (chordGesture) {
                                    ChordGesture.TAP -> {
                                        lastTapCell = -1
                                        // このマスを開けたタップのすぐあとのタップは、確定の操作にしない
                                        val justOpened = hiddenTapCell == downCell &&
                                            now - hiddenTapTime <= CHORD_TAP_GUARD_MS
                                        hiddenTapCell = -1
                                        if (!justOpened) currentOnAction(downCell, CellAction.CHORD)
                                    }

                                    ChordGesture.DOUBLE_TAP -> {
                                        if (lastTapCell == downCell && now - lastTapTime <= timing.chordDoubleTapMs) {
                                            lastTapCell = -1
                                            currentOnAction(downCell, CellAction.CHORD)
                                        } else {
                                            lastTapCell = downCell
                                            lastTapTime = now
                                        }
                                    }

                                    // ロングタップで行う設定では、タップは何もしない
                                    ChordGesture.LONG_TAP -> lastTapCell = -1
                                }
                            } else if (controls.scheme == ControlScheme.TAP_DOUBLE) {
                                lastTapCell = -1
                                hiddenTapCell = downCell
                                hiddenTapTime = now
                                val chained = quickCell == downCell && now - quickTime <= timing.doubleTapMs
                                quickCell = -1
                                if (chained && quickOpens) {
                                    // 旗を立てたタップに続く 2 回目：旗を外して開ける
                                    currentOnAction(downCell, CellAction.OPEN_FLAGGED)
                                } else {
                                    // 待たずに旗を立てる／外す
                                    val wasFlagged = session.board.isFlagged(downCell)
                                    currentOnAction(downCell, CellAction.FLAG)
                                    if (!chained) {
                                        // ここからひと続き。旗を外したタップに続く 2 回目は
                                        // 旗を立て直すだけ（上の分岐を通ってひと続きを終える）
                                        quickCell = downCell
                                        quickTime = now
                                        quickOpens = !wasFlagged
                                    }
                                }
                            } else {
                                lastTapCell = -1
                                hiddenTapCell = downCell
                                hiddenTapTime = now
                                val tapActs = controls.scheme == ControlScheme.TAP_SWIPE ||
                                    controls.scheme == ControlScheme.TAP_LONG
                                if (tapActs) currentOnAction(downCell, controls.primary)
                            }
                        }
                    }

                    pressedCell = -1
                    pendingAction = null
                    dragOffset = Offset.Zero
                }
            }
    ) {
        val tick = session.version
        val board = session.board
        val cell = session.cellPx
        if (cell <= 0f || tick < 0) return@Canvas

        // 操作中・スナップ位置へ移る途中は端数の位置になる（session が毎フレーム更新する）
        val ox = -session.scrollX * cell
        val oy = -session.scrollY * cell
        val c0 = floor(-ox / cell).toInt().coerceAtLeast(0)
        val c1 = ceil((size.width - ox) / cell).toInt().coerceAtMost(board.cols)
        val r0 = floor(-oy / cell).toInt().coerceAtLeast(0)
        val r1 = ceil((size.height - oy) / cell).toInt().coerceAtMost(board.rows)

        val gap = max(1f, cell * 0.045f)
        val corner = CornerRadius(cell * 0.14f, cell * 0.14f)
        val tileSize = Size(cell - gap, cell - gap)
        val lost = board.phase == Phase.LOST
        val mineRadius = cell * 0.17f

        paint.textSize = cell * 0.54f
        val baseline = -(paint.ascent() + paint.descent()) / 2f
        val inkArgb = mono.ink.toArgb()

        for (r in r0 until r1) {
            for (c in c0 until c1) {
                val i = board.indexOf(c, r)
                val topLeft = Offset(ox + c * cell + gap / 2f, oy + r * cell + gap / 2f)
                val center = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell)
                when {
                    board.isOpen(i) -> {
                        val exploded = i == board.explodedIndex
                        drawRoundRect(
                            color = if (exploded) mono.accent else mono.open,
                            topLeft = topLeft,
                            size = tileSize,
                            cornerRadius = corner,
                        )
                        if (board.isMine(i)) {
                            drawMine(center, mineRadius, if (exploded) mono.onAccent else mono.ink)
                        } else {
                            val n = board.adjacentMines(i)
                            if (n > 0) {
                                paint.color = inkArgb
                                paint.alpha = numberAlpha(n)
                                drawIntoCanvas {
                                    it.nativeCanvas.drawText(DIGITS[n], center.x, center.y + baseline, paint)
                                }
                            }
                        }
                    }

                    // 負けたときは、旗を立てていなかった爆弾を見せる
                    lost && board.isMine(i) && !board.isFlagged(i) -> {
                        drawRoundRect(color = mono.open, topLeft = topLeft, size = tileSize, cornerRadius = corner)
                        drawMine(center, mineRadius, mono.ink)
                    }

                    // 押しているマスは最後に（ずらして）描く
                    i == pressedCell -> Unit

                    else -> {
                        drawRoundRect(color = mono.tile, topLeft = topLeft, size = tileSize, cornerRadius = corner)
                        if (board.isFlagged(i)) {
                            drawFlag(center, cell, mono.onTile)
                            if (lost && !board.isMine(i)) drawCross(center, cell, mono.accent)
                        }
                    }
                }
            }
        }

        // 押しているマス：指の動きに合わせて少しずらし、これから行う操作を予告する
        val pressed = pressedCell
        if (pressed >= 0 && pressed < board.size && !board.isOpen(pressed)) {
            val c = board.colOf(pressed)
            val r = board.rowOf(pressed)
            val baseTopLeft = Offset(ox + c * cell + gap / 2f, oy + r * cell + gap / 2f)
            val shift = dragOffset
            val pending = pendingAction
            drawRoundRect(color = mono.line, topLeft = baseTopLeft, size = tileSize, cornerRadius = corner)
            drawRoundRect(
                color = mono.tilePressed,
                topLeft = baseTopLeft + shift,
                size = tileSize,
                cornerRadius = corner,
                alpha = if (pending == CellAction.OPEN) 0.45f else 1f,
            )
            val flagged = board.isFlagged(pressed)
            val center = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell) + shift
            if (pending == CellAction.FLAG) {
                // 旗を立てる予告は濃く、外す予告は薄く
                drawFlag(center, cell, mono.onTile, alpha = if (flagged) 0.3f else 1f)
            } else if (flagged) {
                drawFlag(center, cell, mono.onTile)
            }
        }

        // お助けで開けたマスなどの強調表示
        val highlight = session.highlight
        if (highlight >= 0 && highlight < board.size) {
            val c = board.colOf(highlight)
            val r = board.rowOf(highlight)
            val ring = max(2f, cell * 0.09f)
            drawRoundRect(
                color = mono.ink,
                topLeft = Offset(ox + c * cell + gap / 2f + ring / 2f, oy + r * cell + gap / 2f + ring / 2f),
                size = Size(cell - gap - ring, cell - gap - ring),
                cornerRadius = corner,
                style = Stroke(width = ring),
            )
        }
    }
}

/** 数字は 1 → 2 → 3 以上 の順に濃くする（色は使わず濃淡で危険度を表す） */
private fun numberAlpha(n: Int): Int = when (n) {
    1 -> 150
    2 -> 205
    else -> 255
}

/** 指の移動量から、スワイプによる操作を求める。スワイプとみなせなければ null。 */
private fun swipeAction(controls: Controls, drag: Offset, threshold: Float): CellAction? =
    when (controls.scheme) {
        // 向き（上か下か・左か右か）は問わず、縦横どちらの軸に払ったかだけで決める
        ControlScheme.SWIPE_AXIS ->
            when {
                abs(drag.y) >= threshold && abs(drag.y) > abs(drag.x) -> controls.primary
                abs(drag.x) >= threshold && abs(drag.x) > abs(drag.y) -> controls.secondary
                else -> null
            }

        ControlScheme.TAP_SWIPE -> if (drag.getDistance() >= threshold) controls.secondary else null
        ControlScheme.TAP_LONG, ControlScheme.TAP_DOUBLE -> null
    }

/** 押しているマスをずらして見せる量（方式ごとに動ける向きを制限する） */
private fun constrainDrag(scheme: ControlScheme, drag: Offset, limit: Float): Offset =
    when (scheme) {
        // 大きく動いている軸の方向にだけずらす
        ControlScheme.SWIPE_AXIS ->
            if (abs(drag.y) > abs(drag.x)) {
                Offset(0f, drag.y.coerceIn(-limit, limit))
            } else {
                Offset(drag.x.coerceIn(-limit, limit), 0f)
            }
        ControlScheme.TAP_SWIPE -> {
            val distance = drag.getDistance()
            if (distance <= limit || distance == 0f) drag else drag * (limit / distance)
        }

        ControlScheme.TAP_LONG, ControlScheme.TAP_DOUBLE -> Offset.Zero
    }
