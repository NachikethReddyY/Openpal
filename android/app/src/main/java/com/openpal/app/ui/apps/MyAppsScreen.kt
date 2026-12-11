package com.openpal.app.ui.apps

import androidx.compose.material.icons.filled.Lock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.BottomBarHeight
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.ListMode
import com.openpal.app.data.Rule
import com.openpal.app.data.Store
import com.openpal.app.engine.BlockEngine
import com.openpal.app.ui.components.AppIcon
import com.openpal.app.ui.components.AppPickerSheet
import com.openpal.app.ui.components.CircleIconButton
import com.openpal.app.ui.components.IconGrid
import com.openpal.app.ui.components.SectionTitle
import com.openpal.app.ui.components.Selection
import com.openpal.app.ui.components.bouncyClick
import com.openpal.app.ui.theme.OP
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class AppsPage { MAIN, RULES, NEVER }
private enum class GroupEdit { DISTRACTING, ALLOWED }

/** null = closed; NEW_RULE = create; otherwise edit. */
private val NEW_RULE = Rule("__new__", "", com.openpal.app.data.RuleType.SCHEDULE)

@Composable
fun MyAppsScreen() {
    val context = LocalContext.current
    val s by Store.state.collectAsState()
    var page by remember { mutableStateOf(AppsPage.MAIN) }
    var editing by remember { mutableStateOf<Rule?>(null) }
    var groupEdit by remember { mutableStateOf<GroupEdit?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var blocked by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) { while (true) { delay(15_000); tick++ } }
    LaunchedEffect(s, tick) {
        val candidates = (s.distracting + s.rules.flatMap { it.apps } + (s.session?.apps ?: emptyList())).distinct()
        blocked = withContext(Dispatchers.IO) {
            candidates.filter { AppCatalog.isInstalled(it) && BlockEngine.decideApp(context, it) != null }
        }
    }

    BackHandler(page != AppsPage.MAIN) { page = AppsPage.MAIN }

    val togglePause = { r: Rule -> if (!isLocked(context, r)) Store.upsertRule(r.copy(paused = !r.paused)) }
    val delete = { r: Rule -> if (!isLocked(context, r)) Store.deleteRule(r.id) }

    AnimatedContent(
        page, Modifier.fillMaxSize(), label = "appsPage",
        transitionSpec = {
            val fwd = targetState.ordinal > initialState.ordinal
            (slideInHorizontally(tween(320)) { if (fwd) it else -it / 3 } togetherWith
                slideOutHorizontally(tween(320)) { if (fwd) -it / 3 else it }).using(SizeTransform(clip = false))
        },
    ) { p ->
        Box(Modifier.fillMaxSize().background(OP.Black)) {
            when (p) {
                AppsPage.MAIN -> Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(bottom = BottomBarHeight)) {
                    Text("Apps", style = MaterialTheme.typography.displayMedium.copy(fontSize = 44.sp), color = OP.Text, modifier = Modifier.padding(start = 24.dp, top = 24.dp, bottom = 20.dp))

                    androidx.compose.foundation.layout.Row(Modifier.padding(start = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Lock, null, tint = OP.Text, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Blocked", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp), color = OP.Text)
                    }
                    Spacer(Modifier.height(14.dp))
                    BlockedRow(blocked)

                    Spacer(Modifier.height(30.dp))
                    Row(Modifier.fillMaxWidth().padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Rules", Modifier.weight(1f))
                        CircleIconButton(Icons.AutoMirrored.Filled.ArrowForward, size = 44.dp) { page = AppsPage.RULES }
                    }
                    Spacer(Modifier.height(14.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(s.rules, key = { it.id }) { r ->
                            RuleCard(r, tick, Modifier.width(210.dp).height(240.dp), { editing = r }, { togglePause(r) }, { delete(r) })
                        }
                        item(key = "add") { AddRuleCard(Modifier.width(210.dp).height(240.dp)) { editing = NEW_RULE } }
                    }

                    Spacer(Modifier.height(30.dp))
                    SectionTitle("Apps")
                    Spacer(Modifier.height(14.dp))
                    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            GroupCard("Distracting", "${s.distracting.size + s.distractingSites.size} items", { groupEdit = GroupEdit.DISTRACTING }) {
                                IconGrid(s.distracting.take(4), s.distracting.size, cell = 48.dp)
                            }
                        }
                        item {
                            GroupCard("Always allowed", "${s.alwaysAllowed.size} items", { groupEdit = GroupEdit.ALLOWED }) {
                                IconGrid(s.alwaysAllowed.take(4), s.alwaysAllowed.size, cell = 48.dp)
                            }
                        }
                        item {
                            GroupCard("Never allowed", "Hidden", { page = AppsPage.NEVER }, dark = true) {
                                Box(Modifier.size(106.dp), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.VisibilityOff, null, tint = OP.MintDeep, modifier = Modifier.size(56.dp))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
                AppsPage.RULES -> RulesGridPage(s.rules, tick, { page = AppsPage.MAIN }, { editing = NEW_RULE }, { editing = it }, { togglePause(it) }, { delete(it) })
                AppsPage.NEVER -> NeverAllowedPage { page = AppsPage.MAIN }
            }
        }
    }

    editing?.let { r ->
        RuleEditorSheet(existing = if (r === NEW_RULE) null else r, onDismiss = { editing = null })
    }

    groupEdit?.let { g ->
        val isD = g == GroupEdit.DISTRACTING
        AppPickerSheet(
            title = if (isD) "Distracting" else "Always allowed",
            initial = Selection(if (isD) s.distracting else s.alwaysAllowed, if (isD) s.distractingSites else emptyList(), ListMode.BLOCK),
            showModeToggle = false, showSites = isD,
            onDismiss = { groupEdit = null },
            onDone = {
                if (isD) Store.setDistracting(it.apps, it.sites) else Store.setAlwaysAllowed(it.apps)
                groupEdit = null
            },
        )
    }
}

@Composable
private fun BlockedRow(pkgs: List<String>) {
    if (pkgs.isEmpty()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { Box(Modifier.size(68.dp).clip(CircleShape).background(Color(0xFF111111))) }
            }
            Text("No apps are blocked currently", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xCC000000)).padding(horizontal = 14.dp, vertical = 6.dp))
        }
    } else LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(pkgs, key = { it }) { p ->
            Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                AppIcon(p, 68.dp, locked = true)
                Spacer(Modifier.height(6.dp))
                Text(AppCatalog.label(p), color = OP.TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun GroupCard(title: String, sub: String, onClick: () -> Unit, dark: Boolean = false, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(OP.Radius)
    Column(
        Modifier.width(170.dp).height(250.dp).clip(shape)
            .background(if (dark) Brush.verticalGradient(listOf(Color(0xFF0E1511), Color(0xFF0A0A0A))) else Brush.verticalGradient(listOf(Color(0xFF181B19), Color(0xFF111111))))
            .border(1.dp, Color(0x14FFFFFF), shape).bouncyClick(onClick = onClick).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { content() }
        Text(title, color = OP.Text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Text(sub, color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
    }
}
