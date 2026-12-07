package com.kotsukotsu.kuku.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kotsukotsu.kuku.R

// 「ふつう」テーマの色（これまでの見た目）
val Cream = Color(0xFFFFF8E1)
val Orange = Color(0xFFFF8F00)
val Sky = Color(0xFF29B6F6)
val Grass = Color(0xFF43A047)
val Berry = Color(0xFFE53935)
val Ink = Color(0xFF3E2723)
val Purple = Color(0xFF8E24AA)

/**
 * 九九の見た目（docs/06 1.8）。文字の色（primary など）と、ボタンの地の色（primaryBtn など）を分けている。
 * 「ゆるふわ」はボタンが淡い色なので、ボタンの文字は濃い茶色（onButton）にする。
 */
data class KukuPalette(
    val background: Color,
    val card: Color,
    val ink: Color,
    val muted: Color,
    val primary: Color,
    val secondary: Color,
    val good: Color,
    val bad: Color,
    val accent: Color,
    val primaryBtn: Color,
    val secondaryBtn: Color,
    val goodBtn: Color,
    val neutralBtn: Color,
    val doneBtn: Color,
    val onButton: Color,
    val corner: Dp,
    val fontFamily: FontFamily,
    /** 背景の水玉・ハートや星の紙ふぶき・相棒を出す */
    val fancy: Boolean,
    val confetti: List<Color>,
)

val StandardPalette = KukuPalette(
    background = Cream, card = Color.White, ink = Ink, muted = Color.Gray,
    primary = Orange, secondary = Sky, good = Grass, bad = Berry, accent = Purple,
    primaryBtn = Orange, secondaryBtn = Sky, goodBtn = Grass, neutralBtn = Color.Gray, doneBtn = Color(0xFF90A4AE),
    onButton = Color.White, corner = 20.dp, fontFamily = FontFamily.Default, fancy = false,
    confetti = listOf(Orange, Sky, Grass, Berry, Purple, Color(0xFFFFD54F)),
)

private val Rounded = FontFamily(Font(R.font.rounded_mplus_bold, FontWeight.Bold), Font(R.font.rounded_mplus_bold, FontWeight.Black),
    Font(R.font.rounded_mplus_bold, FontWeight.Normal))

/** ゆるふわ：パステル（さくら色・クリーム・みず色・ミント・ラベンダー）、まるい文字とボタン。 */
val YurufuwaPalette = KukuPalette(
    background = Color(0xFFFFF4F7), card = Color(0xFFFFFFFF), ink = Color(0xFF6D4C41), muted = Color(0xFFA1887F),
    primary = Color(0xFFE76F9A), secondary = Color(0xFF4A9CC9), good = Color(0xFF3FA37E), bad = Color(0xFFE06C75),
    accent = Color(0xFF8E6CC9),
    primaryBtn = Color(0xFFF8C8DA), secondaryBtn = Color(0xFFC6E6F7), goodBtn = Color(0xFFCDEBD8),
    neutralBtn = Color(0xFFEDE3DE), doneBtn = Color(0xFFE3D9F2),
    onButton = Color(0xFF5D4037), corner = 30.dp, fontFamily = Rounded, fancy = true,
    confetti = listOf(Color(0xFFF8BBD0), Color(0xFFB3E5FC), Color(0xFFC8E6C9), Color(0xFFD1C4E9), Color(0xFFFFE0B2), Color(0xFFFFF59D)),
)

val LocalPalette = staticCompositionLocalOf { StandardPalette }

@Composable
fun KukuTheme(palette: KukuPalette = StandardPalette, content: @Composable () -> Unit) {
    val base = Typography()
    val typo = if (palette.fontFamily == FontFamily.Default) base else Typography(
        displayLarge = base.displayLarge.copy(fontFamily = palette.fontFamily),
        headlineLarge = base.headlineLarge.copy(fontFamily = palette.fontFamily),
        titleLarge = base.titleLarge.copy(fontFamily = palette.fontFamily),
        titleMedium = base.titleMedium.copy(fontFamily = palette.fontFamily),
        bodyLarge = base.bodyLarge.copy(fontFamily = palette.fontFamily),
        bodyMedium = base.bodyMedium.copy(fontFamily = palette.fontFamily),
        bodySmall = base.bodySmall.copy(fontFamily = palette.fontFamily),
        labelLarge = base.labelLarge.copy(fontFamily = palette.fontFamily),
        labelMedium = base.labelMedium.copy(fontFamily = palette.fontFamily),
    )
    MaterialTheme(
        colorScheme = lightColorScheme(primary = palette.primaryBtn, secondary = palette.secondaryBtn, background = palette.background,
            surface = palette.card, onBackground = palette.ink, onSurface = palette.ink),
        typography = typo,
    ) {
        if (palette.fontFamily == FontFamily.Default) {
            CompositionLocalProvider(LocalPalette provides palette, content = content)
        } else {
            // 文字の形だけを変える（色は各画面で指定する）
            CompositionLocalProvider(LocalPalette provides palette,
                androidx.compose.material3.LocalTextStyle provides TextStyle(fontFamily = palette.fontFamily), content = content)
        }
    }
}
