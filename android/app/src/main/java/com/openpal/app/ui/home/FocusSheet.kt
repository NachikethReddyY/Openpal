package com.openpal.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.openpal.app.data.ListMode
import com.openpal.app.data.Store
import com.openpal.app.service.Permissions
import com.openpal.app.ui.components.AppPickerSheet
import com.openpal.app.ui.components.Chip
import com.openpal.app.ui.components.CircleIconButton
import com.openpal.app.ui.components.IconStack
import com.openpal.app.ui.components.OPSwitch
import com.openpal.app.ui.components.Selection
import com.openpal.app.ui.components.SheetRow
import com.openpal.app.ui.components.bouncyClick
import com.openpal.app.ui.theme.OP
import kotlinx.coroutines.delay

private val Durations = listOf(5, 10, 15, 20, 30, 45, 60, 90, 120, 180, 240)

internal fun durLabel(m: Int): String = when {
    m < 60 -> "${m}m"
    m % 60 == 0 -> "${m / 60}h"
    else -> "${m / 60}h ${m % 60}m"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusSheet(onDismiss: () -> Unit) {
    val s by Store.state.collectAsState()
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showPicker by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var resume by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { resume++; onPauseOrDispose { } }
    val accOn = remember(resume) { Permissions.accessibilityEnabled(ctx) }

    val running = s.session
    val prog = remember { Animatable(0f) }
    var holding by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }

    LaunchedEffect(holding) {
        if (done) return@LaunchedEffect
        if (holding) {
            prog.animateTo(1f, tween((1500 * (1f - prog.value)).toInt().coerceAtLeast(1), easing = LinearEasing))
            if (prog.value >= 1f && !done) {
                done = true
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                Store.startSession(
                    minutes = s.focusDurationMinutes, hardMode = s.focusHardMode,
                    name = name.ifBlank { "Focus session" }, apps = s.distracting, mode = ListMode.BLOCK,
                )
                onDismiss()
            }
        } else {
            prog.animateTo(0f, tween(320))
        }
    }
    LaunchedEffect(holding) {
        if (holding) while (true) { delay(130); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = sheetState,
        containerColor = OP.Sheet, shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().background(OP.SheetGradient).navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                CircleIconButton(Icons.Filled.Close, size = 46.dp, onClick = onDismiss)
                Text(
                    name.ifBlank { "Focus Rule" }, color = OP.Text, style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1,
                )
                CircleIconButton(Icons.Filled.Edit, size = 46.dp, onClick = { renaming = true })
            }
            Spacer(Modifier.height(4.dp))

            SheetRow(onClick = { showPicker = true }) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Apps", color = OP.Text, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconStack(s.distracting, size = 30.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "${s.distracting.size} apps, ${s.distractingSites.size} websites",
                                color = OP.TextDim, style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = OP.Text)
                }
            }

            SheetRow {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("For this long", color = OP.Text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Box {
                        Row(
                            Modifier.clip(RoundedCornerShape(50)).background(Color(0xFF2E2E2E))
                                .bouncyClick { menu = true }.padding(start = 18.dp, end = 12.dp, top = 9.dp, bottom = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(durLabel(s.focusDurationMinutes), color = OP.Text, style = MaterialTheme.typography.labelLarge)
                            Icon(Icons.Filled.KeyboardArrowDown, null, tint = OP.Text, modifier = Modifier.size(20.dp))
                        }
                        DropdownMenu(menu, { menu = false }, containerColor = Color(0xFF262626)) {
                            Durations.forEach { m ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            durLabel(m),
                                            color = if (m == s.focusDurationMinutes) OP.Mint else OP.Text,
                                            fontWeight = if (m == s.focusDurationMinutes) FontWeight.SemiBold else FontWeight.Normal,
                                        )
                                    },
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        Store.update { it.copy(focusDurationMinutes = m) }; menu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            SheetRow {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hard mode", color = OP.Text, style = MaterialTheme.typography.titleMedium)
                        Text("No unblocks allowed", color = OP.TextDim, style = MaterialTheme.typography.bodyMedium)
                    }
                    OPSwitch(s.focusHardMode) { v ->
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        Store.update { it.copy(focusHardMode = v) }
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            val shape = RoundedCornerShape(50)
            Box(
                Modifier.fillMaxWidth().height(74.dp).clip(shape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF6B7F52), Color(0xFF5E8272), Color(0xFF5B8088))))
                    .drawWithContent {
                        drawContent()
                    }
                    .pointerInput(running, s.distracting, s.distractingSites) {
                        detectTapGestures(onPress = {
                            if (s.distracting.isEmpty() && s.distractingSites.isEmpty()) {
                                showPicker = true
                            } else {
                                holding = true
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                tryAwaitRelease()
                                holding = false
                            }
                        })
                    },
                contentAlignment = Alignment.Center,
            ) {
                // bright sweeping fill
                Box(
                    Modifier.matchParentSizeDraw(prog.value),
                )
                val label = when {
                    s.distracting.isEmpty() && s.distractingSites.isEmpty() -> "Pick apps first"
                    holding && prog.value > 0.02f -> "Keep holding…"
                    else -> "Hold to commit"
                }
                Text(label, color = Color.Black, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
            }
            if (!accOn) {
                Text(
                    "Blocking is off — enable OpenPal in Accessibility",
                    color = OP.Gold, style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.fillMaxWidth().bouncyClick { Permissions.openAccessibility(ctx) }.padding(vertical = 6.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }

    if (showPicker) {
        AppPickerSheet(
            title = "Selected apps & websites",
            initial = Selection(s.distracting, s.distractingSites, ListMode.BLOCK),
            showModeToggle = false,
            onDismiss = { showPicker = false },
            onDone = { sel -> Store.setDistracting(sel.apps, sel.sites); showPicker = false },
        )
    }
    if (renaming) {
        var text by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            containerColor = OP.Sheet,
            title = { Text("Name this session", color = OP.Text) },
            text = {
                OutlinedTextField(
                    text, { text = it.take(28) }, singleLine = true, placeholder = { Text("Focus session") },
                )
            },
            confirmButton = { TextButton({ name = text.trim(); renaming = false }) { Text("Save", color = OP.Mint) } },
            dismissButton = { TextButton({ renaming = false }) { Text("Cancel", color = OP.TextDim) } },
        )
    }
}

/** A box that fills the parent and paints a bright gradient to [progress] of its width. */
private fun Modifier.matchParentSizeDraw(progress: Float): Modifier = this
    .fillMaxWidth()
    .height(74.dp)
    .drawWithContent {
        val wd = size.width * progress
        if (wd > 0f) {
            drawRect(
                Brush.horizontalGradient(listOf(Color(0xFFD9F99D), Color(0xFFBDF5C9), Color(0xFFA5F3FC)), 0f, size.width),
                Offset.Zero, Size(wd, size.height),
            )
        }
    }
