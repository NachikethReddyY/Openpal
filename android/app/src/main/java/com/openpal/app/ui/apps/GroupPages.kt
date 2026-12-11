package com.openpal.app.ui.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NoAdultContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.openpal.app.BottomBarHeight
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.ListMode
import com.openpal.app.data.Rule
import com.openpal.app.data.Store
import com.openpal.app.ui.components.AppIcon
import com.openpal.app.ui.components.AppPickerSheet
import com.openpal.app.ui.components.CircleIconButton
import com.openpal.app.ui.components.GlassCard
import com.openpal.app.ui.components.OPSwitch
import com.openpal.app.ui.components.ScreenHeader
import com.openpal.app.ui.components.Selection
import com.openpal.app.ui.components.bouncyClick
import com.openpal.app.ui.theme.OP
import kotlinx.coroutines.delay

@Composable
fun RulesGridPage(
    rules: List<Rule>, tick: Int, onBack: () -> Unit, onAdd: () -> Unit, onEdit: (Rule) -> Unit,
    onTogglePause: (Rule) -> Unit, onDelete: (Rule) -> Unit,
) {
    Column(Modifier.statusBarsPadding()) {
        ScreenHeader("Rules", onBack) { CircleIconButton(Icons.Filled.Add, onClick = onAdd) }
        LazyVerticalGrid(
            GridCells.Fixed(2),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = BottomBarHeight),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(rules, key = { it.id }) { r ->
                RuleCard(r, tick, Modifier.fillMaxWidth().height(230.dp), { onEdit(r) }, { onTogglePause(r) }, { onDelete(r) })
            }
            item(key = "add") { AddRuleCard(Modifier.fillMaxWidth().height(230.dp), onAdd) }
        }
    }
}

private sealed interface NeverItem {
    val key: String
    data class App(val pkg: String) : NeverItem { override val key get() = "a:$pkg" }
    data class Site(val domain: String) : NeverItem { override val key get() = "s:$domain" }
}

@Composable
fun NeverAllowedPage(onBack: () -> Unit) {
    val s by Store.state.collectAsState()
    var picker by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<NeverItem?>(null) }
    val items = s.neverAllowed.map { NeverItem.App(it) } + s.neverAllowedSites.map { NeverItem.Site(it) }

    Column(Modifier.statusBarsPadding()) {
        ScreenHeader("Never allowed", onBack)
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = BottomBarHeight), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                GlassCard(Modifier.fillMaxWidth(), glow = false) {
                    Text("Never Allowed apps & websites will be fully hidden and inaccessible on this device.", color = OP.Text, style = MaterialTheme.typography.bodyLarge)
                }
            }
            item {
                GlassCard(Modifier.fillMaxWidth(), glow = false, padding = PaddingValues(horizontal = 22.dp, vertical = 16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF2A2A2A)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.NoAdultContent, null, tint = OP.Mint)
                        }
                        Spacer(Modifier.width(16.dp))
                        Text("Adult websites", color = OP.Text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        OPSwitch(s.blockAdultSites) { Store.setBlockAdult(it) }
                    }
                }
            }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF1C1C1C))
                        .bouncyClick { picker = true }.padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Add, null, tint = OP.Mint)
                    Spacer(Modifier.width(14.dp))
                    Text("Add app or website", color = OP.Mint, style = MaterialTheme.typography.titleMedium)
                }
            }
            items(items, key = { it.key }) { item ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF141414)).padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    when (item) {
                        is NeverItem.App -> {
                            AppIcon(item.pkg, 46.dp, locked = true)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(AppCatalog.label(item.pkg), color = OP.Text, style = MaterialTheme.typography.titleMedium)
                                Text("App", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        is NeverItem.Site -> {
                            Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF2A2A2A)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.Language, null, tint = OP.Mint)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.domain, color = OP.Text, style = MaterialTheme.typography.titleMedium)
                                Text("Website", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    CircleIconButton(Icons.Filled.Close, size = 40.dp) { pending = item }
                }
            }
        }
    }

    if (picker) AppPickerSheet(
        title = "Add to Never allowed",
        initial = Selection(emptyList(), emptyList(), ListMode.BLOCK),
        showModeToggle = false,
        onDismiss = { picker = false },
        onDone = { sel ->
            Store.setNeverAllowed(s.neverAllowed + sel.apps, s.neverAllowedSites + sel.sites)
            picker = false
        },
    )

    pending?.let { item ->
        var left by remember(item) { mutableIntStateOf(10) }
        LaunchedEffect(item) { while (left > 0) { delay(1000); left-- } }
        val name = when (item) { is NeverItem.App -> AppCatalog.label(item.pkg); is NeverItem.Site -> item.domain }
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = OP.Sheet,
            title = { Text("Remove $name?", color = OP.Text) },
            text = { Text("Take a breath. Are you sure you want this back on your device? You can remove it once the timer ends.", color = OP.TextDim) },
            confirmButton = {
                TextButton(enabled = left == 0, onClick = {
                    when (item) {
                        is NeverItem.App -> Store.setNeverAllowed(s.neverAllowed - item.pkg)
                        is NeverItem.Site -> Store.setNeverAllowed(s.neverAllowed, s.neverAllowedSites - item.domain)
                    }
                    pending = null
                }) { Text(if (left > 0) "Remove (${left}s)" else "Remove", color = if (left > 0) OP.TextFaint else OP.Danger) }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Keep blocked", color = OP.Mint) } },
        )
    }
}
