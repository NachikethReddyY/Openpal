package com.openpal.app.ui.block

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.engine.BlockDecision
import com.openpal.app.engine.BlockEngine
import com.openpal.app.engine.BlockKind
import com.openpal.app.ui.components.*
import com.openpal.app.ui.theme.OP
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
private fun SmokeBackdrop() {
    val t by rememberInfiniteTransition(label = "smoke").animateFloat(0f, 1f, infiniteRepeatable(tween(40000, easing = LinearEasing)), label = "t")
    val grain = remember { val r = Random(5); List(260) { Offset(r.nextFloat(), r.nextFloat()) } }
    Canvas(Modifier.fillMaxSize()) {
        drawRect(Color(0xFF050505))
        val a = t * 2 * PI.toFloat()
        for (i in 0 until 7) {
            val ph = i * 0.9f
            val c = Offset(size.width * (0.5f + 0.4f * sin(a + ph)), size.height * (0.5f + 0.38f * cos(a * (1 + i % 2) + ph * 1.7f)))
            val r = size.width * (0.5f + 0.15f * ((i * 3) % 4) / 3f)
            val g = 0.10f + 0.03f * (i % 3)
            drawCircle(Brush.radialGradient(listOf(Color(g, g, g * 1.05f, 0.75f), Color.Transparent), c, r), r, c)
        }
        drawRect(Brush.verticalGradient(listOf(Color(0x99000000), Color.Transparent, Color(0xCC000000))))
        for (g in grain) drawCircle(Color(0x16FFFFFF), 1f, Offset(g.x * size.width, g.y * size.height))
    }
}

private enum class Phase { Idle, Breathing, Choose }

@Composable
fun BlockScreen(
    appLabel: String,
    appIcon: ImageBitmap?,
    decision: BlockDecision,
    unblocksToday: Int,
    onClose: () -> Unit,
    onUnblock: (Int) -> Unit,
    onOpenApp: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var phase by remember { mutableStateOf(Phase.Idle) }
    var elapsed by remember { mutableLongStateOf(0L) }

    LaunchedEffect(phase) {
        if (phase == Phase.Breathing) {
            val start = withFrameNanos { it }
            while (true) {
                val e = (withFrameNanos { it } - start) / 1_000_000L
                elapsed = e
                if (e >= 10_000) break
            }
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            phase = Phase.Choose
        }
    }

    val headline = when (decision.kind) {
        BlockKind.SESSION -> "You're in ${decision.sourceName}"
        BlockKind.SCHEDULE -> "${decision.sourceName} is on"
        BlockKind.TIME_LIMIT -> "You've hit your limit"
        BlockKind.OPEN_LIMIT -> "No more opens today"
        BlockKind.NEVER_ALLOWED -> "This is never allowed"
    }
    val sub = buildString {
        when (decision.kind) {
            BlockKind.TIME_LIMIT, BlockKind.OPEN_LIMIT -> if (decision.detail.isNotBlank()) append(decision.detail)
            BlockKind.NEVER_ALLOWED -> append("$appLabel is always blocked.")
            else -> append("$appLabel is blocked.")
        }
        decision.until?.let {
            val left = it - System.currentTimeMillis()
            if (left > 0) { if (isNotEmpty()) append("  "); append("Back in ${BlockEngine.formatDuration(left)}") }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        SmokeBackdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.6f))
            Wordmark(34f)
            Spacer(Modifier.weight(0.5f))
            AnimatedContent(phase, transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(250)) }, modifier = Modifier.weight(5f), label = "phase") { p ->
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (p) {
                        Phase.Idle -> {
                            Spacer(Modifier.weight(1f))
                            if (appIcon != null) {
                                Image(appIcon, null, Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).alpha(0.55f),
                                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }))
                                VSpace(22.dp)
                            }
                            Text(
                                if (decision.kind == BlockKind.SESSION || decision.kind == BlockKind.SCHEDULE) "Take a breath.\n$headline" else "Take a breath.\n$headline",
                                color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 42.sp, letterSpacing = (-1).sp,
                            )
                            VSpace(14.dp)
                            Text(sub, color = Color(0xFF8C8C8C), fontSize = 17.sp, textAlign = TextAlign.Center, lineHeight = 24.sp)
                            Spacer(Modifier.weight(1.2f))
                        }
                        Phase.Breathing -> {
                            val e = elapsed
                            val cycle = (e % 5000) / 5000f
                            val inhale = cycle < 0.5f
                            val k = if (inhale) cycle * 2 else (1 - cycle) * 2
                            val ease = 0.5f - 0.5f * cos(k * PI.toFloat())
                            val secs = ((10_000 - e + 999) / 1000).coerceIn(0, 10)
                            Spacer(Modifier.weight(1f))
                            Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
                                Canvas(Modifier.fillMaxSize()) {
                                    val r = size.minDimension / 2 * (0.45f + 0.55f * ease)
                                    drawCircle(Brush.radialGradient(listOf(Color(0x66B8F5C8), Color.Transparent), center, r * 1.4f), r * 1.4f, center)
                                    drawCircle(Brush.radialGradient(listOf(Color(0x55FFFFFF), Color(0x15FFFFFF)), center, r), r, center)
                                    drawCircle(Color(0x66FFFFFF), r, center, style = androidx.compose.ui.graphics.drawscope.Stroke(2f))
                                }
                                Text("$secs", color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Light)
                            }
                            VSpace(24.dp)
                            Text(if (inhale) "Breathe in…" else "Breathe out…", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                            VSpace(14.dp)
                            Text("Cancel", color = Color(0xFF8C8C8C), fontSize = 16.sp, modifier = Modifier.bouncyClick { phase = Phase.Idle }.padding(12.dp))
                            Spacer(Modifier.weight(1.2f))
                        }
                        Phase.Choose -> {
                            Spacer(Modifier.weight(1f))
                            Text("How long do you need?", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            VSpace(8.dp)
                            Text("Be intentional with $appLabel.", color = Color(0xFF8C8C8C), fontSize = 16.sp)
                            VSpace(28.dp)
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                for (m in listOf(5, 15)) {
                                    Box(
                                        Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(50)).background(Color(0xFF1E1E1E))
                                            .bouncyClick { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onUnblock(m) },
                                        contentAlignment = Alignment.Center,
                                    ) { Text("$m minutes", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium) }
                                }
                            }
                            VSpace(14.dp)
                            Text("Never mind", color = Color(0xFF8C8C8C), fontSize = 16.sp, modifier = Modifier.bouncyClick { phase = Phase.Idle }.padding(12.dp))
                            Spacer(Modifier.weight(1.2f))
                        }
                    }
                }
            }
            PrimaryButton("Close $appLabel", onClick = onClose)
            VSpace(8.dp)
            if (decision.canUnblock) {
                if (phase == Phase.Idle) Text("Unblock", color = Color(0xFFBDBDBD), fontSize = 17.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.bouncyClick { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); elapsed = 0; phase = Phase.Breathing }.padding(horizontal = 24.dp, vertical = 12.dp))
                else Spacer(Modifier.height(48.dp))
                if (unblocksToday > 0) Text("Unblocked $unblocksToday ${if (unblocksToday == 1) "time" else "times"} today", color = Color(0xFF5A5A5A), fontSize = 13.sp)
            } else {
                Text("Hard mode — no unblocks allowed", color = Color(0xFF5A5A5A), fontSize = 14.sp, modifier = Modifier.padding(vertical = 14.dp))
            }
            VSpace(10.dp)
            Row(Modifier.bouncyClick(onClick = onOpenApp).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Blocked by ", color = Color(0xFF6A6A6A), fontSize = 13.sp)
                OpenPalMark(size = 14.dp, color = Color(0xFF9A9A9A), stroke = 2.dp)
                Text(" OpenPal", color = Color(0xFF9A9A9A), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            VSpace(6.dp)
        }
    }
}
