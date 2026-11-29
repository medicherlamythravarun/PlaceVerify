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

val LiquidNavyGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF1E3A8A), Color(0xFF0F172A), Color(0xFF172554))
)

val LiquidBlueGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF3B82F6), Color(0xFF2563EB), Color(0xFF1D4ED8))
)

val LiquidGlassBackdrop = Brush.verticalGradient(
    colors = listOf(Color(0xFFF8FAFC), Color(0xFFEFF6FF), Color(0xFFF1F5F9))
)

val GlassBorderBrush = Brush.linearGradient(
    colors = listOf(PureWhite, PureWhite.copy(alpha = 0.3f))
)

val GlassDarkBorderBrush = Brush.linearGradient(
    colors = listOf(PureWhite.copy(alpha = 0.4f), PureWhite.copy(alpha = 0.1f))
)

fun Modifier.liquidGlassCard(
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color = PureWhite.copy(alpha = 0.88f),
    borderColor: Color = PureWhite.copy(alpha = 0.7f)
) = this
    .clip(shape)
    .background(backgroundColor)
    .border(1.dp, Brush.linearGradient(listOf(borderColor, borderColor.copy(alpha = 0.2f))), shape)

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    backgroundColor: Color = PureWhite.copy(alpha = 0.9f),
    borderColor: Color = CardBorder.copy(alpha = 0.8f),
    elevation: Dp = 2.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.border(1.dp, borderColor, shape),
        shape = shape,
        color = backgroundColor,
        shadowElevation = elevation
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            content()
        }
    }
}
