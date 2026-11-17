package com.willone.willdesign.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val WdColorScheme = lightColorScheme(
    primary = WdColors.Primary,
    onPrimary = WdColors.OnPrimary,
    primaryContainer = WdColors.SecondaryContainer,
    onPrimaryContainer = WdColors.OnSecondaryContainer,
    secondary = WdColors.ChipSelected,
    onSecondary = WdColors.OnPrimary,
    secondaryContainer = WdColors.SecondaryContainer,
    onSecondaryContainer = WdColors.OnSecondaryContainer,
    background = WdColors.Background,
    onBackground = WdColors.TextPrimary,
    surface = WdColors.Surface,
    onSurface = WdColors.TextPrimary,
    surfaceVariant = WdColors.Surface,
    onSurfaceVariant = WdColors.TextSecondary,
    surfaceContainerHighest = WdColors.Surface,
    outline = WdColors.TextTertiary,
    outlineVariant = WdColors.OutlineVariant,
    error = WdColors.Error,
    errorContainer = WdColors.ErrorContainer,
)

private val WdShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun WillDesignTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WdColorScheme, typography = WdTypography, shapes = WdShapes, content = content)
}
