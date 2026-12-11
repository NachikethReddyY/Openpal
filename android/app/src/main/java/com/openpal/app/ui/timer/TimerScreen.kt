package com.openpal.app.ui.timer

import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Timer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.BottomBarHeight
import com.openpal.app.data.FocusSession
import com.openpal.app.data.Store
import com.openpal.app.engine.BlockEngine
import com.openpal.app.ui.components.*
import com.openpal.app.ui.theme.OP
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private fun fmtMinutes(m: Int): String = when {
    m < 60 -> "${m}m"
    m % 60 == 0 -> "${m / 60}h"
    else -> "${m / 60}h ${m % 60}m"
}

// ---------------------------------------------------------------- seven segment

private val MASKS = intArrayOf(
    0b0111111, 0b0000110, 0b1011011, 0b1001111, 0b1100110, 0b1101101, 0b1111101, 0b0000111, 0b1111111, 0b1101111,
) // bits: a b c d e f g

private fun DrawScope.drawDigit(d: Int, ox: Float, oy: Float, w: Float, h: Float, th: Float, on: Color, off: Color, lit: Boolean) {
    val skew = 0.1f
    fun p(x: Float, y: Float) = Offset(ox + x + (h - y) * skew, oy + y)
    fun hSeg(y: Float, bit: Int) {
        val x0 = th * 0.55f; val x1 = w - th * 0.55f
        val path = Path().apply {
            val a = p(x0 - th * 0.35f, y); moveTo(a.x, a.y)
            val b = p(x0 + th * 0.2f, y - th / 2); lineTo(b.x, b.y)
            val c = p(x1 - th * 0.2f, y - th / 2); lineTo(c.x, c.y)
            val dd = p(x1 + th * 0.35f, y); lineTo(dd.x, dd.y)
            val e = p(x1 - th * 0.2f, y + th / 2); lineTo(e.x, e.y)
            val f = p(x0 + th * 0.2f, y + th / 2); lineTo(f.x, f.y)
            close()
        }
        val c = if (lit && (MASKS[d] shr bit) and 1 == 1) on else off
        drawPath(path, c); drawPath(path, c, style = Stroke(th * 0.12f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
    fun vSeg(x: Float, y0: Float, y1: Float, bit: Int) {
        val path = Path().apply {
            val a = p(x, y0 - th * 0.35f); moveTo(a.x, a.y)
            val b = p(x + th / 2, y0 + th * 0.2f); lineTo(b.x, b.y)
            val c = p(x + th / 2, y1 - th * 0.2f); lineTo(c.x, c.y)
            val dd = p(x, y1 + th * 0.35f); lineTo(dd.x, dd.y)
            val e = p(x - th / 2, y1 - th * 0.2f); lineTo(e.x, e.y)
            val f = p(x - th / 2, y0 + th * 0.2f); lineTo(f.x, f.y)
            close()
        }
        val c = if (lit && (MASKS[d] shr bit) and 1 == 1) on else off
        drawPath(path, c); drawPath(path, c, style = Stroke(th * 0.12f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
    val mid = h / 2
    hSeg(th / 2, 0); hSeg(mid, 6); hSeg(h - th / 2, 3)
    vSeg(w - th / 2, th * 0.6f, mid - th * 0.3f, 1); vSeg(w - th / 2, mid + th * 0.3f, h - th * 0.6f, 2)
    vSeg(th / 2, mid + th * 0.3f, h - th * 0.6f, 4); vSeg(th / 2, th * 0.6f, mid - th * 0.3f, 5)
}

private fun DrawScope.drawColon(ox: Float, oy: Float, h: Float, th: Float, c: Color) {
    val skew = 0.1f
    for (y in listOf(h * 0.32f, h * 0.68f)) {
        drawRoundRect(c, Offset(ox + (h - y) * skew - th / 2, oy + y - th / 2), Size(th, th), CornerRadius(th * 0.2f))
    }
}

@Composable
private fun LcdClock(text: String, modifier: Modifier = Modifier) {
    val ink = Color(0xFF16222B)
    val ghost = Color(0x1F16222B)
    Box(
        modifier.fillMaxWidth().height(190.dp)
            .clip(RoundedCornerShape(34.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF2A2A2C), Color(0xFF0A0A0B))))
            .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(34.dp))
            .padding(14.dp),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val r = 22.dp.toPx()
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF9FB4C4), Color(0xFF6F8898))), cornerRadius = CornerRadius(r))
            // inner shadow
            drawRoundRect(Brush.verticalGradient(listOf(Color(0x66000000), Color.Transparent), endY = 36.dp.toPx()), cornerRadius = CornerRadius(r))
            drawRoundRect(Brush.horizontalGradient(listOf(Color(0x33000000), Color.Transparent, Color.Transparent, Color(0x33000000))), cornerRadius = CornerRadius(r))
            // layout
            val chars = text.toList()
            val nd = chars.count { it != ':' }; val nc = chars.count { it == ':' }
            val pad = 22.dp.toPx()
            val avail = size.width - pad * 2
            val gap = 0.28f; val colonW = 0.35f
            var w = avail / (nd + nc * colonW + (chars.size - 1) * gap)
            val maxH = size.height - 44.dp.toPx()
            if (w * 1.9f > maxH) w = maxH / 1.9f
            val h = w * 1.9f; val th = w * 0.2f
            val total = nd * w + nc * colonW * w + (chars.size - 1) * gap * w
            var x = (size.width - total) / 2 - h * 0.05f
            val y = (size.height - h) / 2
            for (ch in chars) {
                if (ch == ':') {
                    drawColon(x, y, h, th, ghost); drawColon(x, y, h, th, ink)
                    x += (colonW + gap) * w
                } else {
                    val d = ch - '0'
                    // shadow, ghost, lit
                    drawDigit(8, x + 2f, y + 3f, w, h, th, ghost, Color(0x14FFFFFF), false)
                    drawDigit(8, x, y, w, h, th, ghost, ghost, false)
                    drawDigit(d, x, y, w, h, th, ink, Color.Transparent, true)
                    x += (1 + gap) * w
                }
            }
            // specular highlight
            val hl = Path().apply {
                addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height * 0.46f, CornerRadius(r), CornerRadius(r), CornerRadius(60f), CornerRadius(60f)))
            }
            drawPath(hl, Brush.verticalGradient(listOf(Color(0x55FFFFFF), Color(0x0AFFFFFF))))
            drawRoundRect(Color(0x33000000), cornerRadius = CornerRadius(r), style = Stroke(2.dp.toPx()))
        }
    }
}

// ---------------------------------------------------------------- hero rocky backdrop

@Composable
private fun RockBackdrop(modifier: Modifier) {
    val blobs = remember {
        val r = Random(11)
        List(46) { Triple(Offset(r.nextFloat(), r.nextFloat()), 0.05f + r.nextFloat() * 0.22f, r.nextFloat()) }
    }
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF2B2B2D), Color(0xFF151516), Color.Black)))
        for ((o, rad, v) in blobs) {
            val c = Offset(o.x * size.width, o.y * size.height * 0.9f)
            val rr = rad * size.width
            val tone = 0.10f + v * 0.12f
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(tone + 0.04f, tone + 0.04f, tone + 0.05f, 0.85f), Color(tone * 0.5f, tone * 0.5f, tone * 0.55f, 0f)),
                    center = c - Offset(rr * 0.2f, rr * 0.25f), radius = rr,
                ),
                radius = rr, center = c,
            )
        }
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = size.height * 0.55f))
    }
}

// ---------------------------------------------------------------- preset cards

private class Preset(val title: String, val minutes: Int, val art: Int)
private class Detox(val title: String, val tag: String, val minutes: Int, val label: String, val art: Int)

private val FOR_YOU = listOf(
    Preset("Deep study", 90, 0), Preset("Commute", 45, 1), Preset("Workout", 60, 2),
    Preset("Reading", 30, 3), Preset("Creative flow", 120, 4),
)
private val DETOX = listOf(
    Detox("Touch grass", "8 hours", 8 * 60, "8 hours", 0),
    Detox("Quiet day", "1 day", 24 * 60, "1 day", 1),
    Detox("Dopamine bath", "3 days", 3 * 24 * 60, "3 days", 2),
    Detox("The retreat", "5 days", 5 * 24 * 60, "5 days", 3),
)

private fun DrawScope.artForYou(kind: Int, t: Float) {
    val w = size.width; val h = size.height
    val grads = listOf(
        listOf(Color(0xFF1B2A6B), Color(0xFF5B5BD6), Color(0xFFBFA8FF)),
        listOf(Color(0xFF3A2A5E), Color(0xFFD9778A), Color(0xFFFFC9A3)),
        listOf(Color(0xFF2A2F6B), Color(0xFFE56BA8), Color(0xFFFFE08A)),
        listOf(Color(0xFF15414A), Color(0xFF4DB7A0), Color(0xFFE8F5C8)),
        listOf(Color(0xFF3B1F66), Color(0xFF8E5CF0), Color(0xFF6CE0F5)),
    )
    drawRect(Brush.verticalGradient(grads[kind]))
    val sh = sin(t * 2 * PI).toFloat()
    // light haze
    drawCircle(
        Brush.radialGradient(listOf(Color(0x88FFFFFF), Color.Transparent), center = Offset(w * (0.5f + 0.08f * sh), h * 0.38f), radius = w * 0.7f),
        radius = w * 0.7f, center = Offset(w * (0.5f + 0.08f * sh), h * 0.38f),
    )
    when (kind) {
        0 -> { // books
            val cols = listOf(Color(0xCC1B2A6B), Color(0xCC8E7CFF), Color(0xCCD5C8FF), Color(0xCC3D4BB5))
            var x = w * 0.18f
            for (i in 0..5) {
                val bw = w * 0.07f; val bh = h * (0.16f + 0.05f * ((i * 7) % 4))
                drawRoundRect(cols[i % 4], Offset(x, h * 0.72f - bh), Size(bw, bh), CornerRadius(6f)); x += bw + w * 0.015f
            }
            drawRoundRect(Color(0xCCFFFFFF), Offset(w * 0.2f, h * 0.72f), Size(w * 0.6f, 8.dp.toPx()), CornerRadius(8f))
        }
        1 -> for (i in 0..3) drawLine(Color(0x55FFFFFF), Offset(0f, h * (0.6f + i * 0.07f)), Offset(w, h * (0.58f + i * 0.07f + 0.02f * sh)), 3.dp.toPx())
        2 -> { // runner suggestion
            val c = Color(0xDD1A1030); val cx = w * 0.5f + 8 * sh; val cy = h * 0.55f
            drawCircle(c, 12.dp.toPx(), Offset(cx + 10, cy - 52.dp.toPx()))
            drawLine(c, Offset(cx, cy - 36.dp.toPx()), Offset(cx - 10, cy + 2.dp.toPx()), 9.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(cx - 10, cy + 2.dp.toPx()), Offset(cx + 22, cy + 30.dp.toPx()), 8.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(cx - 10, cy + 2.dp.toPx()), Offset(cx - 34, cy + 28.dp.toPx()), 8.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(cx - 4, cy - 28.dp.toPx()), Offset(cx + 26, cy - 14.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(cx - 4, cy - 28.dp.toPx()), Offset(cx - 28, cy - 8.dp.toPx()), 7.dp.toPx(), StrokeCap.Round)
        }
        3 -> {
            val p = Path().apply {
                moveTo(w * 0.5f, h * 0.6f); cubicTo(w * 0.35f, h * 0.5f, w * 0.2f, h * 0.55f, w * 0.2f, h * 0.7f)
                lineTo(w * 0.5f, h * 0.7f); lineTo(w * 0.8f, h * 0.7f); cubicTo(w * 0.8f, h * 0.55f, w * 0.65f, h * 0.5f, w * 0.5f, h * 0.6f)
            }
            drawPath(p, Color(0xBBFFFFFF)); drawLine(Color(0x88104040), Offset(w * 0.5f, h * 0.6f), Offset(w * 0.5f, h * 0.7f), 3f)
        }
        else -> for (i in 0..6) {
            val a = i * 0.9f + t * 6.28f
            drawCircle(Color(0x33FFFFFF), 16.dp.toPx() + 6.dp.toPx() * sin(a), Offset(w * (0.2f + 0.1f * i), h * (0.6f + 0.08f * cos(a))))
        }
    }
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x99000000)), startY = h * 0.5f))
}

private fun DrawScope.artDetox(kind: Int, t: Float) {
    val w = size.width; val h = size.height
    val sh = sin(t * 2 * PI).toFloat()
    when (kind) {
        0 -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF9FD8F0), Color(0xFFE5F6D0), Color(0xFF7BC95E))))
            drawCircle(Color(0xFFFFF3B0), 30.dp.toPx(), Offset(w * 0.75f, h * 0.2f))
            val r = Random(3)
            for (i in 0..70) {
                val bx = r.nextFloat() * w; val bh = h * (0.18f + r.nextFloat() * 0.25f)
                val base = h * (0.72f + r.nextFloat() * 0.3f)
                val sway = sin(t * 2 * PI + i * 0.7).toFloat() * 14f * (bh / h * 3)
                val path = Path().apply { moveTo(bx - 4f, base); quadraticTo(bx + sway * 0.3f, base - bh * 0.6f, bx + sway, base - bh); quadraticTo(bx + sway * 0.3f + 4f, base - bh * 0.5f, bx + 6f, base) ; close() }
                drawPath(path, Color(0xFF2E8B3A).copy(alpha = 0.6f + 0.4f * r.nextFloat()).let { if (i % 3 == 0) Color(0xFF58B84A) else it })
            }
        }
        1 -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFBFE9E4), Color(0xFFE9F7F0), Color(0xFFCFEFE6))))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF0FBF7)), radius = w * 0.3f, center = Offset(w * 0.6f, h * 0.28f)), w * 0.24f, Offset(w * 0.6f, h * 0.28f))
            val tc = Color(0xFF1F4A44)
            drawRect(tc, Offset(w * 0.28f, h * 0.62f), Size(8.dp.toPx(), h * 0.3f))
            drawCircle(tc, w * 0.15f, Offset(w * 0.28f + 4.dp.toPx() + 3 * sh, h * 0.55f))
            drawCircle(tc, w * 0.1f, Offset(w * 0.2f + 3 * sh, h * 0.62f))
            drawCircle(tc, w * 0.1f, Offset(w * 0.37f + 3 * sh, h * 0.61f))
        }
        2 -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFB8A5F0), Color(0xFFE4C8F5), Color(0xFFF8D9C8))))
            drawRect(Brush.verticalGradient(listOf(Color(0xFFF3D9B5), Color(0xFFE2B98A))), Offset(0f, h * 0.72f), Size(w, h * 0.28f))
            drawRect(Color(0xFF8DD4DB).copy(alpha = 0.6f), Offset(0f, h * 0.66f), Size(w, h * 0.06f + 2f * sh))
            val c = Color(0xFF6A4C9C)
            drawLine(c, Offset(w * 0.4f, h * 0.65f), Offset(w * 0.55f, h * 0.8f), 5.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(w * 0.55f, h * 0.8f), Offset(w * 0.68f, h * 0.7f), 5.dp.toPx(), StrokeCap.Round)
            drawLine(c, Offset(w * 0.4f, h * 0.65f), Offset(w * 0.35f, h * 0.82f), 4.dp.toPx(), StrokeCap.Round)
            drawCircle(Color(0x88FFFFFF), 22.dp.toPx(), Offset(w * 0.25f, h * 0.2f))
        }
        else -> {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFF5C9DD), Color(0xFFD9D4F7), Color(0xFFBFE5F2))))
            drawCircle(Color(0xFFFFFFFF), 26.dp.toPx(), Offset(w * 0.75f, h * 0.2f))
            drawRect(Color(0xFF9CD6D8).copy(alpha = 0.7f), Offset(0f, h * 0.7f), Size(w, h * 0.3f))
            val isl = Path().apply { moveTo(w * 0.15f, h * 0.74f); quadraticTo(w * 0.5f, h * 0.55f + 4f * sh, w * 0.85f, h * 0.74f); close() }
            drawPath(isl, Color(0xFF7CC28A))
            val fl = listOf(Color(0xFFFF8AB5), Color(0xFFFFE066), Color(0xFFFFFFFF))
            for (i in 0..9) drawCircle(fl[i % 3], 4.dp.toPx(), Offset(w * (0.25f + 0.055f * i), h * (0.67f + 0.015f * (i % 3))))
        }
    }
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color(0x88000000)), startY = h * 0.45f))
}

@Composable
private fun GlassPill(text: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(Color(0x33FFFFFF)).border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(50))
            .bouncyClick(onClick = onClick).padding(horizontal = 26.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Text("▶  $text", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Medium) }
}

@Composable
private fun ArtCard(art: DrawScope.(Float) -> Unit, title: String, sub: String?, line: String, pill: String, titleSize: Int = 30, onStart: () -> Unit) {
    val t by rememberInfiniteTransition(label = "art").animateFloat(0f, 1f, infiniteRepeatable(tween(5000, easing = LinearEasing)), label = "t")
    Box(Modifier.width(300.dp).height(360.dp).clip(RoundedCornerShape(36.dp))) {
        Canvas(Modifier.fillMaxSize()) { art(t) }
        Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(28.dp))
            Text(title, color = Color.White, fontSize = titleSize.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = (titleSize + 4).sp)
            if (sub != null) Text(sub, color = Color(0xCCFFFFFF), fontSize = 15.sp, textAlign = TextAlign.Center)
            if (line.isNotEmpty()) androidx.compose.foundation.layout.Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Timer, null, tint = Color(0xDDFFFFFF), modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(line.removePrefix("⏱ "), color = Color(0xDDFFFFFF), fontSize = 16.sp)
            }
            Spacer(Modifier.weight(1f))
            GlassPill(pill, onStart)
        }
    }
}

// ---------------------------------------------------------------- screen

@Composable
fun TimerScreen() {
    val s by Store.state.collectAsState()
    val haptic = LocalHapticFeedback.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val session = s.session
    var done by rememberSaveable { mutableStateOf(false) }
    var tracked by remember { mutableStateOf<FocusSession?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf<Detox?>(null) }

    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(250) } }
    LaunchedEffect(session) {
        if (session != null) { tracked = session; done = false }
        else tracked?.let { if (System.currentTimeMillis() >= it.endsAt - 2000) { done = true; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }; tracked = null }
    }
    LaunchedEffect(session != null && now >= (session?.endsAt ?: Long.MAX_VALUE)) {
        if (session != null && now >= session.endsAt) Store.housekeeping()
    }
    LaunchedEffect(message) { if (message != null) { delay(2500); message = null } }

    val running = session != null
    val remainingMs = if (session != null) (session.endsAt - now).coerceAtLeast(0) else 0L
    val shownSec = if (running) (remainingMs + 999) / 1000 else s.timerMinutes * 60L
    val text = remember(shownSec) {
        val h = shownSec / 3600; val m = (shownSec % 3600) / 60; val sec = shownSec % 60
        if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
    }
    val progress = if (session != null) 1f - remainingMs.toFloat() / (session.endsAt - session.startedAt).coerceAtLeast(1) else 0f

    fun start(minutes: Int, hard: Boolean, name: String, block: Boolean) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        done = false
        Store.startSession(minutes, hardMode = hard, name = name, blockApps = block)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = BottomBarHeight)) {
        Box(Modifier.fillMaxWidth()) {
            RockBackdrop(Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp)) {
                Text("Timer", color = OP.Text, fontSize = 44.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp, modifier = Modifier.padding(start = 4.dp, top = 12.dp))
                VSpace(22.dp)
                LcdClock(if (done && !running) "00:00" else text)
                VSpace(20.dp)

                AnimatedContent(targetState = if (running) 1 else if (done) 2 else 0, label = "mode") { mode ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        when (mode) {
                            0 -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                    CircleIconButton(Icons.Filled.Remove, size = 58.dp) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val m = s.timerMinutes; val n = if (m <= 30) m - 5 else m - 15
                                        Store.update { it.copy(timerMinutes = n.coerceIn(5, 240)) }
                                    }
                                    Box(Modifier.height(58.dp).width(130.dp).clip(RoundedCornerShape(50)).background(Color(0xFF1C1C1C)), contentAlignment = Alignment.Center) {
                                        Text(fmtMinutes(s.timerMinutes), color = OP.Text, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                                    }
                                    CircleIconButton(Icons.Filled.Add, size = 58.dp) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        val m = s.timerMinutes; val n = if (m < 30) m + 5 else m + 15
                                        Store.update { it.copy(timerMinutes = n.coerceIn(5, 240)) }
                                    }
                                }
                                VSpace(16.dp)
                                PrimaryButton("Start", icon = androidx.compose.material.icons.Icons.Filled.PlayArrow) { start(s.timerMinutes, false, "Timer", s.timerBlockApps) }
                                VSpace(14.dp)
                                Chip(
                                    icon = androidx.compose.material.icons.Icons.Filled.Shield,
                                    text = "Block apps   " + if (s.timerBlockApps) "Yes" else "No",
                                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); Store.update { it.copy(timerBlockApps = !it.timerBlockApps) } },
                                )
                            }
                            1 -> {
                                Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color(0xFF262626))) {
                                    Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(OP.CtaGradient))
                                }
                                VSpace(8.dp)
                                Text(session?.name ?: "", color = OP.TextDim, fontSize = 15.sp)
                                VSpace(12.dp)
                                PrimaryButton("Stop") {
                                    if (!Store.endSession()) { message = "Hard mode is on. You can't stop this one." ; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                                }
                            }
                            else -> {
                                Text("Done", color = OP.Text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                                Text("+1 to your streak", color = OP.Mint, fontSize = 16.sp)
                                VSpace(14.dp)
                                PrimaryButton("Nice") { done = false }
                            }
                        }
                    }
                }
                message?.let { Text(it, color = OP.Danger, modifier = Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally)) }
                VSpace(32.dp)
            }
        }

        SectionTitle("For you")
        VSpace(14.dp)
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(FOR_YOU) { p ->
                ArtCard({ t -> artForYou(p.art, t) }, p.title, null, "⏱ ${fmtMinutes(p.minutes)}", fmtMinutes(p.minutes).let { "Start" }) {
                    start(p.minutes, false, p.title, true)
                }
            }
        }
        VSpace(36.dp)
        SectionTitle("Digital detox")
        Text("Choose a longer reset.", color = OP.TextDim, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        VSpace(14.dp)
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(DETOX) { d ->
                ArtCard({ t -> artDetox(d.art, t) }, d.title, "No distracting apps", d.tag, d.label, titleSize = 28) { confirm = d }
            }
        }
        VSpace(16.dp)
    }

    confirm?.let { d ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = OP.Sheet,
            title = { Text("Commit to a ${d.label} detox?", color = OP.Text) },
            text = { Text("Hard mode will be on — no unblocks.", color = OP.TextDim) },
            confirmButton = { TextButton({ start(d.minutes, true, d.title, true); confirm = null }) { Text("Commit", color = OP.Mint) } },
            dismissButton = { TextButton({ confirm = null }) { Text("Cancel", color = OP.TextDim) } },
        )
    }
}
