package com.example.placeverify.ui.auth

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.PrimaryAmberYellow
import com.example.placeverify.ui.theme.RoyalBlue
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

@Composable
fun SplashScreen(
    onNavigateToDashboard: (String) -> Unit,
    onNavigateToRoleSelection: () -> Unit
) {
    val isPreview = androidx.compose.ui.platform.LocalInspectionMode.current
    var startAnimation by remember { mutableStateOf(isPreview) }
    val alphaAnim = animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0.8f,
        animationSpec = tween(durationMillis = 1200),
        label = "splash_alpha"
    )
    val scaleAnim = animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0.8f,
        animationSpec = tween(durationMillis = 1000),
        label = "splash_scale"
    )

    val repository = remember(isPreview) { if (!isPreview) PlaceVerifyRepository() else null }

    var attempt by remember { mutableIntStateOf(0) }
    var sessionError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(attempt, isPreview) {
        startAnimation = true
        if (isPreview) return@LaunchedEffect
        sessionError = null
        delay(2000)
        val repo = repository ?: return@LaunchedEffect
        val currentUserId = repo.getCurrentUserId()
        if (currentUserId != null) {
            try { onNavigateToDashboard(repo.sessionClaims().first) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { sessionError = com.example.placeverify.ui.safeError(e).message }
        } else {
            onNavigateToRoleSelection()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DeepNavy, RoyalBlue)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Ambient Particle Network Layer
        SplashParticleEffect(
            modifier = Modifier.fillMaxSize(),
            particleCount = 50
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(24.dp)
                .scale(scaleAnim.value)
                .alpha(alphaAnim.value)
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = Color.White.copy(alpha = 0.15f),
                modifier = Modifier.size(100.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Verified,
                        contentDescription = "Logo",
                        tint = Color.White,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "PlaceVerify",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                ),
                color = Color.White
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Verified Placement Intelligence Platform",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            sessionError?.let {
                Text(it, color = Color.White)
                Button(onClick = { attempt++ }) { Text("Retry") }
                TextButton(onClick = { repository?.signOut(); onNavigateToRoleSelection() }) { Text("Sign out", color = Color.White) }
            }
            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "\"Trust Every Placement Update.\"",
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                    fontWeight = FontWeight.Medium
                ),
                color = Color.White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )
        }
    }
}

private data class SplashParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var radius: Float,
    var baseAlpha: Float,
    var alphaPulseSpeed: Float,
    var pulsePhase: Float,
    val color: Color
)

@Composable
fun SplashParticleEffect(
    modifier: Modifier = Modifier,
    particleCount: Int = 45
) {
    val particleColors = remember {
        listOf(
            PrimaryAmberYellow,
            Color.White,
            Color(0xFF60A5FA),
            Color(0xFFFDE047)
        )
    }

    val particles = remember {
        List(particleCount) {
            SplashParticle(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                vx = (Random.nextFloat() - 0.5f) * 0.0005f,
                vy = -(Random.nextFloat() * 0.0008f + 0.0002f),
                radius = Random.nextFloat() * 3.5f + 1.5f,
                baseAlpha = Random.nextFloat() * 0.5f + 0.2f,
                alphaPulseSpeed = Random.nextFloat() * 0.04f + 0.015f,
                pulsePhase = Random.nextFloat() * 2f * Math.PI.toFloat(),
                color = particleColors[Random.nextInt(particleColors.size)]
            )
        }
    }

    var timeNanos by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { frameTimeNanos ->
                timeNanos = frameTimeNanos
            }
        }
    }

    Canvas(modifier = modifier) {
        val currentFrame = timeNanos
        if (currentFrame < 0L) return@Canvas

        val width = size.width
        val height = size.height
        val maxConnectDist = 90.dp.toPx()
        val maxConnectDistSq = maxConnectDist * maxConnectDist

        // Update positions & draw connection lines first
        for (i in particles.indices) {
            val p1 = particles[i]
            p1.x += p1.vx
            p1.y += p1.vy
            p1.pulsePhase += p1.alphaPulseSpeed

            if (p1.y < -0.05f) {
                p1.y = 1.05f
                p1.x = Random.nextFloat()
            }
            if (p1.x < -0.05f) p1.x = 1.05f
            if (p1.x > 1.05f) p1.x = -0.05f

            val p1x = p1.x * width
            val p1y = p1.y * height

            for (j in i + 1 until particles.size) {
                val p2 = particles[j]
                val p2x = p2.x * width
                val p2y = p2.y * height
                val dx = p1x - p2x
                val dy = p1y - p2y
                val distSq = dx * dx + dy * dy

                if (distSq < maxConnectDistSq) {
                    val dist = sqrt(distSq)
                    val lineAlpha = (1f - dist / maxConnectDist) * 0.12f
                    drawLine(
                        color = PrimaryAmberYellow.copy(alpha = lineAlpha),
                        start = Offset(p1x, p1y),
                        end = Offset(p2x, p2y),
                        strokeWidth = 0.8.dp.toPx()
                    )
                }
            }
        }

        // Draw individual particles
        particles.forEach { particle ->
            val pulse = (sin(particle.pulsePhase) + 1f) / 2f
            val currentAlpha = (particle.baseAlpha * (0.4f + 0.6f * pulse)).coerceIn(0f, 1f)

            val px = particle.x * width
            val py = particle.y * height
            val radiusPx = particle.radius.dp.toPx()

            // Outer soft glow for larger particles
            if (particle.radius > 3.5f) {
                drawCircle(
                    color = particle.color.copy(alpha = currentAlpha * 0.25f),
                    radius = radiusPx * 2.2f,
                    center = Offset(px, py)
                )
            }

            // Core particle circle
            drawCircle(
                color = particle.color.copy(alpha = currentAlpha),
                radius = radiusPx,
                center = Offset(px, py)
            )
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun SplashScreenPreview() {
    SplashScreen(
        onNavigateToDashboard = {},
        onNavigateToRoleSelection = {}
    )
}


