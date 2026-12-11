package com.openpal.app.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val GemRadii = floatArrayOf(1.0f, 0.9f, 1.06f, 0.86f, 0.98f, 1.09f, 0.9f, 1.0f, 0.84f, 1.04f)

/** Irregular rounded blob (closed Catmull-Rom spline). */
internal fun gemPath(cx: Float, cy: Float, r: Float): Path {
    val n = GemRadii.size
    val pts = List(n) { i ->
        val a = i * 2 * PI / n - PI / 2 + 0.15
        Offset(cx + (cos(a) * r * GemRadii[i] * 1.04).toFloat(), cy + (sin(a) * r * GemRadii[i] * 1.1).toFloat())
    }
    val p = Path()
    p.moveTo(pts[0].x, pts[0].y)
    for (i in 0 until n) {
        val p0 = pts[(i - 1 + n) % n]; val p1 = pts[i]; val p2 = pts[(i + 1) % n]; val p3 = pts[(i + 2) % n]
        p.cubicTo(
            p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f,
            p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f,
            p2.x, p2.y,
        )
    }
    p.close()
    return p
}

private val SpotColors = listOf(Color(0xFFFF7AD9), Color(0xFFFFE066), Color(0xFF5DFFA8), Color(0xFF4DEBFF), Color(0xFFB69CFF))

/** Draws the iridescent opal. [phase] 0..1 drives the slow colour rotation. */
internal fun DrawScope.drawGem(center: Offset, r: Float, phase: Float, glow: Boolean = true, twinkle: Float = 0f) {
    if (glow) {
        drawCircle(
            Brush.radialGradient(listOf(Color(0x664FE7F0), Color(0x2200E5FF), Color.Transparent), center, r * 2.7f),
            r * 2.7f, center,
        )
    }
    val path = gemPath(center.x, center.y, r)
    val ang = phase * 360f
    clipPath(path) {
        drawRect(
            Brush.radialGradient(
                listOf(Color(0xFFA6FFF2), Color(0xFF25BDB6), Color(0xFF0B5A66), Color(0xFF06303A)),
                center = center - Offset(r * 0.2f, r * 0.3f), radius = r * 1.7f,
            ),
        )
        rotate(ang, center) {
            drawCircle(
                Brush.sweepGradient(
                    0f to Color(0xFF4DEBFF), 0.18f to Color(0xFF5DFFA8), 0.36f to Color(0xFFFFE066),
                    0.55f to Color(0xFFFF7AD9), 0.75f to Color(0xFF8E7BFF), 1f to Color(0xFF4DEBFF),
                    center = center,
                ),
                radius = r * 1.6f, center = center, alpha = 0.62f,
            )
        }
        for (k in SpotColors.indices) {
            val dir = if (k % 2 == 0) 1 else -1
            val a = phase * 2 * PI * dir + k * 1.37
            val rr = r * (0.28f + 0.14f * (k % 3))
            val pos = Offset(center.x + (cos(a) * rr).toFloat(), center.y + (sin(a) * rr * 0.9f).toFloat())
            drawCircle(
                Brush.radialGradient(listOf(SpotColors[k].copy(alpha = 0.75f), Color.Transparent), pos, r * 0.62f),
                r * 0.62f, pos,
            )
        }
        // inner facet glints
        for (k in 0 until 5) {
            val a = k * 1.26 + phase * 2 * PI * 0.5
            drawLine(
                Color.White.copy(alpha = 0.10f),
                center, Offset(center.x + (cos(a) * r * 1.2f).toFloat(), center.y + (sin(a) * r * 1.2f).toFloat()),
                strokeWidth = r * 0.02f,
            )
        }
        // edge vignette
        drawRect(
            Brush.radialGradient(
                0.55f to Color.Transparent, 1f to Color(0x77001A2A),
                center = center, radius = r * 1.2f,
            ),
        )
        // highlights
        val hl = Offset(center.x - r * 0.42f, center.y - r * 0.5f)
        drawOval(
            Brush.radialGradient(listOf(Color(0xCCFFFFFF), Color.Transparent), hl, r * 0.55f),
            topLeft = Offset(hl.x - r * 0.5f, hl.y - r * 0.3f), size = Size(r * 1.0f, r * 0.6f),
        )
        val rim = Offset(center.x + r * 0.5f, center.y + r * 0.6f)
        drawCircle(Brush.radialGradient(listOf(Color(0x664DEBFF), Color.Transparent), rim, r * 0.5f), r * 0.5f, rim)
    }
    drawPath(path, Color(0x99D8FFFF), style = Stroke(r * 0.028f))
    if (glow) {
        val spots = listOf(Offset(-1.25f, -0.9f) to 0f, Offset(1.3f, -0.45f) to 1.7f, Offset(0.95f, 1.0f) to 3.3f, Offset(-1.05f, 0.7f) to 4.6f)
        spots.forEachIndexed { i, (o, off) ->
            val al = (0.5f + 0.5f * sin(twinkle + off)).coerceIn(0f, 1f)
            sparkle(Offset(center.x + o.x * r, center.y + o.y * r), r * (0.10f + 0.07f * (i % 2)) * (0.6f + al * 0.6f), al)
        }
    }
}

internal fun DrawScope.sparkle(c: Offset, s: Float, alpha: Float) {
    val col = Color.White.copy(alpha = alpha)
    drawLine(Brush.horizontalGradient(listOf(Color.Transparent, col, Color.Transparent), c.x - s, c.x + s), Offset(c.x - s, c.y), Offset(c.x + s, c.y), strokeWidth = s * 0.14f)
    drawLine(Brush.verticalGradient(listOf(Color.Transparent, col, Color.Transparent), c.y - s, c.y + s), Offset(c.x, c.y - s), Offset(c.x, c.y + s), strokeWidth = s * 0.14f)
    drawCircle(col, s * 0.12f, c)
}

/** Small standalone gem for cards. */
@Composable
fun GemImage(size: Dp, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "gemimg")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(18000, easing = LinearEasing)), label = "p")
    val tw by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(4000, easing = LinearEasing)), label = "t")
    Canvas(modifier.size(size)) {
        drawGem(center, this.size.minDimension * 0.30f, phase, glow = true, twinkle = tw)
    }
}

private class Star(val x: Float, val y: Float, val s: Float, val off: Float)

/** The cave: rock walls, stars, pedestal, floating opal. */
@Composable
fun HeroScene(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "hero")
    val phase by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing)), label = "phase")
    val bob by inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing, delayMillis = 0), RepeatMode.Reverse), label = "bob")
    val tw by inf.animateFloat(0f, (2 * PI).toFloat(), infiniteRepeatable(tween(5200, easing = LinearEasing)), label = "tw")
    val stars = remember {
        val rnd = Random(11)
        List(70) { Star(0.16f + rnd.nextFloat() * 0.68f, rnd.nextFloat() * 0.62f, 0.6f + rnd.nextFloat() * 1.6f, rnd.nextFloat() * 6.28f) }
    }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF121719), Color(0xFF070909), Color.Black)))

        // back glow behind the gem
        val cx = w / 2
        val r = minOf(w * 0.19f, h * 0.2f)
        val top = h * 0.8f
        val gy = top - r * 1.45f + bob * r * 0.1f
        drawCircle(Brush.radialGradient(listOf(Color(0x3322D3EE), Color.Transparent), Offset(cx, gy), w * 0.55f), w * 0.55f, Offset(cx, gy))

        // stars
        stars.forEach { st ->
            val a = (0.25f + 0.75f * (0.5f + 0.5f * sin(tw * (1 + (st.off % 2).toInt()) + st.off))).coerceIn(0f, 1f)
            drawCircle(Color.White.copy(alpha = a * 0.85f), st.s, Offset(st.x * w, st.y * h))
        }

        // rock walls
        val left = Path().apply {
            moveTo(0f, 0f); lineTo(w * 0.34f, 0f)
            cubicTo(w * 0.22f, h * 0.12f, w * 0.30f, h * 0.22f, w * 0.17f, h * 0.38f)
            cubicTo(w * 0.10f, h * 0.48f, w * 0.24f, h * 0.60f, w * 0.20f, h * 0.76f)
            cubicTo(w * 0.18f, h * 0.88f, w * 0.10f, h * 0.94f, w * 0.12f, h)
            lineTo(0f, h); close()
        }
        drawPath(left, Brush.horizontalGradient(listOf(Color(0xFF1B1E20), Color(0xFF34393C), Color(0xFF191C1E)), 0f, w * 0.34f))
        drawPath(left, Color(0x22FFFFFF), style = Stroke(1.5f))
        val right = Path().apply {
            moveTo(w, 0f); lineTo(w * 0.70f, 0f)
            cubicTo(w * 0.80f, h * 0.10f, w * 0.72f, h * 0.24f, w * 0.84f, h * 0.36f)
            cubicTo(w * 0.92f, h * 0.46f, w * 0.78f, h * 0.62f, w * 0.83f, h * 0.78f)
            cubicTo(w * 0.86f, h * 0.88f, w * 0.92f, h * 0.95f, w * 0.90f, h)
            lineTo(w, h); close()
        }
        drawPath(right, Brush.horizontalGradient(listOf(Color(0xFF191C1E), Color(0xFF323739), Color(0xFF1B1E20)), w * 0.66f, w))
        drawPath(right, Color(0x22FFFFFF), style = Stroke(1.5f))
        // ceiling shade
        drawRect(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent), 0f, h * 0.3f))

        // pedestal
        val ped = Path().apply {
            moveTo(cx - w * 0.2f, h)
            cubicTo(cx - w * 0.17f, h * 0.9f, cx - w * 0.15f, top + h * 0.05f, cx - w * 0.12f, top + h * 0.02f)
            lineTo(cx + w * 0.12f, top + h * 0.02f)
            cubicTo(cx + w * 0.15f, top + h * 0.05f, cx + w * 0.17f, h * 0.9f, cx + w * 0.2f, h)
            close()
        }
        drawPath(ped, Brush.verticalGradient(listOf(Color(0xFF3E4448), Color(0xFF1B1F21), Color(0xFF0A0B0C)), top, h))
        // disc stand
        val dw = w * 0.15f; val dh = h * 0.028f
        drawOval(Color(0xFF050505), Offset(cx - dw, top + h * 0.005f), Size(dw * 2, dh * 2))
        drawRect(Color(0xFF050505), Offset(cx - dw, top + dh), Size(dw * 2, h * 0.012f))
        drawOval(Color.Black, Offset(cx - dw, top - dh * 0.1f), Size(dw * 2, dh * 2))
        drawOval(Color(0x55CFEFFF), Offset(cx - dw, top - dh * 0.1f), Size(dw * 2, dh * 2), style = Stroke(1.5f))
        // glow on the disc
        val ga = 0.38f - 0.12f * bob
        drawOval(
            Brush.radialGradient(listOf(Color(0xFF4DEBFF).copy(alpha = ga), Color.Transparent), Offset(cx, top + dh * 0.9f), dw),
            Offset(cx - dw, top - dh * 0.1f), Size(dw * 2, dh * 2),
        )
        // gem
        drawGem(Offset(cx, gy), r, phase, glow = true, twinkle = tw)

        // fade into the page
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), h * 0.86f, h))
    }
}

/** Gold flame drawn from a path. */
internal fun flamePath(w: Float, h: Float): Path = Path().apply {
    moveTo(w * 0.5f, 0f)
    cubicTo(w * 0.56f, h * 0.22f, w * 0.96f, h * 0.38f, w * 0.92f, h * 0.67f)
    cubicTo(w * 0.9f, h * 0.9f, w * 0.72f, h, w * 0.5f, h)
    cubicTo(w * 0.28f, h, w * 0.1f, h * 0.9f, w * 0.08f, h * 0.66f)
    cubicTo(w * 0.06f, h * 0.5f, w * 0.18f, h * 0.38f, w * 0.3f, h * 0.28f)
    cubicTo(w * 0.3f, h * 0.42f, w * 0.38f, h * 0.5f, w * 0.43f, h * 0.5f)
    cubicTo(w * 0.38f, h * 0.3f, w * 0.44f, h * 0.12f, w * 0.5f, 0f)
    close()
}

@Composable
fun FlameIcon(width: Dp, modifier: Modifier = Modifier, active: Boolean = true) {
    val inf = rememberInfiniteTransition(label = "flame")
    val flick by inf.animateFloat(0.96f, 1.05f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "f")
    val glowA by inf.animateFloat(0.5f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")
    Canvas(modifier.size(width, width * 1.25f)) {
        val w = size.width; val h = size.height
        if (active) {
            drawCircle(
                Brush.radialGradient(listOf(Color(0x66F59E0B).copy(alpha = 0.45f * glowA), Color.Transparent), Offset(w / 2, h * 0.62f), w * 1.0f),
                w * 1.0f, Offset(w / 2, h * 0.62f),
            )
        }
        scale(1f, if (active) flick else 1f, pivot = Offset(w / 2, h)) {
            val outer = flamePath(w, h)
            drawPath(
                outer,
                Brush.verticalGradient(
                    if (active) listOf(Color(0xFFFFE9A6), Color(0xFFF5C451), Color(0xFFEF8A1B)) else listOf(Color(0xFF555555), Color(0xFF333333)),
                ),
            )
            val iw = w * 0.5f; val ih = h * 0.55f
            scale(1f, 1f, pivot = Offset(w / 2, h)) {
                translate(w * 0.25f, h * 0.43f) {
                    drawPath(
                        flamePath(iw, ih),
                        Brush.verticalGradient(
                            if (active) listOf(Color(0xFFFFF7DA), Color(0xFFFFD36E)) else listOf(Color(0xFF444444), Color(0xFF2A2A2A)),
                        ),
                    )
                }
            }
        }
    }
}
