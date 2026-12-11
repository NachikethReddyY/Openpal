package com.openpal.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.data.AppCatalog
import com.openpal.app.data.ListMode
import com.openpal.app.engine.BlockEngine
import com.openpal.app.ui.theme.OP

/** Result of the picker. */
data class Selection(val apps: List<String>, val sites: List<String>, val mode: ListMode)

/**
 * "Selected apps & websites" sheet: Block / Allow only segmented control, selected list with ✕,
 * and an "Add app or website" browser with search. Allow-only is free in OpenPal.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerSheet(
    title: String = "Selected apps & websites",
    initial: Selection,
    showModeToggle: Boolean = true,
    showSites: Boolean = true,
    onDismiss: () -> Unit,
    onDone: (Selection) -> Unit,
) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val apps = remember { mutableStateListOf<String>().apply { addAll(initial.apps) } }
    val sites = remember { mutableStateListOf<String>().apply { addAll(initial.sites) } }
    var mode by remember { mutableStateOf(initial.mode) }
    var browsing by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = state, containerColor = OP.Sheet,
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        dragHandle = { Box(Modifier.padding(top = 12.dp).size(44.dp, 5.dp).clip(CircleShape).background(Color(0xFF3A3A3A))) },
    ) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).background(OP.SheetGradient).navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack) { if (browsing) browsing = false else onDismiss() }
                Spacer(Modifier.width(18.dp))
                Text(if (browsing) "Add apps & websites" else title, style = MaterialTheme.typography.titleLarge, color = OP.Text)
            }
            AnimatedContent(browsing, label = "picker", modifier = Modifier.weight(1f)) { b ->
                if (b) Browser(apps, sites, showSites)
                else Column {
                    if (showModeToggle) Segmented(mode) { mode = it }
                    Column(
                        Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().weight(1f)
                            .clip(RoundedCornerShape(OP.Radius)).background(Color(0xFF1C1C1C)),
                    ) {
                        LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                            item {
                                AddRow { browsing = true }
                            }
                            if (mode == ListMode.ALLOW_ONLY) item {
                                Text("Everything except these will be blocked (plus your Always allowed apps).",
                                    color = OP.TextDim, style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                            }
                            items(apps.toList(), key = { it }) { pkg ->
                                SelectedRow(label = AppCatalog.label(pkg), sub = "App", leading = { AppIcon(pkg, 46.dp) }) { apps.remove(pkg) }
                            }
                            items(sites.toList(), key = { "s:$it" }) { site ->
                                SelectedRow(label = site, sub = "Website", leading = {
                                    Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF2A2A2A)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Language, null, tint = OP.Mint)
                                    }
                                }) { sites.remove(site) }
                            }
                        }
                    }
                }
            }
            Box(Modifier.background(Color(0xFF1A1A1A)).padding(20.dp)) {
                PrimaryButton(if (browsing) "Add" else "Done") {
                    if (browsing) browsing = false else onDone(Selection(apps.toList(), sites.toList(), mode))
                }
            }
        }
    }
}

@Composable
private fun Segmented(mode: ListMode, onChange: (ListMode) -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(56.dp).clip(RoundedCornerShape(50))
            .border(1.dp, Color(0xFF333333), RoundedCornerShape(50)),
    ) {
        listOf(ListMode.BLOCK to "Block", ListMode.ALLOW_ONLY to "Allow only").forEach { (m, label) ->
            val sel = m == mode
            Row(
                Modifier.weight(1f).fillMaxHeight().background(if (sel) Color(0xFF3A3A3A) else Color.Transparent).bouncyClick { onChange(m) },
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                if (sel) { Icon(Icons.Filled.Check, null, tint = OP.Text, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
                Text(label, color = if (sel) OP.Text else OP.TextDim, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun AddRow(onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().bouncyClick(onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF2A2A2A)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, null, tint = OP.Text)
        }
        Spacer(Modifier.width(18.dp))
        Text("Add app or website", color = OP.Text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun SelectedRow(label: String, sub: String, leading: @Composable () -> Unit, onRemove: () -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            leading()
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = OP.Text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(sub, color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
            }
            CircleIconButton(Icons.Filled.Close, size = 40.dp, bg = Color(0xFF2E2E2E), onClick = onRemove)
        }
        HorizontalDivider(Modifier.padding(start = 88.dp, end = 24.dp), color = Color(0xFF2A2A2A))
    }
}

@Composable
private fun Browser(apps: MutableList<String>, sites: MutableList<String>, showSites: Boolean) {
    val all by AppCatalog.apps.collectAsState()
    var q by remember { mutableStateOf("") }
    val filtered = remember(all, q) { all.filter { q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true) } }
    val asSite = BlockEngine.hostOf(q)
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color(0xFF222222)).padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Search, null, tint = OP.TextDim)
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (q.isEmpty()) Text(if (showSites) "Search apps or type a website" else "Search apps", color = OP.TextDim, fontSize = 17.sp)
                BasicTextField(q, { q = it }, singleLine = true, textStyle = TextStyle(color = OP.Text, fontSize = 17.sp), cursorBrush = SolidColor(OP.Mint), modifier = Modifier.fillMaxWidth())
            }
        }
        LazyColumn(Modifier.padding(top = 8.dp)) {
            if (showSites && asSite != null) item {
                val sel = asSite in sites
                PickRow(asSite, "Website", sel, leading = {
                    Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF2A2A2A)), contentAlignment = Alignment.Center) { Icon(Icons.Filled.Language, null, tint = OP.Mint) }
                }) { if (sel) sites.remove(asSite) else sites.add(asSite) }
            }
            items(filtered, key = { it.pkg }) { app ->
                val sel = app.pkg in apps
                PickRow(app.label, if (sel) "Selected" else "", sel, leading = { AppIcon(app.pkg, 46.dp) }) {
                    if (sel) apps.remove(app.pkg) else apps.add(app.pkg)
                }
            }
        }
    }
}

@Composable
private fun PickRow(label: String, sub: String, selected: Boolean, leading: @Composable () -> Unit, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().bouncyClick(onClick = onToggle).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        leading()
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = OP.Text, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            if (sub.isNotEmpty()) Text(sub, color = OP.TextDim, style = MaterialTheme.typography.labelMedium)
        }
        Box(
            Modifier.size(28.dp).clip(CircleShape)
                .then(if (selected) Modifier.background(OP.Mint) else Modifier.border(2.dp, Color(0xFF4A4A4A), CircleShape)),
            contentAlignment = Alignment.Center,
        ) { if (selected) Icon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(18.dp)) }
    }
}
