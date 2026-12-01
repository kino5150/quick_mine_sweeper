package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bamboo_shoot_apps.easy_mine_sweeper.GameViewModel
import com.bamboo_shoot_apps.easy_mine_sweeper.game.CellAction
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ControlScheme
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Outcome
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Phase
import com.bamboo_shoot_apps.easy_mine_sweeper.game.formatTime
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme.LocalMono
import kotlinx.coroutines.delay

private val PanelButtonHeight = 48.dp
private val PanelGap = 8.dp
/** 下段の縮小図とボタン列のあいだの間隔（画面を半分ずつに分ける） */
private val PanelSplitGap = 12.dp

/**
 * ゲーム画面。上から
 * 1. 残り爆弾数・経過時間（とベストタイム）、右端に設定ボタン
 * 2. メイン盤面（拡大図）
 * 3. 盤面縮小図 と お助け／切り替え／やり直しボタン
 */
@Composable
fun GameScreen(vm: GameViewModel) {
    val mono = LocalMono.current
    val session = vm.session
    val settings = vm.settings
    val haptics = LocalHapticFeedback.current
    val phase = session.phase
    val finished = phase == Phase.WON || phase == Phase.LOST

    // プレイ中だけタイマーを進める
    LaunchedEffect(phase) {
        if (phase == Phase.PLAYING) {
            vm.resumeClock()
            while (true) {
                vm.tick()
                delay(33L)
            }
        }
    }

    // お助けの強調表示はしばらくしたら消す
    val highlight = session.highlight
    LaunchedEffect(highlight) {
        if (highlight >= 0) {
            delay(1500L)
            session.highlight = -1
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(mono.background)
            .safeDrawingPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        StatusBar(vm)

        Spacer(Modifier.height(8.dp))

        // メイン盤面。残った領域の中央に (N + 0.6) × (M + 0.6) マスの枠を置く
        MainBoard(
            session = session,
            controls = settings.controls,
            chordGesture = settings.chordGesture,
            timing = settings.timing,
            enabled = !finished,
            onAction = { index, action ->
                val outcome = vm.onCellAction(index, action)
                val buzz = outcome == Outcome.FLAGGED || outcome == Outcome.UNFLAGGED ||
                    outcome == Outcome.EXPLODED
                if (settings.haptics && buzz) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (finished) {
                ResultBanner(
                    vm = vm,
                    won = phase == Phase.WON,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(PanelButtonHeight * 3 + PanelGap * 2),
        ) {
            // 標準は「左に縮小図・右にボタン」。設定で左右を入れ替えられる。
            // 縮小図とボタン列は幅を半分ずつ分け合う。縮小図はその半分の枠に収まる大きさで描くので、
            // 枠より横長の盤面は横幅に合わせて小さくなり、上下の中央に置かれる。
            if (settings.swapLayout) {
                PanelButtons(vm, finished, Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(PanelSplitGap))
                MiniMap(session, alignEnd = true, modifier = Modifier.weight(1f).fillMaxHeight())
            } else {
                MiniMap(session, alignEnd = false, modifier = Modifier.weight(1f).fillMaxHeight())
                Spacer(Modifier.width(PanelSplitGap))
                PanelButtons(vm, finished, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** 残り爆弾数と経過時間（どちらも左寄せ）、右端に設定ボタン */
@Composable
private fun StatusBar(vm: GameViewModel) {
    val mono = LocalMono.current
    val session = vm.session
    val tick = session.version
    val remaining = if (tick >= 0) session.board.remainingMines else 0
    val difficulty = vm.difficulty

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 盤面の広さの表示で幅が変わって時間の位置がずれないよう、最小幅を取る
        Column(modifier = Modifier.widthIn(min = 112.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.MINE, mono.ink, Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = remaining.toString().padStart(3, '0'),
                    color = if (remaining < 0) mono.accent else mono.ink,
                    fontSize = 30.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            // 「サイズ：N×M」と「爆弾アイコン X」のあいだは 15dp 空ける
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "サイズ ${difficulty.cols}×${difficulty.rows}",
                    color = mono.inkSoft,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
                Spacer(Modifier.width(15.dp))
                GlyphIcon(Glyph.MINE, mono.inkSoft, Modifier.size(12.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "${session.board.mineCount}",
                    color = mono.inkSoft,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlyphIcon(Glyph.CLOCK, mono.ink, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = formatTime(vm.elapsedMs),
                    color = mono.ink,
                    fontSize = 30.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
            // ベストタイムは時計アイコンと左端をそろえる
            Text(
                text = if (vm.bestMs > 0L) "BEST ${formatTime(vm.bestMs)}" else "BEST -:--.-",
                color = mono.inkSoft,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
            )
        }
        // 設定（アイコンのみ）
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = { vm.openSettings() })
                .semantics { contentDescription = "設定" },
            contentAlignment = Alignment.Center,
        ) {
            GlyphIcon(Glyph.SETTINGS, mono.ink, Modifier.size(24.dp))
        }
    }
}

/** お助け・切り替え・やり直しの 3 段ボタン */
@Composable
private fun PanelButtons(vm: GameViewModel, finished: Boolean, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PanelGap)) {
        PanelButton(
            glyph = Glyph.HELP,
            label = "お助け",
            badge = "×${vm.hintsLeft}",
            enabled = !finished && vm.hintsLeft > 0,
            onClick = { vm.useHint() },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        ControlsToggleButton(
            controls = vm.settings.controls,
            onClick = {
                if (!vm.toggleReversed()) {
                    Toast.makeText(context, "この操作方法は切り替えできません", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        RestartButton(
            emphasized = finished,
            onLongClick = {
                if (vm.settings.haptics) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                vm.newGame()
            },
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
    }
}

private val PanelShape = RoundedCornerShape(10.dp)
private val MappingIconSize = 20.dp

/**
 * 「割り当てを逆にする」の切り替えボタン。いまの割り当てを
 * 「操作のアイコン › 結果のアイコン」で表示する（上の行が タップ・縦スワイプ 側）。
 * タップとロングタップの方式だけは 1 行で「タップ 短い押し → 長押し」の結果を並べる。
 * タップとダブルタップの方式は割り当てを逆にできないので、いまの割り当てを見せるだけ
 * （押すと、切り替えられないことをトーストで知らせる）。
 */
@Composable
private fun ControlsToggleButton(controls: Controls, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val mono = LocalMono.current
    val current = "いまは 開ける：${controls.openGesture}、旗：${controls.flagGesture}"
    val description = if (controls.canReverse) "割り当てを切り替える。$current" else "割り当て（切り替えできません）。$current"
    Column(
        modifier = modifier
            .clip(PanelShape)
            .background(mono.surface)
            .border(1.dp, mono.line, PanelShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val primary = resultGlyph(controls.primary)
        val secondary = resultGlyph(controls.secondary)
        when (controls.scheme) {
            ControlScheme.SWIPE_AXIS -> {
                MappingRow(Glyph.ARROWS_V, "›", primary)
                MappingRow(Glyph.ARROWS_H, "›", secondary)
            }
            ControlScheme.TAP_SWIPE -> {
                MappingRow(Glyph.TAP, "›", primary)
                MappingRow(Glyph.SWIPE, "›", secondary)
            }
            ControlScheme.TAP_DOUBLE -> {
                MappingRow(Glyph.TAP, "›", primary)
                MappingRow(Glyph.DOUBLE_TAP, "›", secondary)
            }
            ControlScheme.TAP_LONG -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GlyphIcon(Glyph.TAP, mono.ink, Modifier.size(MappingIconSize))
                    Spacer(Modifier.width(8.dp))
                    MappingRow(primary, "→", secondary)
                }
            }
        }
    }
}

private fun resultGlyph(action: CellAction): Glyph =
    if (action == CellAction.FLAG) Glyph.FLAG else Glyph.CELL

@Composable
private fun MappingRow(left: Glyph, separator: String, right: Glyph) {
    val mono = LocalMono.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        GlyphIcon(left, mono.ink, Modifier.size(MappingIconSize))
        Text(
            text = separator,
            color = mono.inkSoft,
            fontSize = 14.sp,
            lineHeight = 14.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        GlyphIcon(right, mono.ink, Modifier.size(MappingIconSize))
    }
}

/** やり直し：長押しで新しい盤面。タップでは「長押しでやり直し」とトーストで知らせる。 */
@Composable
private fun RestartButton(emphasized: Boolean, onLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val mono = LocalMono.current
    val context = LocalContext.current
    val container = if (emphasized) mono.ink else mono.surface
    val content = if (emphasized) mono.background else mono.ink
    Row(
        modifier = modifier
            .clip(PanelShape)
            .background(container)
            .border(1.dp, if (emphasized) mono.ink else mono.line, PanelShape)
            .combinedClickable(
                role = Role.Button,
                onLongClickLabel = "やり直し",
                onLongClick = onLongClick,
                // 振動は設定に合わせて onLongClick 側で鳴らす
                hapticFeedbackEnabled = false,
                onClick = {
                    Toast.makeText(context, "長押しでやり直し", Toast.LENGTH_SHORT).show()
                },
            )
            .padding(horizontal = 12.dp),
        // アイコンとラベルをまとめてボタンの中央にそろえる
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.RESTART, content, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = "やり直し",
            color = content,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** クリア／失敗の結果表示。盤面を見返せるよう、メイン盤面の下端に小さく出す。 */
@Composable
private fun ResultBanner(vm: GameViewModel, won: Boolean, modifier: Modifier = Modifier) {
    val mono = LocalMono.current
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(mono.ink)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (won) "CLEAR  ${formatTime(vm.elapsedMs)}" else "FAILED  ${formatTime(vm.elapsedMs)}",
                color = mono.background,
                fontSize = 20.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            val detail = when {
                !won -> "爆弾を踏んでしまいました"
                vm.newRecord -> "ベストタイム更新！"
                vm.bestMs > 0L -> "ベスト ${formatTime(vm.bestMs)}"
                else -> "クリアしました"
            }
            Text(
                text = detail,
                color = mono.background.copy(alpha = 0.75f),
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
        Spacer(Modifier.width(10.dp))
        PillButton(label = "もう一度", onClick = { vm.newGame() })
    }
}
