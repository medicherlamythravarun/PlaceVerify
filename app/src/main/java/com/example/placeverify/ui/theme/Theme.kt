package com.example.placeverify.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val PlaceVerifyColorScheme = lightColorScheme(
    primary = DarkCharcoal,
    onPrimary = PureWhite,
    primaryContainer = PrimaryAmberYellow,
    onPrimaryContainer = DarkCharcoal,
    secondary = DarkCharcoal,
    onSecondary = PureWhite,
    background = OffWhiteBg,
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
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = true
                insetsController.isAppearanceLightNavigationBars = true
            }
        }
    }

    MaterialTheme(
        colorScheme = PlaceVerifyColorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}
