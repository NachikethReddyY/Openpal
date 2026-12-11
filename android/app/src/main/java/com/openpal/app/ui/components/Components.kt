package com.openpal.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openpal.app.data.AppCatalog
import com.openpal.app.ui.theme.OP
import kotlin.math.cos
import kotlin.math.sin

/** Press-to-shrink clickable used everywhere for a tactile feel. */
@Composable
fun Modifier.bouncyClick(enabled: Boolean = true, onClick: () -> Unit): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    return this.scale(s).clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

/** The rounded dark card with a faint mint glow at the bottom. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    glow: Boolean = true,
    padding: PaddingValues = PaddingValues(24.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(OP.Radius)
    Column(
        modifier
            .clip(shape)
            .background(if (glow) OP.CardGlow else Brush.linearGradient(listOf(OP.Card, OP.Card)))
            .then(if (glow) Modifier.background(
                Brush.radialGradient(listOf(Color(0x2A9FE8B8), Color.Transparent), center = Offset(Float.POSITIVE_INFINITY / 2, Float.POSITIVE_INFINITY), radius = 700f)
            ) else Modifier)
            .border(BorderStroke(1.dp, Color(0x0FFFFFFF)), shape)
            .then(if (onClick != null) Modifier.bouncyClick(onClick = onClick) else Modifier)
            .padding(padding),
        content = content,
    )
}

/** Real app icon if installed, otherwise a colored letter disc. Optional lock overlay + ring. */
@Composable
fun AppIcon(pkg: String, size: Dp = 44.dp, locked: Boolean = false, ring: Boolean = false, modifier: Modifier = Modifier) {
    val bmp = remember(pkg) { AppCatalog.icon(pkg) }
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        val inner = if (ring) size - 10.dp else size
        if (ring) Box(Modifier.size(size).border(2.dp, Color(0xFF6E8A5E), CircleShape))
        if (bmp != null) {
            Image(
                bmp, null,
                Modifier.size(inner).clip(CircleShape),
                colorFilter = if (locked) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.25f) }) else null,
            )
        } else {
            val label = AppCatalog.label(pkg)
            Box(
                Modifier.size(inner).clip(CircleShape).background(colorFor(pkg)),
                contentAlignment = Alignment.Center,
            ) { Text(label.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = (inner.value * 0.42f).sp) }
        }
        if (locked) {
            Box(Modifier.size(inner).clip(CircleShape).background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Lock, null, tint = Color(0xFFE8E8E8), modifier = Modifier.size(inner * 0.32f))
            }
        }
    }
}

fun colorFor(key: String): Color {
    val palette = listOf(0xFF5865F2, 0xFFE1306C, 0xFFFF4500, 0xFF1DA1F2, 0xFF25D366, 0xFFFF9900, 0xFF9146FF, 0xFF0A66C2, 0xFFE50914, 0xFF00B2A9)
    return Color(palette[(key.hashCode() and 0x7fffffff) % palette.size])
}

/** Overlapping icon stack with "+N" bubble, like "🅰️🅱️+18". */
@Composable
fun IconStack(pkgs: List<String>, extra: Int = 0, size: Dp = 30.dp, max: Int = 2) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        pkgs.take(max).forEachIndexed { i, p ->
            AppIcon(p, size, modifier = Modifier.offset(x = (-8 * i).dp).border(2.dp, OP.CardHi, CircleShape))
        }
        val more = extra + (pkgs.size - max).coerceAtLeast(0)
        if (more > 0) Box(
            Modifier.offset(x = (-8 * pkgs.take(max).size).dp).size(size).clip(CircleShape).background(Color(0xFF0E0E0E))
                .border(2.dp, OP.CardHi, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Text("+$more", color = OP.Text, fontSize = (size.value * 0.36f).sp) }
    }
}

/** 2x2 icon grid used by group cards (Distracting / Always allowed). */
@Composable
fun IconGrid(pkgs: List<String>, total: Int, cell: Dp = 52.dp) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (r in 0 until 2) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (c in 0 until 2) {
                val idx = r * 2 + c
                when {
                    idx == 3 && total > 4 -> Box(Modifier.size(cell).clip(CircleShape).background(Color(0xFF1F1F1F)), contentAlignment = Alignment.Center) {
                        Text("+${total - 3}", color = OP.Text, fontSize = 18.sp)
                    }
                    idx < pkgs.size -> AppIcon(pkgs[idx], cell)
                    else -> Box(Modifier.size(cell).clip(CircleShape).background(Color(0xFF161616)))
                }
            }
        }
    }
}

@Composable
fun CircleIconButton(icon: ImageVector, modifier: Modifier = Modifier, size: Dp = 52.dp, tint: Color = OP.Text, bg: Color = Color(0xFF1C1C1C), onClick: () -> Unit) {
    Box(modifier.size(size).clip(CircleShape).background(bg).bouncyClick(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.46f))
    }
}

/** Big white pill (e.g. "Start", "Done", "Close YouTube"). */
@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(50))
            .background(if (enabled) Color.White else Color(0xFF6B6B6B))
            .bouncyClick(enabled, onClick),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.Black, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, color = Color.Black, style = MaterialTheme.typography.titleMedium, fontSize = 19.sp)
    }
}

/** Lime→cyan gradient pill (e.g. "Upgrade", "Get started"). */
@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, onClick: () -> Unit) {
    Row(
        modifier.height(60.dp).clip(RoundedCornerShape(50)).background(OP.CtaGradient).bouncyClick(onClick = onClick).padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.Black, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = Color.Black, style = MaterialTheme.typography.titleMedium, fontSize = 19.sp)
    }
}

/** Small dark chip, e.g. "20m ⌄", "Starts in 17h", "Paused". */
@Composable
fun Chip(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, outlined: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(
        modifier.clip(RoundedCornerShape(50))
            .then(if (outlined) Modifier.border(1.dp, Color(0xFF3A3A3A), RoundedCornerShape(50)) else Modifier.background(Color(0xFF262626)))
            .then(if (onClick != null) Modifier.bouncyClick(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) { Icon(icon, null, tint = OP.Text, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = OP.Text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun OPSwitch(checked: Boolean, onChange: (Boolean) -> Unit) = Switch(
    checked = checked, onCheckedChange = onChange,
    colors = SwitchDefaults.colors(
        checkedThumbColor = Color.Black, checkedTrackColor = OP.Mint,
        uncheckedThumbColor = Color(0xFF555555), uncheckedTrackColor = Color(0xFF0E0E0E), uncheckedBorderColor = Color(0xFF444444),
    ),
)

/** Row inside a sheet: dark rounded container with label left and content right. */
@Composable
fun SheetRow(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(OP.RadiusSm)).background(Color(0xFF202020))
            .then(if (onClick != null) Modifier.bouncyClick(onClick = onClick) else Modifier)
            .padding(horizontal = 22.dp, vertical = 18.dp),
        content = content,
    )
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit, trailing: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        CircleIconButton(Icons.AutoMirrored.Filled.ArrowBack, onClick = onBack)
        Spacer(Modifier.width(18.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = OP.Text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing?.invoke()
    }
}

/** Original OpenPal mark: a soft, slightly irregular rounded blob ring. */
@Composable
fun OpenPalMark(size: Dp = 34.dp, color: Color = OP.Text, stroke: Dp = 5.dp) {
    Canvas(Modifier.size(size)) {
        val c = center; val r = this.size.minDimension / 2 - stroke.toPx() / 2
        val p = Path()
        val n = 120
        for (i in 0..n) {
            val a = (i.toFloat() / n) * 2 * Math.PI
            val wobble = 1f + 0.07f * sin(3 * a + 0.6).toFloat() + 0.03f * cos(5 * a).toFloat()
            val x = c.x + (r * wobble * cos(a)).toFloat(); val y = c.y + (r * wobble * sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        drawPath(p, color, style = Stroke(stroke.toPx()))
    }
}

@Composable
fun Wordmark(size: Float = 40f) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OpenPalMark(size = (size * 0.9f).dp, stroke = (size / 8f).dp)
        Spacer(Modifier.width(6.dp))
        Text("OpenPal", color = OP.Text, fontSize = size.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp), color = OP.Text, modifier = modifier.padding(horizontal = 24.dp))

@Composable
fun VSpace(h: Dp) = Spacer(Modifier.height(h))
