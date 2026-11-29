package com.example.placeverify.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.placeverify.ui.theme.*

@Composable
fun CircularScoreGauge(
    score: Int,
    maxScore: Int = 100,
    title: String = "Score",
    subtitle: String = "",
    size: Dp = 140.dp,
    strokeWidth: Dp = 12.dp,
    primaryColor: Color = RoyalBlue,
    secondaryColor: Color = SuccessGreen,
    modifier: Modifier = Modifier
) {
    val percentage = (score.coerceIn(0, maxScore).toFloat() / maxScore).coerceIn(0f, 1f)
    val sweepAngle = percentage * 260f
    val startAngle = 140f

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(size)
            ) {
                Canvas(modifier = Modifier.size(size)) {
                    val strokePx = strokeWidth.toPx()
                    val arcSize = size.toPx() - strokePx

                    // Background Track Arc
                    drawArc(
                        color = InputBg,
                        startAngle = startAngle,
                        sweepAngle = 260f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(strokePx / 2, strokePx / 2),
                        size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )

                    // Foreground Gradient Progress Arc
                    if (sweepAngle > 0f) {
                        drawArc(
                            brush = Brush.horizontalGradient(
                                colors = listOf(primaryColor, secondaryColor)
                            ),
                            startAngle = startAngle,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = androidx.compose.ui.geometry.Offset(strokePx / 2, strokePx / 2),
                            size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }

                // Inner Content Readout
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$score%",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = DeepNavy
                    )
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }

            if (title.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SoftBlueBg
                ) {
                    Text(
                        text = title,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = RoyalBlue
                    )
                }
            }
        }
    }
}
