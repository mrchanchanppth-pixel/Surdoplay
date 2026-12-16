package com.surdoplay.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SurdoDarkColorScheme = darkColorScheme(
    primary = SurdoColors.AppleBlue,
    onPrimary = SurdoColors.PureWhite,
    secondary = SurdoColors.AppleGreen,
    onSecondary = SurdoColors.PureBlack,
    background = SurdoColors.OledBlack,
    onBackground = SurdoColors.TextPrimary,
    surface = SurdoColors.CardSurface,
    onSurface = SurdoColors.TextPrimary,
    surfaceVariant = SurdoColors.ElevatedSurface,
    onSurfaceVariant = SurdoColors.TextSecondary,
    outline = SurdoColors.HairlineDivider
)

@Composable
fun SurdoplayTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SurdoDarkColorScheme,
        typography = SurdoTypography,
        content = content
    )
}
