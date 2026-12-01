package com.bamboo_shoot_apps.easy_mine_sweeper.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ChordGesture
import com.bamboo_shoot_apps.easy_mine_sweeper.game.ControlScheme
import com.bamboo_shoot_apps.easy_mine_sweeper.game.Controls
import com.bamboo_shoot_apps.easy_mine_sweeper.game.GestureTiming
import com.bamboo_shoot_apps.easy_mine_sweeper.game.formatSeconds
import com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme.LocalMono
import kotlin.math.roundToInt

/**
 * 画面下部のボタン（いまは「お助け」で使用）。
 * アイコン・ラベル・個数（badge）をまとめてボタンの中央にそろえ、ラベルと個数のあいだは 20dp 空ける。
 */
@Composable
fun PanelButton(
    glyph: Glyph,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    badge: String? = null,
    emphasized: Boolean = false,
) {
    val mono = LocalMono.current
    val shape = RoundedCornerShape(10.dp)
    val container = if (emphasized) mono.ink else mono.surface
    val content = (if (emphasized) mono.background else mono.ink).copy(alpha = if (enabled) 1f else 0.35f)
    Row(
        modifier = modifier
            .clip(shape)
            .background(container)
            .border(1.dp, if (emphasized) mono.ink else mono.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(glyph, content, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            color = content,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // 幅が足りないときだけ縮んで省略する（余った幅は取らず、中央そろえを保つ）
            modifier = Modifier.weight(1f, fill = false),
        )
        if (badge != null) {
            Spacer(Modifier.width(20.dp))
            Text(
                text = badge,
                color = content,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

/** 角丸の小さなボタン。filled = true で塗りつぶし（主ボタン）。 */
@Composable
fun PillButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = false,
    enabled: Boolean = true,
) {
    val mono = LocalMono.current
    val shape = RoundedCornerShape(50)
    val alpha = if (enabled) 1f else 0.35f
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (filled) mono.ink.copy(alpha = alpha) else mono.surface)
            .border(1.dp, if (filled) mono.ink.copy(alpha = alpha) else mono.line, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (filled) mono.background else mono.ink.copy(alpha = alpha),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** モノトーンのスイッチ */
@Composable
fun MonoToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mono = LocalMono.current
    val thumbX by animateDpAsState(targetValue = if (checked) 21.dp else 3.dp, label = "toggle")
    Box(
        modifier = modifier
            .size(width = 48.dp, height = 28.dp)
            .clip(CircleShape)
            .background(if (checked) mono.ink else mono.line)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbX, y = 3.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(mono.background),
        )
    }
}

/** 見出し（設定画面などの区切り） */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    val mono = LocalMono.current
    Text(
        text = text,
        color = mono.inkSoft,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.5.sp,
        modifier = modifier.padding(top = 20.dp, bottom = 8.dp),
    )
}

/** タイトル＋説明＋スイッチの行 */
@Composable
fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
) {
    val mono = LocalMono.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = mono.ink, fontSize = 15.sp)
            if (description != null) {
                Text(text = description, color = mono.inkSoft, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        MonoToggle(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * ラジオボタン風の選択カード。
 * [expanded] を渡すと、選ばれているあいだだけカードの下側が開いて、その中身（その選択肢だけの設定）を出す。
 * 選択の切り替えはカード上段（ラジオボタンの行）のタップで行う。
 */
@Composable
fun ChoiceCard(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val mono = LocalMono.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(mono.surface)
            .border(if (selected) 2.dp else 1.dp, if (selected) mono.ink else mono.line, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .border(2.dp, if (selected) mono.ink else mono.inkSoft, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(mono.ink)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, color = mono.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                Text(text = description, color = mono.inkSoft, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        if (expanded != null) {
            // 選ばれているあいだだけ開く部分（開閉はアニメーションする）
            AnimatedVisibility(visible = selected) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(mono.line)
                    )
                    expanded()
                }
            }
        }
    }
}

/**
 * 操作方法の選択（設定画面とチュートリアルで共通）。
 * scheme が null のときは「まだ選んでいない」状態。
 *
 * 選択肢ごとにラジオボタンのカードを並べる。選ばれているあいだだけカードの下側が開いて、
 * その方式だけの設定が出る：
 * - 割り当てを逆にできる方式（タップとダブルタップ以外）は「割り当てを逆にする」のスイッチ
 * - タップとロングタップは、ロングタップの判定時間のスライダー
 * - タップとダブルタップは、ダブルタップのタップ間隔のスライダー
 */
@Composable
fun ControlPicker(
    scheme: ControlScheme?,
    reversed: Boolean,
    onSchemeChange: (ControlScheme) -> Unit,
    onReversedChange: (Boolean) -> Unit,
    timing: GestureTiming,
    onTimingChange: (GestureTiming) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SchemeCard(
            target = ControlScheme.TAP_SWIPE,
            title = "タップとスワイプ",
            description = "タップか、スワイプ（向きは自由）かで仕分ける",
            scheme = scheme,
            reversed = reversed,
            onSchemeChange = onSchemeChange,
            onReversedChange = onReversedChange,
            timing = timing,
            onTimingChange = onTimingChange,
        )
        SchemeCard(
            target = ControlScheme.TAP_LONG,
            title = "タップとロングタップ",
            description = "タップか、長押しかで仕分ける",
            scheme = scheme,
            reversed = reversed,
            onSchemeChange = onSchemeChange,
            onReversedChange = onReversedChange,
            timing = timing,
            onTimingChange = onTimingChange,
        )
        SchemeCard(
            target = ControlScheme.SWIPE_AXIS,
            title = "縦横スワイプ",
            description = "マスに触れて、縦（上下）か横（左右）のどちらにスワイプするかで仕分ける。向きはどちらでもよい",
            scheme = scheme,
            reversed = reversed,
            onSchemeChange = onSchemeChange,
            onReversedChange = onReversedChange,
            timing = timing,
            onTimingChange = onTimingChange,
        )
        SchemeCard(
            target = ControlScheme.TAP_DOUBLE,
            title = "タップとダブルタップ",
            description = "タップで旗を立てる／外す。すばやく 2 回タップすると開ける",
            scheme = scheme,
            reversed = reversed,
            onSchemeChange = onSchemeChange,
            onReversedChange = onReversedChange,
            timing = timing,
            onTimingChange = onTimingChange,
        )
    }
}

/**
 * 「数字を使った確定」の設定（設定画面とチュートリアルで共通）。
 * 行う動き（ダブルタップ／ロングタップ／タップ）をラジオボタンのカードで選ぶ。
 * 選ばれているカードの下側が開いて、2 つの動き（安全マスを開ける／旗を立てる）の ON/OFF が出る。
 * ON/OFF はどの動きを選んでいても共通の設定。
 * ダブルタップにはタップ間隔、ロングタップには判定時間のスライダーも、その下に出る。
 */
@Composable
fun ChordGesturePicker(
    gesture: ChordGesture,
    chordOpen: Boolean,
    chordFlag: Boolean,
    onGestureChange: (ChordGesture) -> Unit,
    onChordOpenChange: (Boolean) -> Unit,
    onChordFlagChange: (Boolean) -> Unit,
    timing: GestureTiming,
    onTimingChange: (GestureTiming) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // 並び順は enum の順（ダブルタップ／ロングタップ／タップ）
        for (choice in ChordGesture.values()) {
            ChoiceCard(
                selected = gesture == choice,
                title = choice.label,
                description = when (choice) {
                    ChordGesture.DOUBLE_TAP -> "開いている数字をすばやく 2 回タップする"
                    ChordGesture.LONG_TAP -> "開いている数字を長押しする"
                    ChordGesture.TAP -> "開いている数字をタップする"
                },
                onClick = { onGestureChange(choice) },
            ) {
                ToggleRow(
                    title = "確定した安全マスを開ける",
                    description = "周りの旗の数が数字と同じなら、残りをまとめて開ける（旗が間違っていると爆発）",
                    checked = chordOpen,
                    onCheckedChange = onChordOpenChange,
                )
                ToggleRow(
                    title = "確定した旗を立てる",
                    description = "周りの未開封マスの数が数字と同じなら、残りすべてに旗を立てる",
                    checked = chordFlag,
                    onCheckedChange = onChordFlagChange,
                )
                // その動きだけの判定時間
                when (choice) {
                    ChordGesture.DOUBLE_TAP -> TimingSlider(
                        label = "ダブルタップのタップ間隔",
                        ms = timing.chordDoubleTapMs,
                        onChange = { onTimingChange(timing.copy(chordDoubleTapMs = it)) },
                    )

                    ChordGesture.LONG_TAP -> TimingSlider(
                        label = "ロングタップの判定時間",
                        ms = timing.chordLongTapMs,
                        onChange = { onTimingChange(timing.copy(chordLongTapMs = it)) },
                    )

                    ChordGesture.TAP -> Unit
                }
            }
        }
    }
}

/**
 * 操作方法 1 つぶんのカード。選ばれているあいだ、その方式だけの設定を下に開いて出す
 * （割り当てを逆にするスイッチ、ロングタップの判定時間・ダブルタップのタップ間隔のスライダー）。
 */
@Composable
private fun SchemeCard(
    target: ControlScheme,
    title: String,
    description: String,
    scheme: ControlScheme?,
    reversed: Boolean,
    onSchemeChange: (ControlScheme) -> Unit,
    onReversedChange: (Boolean) -> Unit,
    timing: GestureTiming,
    onTimingChange: (GestureTiming) -> Unit,
) {
    val controls = Controls(target, reversed)
    ChoiceCard(
        selected = scheme == target,
        title = title,
        description = description,
        onClick = { onSchemeChange(target) },
    ) {
        if (controls.canReverse) {
            ToggleRow(
                title = "割り当てを逆にする",
                // いまの割り当て（スイッチを切り替えると入れ替わる）
                description = "開ける：${controls.openGesture}\n旗を立てる：${controls.flagGesture}",
                checked = reversed,
                onCheckedChange = onReversedChange,
            )
        }
        // その方式だけの判定時間
        when (target) {
            ControlScheme.TAP_LONG -> TimingSlider(
                label = "ロングタップの判定時間",
                ms = timing.longTapMs,
                onChange = { onTimingChange(timing.copy(longTapMs = it)) },
            )

            ControlScheme.TAP_DOUBLE -> TimingSlider(
                label = "ダブルタップのタップ間隔",
                ms = timing.doubleTapMs,
                onChange = { onTimingChange(timing.copy(doubleTapMs = it)) },
            )

            ControlScheme.TAP_SWIPE, ControlScheme.SWIPE_AXIS -> Unit
        }
    }
}

/**
 * 動きの判定時間のスライダー（[GestureTiming.MIN_MS]〜[GestureTiming.MAX_MS] ミリ秒、
 * [GestureTiming.STEP_MS] ミリ秒刻み）。値は「0.30 秒」の形で出す。
 */
@Composable
fun TimingSlider(label: String, ms: Int, onChange: (Int) -> Unit) {
    IntSlider(
        label = label,
        value = (GestureTiming.snap(ms) - GestureTiming.MIN_MS) / GestureTiming.STEP_MS,
        min = 0,
        max = (GestureTiming.MAX_MS - GestureTiming.MIN_MS) / GestureTiming.STEP_MS,
        display = formatSeconds(ms),
        onChange = { onChange(GestureTiming.MIN_MS + it * GestureTiming.STEP_MS) },
    )
}

/** 整数のスライダー。ラベルと、いまの値の表示（display）を上の行に出す */
@Composable
fun IntSlider(
    label: String,
    value: Int,
    min: Int,
    max: Int,
    display: String,
    onChange: (Int) -> Unit,
) {
    val mono = LocalMono.current
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = label, color = mono.ink, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(
                text = display,
                color = mono.ink,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { raw ->
                val next = raw.roundToInt().coerceIn(min, max)
                if (next != value) onChange(next)
            },
            valueRange = min.toFloat()..max.toFloat(),
            steps = (max - min - 1).coerceAtLeast(0),
            colors = SliderDefaults.colors(
                thumbColor = mono.ink,
                activeTrackColor = mono.ink,
                inactiveTrackColor = mono.line,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
        )
    }
}
