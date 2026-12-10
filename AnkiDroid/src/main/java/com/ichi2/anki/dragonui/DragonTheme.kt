package com.ichi2.anki.dragonui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

object DragonColors {
    val CanvasBg = Color(0xFF0B1120)
    val GlassFill = Color(0x1C3B82F6)
    val GlassFillElevated = Color(0x333B82F6)
    val GlassBorder = Color(0x4D60A5FA)
    val GlassBorderStrong = Color(0x9E60A5FA)

    val PrimaryBlue = Color(0xFF3B82F6)
    val AccentViolet = Color(0xFF8B5CF6)
    val AccentIndigo = Color(0xFF6366F1)

    val TextPrimary = Color(0xFFE2E8F0)
    val TextSecondary = Color(0xFF94A3B8)

    val CountNew = Color(0xFF60A5FA)
    val CountLearn = Color(0xFFFBBF24)
    val CountDue = Color(0xFF34D399)

    val HeroOrange = Color(0xFFF97316)
    val HeroAmber = Color(0xFFFBBF24)
    val EnemyPurple = Color(0xFF9333EA)
    val EnemyFuchsia = Color(0xFFE879F9)
    val DangerRose = Color(0xFFF87171)

    val PrimaryGradient = Brush.linearGradient(listOf(PrimaryBlue, AccentIndigo))
    val RingGradient = Brush.sweepGradient(listOf(PrimaryBlue, AccentViolet, PrimaryBlue))
}

private val DragonDarkScheme = darkColorScheme(
    primary = DragonColors.PrimaryBlue,
    secondary = DragonColors.AccentViolet,
    background = DragonColors.CanvasBg,
    surface = DragonColors.GlassFill,
    onPrimary = Color.White,
    onBackground = DragonColors.TextPrimary,
    onSurface = DragonColors.TextPrimary
)

@Composable
fun DragonTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DragonDarkScheme,
        content = content
    )
}

fun Modifier.dragonGlassCard(
    radius: Dp = 16.dp,
    elevated: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(if (elevated) DragonColors.GlassFillElevated else DragonColors.GlassFill)
        .border(
            BorderStroke(1.dp, if (elevated) DragonColors.GlassBorderStrong else DragonColors.GlassBorder),
            shape
        )
}
