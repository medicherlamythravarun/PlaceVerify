package com.example.placeverify.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.placeverify.ui.theme.*

// Material Design 3 Soft UI Bevel Highlight Border Brush
val Card3DBorderBrush = Brush.verticalGradient(
    colors = listOf(
        Color(0xFFFFFFFF),       // Crisp Top Light Highlight
        Color(0xFFF1F5F9),       // Soft Neutral Mid-tone
        Color(0xFFE2E8F0)        // Subtle Bottom Shadow Outline
    )
)

val LiquidNavyGradient = Brush.linearGradient(
    colors = listOf(DarkCharcoal, Color(0xFF1E293B), DarkCharcoal)
)

val LiquidBlueGradient = Brush.linearGradient(
    colors = listOf(DarkCharcoal, DarkCharcoal)
)

val LiquidGlassBackdrop = Brush.verticalGradient(
    colors = listOf(OffWhiteBg, OffWhiteBg)
)

val GlassBorderBrush = Brush.linearGradient(
    colors = listOf(PureWhite, PureWhite.copy(alpha = 0.5f))
)

val GlassDarkBorderBrush = Brush.linearGradient(
    colors = listOf(PureWhite.copy(alpha = 0.4f), PureWhite.copy(alpha = 0.1f))
)

fun Modifier.liquidGlassCard(
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color = PureWhite,
    borderColor: Color = CardBorder
) = this
    .clip(shape)
    .background(backgroundColor)
    .border(1.dp, Card3DBorderBrush, shape)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color = PureWhite,
    borderColor: Color = CardBorder,
    elevation: Dp = 4.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.border(1.dp, Card3DBorderBrush, shape),
        shape = shape,
        color = backgroundColor,
        shadowElevation = elevation,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            content()
        }
    }
}
