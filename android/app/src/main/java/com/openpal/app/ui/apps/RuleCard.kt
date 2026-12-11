package com.openpal.app.ui.apps

import androidx.compose.material.icons.filled.Pause
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.HourglassBottom
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.data.ListMode
import com.openpal.app.data.Rule
import com.openpal.app.data.RuleType
import com.openpal.app.engine.BlockEngine
import com.openpal.app.ui.components.Chip
import com.openpal.app.ui.theme.OP

val MintIconGradient = Brush.linearGradient(listOf(Color(0xFFD9F99D), Color(0xFF9FE8C0)))

fun ruleTypeIcon(t: RuleType): ImageVector = when (t) {
    RuleType.SCHEDULE -> Icons.Filled.CalendarMonth
    RuleType.TIME_LIMIT -> Icons.Filled.HourglassBottom
    RuleType.OPEN_LIMIT -> Icons.Filled.TouchApp
}

fun ruleSubtitle(r: Rule): String {
    val a = "${r.apps.size} app${if (r.apps.size == 1) "" else "s"}"
    val w = "${r.websites.size} website${if (r.websites.size == 1) "" else "s"}"
    return when {
        r.mode == ListMode.ALLOW_ONLY -> "Allow only $a"
        r.type == RuleType.SCHEDULE -> "$a, $w blocked"
        else -> "Block $a, $w"
    }
}

@Composable
fun RuleIconPair(type: RuleType) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(CircleShape).background(MintIconGradient), contentAlignment = Alignment.Center) {
            Icon(ruleTypeIcon(type), null, tint = Color(0xFF0B2014), modifier = Modifier.size(24.dp))
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = OP.TextDim, modifier = Modifier.padding(horizontal = 4.dp).size(16.dp))
        Box(Modifier.size(44.dp).clip(CircleShape).background(Color(0xFF123222)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Shield, null, tint = OP.MintDeep, modifier = Modifier.size(24.dp))
        }
    }
}

/** Is the rule hard-mode and currently enforcing? Then it cannot be paused/edited/deleted. */
fun isLocked(context: android.content.Context, r: Rule) = r.hardMode && BlockEngine.isRuleActive(context, r)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RuleCard(
    rule: Rule,
    tick: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onTogglePause: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "ruleScale")
    val dim by animateFloatAsState(if (rule.paused) 0.35f else 1f, label = "ruleDim")
    val status = remember(tick, rule) { BlockEngine.ruleStatus(context, rule) }
    val locked = remember(tick, rule) { isLocked(context, rule) }
    var menu by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(OP.Radius)

    Box(modifier.scale(scale)) {
        Box(
            Modifier.fillMaxSize().clip(shape)
                .background(Brush.verticalGradient(listOf(Color(0xFF181B19), Color(0xFF111111), Color(0xFF111A15))))
                .border(BorderStroke(1.dp, Brush.verticalGradient(listOf(Color(0x24FFFFFF), Color(0x08FFFFFF)))), shape)
                .combinedClickable(
                    interactionSource = source, indication = null,
                    onClick = onClick,
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); menu = true },
                ),
        ) {
            Column(Modifier.fillMaxSize().padding(20.dp).alpha(dim)) {
                RuleIconPair(rule.type)
                Spacer(Modifier.size(12.dp))
                if (!rule.paused) Chip(status, outlined = true)
                Spacer(Modifier.weight(1f))
                Text(rule.name, color = OP.Text, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.size(4.dp))
                Text(ruleSubtitle(rule), color = OP.TextDim, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (rule.paused) Box(
                Modifier.align(Alignment.Center).clip(RoundedCornerShape(50)).background(Color(0xFF2A2A2A))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Pause, null, tint = OP.Text, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.size(6.dp))
                    Text("Paused", color = OP.Text, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        DropdownMenu(menu, { menu = false }, containerColor = Color(0xFF222222)) {
            DropdownMenuItem(
                text = { Text(if (rule.paused) "Resume" else "Pause", color = OP.Text) },
                enabled = !locked,
                onClick = { menu = false; onTogglePause() },
            )
            DropdownMenuItem(
                text = { Text("Delete", color = OP.Danger) },
                enabled = !locked,
                onClick = { menu = false; onDelete() },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AddRuleCard(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(OP.Radius)
    Column(
        modifier.clip(shape).background(Color(0xFF0C0C0C))
            .border(BorderStroke(1.dp, Color(0xFF2A2A2A)), shape)
            .combinedClickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(Color(0xFF1E1E1E)), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Add, null, tint = OP.Mint, modifier = Modifier.size(34.dp))
        }
        Spacer(Modifier.size(14.dp))
        Text("Add Rule", color = OP.Text, style = MaterialTheme.typography.titleMedium)
    }
}
