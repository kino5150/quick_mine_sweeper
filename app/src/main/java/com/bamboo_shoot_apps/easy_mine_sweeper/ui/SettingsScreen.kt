package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bamboo_shoot_apps.easy_mine_sweeper.GameViewModel
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Difficulty
import com.bamboo_shoot_apps.easy_mine_sweeper.game.formatTime
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme.LocalMono

/** 設定画面：操作方法・効果音・レイアウト・難易度 */
@Composable
fun SettingsScreen(vm: GameViewModel) {
    val mono = LocalMono.current
    val settings = vm.settings
    val difficulty = settings.difficulty

    BackHandler { vm.closeSettings() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(mono.background)
            .safeDrawingPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "設定",
                color = mono.ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
            )
            PillButton(label = "閉じる", onClick = { vm.closeSettings() }, filled = true)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            // ---- 難易度 ----
            SectionTitle("難易度")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PresetButton("かんたん", Difficulty.EASY, difficulty, vm)
                PresetButton("ふつう", Difficulty.NORMAL, difficulty, vm)
                PresetButton("むずかしい", Difficulty.HARD, difficulty, vm)
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(mono.surface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                IntSlider(
                    label = "盤面の横マス数",
                    value = difficulty.cols,
                    min = Difficulty.MIN_COLS,
                    max = Difficulty.MAX_COLS,
                    display = "${difficulty.cols}",
                    onChange = { vm.updateSettings(settings.copy(difficulty = difficulty.copy(cols = it))) },
                )
                IntSlider(
                    label = "盤面の縦マス数",
                    value = difficulty.rows,
                    min = Difficulty.MIN_ROWS,
                    max = Difficulty.MAX_ROWS,
                    display = "${difficulty.rows}",
                    onChange = { vm.updateSettings(settings.copy(difficulty = difficulty.copy(rows = it))) },
                )
                IntSlider(
                    label = "爆弾の割合",
                    value = difficulty.minePercent,
                    min = Difficulty.MIN_PERCENT,
                    max = Difficulty.MAX_PERCENT,
                    display = "${difficulty.minePercent}%（${difficulty.mineCount}個）",
                    onChange = { vm.updateSettings(settings.copy(difficulty = difficulty.copy(minePercent = it))) },
                )
                IntSlider(
                    label = "お助けの回数（1ゲームあたり）",
                    value = difficulty.hints,
                    min = 0,
                    max = Difficulty.MAX_HINTS,
                    display = "${difficulty.hints}回",
                    onChange = { vm.updateSettings(settings.copy(difficulty = difficulty.copy(hints = it))) },
                )
            }
            val best = vm.bestTimeFor(difficulty)
            Text(
                text = "この難易度のベストタイム：" + (if (best > 0L) formatTime(best) else "記録なし"),
                color = mono.inkSoft,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (difficulty != vm.difficulty) {
                Text(
                    text = "難易度を変更しました。設定を閉じると新しいゲームが始まります。",
                    color = mono.ink,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            // ---- 操作方法 ----
            SectionTitle("操作方法")
            ControlPicker(
                scheme = settings.controls.scheme,
                reversed = settings.controls.reversed,
                onSchemeChange = { vm.updateSettings(settings.copy(controls = Controls(it, settings.controls.reversed))) },
                onReversedChange = { vm.updateSettings(settings.copy(controls = settings.controls.copy(reversed = it))) },
                timing = settings.timing,
                onTimingChange = { vm.updateSettings(settings.copy(timing = it)) },
            )
            Text(
                text = "数字を使った確定（下の「数字を使った確定」で設定）、盤面のスクロール（開いたマスをドラッグ、または2本指でドラッグ）、拡大・縮小（2本指でつまむ／広げる）は、どの操作方法でも使えます。",
                color = mono.inkSoft,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 8.dp),
            )

            // ---- 数字を使った確定 ----
            // 開いている数字マスへの動きを選ぶ。選ばれている動きのカードが開いて、2 つの動きの ON/OFF が出る
            SectionTitle("数字を使った確定")
            ChordGesturePicker(
                gesture = settings.chordGesture,
                chordOpen = settings.chordOpen,
                chordFlag = settings.chordFlag,
                onGestureChange = { vm.updateSettings(settings.copy(chordGesture = it)) },
                onChordOpenChange = { vm.updateSettings(settings.copy(chordOpen = it)) },
                onChordFlagChange = { vm.updateSettings(settings.copy(chordFlag = it)) },
                timing = settings.timing,
                onTimingChange = { vm.updateSettings(settings.copy(timing = it)) },
            )

            // ---- 効果音・表示 ----
            SectionTitle("効果音・表示")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(mono.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                ToggleRow(
                    title = "効果音",
                    checked = settings.sound,
                    onCheckedChange = { vm.updateSettings(settings.copy(sound = it)) },
                )
                ToggleRow(
                    title = "振動",
                    description = "旗を立てたとき・爆発したときに振動する",
                    checked = settings.haptics,
                    onCheckedChange = { vm.updateSettings(settings.copy(haptics = it)) },
                )
                ToggleRow(
                    title = "ボタンを左側に置く",
                    description = "下段の縮小図とボタンの左右を入れ替える",
                    checked = settings.swapLayout,
                    onCheckedChange = { vm.updateSettings(settings.copy(swapLayout = it)) },
                )
            }

            // ---- その他 ----
            SectionTitle("その他")
            PillButton(label = "チュートリアルをもう一度見る", onClick = { vm.openTutorial() })
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun PresetButton(label: String, preset: Difficulty, current: Difficulty, vm: GameViewModel) {
    // プリセットは盤面の広さと爆弾の割合だけを切り替える（お助け回数はそのまま）
    val selected = current.cols == preset.cols && current.rows == preset.rows &&
        current.minePercent == preset.minePercent
    PillButton(
        label = label,
        filled = selected,
        onClick = {
            vm.updateSettings(
                vm.settings.copy(
                    difficulty = current.copy(
                        cols = preset.cols,
                        rows = preset.rows,
                        minePercent = preset.minePercent,
                    )
                )
            )
        },
    )
}
