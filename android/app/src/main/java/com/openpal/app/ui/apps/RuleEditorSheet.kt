package com.openpal.app.ui.apps

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.data.ListMode
import com.openpal.app.data.Rule
import com.openpal.app.data.RuleType
import com.openpal.app.data.Store
import com.openpal.app.ui.components.AppPickerSheet
import com.openpal.app.ui.components.IconStack
import com.openpal.app.ui.components.OPSwitch
import com.openpal.app.ui.components.PrimaryButton
import com.openpal.app.ui.components.Selection
import com.openpal.app.ui.components.SheetRow
import com.openpal.app.ui.components.bouncyClick
import com.openpal.app.ui.theme.OP

private val TYPE_INFO = listOf(
    Triple(RuleType.SCHEDULE, "Schedule", "Block apps at set times"),
    Triple(RuleType.TIME_LIMIT, "Time limit", "Block after a daily time budget"),
    Triple(RuleType.OPEN_LIMIT, "Open limit", "Block after N opens a day"),
)

private fun defaultName(t: RuleType) = when (t) {
    RuleType.SCHEDULE -> "Study Time"; RuleType.TIME_LIMIT -> "Time Keeper"; RuleType.OPEN_LIMIT -> "Open Limit"
}

fun fmtClock(minute: Int): String {
    val m = ((minute % 1440) + 1440) % 1440
    val h = m / 60; val mm = m % 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$h12:${mm.toString().padStart(2, '0')} ${if (h < 12) "AM" else "PM"}"
}

private fun fmtLimit(min: Int): String = if (min < 60) "${min}m" else if (min % 60 == 0) "${min / 60}h" else "${min / 60}h ${min % 60}m"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorSheet(existing: Rule?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val state = Store.value
    var type by remember { mutableStateOf(existing?.type) }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var apps by remember { mutableStateOf(existing?.apps ?: state.distracting) }
    var sites by remember { mutableStateOf(existing?.websites ?: state.distractingSites) }
    var mode by remember { mutableStateOf(existing?.mode ?: ListMode.BLOCK) }
    var days by remember { mutableStateOf(existing?.days ?: (1..7).toSet()) }
    var start by remember { mutableStateOf(existing?.startMinute ?: 9 * 60) }
    var end by remember { mutableStateOf(existing?.endMinute ?: 17 * 60) }
    var limit by remember { mutableStateOf(existing?.limitMinutes ?: 60) }
    var opens by remember { mutableStateOf(existing?.maxOpens ?: 5) }
    var hard by remember { mutableStateOf(existing?.hardMode ?: false) }
    var picker by remember { mutableStateOf(false) }
    val locked = existing != null && isLocked(context, existing)

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState, containerColor = OP.Sheet,
        shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
        dragHandle = { Box(Modifier.padding(top = 12.dp).size(44.dp, 5.dp).clip(CircleShape).background(Color(0xFF3A3A3A))) },
    ) {
        AnimatedContent(type, Modifier.fillMaxWidth().fillMaxHeight(0.94f), label = "editorStep") { t ->
            if (t == null) TypeChooser { type = it; if (name.isBlank()) name = defaultName(it) }
            else Column(Modifier.fillMaxWidth().background(OP.SheetGradient).navigationBarsPadding()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (existing == null) "New rule" else "Edit rule", style = MaterialTheme.typography.headlineMedium, color = OP.Text, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    if (locked) Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF3A1E1E)).padding(18.dp)) {
                        Text("This rule is in Hard mode and active right now, so it can't be edited or deleted until it ends.", color = OP.Danger, style = MaterialTheme.typography.bodyMedium)
                    }
                    SheetRow {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Name", color = OP.TextDim, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(16.dp))
                            BasicTextField(
                                name, { if (it.length <= 30) name = it }, singleLine = true, enabled = !locked,
                                textStyle = TextStyle(color = OP.Text, fontSize = 18.sp, textAlign = TextAlign.End, fontWeight = FontWeight.Medium),
                                cursorBrush = SolidColor(OP.Mint), modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    SheetRow(onClick = if (locked) null else ({ picker = true })) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (mode == ListMode.ALLOW_ONLY) "Allow only" else "Apps", color = OP.Text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            IconStack(apps, extra = sites.size, size = 30.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("${apps.size + sites.size}", color = OP.TextDim)
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = OP.TextDim, modifier = Modifier.padding(start = 8.dp).size(18.dp))
                        }
                    }
                    when (t) {
                        RuleType.SCHEDULE -> {
                            DaysRow(days, !locked) { days = it }
                            Stepper("Start", fmtClock(start), !locked, { start = (start - 15 + 1440) % 1440 }, { start = (start + 15) % 1440 })
                            Stepper("End", fmtClock(end) + if (end <= start) " (+1 day)" else "", !locked, { end = (end - 15 + 1440) % 1440 }, { end = (end + 15) % 1440 })
                        }
                        RuleType.TIME_LIMIT -> {
                            Stepper("Daily limit", fmtLimit(limit), !locked, { limit = (limit - 15).coerceAtLeast(15) }, { limit = (limit + 15).coerceAtMost(480) })
                            DaysRow(days, !locked) { days = it }
                        }
                        RuleType.OPEN_LIMIT -> {
                            Stepper("Opens per day", "$opens", !locked, { opens = (opens - 1).coerceAtLeast(1) }, { opens = (opens + 1).coerceAtMost(50) })
                            DaysRow(days, !locked) { days = it }
                        }
                    }
                    SheetRow {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Hard mode", color = OP.Text, style = MaterialTheme.typography.titleMedium)
                                Text("No unblocks or edits while active", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
                            }
                            OPSwitch(hard) { if (!locked) hard = it }
                        }
                    }
                    if (existing != null) TextButton(
                        onClick = { if (!locked) { Store.deleteRule(existing.id); onDismiss() } },
                        enabled = !locked, modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) { Text("Delete rule", color = if (locked) OP.TextFaint else OP.Danger, style = MaterialTheme.typography.titleMedium) }
                    Spacer(Modifier.height(8.dp))
                }
                Box(Modifier.background(Color(0xFF1A1A1A)).padding(20.dp)) {
                    PrimaryButton("Save rule", enabled = !locked && days.isNotEmpty() && (apps.isNotEmpty() || sites.isNotEmpty())) {
                        val rule = Rule(
                            id = existing?.id ?: Store.newRuleId(),
                            name = name.trim().ifBlank { defaultName(t) }, type = t,
                            apps = apps, websites = sites, mode = mode, days = days,
                            startMinute = start, endMinute = end, limitMinutes = limit, maxOpens = opens,
                            hardMode = hard, paused = existing?.paused ?: false,
                        )
                        Store.upsertRule(rule); onDismiss()
                    }
                }
            }
        }
    }

    if (picker) AppPickerSheet(
        initial = Selection(apps, sites, mode), showModeToggle = true,
        onDismiss = { picker = false },
        onDone = { apps = it.apps; sites = it.sites; mode = it.mode; picker = false },
    )
}

@Composable
private fun TypeChooser(onPick: (RuleType) -> Unit) {
    Column(Modifier.fillMaxWidth().background(OP.SheetGradient).padding(20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("New rule", style = MaterialTheme.typography.headlineMedium, color = OP.Text, modifier = Modifier.padding(top = 8.dp))
        Text("What kind of rule do you want?", color = OP.TextDim, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))
        TYPE_INFO.forEach { (t, title, sub) ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(OP.Radius)).background(Color(0xFF1E1E1E))
                    .border(1.dp, Color(0x14FFFFFF), RoundedCornerShape(OP.Radius))
                    .bouncyClick { onPick(t) }.padding(22.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(56.dp).clip(CircleShape).background(MintIconGradient), contentAlignment = Alignment.Center) {
                    Icon(ruleTypeIcon(t), null, tint = Color(0xFF0B2014), modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, color = OP.Text, style = MaterialTheme.typography.titleLarge)
                    Text(sub, color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
                }
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = OP.TextDim)
            }
        }
    }
}

@Composable
private fun DaysRow(days: Set<Int>, enabled: Boolean, onChange: (Set<Int>) -> Unit) {
    val labels = listOf("M", "T", "W", "T", "F", "S", "S")
    SheetRow {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { i, l ->
                val d = i + 1; val on = d in days
                Box(
                    Modifier.size(36.dp).clip(CircleShape).background(if (on) OP.Mint else Color(0xFF2E2E2E))
                        .bouncyClick(enabled) { onChange(if (on) days - d else days + d) },
                    contentAlignment = Alignment.Center,
                ) { Text(l, color = if (on) Color.Black else OP.TextDim, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, enabled: Boolean, onMinus: () -> Unit, onPlus: () -> Unit) {
    SheetRow {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label, color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
                Text(value, color = OP.Text, style = MaterialTheme.typography.titleLarge)
            }
            StepBtn(Icons.Filled.Remove, enabled, onMinus)
            Spacer(Modifier.width(10.dp))
            StepBtn(Icons.Filled.Add, enabled, onPlus)
        }
    }
}

@Composable
private fun StepBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF333333)).bouncyClick(enabled, onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = OP.Text)
    }
}
