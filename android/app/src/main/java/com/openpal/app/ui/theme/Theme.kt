package com.openpal.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** OpenPal palette: pure black, dark glass cards, mint glow, lime→cyan CTAs, warm gold streaks. */
object OP {
    val Black = Color(0xFF000000)
    val Card = Color(0xFF111111)
    val CardHi = Color(0xFF1A1A1A)
    val CardLine = Color(0xFF242424)
    val Sheet = Color(0xFF151515)
    val Text = Color(0xFFF4F4F2)
    val TextDim = Color(0xFF8C8C8C)
    val TextFaint = Color(0xFF4A4A4A)
    val Mint = Color(0xFFB8F5C8)
    val MintDeep = Color(0xFF7FD9A0)
    val MintGlow = Color(0x337FD9A0)
    val Lime = Color(0xFFD9F99D)
    val Cyan = Color(0xFFA5F3FC)
    val Gold = Color(0xFFF5C451)
    val GoldGlow = Color(0x66F59E0B)
    val Danger = Color(0xFFFF7A7A)

    val CtaGradient = Brush.horizontalGradient(listOf(Lime, Color(0xFFBDF5C9), Cyan))
    val SheetGradient = Brush.verticalGradient(listOf(Color(0xFF1E2620), Sheet, Sheet))
    val CardGlow = Brush.verticalGradient(listOf(Color(0xFF111111), Color(0xFF111111), Color(0xFF16201A)))

    val Radius = 30.dp
    val RadiusSm = 22.dp
}

private val Sans = FontFamily.SansSerif

val OpenPalTypography = Typography(
    displayLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 56.sp, letterSpacing = (-1.5).sp),
    displayMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, letterSpacing = (-1).sp),
    headlineLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 21.sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 17.sp),
    bodyLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp),
)

@Composable
fun OpenPalTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = OP.Mint, onPrimary = Color.Black, background = OP.Black, onBackground = OP.Text,
            surface = OP.Card, onSurface = OP.Text, surfaceVariant = OP.CardHi, onSurfaceVariant = OP.TextDim,
            secondary = OP.Gold, outline = OP.CardLine,
        ),
        typography = OpenPalTypography,
        content = content,
    )
}
