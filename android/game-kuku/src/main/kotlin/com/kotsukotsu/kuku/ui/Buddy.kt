package com.kotsukotsu.kuku.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 相棒キャラ（docs/06 1.8）。うさぎ・ねこ・ハムスターは、このアプリのために描いたオリジナルのデザイン。
 * 既存の作品のキャラクターに似せない（さくら色のたれ耳うさぎ、しまもようのクリーム色のねこ、どんぐりを持つハムスター）。
 * 本人が描いた絵（drawing）は、端末に保存した画像を同じ動きで表示する。
 */
enum class BuddyKind { RABBIT, CAT, HAMSTER, DRAWING;
    companion object {
        fun of(v: String): BuddyKind? = when (v) {
            "rabbit" -> RABBIT; "cat" -> CAT; "hamster" -> HAMSTER; "drawing" -> DRAWING; else -> null
        }
    }
}

enum class Mood { NORMAL, HAPPY, OOPS }

/** 画面に出す相棒（種類と、本人の絵）。null なら相棒は出さない。 */
data class BuddyLook(val kind: BuddyKind, val name: String, val drawing: ImageBitmap?)

/**
 * 相棒を描く。bounceKey が変わるたびに、mood に合わせて動く（よろこび：ぴょん、ありゃ：ぷるぷる）。どちらも 200ms 以内。
 * ふだんは ゆっくり ふわふわ する。
 */
@Composable
fun Buddy(look: BuddyLook, mood: Mood, size: Dp, modifier: Modifier = Modifier, bounceKey: Any? = mood, cheer: Boolean = false) {
    val jump = remember { Animatable(0f) }
    val tilt = remember { Animatable(0f) }
    LaunchedEffect(bounceKey) {
        when {
            // 苦手クリア：大きく 2回 跳ねて、くるっと ゆれる
            cheer && mood == Mood.HAPPY -> {
                jump.animateTo(-2.2f, tween(140)); jump.animateTo(0f, tween(150))
                tilt.animateTo(-14f, tween(60)); jump.animateTo(-1.3f, tween(110))
                tilt.animateTo(14f, tween(80)); jump.animateTo(0f, tween(120)); tilt.animateTo(0f, tween(60))
            }
            else -> when (mood) {
            Mood.HAPPY -> { jump.animateTo(-1f, tween(90)); jump.animateTo(0f, tween(110)) }
            Mood.OOPS -> { tilt.animateTo(-8f, tween(50)); tilt.animateTo(8f, tween(70)); tilt.animateTo(0f, tween(60)) }
            Mood.NORMAL -> Unit
            }
        }
    }
    val breathe by rememberInfiniteTransition(label = "breathe").animateFloat(
        initialValue = 0f, targetValue = 1f, label = "b",
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    )
    val sizePx = size
    Box(
        modifier.size(size).graphicsLayer {
            translationY = jump.value * sizePx.toPx() * 0.18f
            rotationZ = tilt.value
            scaleY = 1f + breathe * 0.025f
            scaleX = 1f - breathe * 0.015f
            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
        },
        contentAlignment = Alignment.Center,
    ) {
        if (look.kind == BuddyKind.DRAWING && look.drawing != null) {
            Image(look.drawing, contentDescription = look.name, modifier = Modifier.fillMaxSize())
            if (mood != Mood.NORMAL) Canvas(Modifier.fillMaxSize()) { moodMarks(mood) }
        } else {
            Canvas(Modifier.fillMaxSize()) {
                when (look.kind) {
                    BuddyKind.RABBIT, BuddyKind.DRAWING -> drawRabbit(mood)
                    BuddyKind.CAT -> drawCat(mood)
                    BuddyKind.HAMSTER -> drawHamster(mood)
                }
            }
        }
    }
}

/** 相棒と吹き出し。相棒がいなければ吹き出しの文だけ。 */
@Composable
fun BuddySays(look: BuddyLook?, text: String, mood: Mood = Mood.HAPPY, buddySize: Dp = 96.dp, fontSize: TextUnit = 22.sp) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (look != null) {
            Buddy(look, mood, buddySize)
            Spacer(Modifier.width(4.dp))
        }
        val tail = p.card
        Box(
            Modifier
                .drawBehind {
                    if (look != null) {
                        val path = Path().apply {
                            moveTo(0f, this@drawBehind.size.height * 0.45f)
                            lineTo(14.dp.toPx(), this@drawBehind.size.height * 0.35f)
                            lineTo(14.dp.toPx(), this@drawBehind.size.height * 0.6f)
                            close()
                        }
                        drawPath(path, tail)
                    }
                }
                .padding(start = if (look != null) 12.dp else 0.dp)
                .clip(RoundedCornerShape(p.corner))
                .background(p.card)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(text, fontSize = fontSize, fontWeight = FontWeight.Bold, color = p.ink, textAlign = TextAlign.Start,
                lineHeight = (fontSize.value * 1.4f).sp)
        }
    }
}

// ---------- 描画（100x100 の座標で描いて、大きさに合わせる） ----------

private val Line = Color(0xFF5D4037)
private val Blush = Color(0x66F06292)

private fun DrawScope.u(v: Float) = v * size.minDimension / 100f
private fun DrawScope.o(x: Float, y: Float) = Offset(u(x) + (size.width - size.minDimension) / 2, u(y) + (size.height - size.minDimension) / 2)
private fun DrawScope.sz(w: Float, h: Float) = Size(u(w), u(h))

private fun DrawScope.oval(color: Color, cx: Float, cy: Float, w: Float, h: Float, stroke: Boolean = true) {
    drawOval(color, topLeft = o(cx - w / 2, cy - h / 2), size = sz(w, h))
    if (stroke) drawOval(Line, topLeft = o(cx - w / 2, cy - h / 2), size = sz(w, h), style = Stroke(u(2.2f)))
}

/** 顔（目・口・ほっぺ）。cx, cy は顔の中心。 */
private fun DrawScope.face(mood: Mood, cx: Float, cy: Float, spread: Float = 13f) {
    val stroke = Stroke(u(2.6f), cap = StrokeCap.Round)
    for (side in listOf(-1f, 1f)) {
        val ex = cx + side * spread
        when (mood) {
            Mood.NORMAL -> drawCircle(Line, u(3.2f), o(ex, cy))
            Mood.HAPPY -> drawArc(Line, 200f, 140f, false, o(ex - 4.5f, cy - 2f), sz(9f, 7f), style = stroke) // にっこり
            Mood.OOPS -> { // > < の目
                val p = Path().apply {
                    moveTo(o(ex - 3.5f * side, cy - 3f).x, o(0f, cy - 3f).y)
                    lineTo(o(ex + 3.5f * side, cy).x, o(0f, cy).y)
                    lineTo(o(ex - 3.5f * side, cy + 3f).x, o(0f, cy + 3f).y)
                }
                drawPath(p, Line, style = stroke)
            }
        }
        drawOval(Blush, topLeft = o(ex + side * 3f - 5f, cy + 4f), size = sz(10f, 5.5f))
    }
    when (mood) {
        Mood.HAPPY -> {
            val p = Path().apply {
                moveTo(o(cx - 4f, cy + 6f).x, o(0f, cy + 6f).y)
                quadraticBezierTo(o(cx, cy + 13f).x, o(0f, cy + 13f).y, o(cx + 4f, cy + 6f).x, o(0f, cy + 6f).y)
                close()
            }
            drawPath(p, Color(0xFFE57373))
            drawPath(p, Line, style = Stroke(u(2f)))
        }
        Mood.NORMAL -> drawArc(Line, 20f, 140f, false, o(cx - 4f, cy + 3f), sz(8f, 6f), style = stroke)
        Mood.OOPS -> {
            val p = Path().apply {
                moveTo(o(cx - 5f, cy + 8f).x, o(0f, cy + 8f).y)
                quadraticBezierTo(o(cx - 2.5f, cy + 5.5f).x, o(0f, cy + 5.5f).y, o(cx, cy + 8f).x, o(0f, cy + 8f).y)
                quadraticBezierTo(o(cx + 2.5f, cy + 10.5f).x, o(0f, cy + 10.5f).y, o(cx + 5f, cy + 8f).x, o(0f, cy + 8f).y)
            }
            drawPath(p, Line, style = stroke)
        }
    }
    if (mood == Mood.OOPS) { // あせ
        val p = Path().apply {
            moveTo(o(cx + 24f, cy - 14f).x, o(0f, cy - 14f).y)
            quadraticBezierTo(o(cx + 30f, cy - 4f).x, o(0f, cy - 4f).y, o(cx + 24f, cy - 3f).x, o(0f, cy - 3f).y)
            quadraticBezierTo(o(cx + 18f, cy - 4f).x, o(0f, cy - 4f).y, o(cx + 24f, cy - 14f).x, o(0f, cy - 14f).y)
        }
        drawPath(p, Color(0xFF81D4FA))
    }
}

/** 本人の絵に重ねる しるし（よろこび：ハート、ありゃ：あせ）。 */
private fun DrawScope.moodMarks(mood: Mood) {
    if (mood == Mood.HAPPY) {
        heart(Color(0xFFF48FB1), o(12f, 18f), u(9f))
        heart(Color(0xFFF8BBD0), o(88f, 10f), u(7f))
    } else if (mood == Mood.OOPS) {
        val p = Path().apply {
            moveTo(o(86f, 8f).x, o(0f, 8f).y)
            quadraticBezierTo(o(94f, 22f).x, o(0f, 22f).y, o(86f, 24f).x, o(0f, 24f).y)
            quadraticBezierTo(o(78f, 22f).x, o(0f, 22f).y, o(86f, 8f).x, o(0f, 8f).y)
        }
        drawPath(p, Color(0xFF81D4FA))
    }
}

fun DrawScope.heart(color: Color, center: Offset, r: Float) {
    val p = Path().apply {
        moveTo(center.x, center.y + r * 0.9f)
        cubicTo(center.x - r * 1.6f, center.y - r * 0.2f, center.x - r * 0.7f, center.y - r * 1.3f, center.x, center.y - r * 0.4f)
        cubicTo(center.x + r * 0.7f, center.y - r * 1.3f, center.x + r * 1.6f, center.y - r * 0.2f, center.x, center.y + r * 0.9f)
        close()
    }
    drawPath(p, color)
}

fun DrawScope.star(color: Color, center: Offset, r: Float) {
    val p = Path()
    for (i in 0 until 10) {
        val rr = if (i % 2 == 0) r else r * 0.45f
        val a = Math.toRadians(-90.0 + i * 36.0)
        val x = center.x + (rr * Math.cos(a)).toFloat()
        val y = center.y + (rr * Math.sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
}

/** さくら色の たれ耳うさぎ。頭に 小さな お花。 */
private fun DrawScope.drawRabbit(mood: Mood) {
    val body = Color(0xFFF9D5E0)
    val inner = Color(0xFFF4A7BE)
    // たれ耳（顔の横に垂れる）
    for (side in listOf(-1f, 1f)) {
        rotate(side * 28f, o(50f + side * 22f, 30f)) {
            oval(body, 50f + side * 30f, 46f, 16f, 40f)
            oval(inner, 50f + side * 30f, 48f, 8f, 28f, stroke = false)
        }
    }
    oval(body, 50f, 78f, 46f, 30f) // からだ
    oval(body, 50f, 50f, 60f, 50f) // あたま
    face(mood, 50f, 52f)
    // お花
    for (k in 0 until 5) {
        val a = Math.toRadians(k * 72.0)
        drawCircle(Color(0xFFFFF59D), u(4.2f), o(66f + 5f * Math.cos(a).toFloat(), 26f + 5f * Math.sin(a).toFloat()))
    }
    drawCircle(Color(0xFFFFB74D), u(3f), o(66f, 26f))
}

/** クリーム色に しまもようの ねこ。首に すず。 */
private fun DrawScope.drawCat(mood: Mood) {
    val body = Color(0xFFFFF1D6)
    val stripe = Color(0xFFE0A86A)
    oval(body, 50f, 80f, 44f, 26f) // からだ
    // しっぽ（しまもよう）
    drawArc(stripe, 250f, 160f, false, o(70f, 60f), sz(22f, 26f), style = Stroke(u(7f), cap = StrokeCap.Round))
    for (side in listOf(-1f, 1f)) { // 三角の耳
        val p = Path().apply {
            moveTo(o(50f + side * 28f, 36f).x, o(0f, 36f).y)
            lineTo(o(50f + side * 24f, 14f).x, o(0f, 14f).y)
            lineTo(o(50f + side * 10f, 28f).x, o(0f, 28f).y)
            close()
        }
        drawPath(p, body)
        drawPath(p, Line, style = Stroke(u(2.2f)))
    }
    oval(body, 50f, 50f, 62f, 48f) // あたま
    for (k in -1..1) drawLine(stripe, o(50f + k * 7f, 28f), o(50f + k * 6f, 36f), u(3.4f), StrokeCap.Round) // おでこの しま
    face(mood, 50f, 52f)
    for (side in listOf(-1f, 1f)) for (k in 0..1) { // ひげ
        drawLine(Line.copy(alpha = 0.5f), o(50f + side * 22f, 56f + k * 4f), o(50f + side * 34f, 54f + k * 7f), u(1.4f))
    }
    drawCircle(Color(0xFFFFD54F), u(4.5f), o(50f, 75f)) // すず
    drawCircle(Line, u(4.5f), o(50f, 75f), style = Stroke(u(1.6f)))
}

/** オレンジの ハムスター。まるい ほっぺ袋と どんぐり。 */
private fun DrawScope.drawHamster(mood: Mood) {
    val body = Color(0xFFFFCC99)
    val belly = Color(0xFFFFF8EE)
    for (side in listOf(-1f, 1f)) oval(body, 50f + side * 22f, 24f, 14f, 13f) // まるい耳
    oval(body, 50f, 58f, 72f, 70f) // からだ（あたまと ひとつづき）
    oval(belly, 50f, 72f, 40f, 34f, stroke = false)
    for (side in listOf(-1f, 1f)) oval(belly, 50f + side * 22f, 56f, 18f, 16f, stroke = false) // ほっぺ袋
    face(mood, 50f, 46f, spread = 12f)
    // どんぐり
    oval(Color(0xFFC68B59), 50f, 82f, 14f, 16f)
    drawArc(Color(0xFF8D6E63), 180f, 180f, true, o(42f, 72f), sz(16f, 12f))
    drawLine(Line, o(50f, 72f), o(51f, 68f), u(2f), StrokeCap.Round)
}
