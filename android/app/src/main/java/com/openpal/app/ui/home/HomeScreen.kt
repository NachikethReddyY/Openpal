package com.openpal.app.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.openpal.app.BottomBarHeight
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.ListMode
import com.openpal.app.data.RuleType
import com.openpal.app.data.Store
import com.openpal.app.data.UsageRepo
import com.openpal.app.data.UsageSummary
import com.openpal.app.engine.BlockEngine
import com.openpal.app.service.Permissions
import com.openpal.app.ui.components.AppIcon
import com.openpal.app.ui.components.GlassCard
import com.openpal.app.ui.components.PrimaryButton
import com.openpal.app.ui.components.Wordmark
import com.openpal.app.ui.components.bouncyClick
import com.openpal.app.ui.theme.OP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Calendar
import java.util.Date

private data class Blocked(val pkg: String, val hard: Boolean)

internal fun fmtMillis(ms: Long): String {
    val m = ms / 60_000L
    return when {
        ms in 1..59_999 -> "<1m"
        m < 60 -> "${m}m"
        else -> if (m % 60 == 0L) "${m / 60}h" else "${m / 60}h ${m % 60}m"
    }
}

@Composable
private fun rememberNow(active: Boolean): State<Long> =
    produceState(System.currentTimeMillis(), active) {
        while (active) {
            value = System.currentTimeMillis()
            delay(1000L - value % 1000L + 5L)
        }
    }

private fun clock(ms: Long): String {
    val t = (ms / 1000).coerceAtLeast(0)
    val h = t / 3600; val m = (t % 3600) / 60; val sec = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onNavigateToApps: () -> Unit) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val s by Store.state.collectAsState()
    val catalog by AppCatalog.apps.collectAsState()
    val snack = remember { SnackbarHostState() }

    var usage by remember { mutableStateOf(UsageSummary()) }
    var yesterdayMs by remember { mutableStateOf(0L) }
    var hasPerm by remember { mutableStateOf(true) }
    var resumeKey by remember { mutableIntStateOf(0) }
    var minuteTick by remember { mutableIntStateOf(0) }

    LifecycleResumeEffect(Unit) { resumeKey++; onPauseOrDispose { } }
    LaunchedEffect(resumeKey) {
        while (true) {
            val (u, y, p) = withContext(Dispatchers.IO) {
                val perm = UsageRepo.hasPermission(ctx)
                val today = UsageRepo.usage(ctx)
                val start = UsageRepo.startOfDay()
                val yest = if (perm) UsageRepo.usage(ctx, start - Store.DAY, start).totalMillis else 0L
                Triple(today, yest, perm)
            }
            usage = u; yesterdayMs = y; hasPerm = p; minuteTick++
            Store.housekeeping()
            delay(60_000)
        }
    }

    var showFocus by remember { mutableStateOf(false) }
    var showProfile by remember { mutableStateOf(false) }
    var showScreenTime by remember { mutableStateOf(false) }
    var showUnblock by remember { mutableStateOf(false) }
    var showPromoInfo by remember { mutableStateOf(false) }

    val session = s.session
    val streak = Store.streak(s)

    val blocked: List<Blocked> = remember(s, catalog, minuteTick) {
        val now = System.currentTimeMillis()
        val granted = s.grants.filter { it.until > now }.map { it.pkg }.toSet()
        val map = LinkedHashMap<String, Boolean>()
        session?.let { se ->
            if (se.blockApps && se.mode == ListMode.BLOCK) se.apps.forEach { map[it] = (map[it] == true) || se.hardMode }
        }
        s.rules.filter { it.type == RuleType.SCHEDULE && it.mode == ListMode.BLOCK && BlockEngine.isRuleActive(ctx, it, now) }
            .forEach { r -> r.apps.forEach { map[it] = (map[it] == true) || r.hardMode } }
        map.filter { (p, _) -> AppCatalog.isInstalled(p) && p !in granted }
            .map { (p, h) -> Blocked(p, h || p in s.neverAllowed) }
    }
    val activeRules = remember(s, minuteTick) {
        s.rules.count { BlockEngine.isRuleActive(ctx, it) } + (if (session != null) 1 else 0)
    }

    fun unblock(b: Blocked) {
        if (b.hard) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar("Hard mode is on") }
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            Store.grantUnblock(b.pkg, 5)
            scope.launch { snack.currentSnackbarData?.dismiss(); snack.showSnackbar("${AppCatalog.label(b.pkg)} unblocked for 5 min") }
        }
    }

    val heroH = (LocalConfiguration.current.screenHeightDp * 0.56f).dp

    Box(Modifier.fillMaxSize().background(OP.Black)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = BottomBarHeight + 90.dp),
        ) {
            // ---------- Hero ----------
            Column(Modifier.fillMaxWidth().height(heroH)) {
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    HeroScene(Modifier.fillMaxSize())
                    Box(
                        Modifier.fillMaxWidth().height(170.dp).align(Alignment.BottomCenter)
                            .background(Brush.verticalGradient(listOf(Color.Transparent, OP.Black))),
                    )
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { Wordmark(30f) }
                        StreakBadge(streak)
                        Spacer(Modifier.width(12.dp))
                        HexAvatar(46.dp, onClick = { showProfile = true })
                    }
                }
                StatsRow(usage, yesterdayMs, hasPerm, s.distracting)
            }

            Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (session != null) SessionCard(session.name, session.startedAt, session.endsAt, session.hardMode)

                AnimatedVisibility(
                    !s.dismissedMilestonesPromo,
                    enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically(),
                ) {
                    PromoCard(
                        onDismiss = { Store.update { it.copy(dismissedMilestonesPromo = true) } },
                        onLearn = { showPromoInfo = true },
                    )
                }

                ScreenTimeCard(usage, hasPerm, onOpen = { showScreenTime = true }, onAllow = { Permissions.openUsage(ctx) })

                StreakCard(streak)

                MyAppsCard(blocked, activeRules, onOpen = onNavigateToApps, onUnblock = ::unblock)
            }
        }

        // ---------- Floating pill ----------
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = BottomBarHeight - 6.dp),
        ) {
            FloatingPill(
                session = session, blocked = blocked,
                onFocus = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); showFocus = true },
                onUnblock = { showUnblock = true },
            )
        }
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).padding(bottom = BottomBarHeight + 60.dp))
    }

    if (showFocus) FocusSheet(onDismiss = { showFocus = false })
    if (showProfile) ProfileSheet(onDismiss = { showProfile = false })
    if (showScreenTime) ScreenTimeSheet(usage, hasPerm, onDismiss = { showScreenTime = false })
    if (showUnblock) UnblockSheet(
        blocked, onUnblock = ::unblock, onDismiss = { showUnblock = false },
        onStartFocus = { showUnblock = false; showFocus = true },
    )
    if (showPromoInfo) AlertDialog(
        onDismissRequest = { showPromoInfo = false },
        containerColor = OP.Sheet,
        icon = { GemImage(84.dp) },
        title = { Text("Milestones", color = OP.Text) },
        text = {
            Text(
                "Gems are unlocked by keeping a focus streak. Complete at least one focus session each day and you'll earn new gems at 3, 7, 14 and 30 days in a row. Miss a day and the streak starts over.",
                color = OP.TextDim,
            )
        },
        confirmButton = { TextButton({ showPromoInfo = false }) { Text("Got it", color = OP.Mint) } },
    )
}

// ================= Header / hero pieces =================

@Composable
private fun StreakBadge(streak: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FlameIcon(20.dp, active = streak > 0)
        Spacer(Modifier.width(4.dp))
        Text(
            "$streak", color = if (streak > 0) OP.Gold else OP.TextDim, fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
            style = TextStyle(shadow = androidx.compose.ui.graphics.Shadow(if (streak > 0) OP.Gold.copy(alpha = 0.7f) else Color.Transparent, blurRadius = 18f)),
        )
    }
}

@Composable
private fun StatsRow(usage: UsageSummary, yesterdayMs: Long, hasPerm: Boolean, distracting: List<String>) {
    val totalMin = usage.totalMillis / 60_000L
    val distMin = usage.apps.filter { it.pkg in distracting }.sumOf { it.millis } / 60_000L
    val score = UsageRepo.score(totalMin, distMin)
    val yMin = yesterdayMs / 60_000L
    val ratio = if (totalMin > 0) distMin.toFloat() / totalMin else 0f
    val yScore = UsageRepo.score(yMin, (yMin * ratio).toLong())
    val up = score >= yScore

    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 6.dp), verticalAlignment = Alignment.Top) {
        StatCol("Score", Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$score", color = OP.Text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                if (hasPerm && yesterdayMs > 0) {
                    Spacer(Modifier.width(4.dp))
                    Text(if (up) "▲" else "▼", color = if (up) OP.Mint else OP.Danger, fontSize = 13.sp)
                }
            }
        }
        StatCol("Screen time", Modifier.weight(1f)) {
            Text(if (hasPerm) fmtMillis(usage.totalMillis).let { if (usage.totalMillis < 60_000) "0m" else it } else "—", color = OP.Text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
        }
        StatCol("Culprits", Modifier.weight(1f)) {
            val top = usage.apps.take(3)
            if (top.isEmpty()) Text("—", color = OP.Text, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            else Row {
                top.forEachIndexed { i, a ->
                    AppIcon(a.pkg, 32.dp, modifier = Modifier.offset(x = (-8 * i).dp).border(2.dp, Color.Black, CircleShape))
                }
            }
        }
    }
}

@Composable
private fun StatCol(label: String, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = OP.Mint, style = MaterialTheme.typography.labelMedium)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.height(36.dp), contentAlignment = Alignment.Center) { content() }
    }
}

// ================= Cards =================

@Composable
private fun SessionCard(name: String, startedAt: Long, endsAt: Long, hard: Boolean) {
    val now by rememberNow(true)
    val haptic = LocalHapticFeedback.current
    val remaining = (endsAt - now).coerceAtLeast(0)
    val total = (endsAt - startedAt).coerceAtLeast(1)
    val frac by animateFloatAsState(1f - remaining.toFloat() / total, tween(900), label = "ring")
    LaunchedEffect(remaining <= 0) { if (remaining <= 0) Store.housekeeping() }

    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 9.dp.toPx()
                    val inset = sw / 2
                    val sz = Size(size.width - sw, size.height - sw)
                    drawArc(Color(0xFF232B26), 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(sw))
                    drawArc(
                        Brush.sweepGradient(listOf(OP.Lime, OP.Cyan, OP.Lime), center),
                        -90f, 360f * frac.coerceIn(0.005f, 1f), false, Offset(inset, inset), sz,
                        style = Stroke(sw, cap = StrokeCap.Round),
                    )
                }
                Text(clock(remaining), color = OP.Text, fontSize = if (remaining >= 3_600_000) 18.sp else 22.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text("In focus", color = OP.Mint, style = MaterialTheme.typography.labelMedium)
                Text(name, color = OP.Text, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Ends " + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(endsAt)),
                    color = OP.TextDim, style = MaterialTheme.typography.bodyMedium,
                )
                if (hard) {
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.clip(RoundedCornerShape(50)).background(Color(0x33F5C451)).padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Lock, null, tint = OP.Gold, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Hard mode", color = OP.Gold, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        if (hard) {
            Text(
                "Hard mode — no way out", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        } else {
            PrimaryButton("End session", Modifier.fillMaxWidth()) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                Store.endSession()
            }
        }
    }
}

@Composable
private fun PromoCard(onDismiss: () -> Unit, onLearn: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 20.dp, top = 18.dp, end = 14.dp, bottom = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GemImage(86.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Meet Milestones", color = OP.Text, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text("Unlock gems as your focus streak grows.", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Learn more", onClick = onLearn)
            }
            Box(
                Modifier.align(Alignment.Top).size(36.dp).clip(CircleShape).bouncyClick(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Close, "Dismiss", tint = OP.TextDim, modifier = Modifier.size(20.dp)) }
        }
    }
}

@Composable
private fun AppUsageRow(pkg: String, millis: Long, max: Long) {
    val f by animateFloatAsState(if (max > 0) millis.toFloat() / max else 0f, tween(700), label = "bar")
    Row(verticalAlignment = Alignment.CenterVertically) {
        AppIcon(pkg, 40.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(AppCatalog.label(pkg), color = OP.Text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Color(0xFF1E1E1E))) {
                Box(Modifier.fillMaxWidth(f.coerceIn(0.02f, 1f)).height(6.dp).clip(CircleShape).background(OP.Mint))
            }
        }
        Spacer(Modifier.width(14.dp))
        Text(fmtMillis(millis), color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun ScreenTimeCard(usage: UsageSummary, hasPerm: Boolean, onOpen: () -> Unit, onAllow: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().animateContentSize(), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Screen time", color = OP.Text, style = MaterialTheme.typography.titleLarge)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = OP.TextDim)
        }
        Spacer(Modifier.height(10.dp))
        if (!hasPerm) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF1C1C1C)).bouncyClick(onClick = onAllow).padding(18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Allow usage access to see screen time", color = OP.Text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = OP.Mint)
            }
        } else {
            Text(
                if (usage.totalMillis < 60_000) "0m" else fmtMillis(usage.totalMillis),
                color = OP.Text, fontSize = 52.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1.5).sp,
            )
            Text("Today", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF242424)))
            Spacer(Modifier.height(18.dp))
            val top = usage.apps.take(5)
            if (top.isEmpty()) {
                Text("No app usage yet today.", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
            } else {
                val max = top.first().millis
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    top.forEach { AppUsageRow(it.pkg, it.millis, max) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScreenTimeSheet(usage: UsageSummary, hasPerm: Boolean, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var week by remember { mutableStateOf(List(7) { 0L }) }
    LaunchedEffect(Unit) { week = withContext(Dispatchers.IO) { UsageRepo.week(ctx) } }
    val maxW = (week.maxOrNull() ?: 0L).coerceAtLeast(1)
    val letters = remember {
        val c = Calendar.getInstance()
        (6 downTo 0).map { i ->
            val cc = c.clone() as Calendar; cc.add(Calendar.DAY_OF_YEAR, -i)
            "SMTWTFS"[cc.get(Calendar.DAY_OF_WEEK) - 1].toString()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OP.Sheet, shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().background(OP.SheetGradient).verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp).padding(bottom = 24.dp).navigationBarsPadding(),
        ) {
            Text("Screen time", color = OP.Text, style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text("Today  ${fmtMillis(usage.totalMillis)}", color = OP.TextDim, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(20.dp))
            if (!hasPerm) {
                Text("Allow usage access to see your screen time.", color = OP.TextDim)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Allow usage access") { Permissions.openUsage(ctx) }
            } else {
                Row(
                    Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF202020)).padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom,
                ) {
                    week.forEachIndexed { i, v ->
                        val f by animateFloatAsState(v.toFloat() / maxW, tween(700), label = "wk")
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                            Text(
                                if (v >= 60) "${v / 60}h" else "${v}m", color = if (i == 6) OP.Mint else OP.TextDim, fontSize = 11.sp,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier.width(22.dp).height((110 * f).coerceAtLeast(4f).dp).clip(RoundedCornerShape(8.dp))
                                    .background(if (i == 6) Brush.verticalGradient(listOf(OP.Lime, OP.MintDeep)) else Brush.verticalGradient(listOf(Color(0xFF4A5A50), Color(0xFF2B352F)))),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(letters[i], color = if (i == 6) OP.Text else OP.TextDim, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Text("All apps", color = OP.Text, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(14.dp))
                val max = usage.apps.firstOrNull()?.millis ?: 0L
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    usage.apps.forEach { AppUsageRow(it.pkg, it.millis, max) }
                    if (usage.apps.isEmpty()) Text("No app usage yet today.", color = OP.TextDim)
                }
            }
        }
    }
}

private fun streakCopy(n: Int): Pair<String, String> = when {
    n <= 0 -> "Start your streak" to "Finish a focus session today and light your first flame."
    n <= 2 -> "First steps" to "Every journey starts somewhere. Come back tomorrow to keep it burning."
    n <= 6 -> "Building rhythm" to "A pattern is forming. Stick with it, this is where change begins."
    n <= 9 -> "One week strong" to "Seven days of showing up. Your focus is becoming a habit."
    n <= 13 -> "Double digits" to "Ten days in. You're not trying anymore, you're becoming someone new."
    n <= 29 -> "Unstoppable" to "Two weeks and counting. Distractions are losing their grip on you."
    else -> "Legendary focus" to "A month of intention. This is who you are now."
}

@Composable
private fun StreakCard(streak: Int) {
    val (title, body) = streakCopy(streak)
    GlassCard(Modifier.fillMaxWidth().animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = OP.Text, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(8.dp))
                Text(body, color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.width(16.dp))
            Box(contentAlignment = Alignment.Center) {
                FlameIcon(84.dp, active = streak > 0)
                Text(
                    "$streak", color = Color(0xFF3A2200), fontSize = 34.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.offset(y = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun MyAppsCard(blocked: List<Blocked>, activeRules: Int, onOpen: () -> Unit, onUnblock: (Blocked) -> Unit) {
    Box(Modifier.fillMaxWidth()) {
        GlassCard(Modifier.fillMaxWidth(), padding = PaddingValues(start = 24.dp, top = 24.dp, end = 24.dp, bottom = 52.dp), onClick = onOpen) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("My apps", color = OP.Text, style = MaterialTheme.typography.titleLarge)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = OP.TextDim)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Verified, null, tint = OP.Mint, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "$activeRules ${if (activeRules == 1) "rule is" else "rules are"} active",
                    color = OP.Text, style = MaterialTheme.typography.bodyLarge,
                )
            }
            Spacer(Modifier.height(22.dp))
            if (blocked.isEmpty()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    repeat(3) { i ->
                        Box(
                            Modifier.size(62.dp).clip(CircleShape).background(Color(0xFF191919)).border(2.dp, Color(0xFF2A2A2A), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { if (i == 1) Icon(Icons.Filled.Check, null, tint = OP.Mint, modifier = Modifier.size(28.dp)) }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text("No apps are blocked", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    blocked.take(3).forEach { b ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            AppIcon(b.pkg, 68.dp, locked = true, ring = true)
                            Spacer(Modifier.height(8.dp))
                            Text(AppCatalog.label(b.pkg), color = OP.Text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "Unblock", color = OP.Mint, style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.bouncyClick { onUnblock(b) }.padding(vertical = 6.dp, horizontal = 8.dp),
                            )
                        }
                    }
                }
            }
        }
        PrimaryButton("Manage apps", Modifier.align(Alignment.BottomCenter).offset(y = (-18).dp), onClick = onOpen)
    }
}

// ================= Floating pill =================

@Composable
private fun FloatingPill(session: com.openpal.app.data.FocusSession?, blocked: List<Blocked>, onFocus: () -> Unit, onUnblock: () -> Unit) {
    val shape = RoundedCornerShape(50)
    val showUnblock = session == null && blocked.isNotEmpty()
    val now by rememberNow(session != null)
    Row(
        Modifier
            .shadow(24.dp, shape, ambientColor = OP.Mint, spotColor = OP.MintDeep)
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF0E2A1C), Color(0xFF143D2E))))
            .border(BorderStroke(1.5.dp, Brush.horizontalGradient(listOf(OP.Lime, OP.Cyan.copy(alpha = 0.8f), OP.MintDeep))), shape)
            .bouncyClick(onClick = if (showUnblock) onUnblock else onFocus)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            session != null -> {
                Icon(Icons.Filled.Lock, null, tint = OP.Lime, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(clock((session.endsAt - now).coerceAtLeast(0)), color = OP.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
            }
            showUnblock -> {
                Row {
                    repeat(2) { i ->
                        Box(
                            Modifier.offset(x = (-8 * i).dp).size(28.dp).clip(CircleShape).background(Color(0xFF1D3A2B)).border(2.dp, Color(0xFF0E2A1C), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Filled.Lock, null, tint = OP.Mint, modifier = Modifier.size(14.dp)) }
                    }
                }
                Spacer(Modifier.width(2.dp))
                Text("+${blocked.size}", color = OP.Mint, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.width(10.dp))
                Text("Unblock apps", color = OP.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
            else -> {
                Icon(Icons.Filled.PlayArrow, null, tint = OP.Text, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start to focus", color = OP.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = OP.Text, modifier = Modifier.size(22.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnblockSheet(blocked: List<Blocked>, onUnblock: (Blocked) -> Unit, onDismiss: () -> Unit, onStartFocus: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OP.Sheet, shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().background(OP.SheetGradient).verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Blocked right now", color = OP.Text, style = MaterialTheme.typography.headlineMedium)
            Text("Unblock gives you 5 minutes in an app.", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
            blocked.forEach { b ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF202020)).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(b.pkg, 44.dp, locked = true)
                    Spacer(Modifier.width(14.dp))
                    Text(AppCatalog.label(b.pkg), color = OP.Text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (b.hard) "Hard mode" else "Unblock", color = if (b.hard) OP.TextDim else OP.Mint, style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.bouncyClick { onUnblock(b) }.padding(8.dp),
                    )
                }
            }
            PrimaryButton("Start a focus session", Modifier.fillMaxWidth(), onClick = onStartFocus)
        }
    }
}
