package com.bamboo_shoot_apps.easy_mine_sweeper.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * モノトーンの配色。色は「墨（ink）」と「紙（background）」の濃淡だけで構成し、
 * accent は爆発・間違った旗などの「危険」を示すときだけ使う。
 */
@Immutable
data class MonoColors(
    val isDark: Boolean,
    /** 画面の背景 */
    val background: Color,
    /** ボタンやパネルの面 */
    val surface: Color,
    /** 開いたマス */
    val open: Color,
    /** 未開封のマス */
    val tile: Color,
    /** 押している間の未開封マス */
    val tilePressed: Color,
    /** 未開封マスの上に描く旗の色 */
    val onTile: Color,
    /** 文字・数字 */
    val ink: Color,
    /** 補助的な文字 */
    val inkSoft: Color,
    /** 罫線・枠 */
    val line: Color,
    /** 危険を示すアクセント */
    val accent: Color,
    val onAccent: Color,
)

val LightMono = MonoColors(
    isDark = false,
    background = Color(0xFFECECE9),
    surface = Color(0xFFF6F6F4),
    open = Color(0xFFFBFBF9),
    tile = Color(0xFF2B2B2D),
    tilePressed = Color(0xFF5A5A5E),
    onTile = Color(0xFFFBFBF9),
    ink = Color(0xFF1A1A1C),
    inkSoft = Color(0xFF6C6C70),
    line = Color(0xFFCFCFCB),
    accent = Color(0xFFC8402F),
    onAccent = Color(0xFFFFFFFF),
)

val DarkMono = MonoColors(
    isDark = true,
    background = Color(0xFF0C0C0D),
    surface = Color(0xFF171718),
    open = Color(0xFF1D1D1F),
    tile = Color(0xFFD3D3CF),
    tilePressed = Color(0xFF9B9B98),
    onTile = Color(0xFF121213),
    ink = Color(0xFFF1F1EE),
    inkSoft = Color(0xFF8E8E93),
    line = Color(0xFF343437),
    accent = Color(0xFFFF6A5A),
    onAccent = Color(0xFF1A0A08),
)

val LocalMono = staticCompositionLocalOf { LightMono }
