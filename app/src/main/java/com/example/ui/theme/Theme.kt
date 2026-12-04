package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SystemHudColorScheme = darkColorScheme(
    primary = SystemCyan,
    onPrimary = SystemObsidian,
    primaryContainer = SystemCyanContainer,
    onPrimaryContainer = SystemCyan,
    secondary = MonarchViolet,
    onSecondary = TextPrimary,
    secondaryContainer = MonarchVioletContainer,
    onSecondaryContainer = MonarchViolet,
    tertiary = QuestEmerald,
    onTertiary = SystemObsidian,
    tertiaryContainer = QuestEmeraldContainer,
    onTertiaryContainer = QuestEmerald,
    error = PenaltyCrimson,
    onError = TextPrimary,
    errorContainer = PenaltyCrimsonContainer,
    onErrorContainer = PenaltyCrimson,
    background = SystemObsidian,
    onBackground = TextPrimary,
    surface = SystemVoidSurface,
    onSurface = TextPrimary,
    surfaceVariant = SystemPanel,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = SystemPanel,
    surfaceContainerHigh = SystemPanelElevated,
    outline = HudBorder,
    outlineVariant = HudBorder.copy(alpha = 0.5f)
)

private val SystemShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp)
)

@Composable
fun AriseFitTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SystemHudColorScheme,
        typography = AriseTypography,
        shapes = SystemShapes,
        content = content
    )
}
