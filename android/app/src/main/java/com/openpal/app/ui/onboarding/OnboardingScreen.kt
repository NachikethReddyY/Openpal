package com.openpal.app.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.data.*
import com.openpal.app.service.Permissions
import com.openpal.app.ui.components.*
import com.openpal.app.ui.theme.OP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun Gem(modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "gem")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
    val pulse by inf.animateFloat(0.96f, 1.04f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "p")
    Canvas(modifier) {
        val c = center; val r = size.minDimension * 0.34f * pulse
        val a = t * 2 * PI.toFloat()
        drawCircle(Brush.radialGradient(listOf(Color(0x55B8F5C8), Color(0x22A5F3FC), Color.Transparent), c, r * 2.3f), r * 2.3f, c)
        val path = Path()
        val n = 140
        for (i in 0..n) {
            val th = i.toFloat() / n * 2 * PI.toFloat()
            val w = 1f + 0.09f * sin(3 * th + a) + 0.05f * cos(2 * th - 2 * a) + 0.03f * sin(5 * th + 3 * a)
            val x = c.x + r * w * cos(th); val y = c.y + r * w * sin(th)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, Brush.sweepGradient(
            listOf(Color(0xFFB8F5C8), Color(0xFFA5F3FC), Color(0xFFC4B5FD), Color(0xFFFBCFE8), Color(0xFFFDE68A), Color(0xFFB8F5C8)), c))
        drawPath(path, Brush.radialGradient(listOf(Color(0x66FFFFFF), Color(0x00FFFFFF), Color(0x55000000)), c - Offset(r * 0.3f, r * 0.35f), r * 1.5f))
        drawCircle(Color(0x88FFFFFF), r * 0.12f, c + Offset(-r * 0.38f + 6f * sin(a), -r * 0.42f))
        drawCircle(Color(0x44FFFFFF), r * 0.3f, c + Offset(-r * 0.4f, -r * 0.45f), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
    }
}

@Composable
private fun Dots(count: Int, index: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == index) 26.dp else 8.dp, label = "dot")
            Box(Modifier.height(8.dp).width(w).clip(CircleShape).background(if (i == index) OP.Mint else Color(0xFF333333)))
        }
    }
}

@Composable
private fun PickStep(title: String, sub: String, selected: Set<String>, onToggle: (String) -> Unit, onContinue: () -> Unit) {
    val apps by AppCatalog.apps.collectAsState()
    var q by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current
    val shown = remember(apps, q) { apps.filter { it.label.contains(q, true) } }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Text(title, color = OP.Text, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
        Text(sub, color = OP.TextDim, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp, bottom = 14.dp))
        OutlinedTextField(
            q, { q = it }, placeholder = { Text("Search apps", color = OP.TextDim) }, singleLine = true,
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(50),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = OP.Text, unfocusedTextColor = OP.Text, focusedBorderColor = OP.MintDeep, unfocusedBorderColor = Color(0xFF2A2A2A), cursorColor = OP.Mint),
        )
        VSpace(8.dp)
        LazyColumn(Modifier.weight(1f)) {
            items(shown, key = { it.pkg }) { app ->
                val on = app.pkg in selected
                Row(
                    Modifier.fillMaxWidth().bouncyClick { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle(app.pkg) }.padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(app.pkg, 44.dp)
                    Text(app.label, color = OP.Text, fontSize = 17.sp, modifier = Modifier.weight(1f).padding(horizontal = 14.dp), maxLines = 1)
                    val bg by animateColorAsState(if (on) OP.Mint else Color(0xFF1C1C1C), label = "chk")
                    Box(Modifier.size(28.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                        if (on) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        VSpace(10.dp)
        PrimaryButton("Continue (${selected.size})", onClick = onContinue)
        VSpace(16.dp)
    }
}

@Composable
private fun PermCard(title: String, sub: String, granted: Boolean, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().bouncyClick(!granted, onClick)) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = OP.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text(sub, color = OP.TextDim, fontSize = 15.sp, modifier = Modifier.padding(top = 3.dp))
            }
            val bg by animateColorAsState(if (granted) OP.Mint else Color(0xFF262626), label = "perm")
            Box(Modifier.size(34.dp).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
                if (granted) Icon(Icons.Default.Check, null, tint = Color.Black, modifier = Modifier.size(20.dp))
                else Text("›", color = OP.TextDim, fontSize = 22.sp)
            }
        }
    }
}

@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val apps by AppCatalog.apps.collectAsState()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var distracting by remember { mutableStateOf(setOf<String>()) }
    var allowed by remember { mutableStateOf(setOf<String>()) }
    var initialised by remember { mutableStateOf(false) }
    LaunchedEffect(apps) {
        if (!initialised && apps.isNotEmpty()) {
            val inst = apps.map { it.pkg }.toSet()
            distracting = DEFAULT_DISTRACTING.filter { it in inst }.toSet()
            allowed = DEFAULT_ALLOWED.filter { it in inst }.toSet()
            initialised = true
        }
    }
    var usage by remember { mutableStateOf(false) }
    var acc by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            withContext(Dispatchers.IO) { usage = Permissions.usageGranted(ctx); acc = Permissions.accessibilityEnabled(ctx) }
            delay(1000)
        }
    }
    fun next() { haptic.performHapticFeedback(HapticFeedbackType.LongPress); step++ }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(vertical = 18.dp)) { Dots(4, step) }
            AnimatedContent(
                targetState = step, modifier = Modifier.weight(1f),
                transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 3 } + fadeOut()) }, label = "steps",
            ) { s ->
                when (s) {
                    0 -> Column(Modifier.fillMaxSize().padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(Modifier.weight(1f))
                        Gem(Modifier.size(300.dp))
                        VSpace(10.dp)
                        Text("OpenPal", color = OP.Text, fontSize = 48.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.5).sp)
                        VSpace(10.dp)
                        Text("Take back your time. Block the apps that steal your focus.", color = OP.TextDim, fontSize = 18.sp, textAlign = TextAlign.Center, lineHeight = 25.sp)
                        Spacer(Modifier.weight(1f))
                        GradientButton("Get started", Modifier.fillMaxWidth()) { next() }
                        VSpace(20.dp)
                    }
                    1 -> PickStep("Pick your distractions", "Apps you want to block during focus.", distracting,
                        { distracting = if (it in distracting) distracting - it else distracting + it }, ::next)
                    2 -> PickStep("Always allowed", "Essentials that are never blocked.", allowed,
                        { allowed = if (it in allowed) allowed - it else allowed + it }, ::next)
                    else -> Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                        Text("Permissions", color = OP.Text, fontSize = 34.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
                        Text("OpenPal needs two switches to work.", color = OP.TextDim, fontSize = 16.sp, modifier = Modifier.padding(top = 4.dp, bottom = 22.dp))
                        PermCard("Usage access", "See your screen time", usage) { Permissions.openUsage(ctx) }
                        VSpace(14.dp)
                        PermCard("Accessibility", "Lets OpenPal block apps. Nothing leaves your phone.", acc) { Permissions.openAccessibility(ctx) }
                        Spacer(Modifier.weight(1f))
                        if (!(usage && acc)) Text("You can do this later", color = OP.TextDim, fontSize = 14.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp))
                        PrimaryButton("Finish") {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            Store.completeOnboarding(distracting.toList(), allowed.toList()); onDone()
                        }
                        VSpace(16.dp)
                    }
                }
            }
        }
    }
}
