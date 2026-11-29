package com.example.placeverify.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val PlaceVerifyColorScheme = lightColorScheme(
    primary = PrimaryText,
    onPrimary = PrimaryWhite,
    primaryContainer = PrimaryYellow,
    onPrimaryContainer = PrimaryText,
    secondary = PrimaryText,
    onSecondary = PrimaryWhite,
    background = PrimaryWhite,
    onBackground = PrimaryText,
    surface = PrimaryWhite,
    onSurface = PrimaryText,
    surfaceVariant = DisabledSurface,
    onSurfaceVariant = SecondaryText,
    error = ErrorRed,
    onError = PrimaryWhite,
    outline = BorderColor
)

@Composable
fun PlaceVerifyTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PlaceVerifyColorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
