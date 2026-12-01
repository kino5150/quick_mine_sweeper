package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bamboo_shoot_apps.easy_mine_sweeper.GameViewModel
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Board
import com.bamboo_shoot_apps.easy_mine_sweeper.game.CellAction
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ChordGesture
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ControlScheme
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.GestureTiming
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Outcome
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Phase
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Viewport
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme.LocalMono
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min

private const val PAGE_COUNT = 4

/** 練習用の盤面（6×5、爆弾 3 個）。左上を開けた状態から始まる。 */
private val PRACTICE_LAYOUT = listOf(
    "......",
    "......",
    "..*...",
    "....*.",
    "*.....",
)

private fun practiceBoard(): Board = Board.fromLayout(PRACTICE_LAYOUT, listOf(0))

/** 練習用の盤面の枠の縦横比：(6 + 0.6) : (5 + 0.6) マス */
private val PRACTICE_ASPECT =
    (PRACTICE_LAYOUT[0].length + Viewport.EXTRA) / (PRACTICE_LAYOUT.size + Viewport.EXTRA)

/** チュートリアルで選んでいる「数字を使った確定」の設定（行う動きと、2 つの動きの ON/OFF） */
private data class ChordChoice(val gesture: ChordGesture, val open: Boolean, val flag: Boolean)

/**
 * 数字を使った確定の練習で、次に操作してほしい数字マス（枠で示す）。
 * まず (1,1) の「1」で旗を立て、次に (1,2) の「1」で残りを開ける。
 * その動きが OFF になっているあいだは、枠を出さない（数字を操作しても何も起きないため）。
 */
private fun lessonTarget(board: Board, chord: ChordChoice): Int {
    val mine = board.indexOf(2, 2)
    val safe = board.indexOf(2, 3)
    return when {
        board.isFinished -> -1
        !board.isFlagged(mine) -> if (chord.flag) board.indexOf(1, 1) else -1
        !board.isOpen(safe) -> if (chord.open) board.indexOf(1, 2) else -1
        else -> -1
    }
}

/**
 * 数字を使った確定の練習で、盤面の下に出す最初の案内。
 * 枠で囲む数字マスがあればその操作を、動きが OFF で枠がないときは代わりにすることを伝える。
 */
private fun lessonIntro(board: Board, chord: ChordChoice): String {
    val gesture = chord.gesture.label
    return when {
        lessonTarget(board, chord) >= 0 -> "枠で囲んだ「1」を${gesture}してみましょう。"
        board.isFinished -> "「リセット」でもう一度試せます。"
        !chord.open && !chord.flag -> "スイッチが 2 つとも OFF のときは、数字を${gesture}しても何も起きません。"
        !board.isFlagged(board.indexOf(2, 2)) -> "「確定した旗を立てる」が OFF のときは、爆弾のマスに自分で旗を立てます。"
        !board.isOpen(board.indexOf(2, 3)) -> "「確定した安全マスを開ける」が OFF のときは、残りのマスを自分で開けます。"
        else -> "「リセット」でもう一度試せます。"
    }
}

/**
 * 起動直後のチュートリアル。
 * 1. ルール  2. 操作方法の選択（＋練習）  3. 数字を使った確定（動きの選択＋練習）  4. 画面の見方
 */
@Composable
fun TutorialScreen(vm: GameViewModel) {
    val mono = LocalMono.current
    val isReplay = vm.tutorialDone

    var page by remember { mutableIntStateOf(0) }
    // 初回は未選択の状態から、ユーザー自身に選んでもらう
    var scheme by remember { mutableStateOf(if (isReplay) vm.settings.controls.scheme else null) }
    var reversed by remember { mutableStateOf(vm.settings.controls.reversed) }
    // 数字を使った確定は、いまの設定（初回は標準のダブルタップ・2 つの動きとも ON）が選ばれた状態から始める
    var chord by remember {
        mutableStateOf(ChordChoice(vm.settings.chordGesture, vm.settings.chordOpen, vm.settings.chordFlag))
    }
    // ロングタップの判定時間・ダブルタップのタップ間隔（2・3 ページ目のスライダーで変えられる）
    var timing by remember { mutableStateOf(vm.settings.timing) }
    val chosenScheme = scheme

    BackHandler(enabled = page > 0 || isReplay) {
        if (page > 0) page-- else vm.dismissTutorial()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(mono.background)
            .safeDrawingPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            when (page) {
                0 -> RulesPage()
                1 -> ControlsPage(
                    scheme = chosenScheme,
                    reversed = reversed,
                    onSchemeChange = { scheme = it },
                    onReversedChange = { reversed = it },
                    chord = chord,
                    timing = timing,
                    onTimingChange = { timing = it },
                    vm = vm,
                )
                2 -> ChordPage(
                    controls = Controls(chosenScheme ?: ControlScheme.TAP_SWIPE, reversed),
                    chord = chord,
                    onChordChange = { chord = it },
                    timing = timing,
                    onTimingChange = { timing = it },
                    vm = vm,
                )
                else -> LayoutPage()
            }
        }

        // ページ送り
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (page > 0) {
                PillButton(label = "戻る", onClick = { page-- })
            } else if (isReplay) {
                PillButton(label = "閉じる", onClick = { vm.dismissTutorial() })
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0 until PAGE_COUNT) {
                    Box(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(if (i == page) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (i == page) mono.ink else mono.line)
                    )
                }
            }
            if (page < PAGE_COUNT - 1) {
                PillButton(
                    label = "次へ",
                    filled = true,
                    // 操作方法を選ぶまでは先へ進めない
                    enabled = page != 1 || chosenScheme != null,
                    onClick = { page++ },
                )
            } else {
                PillButton(
                    label = "はじめる",
                    filled = true,
                    onClick = {
                        vm.finishTutorial(
                            controls = Controls(chosenScheme ?: ControlScheme.TAP_SWIPE, reversed),
                            chordGesture = chord.gesture,
                            chordOpen = chord.open,
                            chordFlag = chord.flag,
                            timing = timing,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun PageTitle(step: String, title: String) {
    val mono = LocalMono.current
    Text(
        text = step,
        color = mono.inkSoft,
        fontSize = 12.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        letterSpacing = 2.sp,
    )
    Text(
        text = title,
        color = mono.ink,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        lineHeight = 34.sp,
        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
    )
}

@Composable
private fun Paragraph(text: String) {
    val mono = LocalMono.current
    Text(
        text = text,
        color = mono.ink,
        fontSize = 15.sp,
        lineHeight = 23.sp,
        modifier = Modifier.padding(bottom = 10.dp),
    )
}

/** アイコン付きの説明行 */
@Composable
private fun GlyphLine(glyph: Glyph, title: String, text: String) {
    val mono = LocalMono.current
    Row(modifier = Modifier.padding(vertical = 8.dp)) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(mono.tile),
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(glyph, mono.onTile, Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = mono.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(text = text, color = mono.inkSoft, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

// ---- 1. ルール ----

@Composable
private fun RulesPage() {
    PageTitle(step = "1 / 4", title = "マインスイーパーのルール")
    Paragraph("爆弾を避けながら、安全なマスをすべて開けるまでの速さを競います。")
    GlyphLine(
        glyph = Glyph.MINE,
        title = "数字は、まわりの爆弾の数",
        text = "開いたマスの数字は、その周囲8マスにある爆弾の数です。数字を手がかりに爆弾の場所を見つけます。",
    )
    GlyphLine(
        glyph = Glyph.FLAG,
        title = "爆弾には旗、安全なマスは開ける",
        text = "爆弾以外のマスをすべて開けるとクリア。爆弾を開けてしまうと失敗です。",
    )
    GlyphLine(
        glyph = Glyph.CLOCK,
        title = "最初の1手でタイマースタート",
        text = "最初に開けるマスは必ず安全です。開けた瞬間から計測が始まり、難易度ごとにベストタイムが残ります。",
    )
    Spacer(Modifier.height(8.dp))
    RevealedExample()
}

/** 1ページ目の例で、矢印で指す爆弾のマス（左下の爆弾） */
private const val EXAMPLE_MINE_COL = 0
private const val EXAMPLE_MINE_ROW = 4

/**
 * 1ページ目の例で、矢印で指す数字「1」のマス。周囲 8 マスがすべて盤面の中にあり、
 * 爆弾はすぐ下の (2,2) の 1 つだけ。真上のマス (2,0) は何も書かれていないので、矢印を通せる。
 */
private const val EXAMPLE_ONE_COL = 2
private const val EXAMPLE_ONE_ROW = 1

/**
 * 練習用の盤面（2・3ページ目と同じ）をすべて開いた状態で見せる静止画。
 * 数字「1」のマスの 1 つを盤面の上から矢印で指して「このマスの周囲に爆弾が1つある」と添え、
 * 爆弾のマスの 1 つを盤面の下から矢印で指して「このマスを空けるとゲームオーバー」と添える。
 * マスの見た目はメイン盤面（BoardCanvas）にそろえる。操作は受け付けない。
 */
@Composable
private fun RevealedExample() {
    val mono = LocalMono.current
    val board = remember { practiceBoard() }
    val paint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }
    val shape = RoundedCornerShape(6.dp)
    val boxCols = board.cols + Viewport.EXTRA
    // 矢印の x 位置：枠の左右には 0.3 マスずつの余白がある
    val arrowCenterFraction = (Viewport.EXTRA / 2f + EXAMPLE_MINE_COL + 0.5f) / boxCols
    val oneArrowCenterFraction = (Viewport.EXTRA / 2f + EXAMPLE_ONE_COL + 0.5f) / boxCols

    Column(modifier = Modifier.padding(bottom = 14.dp)) {
        Text(
            text = "このマスの周囲に爆弾が1つある",
            color = mono.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        // 盤面の上から、数字「1」のマスへ向かう下向きの矢印の、盤面の外に出ている部分（続きは盤面の中に描く）
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(12.dp),
        ) {
            val x = size.width * oneArrowCenterFraction
            drawLine(
                color = mono.ink,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(PRACTICE_ASPECT)
                .clip(shape)
                .border(1.dp, mono.line, shape),
        ) {
            val cell = size.width / boxCols
            val ox = cell * Viewport.EXTRA / 2f
            val oy = (size.height - cell * board.rows) / 2f
            val gap = maxOf(1f, cell * 0.045f)
            val corner = CornerRadius(cell * 0.14f, cell * 0.14f)
            val tileSize = Size(cell - gap, cell - gap)
            paint.textSize = cell * 0.54f
            val baseline = -(paint.ascent() + paint.descent()) / 2f
            val inkArgb = mono.ink.toArgb()

            for (r in 0 until board.rows) {
                for (c in 0 until board.cols) {
                    val i = board.indexOf(c, r)
                    val topLeft = Offset(ox + c * cell + gap / 2f, oy + r * cell + gap / 2f)
                    val center = Offset(ox + (c + 0.5f) * cell, oy + (r + 0.5f) * cell)
                    drawRoundRect(color = mono.open, topLeft = topLeft, size = tileSize, cornerRadius = corner)
                    if (board.isMine(i)) {
                        drawMine(center, cell * 0.17f, mono.ink)
                    } else {
                        val n = board.adjacentMines(i)
                        if (n > 0) {
                            paint.color = inkArgb
                            paint.alpha = when (n) {
                                1 -> 150
                                2 -> 205
                                else -> 255
                            }
                            drawIntoCanvas {
                                it.nativeCanvas.drawText(n.toString(), center.x, center.y + baseline, paint)
                            }
                        }
                    }
                }
            }

            // 矢印で指すマスを枠で囲む
            val ring = maxOf(2f, cell * 0.09f)
            drawRoundRect(
                color = mono.ink,
                topLeft = Offset(
                    ox + EXAMPLE_MINE_COL * cell + gap / 2f + ring / 2f,
                    oy + EXAMPLE_MINE_ROW * cell + gap / 2f + ring / 2f,
                ),
                size = Size(cell - gap - ring, cell - gap - ring),
                cornerRadius = corner,
                style = Stroke(width = ring),
            )
            drawRoundRect(
                color = mono.ink,
                topLeft = Offset(
                    ox + EXAMPLE_ONE_COL * cell + gap / 2f + ring / 2f,
                    oy + EXAMPLE_ONE_ROW * cell + gap / 2f + ring / 2f,
                ),
                size = Size(cell - gap - ring, cell - gap - ring),
                cornerRadius = corner,
                style = Stroke(width = ring),
            )

            // 盤面の上から続く下向きの矢印。何も書かれていないマスの上を通って、数字「1」のマスの枠の手前で止まる
            val arrowX = ox + (EXAMPLE_ONE_COL + 0.5f) * cell
            val head = 8.dp.toPx()
            val tipY = oy + EXAMPLE_ONE_ROW * cell + gap / 2f - 2.dp.toPx()
            drawLine(
                color = mono.ink,
                start = Offset(arrowX, 0f),
                end = Offset(arrowX, tipY - head),
                strokeWidth = 2.dp.toPx(),
            )
            val tip = Path().apply {
                moveTo(arrowX, tipY)
                lineTo(arrowX - head * 0.75f, tipY - head)
                lineTo(arrowX + head * 0.75f, tipY - head)
                close()
            }
            drawPath(path = tip, color = mono.ink)
        }

        // 盤面の下から、指しているマスへ向かう上向きの矢印
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp),
        ) {
            val x = size.width * arrowCenterFraction
            val stroke = 2.dp.toPx()
            val head = 8.dp.toPx()
            val top = 2.dp.toPx()
            drawLine(
                color = mono.ink,
                start = Offset(x, size.height),
                end = Offset(x, top + head),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val tip = Path().apply {
                moveTo(x, top)
                lineTo(x - head * 0.75f, top + head)
                lineTo(x + head * 0.75f, top + head)
                close()
            }
            drawPath(path = tip, color = mono.ink)
        }
        Text(
            text = "このマスを空けるとゲームオーバー",
            color = mono.ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

// ---- 2. 操作方法の選択 ----

@Composable
private fun ControlsPage(
    scheme: ControlScheme?,
    reversed: Boolean,
    onSchemeChange: (ControlScheme) -> Unit,
    onReversedChange: (Boolean) -> Unit,
    chord: ChordChoice,
    timing: GestureTiming,
    onTimingChange: (GestureTiming) -> Unit,
    vm: GameViewModel,
) {
    val mono = LocalMono.current
    PageTitle(step = "2 / 4", title = "操作方法")
    Paragraph("マスを「開ける」か「旗を立てる」かを、どの動きで仕分けるか選んでください。あとから設定でいつでも変えられます。")
    ControlPicker(
        scheme = scheme,
        reversed = reversed,
        onSchemeChange = onSchemeChange,
        onReversedChange = onReversedChange,
        timing = timing,
        onTimingChange = onTimingChange,
    )
    if (scheme != null) {
        Text(
            text = "ためしてみる",
            color = mono.inkSoft,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.5.sp,
            modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
        )
        PracticeBoard(
            controls = Controls(scheme, reversed),
            chord = chord,
            timing = timing,
            chordLesson = false,
            vm = vm,
        )
    }
}

// ---- 3. 数字を使った確定 ----

@Composable
private fun ChordPage(
    controls: Controls,
    chord: ChordChoice,
    onChordChange: (ChordChoice) -> Unit,
    timing: GestureTiming,
    onTimingChange: (GestureTiming) -> Unit,
    vm: GameViewModel,
) {
    val mono = LocalMono.current
    PageTitle(step = "3 / 4", title = "数字を使った確定")
    Paragraph("開いている数字を使うと、確定しているまわりのマスをまとめて処理できます。タイム短縮の決め手です。")
    GlyphLine(
        glyph = Glyph.FLAG,
        title = "残りが爆弾だけなら、旗を立てる",
        text = "まわりの未開封マスの数が数字と同じなら、残りすべてに旗が立ちます。",
    )
    GlyphLine(
        glyph = Glyph.HELP,
        title = "残りが安全なマスだけなら、すべて開ける",
        text = "まわりの旗の数が数字と同じなら、残りのマスが一度に開きます。",
    )
    Spacer(Modifier.height(8.dp))
    Paragraph("開いている数字に、どの動きをしたときに行うか選んでください。あとから設定でいつでも変えられます。")
    // 設定画面と同じ部品。選ばれているカードの下側が開いて、2 つの動きの ON/OFF が出る
    ChordGesturePicker(
        gesture = chord.gesture,
        chordOpen = chord.open,
        chordFlag = chord.flag,
        onGestureChange = { onChordChange(chord.copy(gesture = it)) },
        onChordOpenChange = { onChordChange(chord.copy(open = it)) },
        onChordFlagChange = { onChordChange(chord.copy(flag = it)) },
        timing = timing,
        onTimingChange = onTimingChange,
    )
    Text(
        text = "ためしてみる",
        color = mono.inkSoft,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        modifier = Modifier.padding(top = 20.dp, bottom = 8.dp),
    )
    PracticeBoard(controls = controls, chord = chord, timing = timing, chordLesson = true, vm = vm)
}

// ---- 4. 画面の見方 ----

@Composable
private fun LayoutPage() {
    PageTitle(step = "4 / 4", title = "画面の見方")
    GlyphLine(
        glyph = Glyph.CLOCK,
        title = "上：残り爆弾数と経過時間",
        text = "爆弾の総数から、立てた旗の数を引いた数が表示されます。経過時間の下には、この難易度のベストタイムが表示されます。",
    )
    GlyphLine(
        glyph = Glyph.SETTINGS,
        title = "右上：設定",
        text = "操作方法、効果音、難易度（盤面の広さ・爆弾の割合・お助け回数）、ボタンの左右を変更できます。",
    )
    GlyphLine(
        glyph = Glyph.MINE,
        title = "中央：メイン盤面",
        text = "爆弾探しはここで行います。開いたマスをドラッグするか、2本指でドラッグするとスクロール、2本指でつまむ／広げると拡大・縮小できます。マスが見切れている側には、盤面の続きがあります。",
    )
    GlyphLine(
        glyph = Glyph.FLAG,
        title = "下：盤面の縮小図",
        text = "盤面全体を縮小したマップです。タップ、ドラッグでメイン盤面を移動できます。",
    )
    GlyphLine(
        glyph = Glyph.HELP,
        title = "お助け",
        text = "1ゲームに決まった回数だけ使えます。開いたマスに接している安全なマスを、どこか1つ開けます。",
    )
    GlyphLine(
        glyph = Glyph.SWAP,
        title = "切り替え",
        text = "タップするたびに「開ける」と「旗を立てる」の操作を入れ替えます。ボタンには、いまの割り当てが表示されます。",
    )
    GlyphLine(
        glyph = Glyph.RESTART,
        title = "やり直し",
        text = "長押しすると、同じ難易度で新しい盤面を始めます。",
    )
}

// ---- 操作方法の見本（ポインタ） ----

/** ポインタが現れる・消えるのにかける時間（ミリ秒） */
private const val DEMO_FADE_MS = 220f

/** ポインタが現れてから、動き始めるまでの間 */
private const val DEMO_LEAD_MS = 260f

/** 動き終えてから、消え始めるまでの間 */
private const val DEMO_TRAIL_MS = 420f

/** 押した・離したの切り替わりにかける時間 */
private const val DEMO_RAMP_MS = 50f

/** 押した瞬間に広がる輪が、消えるまでの時間 */
private const val DEMO_RIPPLE_MS = 320f

/** スワイプ：押している時間の合計、押してから動き始めるまで、動いている時間 */
private const val DEMO_SWIPE_MS = 720f
private const val DEMO_SWIPE_HOLD_MS = 140f
private const val DEMO_SWIPE_MOVE_MS = 420f

/** スワイプで動く距離（マス） */
private const val DEMO_SWIPE_CELLS = 0.9f

/** ポインタの半径（マス） */
private const val DEMO_POINTER_RADIUS = 0.3f

/** 盤面が画面に出てから見本を始めるまで、動きと動きのあいだ、ひと回りしたあとの間（ミリ秒） */
private const val DEMO_START_DELAY_MS = 400L
private const val DEMO_STEP_GAP_MS = 300L
private const val DEMO_LOOP_PAUSE_MS = 900L

/** 盤面の高さのうち、この割合以上が画面に出たら見本を始め、この割合以下まで隠れたらやめる */
private const val DEMO_SHOW_FRACTION = 0.8f
private const val DEMO_HIDE_FRACTION = 0.4f

/**
 * ポインタで見せる動き。時間はどれも、ポインタが現れた瞬間からのミリ秒で扱う。
 * ポインタは「輪だけ」が指を浮かせた状態、「塗りつぶした円」が指で押している状態。
 * 色は、爆弾を踏んだときと同じアクセント色（利用者の指定）。
 *
 * - タップ：1 回点滅（押して、すぐ離す）
 * - ダブルタップ：2 回点滅
 * - ロングタップ：押したまま、しばらく留まる
 * - スワイプ：押したまま動く
 */
private enum class DemoMotion(
    val label: String,
    /** 押している区間（始まり, 終わり, 始まり, 終わり …）。動き始めからのミリ秒 */
    val presses: FloatArray,
    /** 押しているあいだに動く向き（スワイプ以外は 0）。実際の向きは盤面の中央へ向かう側にする */
    val moveX: Float = 0f,
    val moveY: Float = 0f,
) {
    TAP("タップ", floatArrayOf(0f, 170f)),
    DOUBLE_TAP("ダブルタップ", floatArrayOf(0f, 150f, 300f, 450f)),
    LONG_PRESS("ロングタップ", floatArrayOf(0f, 750f)),
    SWIPE("スワイプ", floatArrayOf(0f, DEMO_SWIPE_MS), moveX = 0.7071f, moveY = 0.7071f),
    SWIPE_VERTICAL("縦スワイプ", floatArrayOf(0f, DEMO_SWIPE_MS), moveY = 1f),
    SWIPE_HORIZONTAL("横スワイプ", floatArrayOf(0f, DEMO_SWIPE_MS), moveX = 1f);

    /** ポインタが現れてから消えるまでの時間 */
    val totalMs: Float
        get() = DEMO_FADE_MS + DEMO_LEAD_MS + presses[presses.size - 1] + DEMO_TRAIL_MS + DEMO_FADE_MS

    /** 全体の濃さ（現れる → 消える） */
    fun alphaAt(t: Float): Float = min(t / DEMO_FADE_MS, (totalMs - t) / DEMO_FADE_MS).coerceIn(0f, 1f)

    /** 押している度合い（0 = 離している、1 = 押している） */
    fun pressedAt(t: Float): Float {
        val g = t - DEMO_FADE_MS - DEMO_LEAD_MS
        var pressed = 0f
        var i = 0
        while (i < presses.size) {
            val amount = min((g - presses[i]) / DEMO_RAMP_MS, (presses[i + 1] + DEMO_RAMP_MS - g) / DEMO_RAMP_MS)
            pressed = max(pressed, amount.coerceIn(0f, 1f))
            i += 2
        }
        return pressed
    }

    /** いちばん新しく押した瞬間からの、広がる輪の進み具合（0〜1）。輪が出ていなければ -1 */
    fun rippleAt(t: Float): Float {
        val g = t - DEMO_FADE_MS - DEMO_LEAD_MS
        var ripple = -1f
        var i = 0
        while (i < presses.size) {
            if (g >= presses[i]) ripple = (g - presses[i]) / DEMO_RIPPLE_MS
            i += 2
        }
        return if (ripple <= 1f) ripple else -1f
    }

    /** スワイプで動いた割合（0 = 押した位置、1 = 払い終えた位置）。ゆっくり動き出して、ゆっくり止まる */
    fun travelAt(t: Float): Float {
        val g = t - DEMO_FADE_MS - DEMO_LEAD_MS
        val p = ((g - DEMO_SWIPE_HOLD_MS) / DEMO_SWIPE_MOVE_MS).coerceIn(0f, 1f)
        return p * p * (3f - 2f * p)
    }
}

/**
 * 見本のひとこま：どの動きで、何が起きるか。
 *
 * @param cell ポインタを置くマス。負の値なら、盤面の状態から [demoCell] で選ぶ
 */
private class DemoStep(val motion: DemoMotion, val action: CellAction, val cell: Int = -1) {
    val label: String = motion.label + " → " + if (action == CellAction.OPEN) "開ける" else "旗を立てる"
}

/** 選んだ操作方法の 2 つの動き（タップ・縦スワイプ側 → もう一方の順） */
private fun demoSteps(controls: Controls): List<DemoStep> {
    val (first, second) = when (controls.scheme) {
        ControlScheme.TAP_SWIPE -> DemoMotion.TAP to DemoMotion.SWIPE
        ControlScheme.TAP_LONG -> DemoMotion.TAP to DemoMotion.LONG_PRESS
        ControlScheme.SWIPE_AXIS -> DemoMotion.SWIPE_VERTICAL to DemoMotion.SWIPE_HORIZONTAL
        ControlScheme.TAP_DOUBLE -> DemoMotion.TAP to DemoMotion.DOUBLE_TAP
    }
    return listOf(DemoStep(first, controls.primary), DemoStep(second, controls.secondary))
}

/**
 * 見本でポインタを置くマス。「開ける」は安全なマス、「旗」は爆弾のマスから選ぶ
 * （どちらも未開封で旗のないもの）。最初の状態では、数字から爆弾と分かる (2,2) と、その下の (2,3)。
 * 当てはまるマスが残っていなければ -1。
 */
private fun demoCell(board: Board, action: CellAction): Int {
    val wantMine = action == CellAction.FLAG
    val preferred = if (wantMine) board.indexOf(2, 2) else board.indexOf(2, 3)
    if (board.isHidden(preferred) && board.isMine(preferred) == wantMine) return preferred
    for (i in 0 until board.size) {
        if (board.isHidden(i) && board.isMine(i) == wantMine) return i
    }
    return -1
}

/**
 * 数字を使った確定の練習（3 ページ目）の見本：枠で囲んだ数字マス [target] を、
 * 選んだ動き [gesture]（タップ／ダブルタップ／ロングタップ）で操作する。
 * 最初の「1」では旗が立ち、次の「1」では残りのマスが開く（[lessonTarget] と同じ順）。
 * 枠で囲むマスがなければ、何も見せない。
 */
private fun lessonDemoSteps(board: Board, target: Int, gesture: ChordGesture): List<DemoStep> {
    if (target < 0) return emptyList()
    val action = if (board.isFlagged(board.indexOf(2, 2))) CellAction.OPEN else CellAction.FLAG
    val motion = when (gesture) {
        ChordGesture.TAP -> DemoMotion.TAP
        ChordGesture.DOUBLE_TAP -> DemoMotion.DOUBLE_TAP
        ChordGesture.LONG_TAP -> DemoMotion.LONG_PRESS
    }
    return listOf(DemoStep(motion, action, cell = target))
}

/**
 * 練習用の盤面に重ねる、操作の見本。[steps] の動きを、ポインタで順に繰り返し見せる
 * （2 ページ目は選んだ操作方法の 2 つの動き、3 ページ目は枠で囲んだ数字マスへの、選んだ動き）。
 * いま見せている動きと結果（「タップ → 開ける」など）は、盤面のいちばん上の行に出す。
 * 描くだけでタッチは受け取らないので、盤面はそのまま操作できる。
 *
 * @param steps 見せる動き。中身が変わるたびに（別のリストを渡すたびに）最初の動きから始める
 * @param running false のあいだは何も出さない。true になるたびに最初の動きから始める
 */
@Composable
private fun GestureDemo(session: BoardSession, steps: List<DemoStep>, running: Boolean) {
    val mono = LocalMono.current
    var shown by remember { mutableStateOf<DemoStep?>(null) }
    var shownCell by remember { mutableIntStateOf(-1) }
    // ポインタが現れてからの時間（ミリ秒）。描画の中だけで読むので、毎フレーム変わっても再コンポーズは起きない
    var elapsed by remember { mutableFloatStateOf(0f) }
    val paint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }

    LaunchedEffect(session, steps, running) {
        shown = null
        if (!running || steps.isEmpty()) return@LaunchedEffect
        delay(DEMO_START_DELAY_MS)
        while (true) {
            for (step in steps) {
                val target = if (step.cell >= 0) step.cell else demoCell(session.board, step.action)
                if (target < 0) continue
                elapsed = 0f
                shownCell = target
                shown = step
                val start = withFrameNanos { it }
                while (elapsed < step.motion.totalMs) {
                    elapsed = (withFrameNanos { it } - start) / 1_000_000f
                }
                shown = null
                delay(DEMO_STEP_GAP_MS)
            }
            delay(DEMO_LOOP_PAUSE_MS)
        }
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val step = shown ?: return@Canvas
        val board = session.board
        val cell = session.cellPx
        val index = shownCell
        if (cell <= 0f || index < 0 || index >= board.size) return@Canvas
        val motion = step.motion
        val t = elapsed
        val alpha = motion.alphaAt(t)
        if (alpha <= 0f) return@Canvas

        val ox = -session.scrollX * cell
        val oy = -session.scrollY * cell
        val col = board.colOf(index)
        val row = board.rowOf(index)
        // 払う向きは、盤面の中央へ向かう側にする（端のマスでも盤面の外へ出ない）
        val towardX = if (col + 0.5f < board.cols / 2f) 1f else -1f
        val towardY = if (row + 0.5f < board.rows / 2f) 1f else -1f
        val travel = motion.travelAt(t) * DEMO_SWIPE_CELLS * cell
        val center = Offset(
            ox + (col + 0.5f) * cell + motion.moveX * towardX * travel,
            oy + (row + 0.5f) * cell + motion.moveY * towardY * travel,
        )
        // 色は、爆弾を踏んだマスと同じアクセント色（縁取りは、そのマスの爆弾と同じ色）
        drawDemoPointer(
            center = center,
            cell = cell,
            alpha = alpha,
            pressed = motion.pressedAt(t),
            ripple = motion.rippleAt(t),
            color = mono.accent,
            halo = mono.onAccent,
        )

        // いま見せている動きと、その結果
        paint.textSize = cell * 0.3f
        val labelWidth = paint.measureText(step.label) + cell * 0.5f
        val labelHeight = cell * 0.6f
        val labelCenter = Offset(ox + board.cols * cell / 2f, oy + cell * 0.5f)
        drawRoundRect(
            color = mono.ink,
            topLeft = Offset(labelCenter.x - labelWidth / 2f, labelCenter.y - labelHeight / 2f),
            size = Size(labelWidth, labelHeight),
            cornerRadius = CornerRadius(labelHeight / 2f, labelHeight / 2f),
            alpha = alpha * 0.92f,
        )
        paint.color = mono.background.toArgb()
        paint.alpha = (alpha * 255f).toInt()
        val baseline = -(paint.ascent() + paint.descent()) / 2f
        drawIntoCanvas {
            it.nativeCanvas.drawText(step.label, labelCenter.x, labelCenter.y + baseline, paint)
        }
    }
}

/**
 * 見本のポインタ。押していないときは輪だけ、押しているあいだは少し縮んで塗りつぶした円になる。
 * 押した瞬間には、外へ広がって消える輪を重ねる。
 *
 * @param pressed 押している度合い（0〜1）
 * @param ripple 広がる輪の進み具合（0〜1）。出さないときは負の値
 * @param color ポインタの色
 * @param halo 細い縁取りの色（ポインタの色が沈むマスの上でも、輪郭が見えるようにする）
 */
private fun DrawScope.drawDemoPointer(
    center: Offset,
    cell: Float,
    alpha: Float,
    pressed: Float,
    ripple: Float,
    color: Color,
    halo: Color,
) {
    val line = max(2f, cell * 0.065f)
    val base = cell * DEMO_POINTER_RADIUS
    if (ripple >= 0f) {
        drawDemoRing(center, base * (1f + 0.9f * ripple), line, alpha * (1f - ripple), color, halo)
    }
    val radius = base * (1f - 0.14f * pressed)
    if (pressed > 0f) {
        drawCircle(color = color, radius = radius, center = center, alpha = alpha * pressed)
    }
    drawDemoRing(center, radius, line, alpha * (0.7f + 0.3f * pressed), color, halo)
}

/** ポインタの輪。色の線の内と外に、細い縁取りを付ける */
private fun DrawScope.drawDemoRing(center: Offset, radius: Float, line: Float, alpha: Float, color: Color, halo: Color) {
    drawCircle(color = halo, radius = radius, center = center, alpha = alpha, style = Stroke(width = line * 1.5f))
    drawCircle(color = color, radius = radius, center = center, alpha = alpha, style = Stroke(width = line))
}

// ---- 練習用の盤面 ----

@Composable
private fun PracticeBoard(
    controls: Controls,
    chord: ChordChoice,
    timing: GestureTiming,
    chordLesson: Boolean,
    vm: GameViewModel,
) {
    val mono = LocalMono.current
    val session = remember {
        BoardSession(practiceBoard()).also { if (chordLesson) it.highlight = lessonTarget(it.board, chord) }
    }
    // 盤面の下に出す最初の案内（数字を使った確定の練習では、いまの盤面と設定に合わせる）
    fun intro(): String = if (chordLesson) {
        lessonIntro(session.board, chord)
    } else {
        "開ける：${controls.openGesture} ／ 旗：${controls.flagGesture}"
    }
    var message by remember(controls, chord, chordLesson) { mutableStateOf(intro()) }
    // 2 つの動きの ON/OFF を切り替えたら、枠で囲む数字マスを選び直す
    LaunchedEffect(chord) {
        if (chordLesson) session.highlight = lessonTarget(session.board, chord)
    }

    // 操作の見本（ポインタ）：盤面が画面に出てきたら始め、盤面に触れたらやめる。
    // 操作方法や数字を使った確定の設定を選び直したとき、枠で囲む数字マスが次へ移ったとき、
    // 「リセット」で、もう一度見せる
    val lessonCell = session.highlight
    val steps = if (chordLesson) {
        remember(lessonCell, chord.gesture) { lessonDemoSteps(session.board, lessonCell, chord.gesture) }
    } else {
        remember(controls) { demoSteps(controls) }
    }
    var boardVisible by remember { mutableStateOf(false) }
    var demoDismissed by remember { mutableStateOf(false) }
    LaunchedEffect(controls, chord, lessonCell) { demoDismissed = false }

    val phase = session.phase
    Column {
        // 練習用の盤面（6×5）がちょうど全体表示になる縦横比にする
        MainBoard(
            session = session,
            controls = controls,
            chordGesture = chord.gesture,
            timing = timing,
            enabled = phase == Phase.PLAYING,
            onAction = { index, action ->
                // 数字を使った確定は、このページで選んでいる 2 つの動きの ON/OFF に従う
                val outcome = session.board.perform(index, action, chordOpen = chord.open, chordFlag = chord.flag)
                if (outcome != Outcome.NONE) {
                    session.sync()
                    vm.playActionOutcome(outcome, action, controls.scheme)
                    message = when (outcome) {
                        Outcome.OPENED ->
                            if (action == CellAction.CHORD) "残りの安全なマスをまとめて開けました。" else "開けました。"
                        Outcome.FLAGGED ->
                            if (action == CellAction.CHORD) "残りが爆弾で確定なので、旗が立ちました。" else "旗を立てました。"
                        Outcome.UNFLAGGED -> "旗を外しました。"
                        Outcome.EXPLODED -> "爆弾でした。練習なので「リセット」で何度でも試せます。"
                        Outcome.WON -> "クリア！ この調子です。"
                        Outcome.UNDETERMINED -> "この数字のまわりは、まだ安全も爆弾も確定していません。"
                        Outcome.NONE -> message
                    }
                    if (chordLesson) session.highlight = lessonTarget(session.board, chord)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(PRACTICE_ASPECT)
                .onGloballyPositioned { coordinates ->
                    // スクロールで隠れている部分を除いた、いま画面に出ている高さの割合
                    val height = coordinates.size.height
                    val shown = if (height > 0) coordinates.boundsInWindow().height / height else 0f
                    if (shown >= DEMO_SHOW_FRACTION) {
                        boardVisible = true
                    } else if (shown <= DEMO_HIDE_FRACTION) {
                        boardVisible = false
                    }
                }
                .pointerInput(Unit) {
                    // 盤面に指が触れたことだけを見る（イベントは消費しないので、盤面の操作はそのまま届く）
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            if (event.changes.any { it.pressed }) demoDismissed = true
                        }
                    }
                },
            overlay = {
                GestureDemo(
                    session = session,
                    steps = steps,
                    running = boardVisible && !demoDismissed && phase == Phase.PLAYING,
                )
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = message,
                color = mono.ink,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            PillButton(
                label = "リセット",
                onClick = {
                    session.reset(practiceBoard())
                    message = intro()
                    demoDismissed = false
                    if (chordLesson) session.highlight = lessonTarget(session.board, chord)
                },
            )
        }
    }
}
