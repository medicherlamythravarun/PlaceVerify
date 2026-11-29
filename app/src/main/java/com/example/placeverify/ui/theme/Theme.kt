package com.example.placeverify.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val PlaceVerifyColorScheme = lightColorScheme(
    primary = PrimaryAmberYellow,
    onPrimary = DarkCharcoal,
    primaryContainer = ActivePillYellow,
    onPrimaryContainer = DarkCharcoal,
    secondary = DarkCharcoal,
    onSecondary = PureWhite,
    background = PrimaryAmberYellow,
    onBackground = TextCharcoal,
    surface = PureWhite,
    onSurface = TextCharcoal,
    surfaceVariant = DisabledSurface,
    onSurfaceVariant = MutedSlateGray,
    error = UnverifiedText,
    onError = PureWhite,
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
