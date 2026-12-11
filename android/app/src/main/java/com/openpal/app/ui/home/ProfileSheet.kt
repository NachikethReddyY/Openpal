package com.openpal.app.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.openpal.app.data.Store
import com.openpal.app.service.Permissions
import com.openpal.app.ui.components.Chip
import com.openpal.app.ui.components.bouncyClick
import com.openpal.app.ui.theme.OP
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Rounded hexagon avatar outline with a person glyph. */
@Composable
fun HexAvatar(size: Dp, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Box(
        modifier.size(size)
            .then(if (onClick != null) Modifier.bouncyClick(onClick = onClick) else Modifier)
            .drawBehind {
                val c = Offset(this.size.width / 2, this.size.height / 2)
                val r = this.size.minDimension / 2 - 3.dp.toPx()
                val p = Path()
                for (i in 0 until 6) {
                    val a = PI / 3 * i - PI / 2
                    val x = c.x + (cos(a) * r).toFloat(); val y = c.y + (sin(a) * r).toFloat()
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close()
                drawPath(p, Color(0xFF0C1410))
                drawPath(
                    p, OP.Mint,
                    style = Stroke(2.dp.toPx(), join = StrokeJoin.Round, pathEffect = PathEffect.cornerPathEffect(r * 0.28f)),
                )
            },
        contentAlignment = Alignment.Center,
    ) { Icon(Icons.Filled.Person, null, tint = OP.Mint, modifier = Modifier.size(size * 0.5f)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileSheet(onDismiss: () -> Unit) {
    val s by Store.state.collectAsState()
    val ctx = LocalContext.current
    var resume by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resume++; onPauseOrDispose { } }
    val acc = remember(resume) { Permissions.accessibilityEnabled(ctx) }
    val usage = remember(resume) { Permissions.usageGranted(ctx) }

    val streak = Store.streak(s)
    val today = Store.dayKey(System.currentTimeMillis())
    val unblocks = s.unblocksToday[today] ?: 0
    val mins = s.totalFocusMinutes
    val hours = if (mins >= 60) "%.1f".format(mins / 60f) else "0.${(mins * 10 / 60).toInt()}"

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OP.Sheet, shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().background(OP.SheetGradient).verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HexAvatar(72.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text("You", color = OP.Text, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        if (streak > 0) "$streak day streak" else "Start your streak today",
                        color = OP.Gold, style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Text("Your focus", color = OP.Text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Streak", "$streak", "days", Modifier.weight(1f))
                StatTile("Focus time", hours, "hours", Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Sessions", "${s.completedSessions}", "completed", Modifier.weight(1f))
                StatTile("Unblocks", "$unblocks", "today", Modifier.weight(1f))
            }

            // 5-week streak calendar
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF202020)).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Last 5 weeks", color = OP.TextDim, style = MaterialTheme.typography.labelMedium)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                        Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Text(it, color = OP.TextDim, fontSize = 12.sp) }
                    }
                }
                val cal = remember {
                    Calendar.getInstance().apply {
                        val dow = (get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0
                        add(Calendar.DAY_OF_YEAR, -dow - 28)
                    }
                }
                val now = System.currentTimeMillis()
                repeat(5) { w ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(7) { d ->
                            val t = cal.timeInMillis + (w * 7 + d) * Store.DAY + Store.DAY / 4
                            val key = Store.dayKey(t)
                            val future = t > now + Store.DAY / 2
                            val on = key in s.focusDays
                            val isToday = key == today
                            Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier.size(if (on) 22.dp else 18.dp).clip(CircleShape)
                                        .background(if (on) OP.Mint else if (future) Color(0xFF181818) else Color(0xFF2C2C2C))
                                        .then(if (isToday) Modifier.border(2.dp, OP.Mint, CircleShape) else Modifier),
                                )
                            }
                        }
                    }
                }
            }

            Text("Permissions", color = OP.Text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 6.dp))
            PermRow("Accessibility", "Detects and blocks apps", acc) { Permissions.openAccessibility(ctx) }
            PermRow("Usage access", "Powers screen time and limits", usage) { Permissions.openUsage(ctx) }

            Text("How blocking works", color = OP.Text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 6.dp))
            Text(
                "OpenPal uses an Accessibility service to notice when a blocked app or website comes to the front, and instantly covers it with a calm block screen. " +
                    "Usage access lets it measure screen time for limits and your daily score. Everything stays on your device.",
                color = OP.TextDim, style = MaterialTheme.typography.bodyMedium,
            )

            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("About OpenPal", color = OP.Text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text("Version 1.0", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, unit: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF202020)).padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Text(label, color = OP.Mint, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = OP.Text, fontSize = 32.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(6.dp))
            Text(unit, color = OP.TextDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 5.dp))
        }
    }
}

@Composable
private fun PermRow(title: String, sub: String, ok: Boolean, onFix: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF202020)).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = OP.Text, style = MaterialTheme.typography.titleMedium)
            Text(sub, color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
        }
        if (ok) Chip("Enabled", outlined = true) else Chip("Enable", onClick = onFix)
    }
}
