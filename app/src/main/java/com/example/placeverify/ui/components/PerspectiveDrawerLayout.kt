package com.example.placeverify.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin

data class DrawerMenuItem(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val badge: String? = null
)

@Composable
fun PerspectiveDrawerLayout(
    isOpen: Boolean,
    onClose: () -> Unit,
    onProfileClick: () -> Unit,
    menuItems: List<DrawerMenuItem>,
    selectedItemId: String,
    onMenuItemClick: (String) -> Unit,
    drawerHeaderTitle: String = "PlaceVerify",
    drawerHeaderSubtitle: String = "Campus Placement Network",
    userName: String? = null,
    content: @Composable () -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = spring(stiffness = 250f, dampingRatio = 0.85f),
        label = "drawerProgress"
    )

    val repository = remember { com.example.placeverify.data.repository.PlaceVerifyRepository() }
    var loadedName by remember { mutableStateOf(userName ?: com.example.placeverify.data.repository.PlaceVerifyRepository.cachedProfile?.name) }

    LaunchedEffect(isOpen) {
        if (isOpen && loadedName.isNullOrBlank()) {
            val profile = repository.getCurrentUserProfile()
            if (profile != null && profile.name.isNotBlank()) {
                loadedName = profile.name
            }
        }
    }

    val displayName = remember(userName, loadedName, drawerHeaderTitle) {
        when {
            !userName.isNullOrBlank() -> userName
            !loadedName.isNullOrBlank() -> loadedName
            else -> drawerHeaderTitle
        }
    }

    val drawerWidth = 290.dp
    val scale = 1f - (progress * 0.15f)
    val translationX = (progress * drawerWidth.value).dp
    val roundedCorners = (progress.coerceAtLeast(0f) * 28.dp.value).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkCharcoal)
    ) {
        // Slow Wavy Animated Background in Menu
        WavyMenuBackground(
            modifier = Modifier
                .fillMaxHeight()
                .width(drawerWidth)
        )

        // Dark Charcoal Navigation Drawer Menu Content
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(drawerWidth)
                .clipToBounds()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 22.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Top
        ) {
            // Drawer Top Header: Yellow PV Badge Far Left & Close Button Far Right
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PrimaryAmberYellow
                ) {
                    Text(
                        text = "PV",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = DarkCharcoal
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.12f),
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(onClick = onClose)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Menu",
                            tint = PureWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = displayName?.ifBlank { drawerHeaderTitle } ?: drawerHeaderTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = PureWhite
            )
            Text(
                text = drawerHeaderSubtitle,
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Drawer Navigation Menu Items (Selected item highlighted in PrimaryAmberYellow)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                menuItems.forEach { item ->
                    val isSelected = selectedItemId == item.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) PrimaryAmberYellow else Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onMenuItemClick(item.id)
                                onClose()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.title,
                                    tint = if (isSelected) DarkCharcoal else PureWhite.copy(alpha = 0.85f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) DarkCharcoal else PureWhite.copy(alpha = 0.85f)
                                )
                            }

                            item.badge?.let { badgeText ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) DarkCharcoal else PrimaryAmberYellow
                                ) {
                                    Text(
                                        text = badgeText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isSelected) PureWhite else DarkCharcoal
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Dedicated Round Profile Icon Button at Bottom (Enlarged & Moved 15% Upside)
            Surface(
                shape = CircleShape,
                color = PureWhite.copy(alpha = 0.15f),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, PrimaryAmberYellow.copy(alpha = 0.6f)),
                modifier = Modifier
                    .size(60.dp)
                    .clickable {
                        onClose()
                        onProfileClick()
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "My Account Profile",
                        tint = PrimaryAmberYellow,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }

        // Main Foreground Perspective Screen Panel (Soft Light Neutral OffWhiteBg #F5F7F8)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.scaleX = scale
                    this.scaleY = scale
                    this.translationX = translationX.toPx()
                    this.transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                }
                .border(
                    width = if (isOpen) 1.dp else 0.dp,
                    color = BorderColor,
                    shape = RoundedCornerShape(roundedCorners)
                )
                .clip(RoundedCornerShape(roundedCorners)),
            shape = RoundedCornerShape(roundedCorners),
            color = OffWhiteBg,
            shadowElevation = if (isOpen) 12.dp else 0.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()

                // Overlay & drag gesture handling over right-side peek strip when drawer is open
                if (isOpen || progress > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(DarkCharcoal.copy(alpha = (progress * 0.2f)))
                            .pointerInput(Unit) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    if (dragAmount < -10f) {
                                        onClose()
                                    }
                                }
                            }
                            .clickable(enabled = isOpen, onClick = onClose)
                    )
                }
            }
        }
    }
}

@Composable
fun WavyMenuBackground(
    modifier: Modifier = Modifier
) {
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

        val time = currentFrame / 1_000_000_000f
        val width = size.width
        val height = size.height

        // 1. Soft Amber Glowing Wave
        val path1 = Path().apply {
            moveTo(0f, height * 0.25f)
            var x = 0f
            val step = 10.dp.toPx()
            while (x <= width) {
                val y = height * 0.25f + sin(x * 0.015f + time * 0.7f) * 30.dp.toPx() + cos(x * 0.008f + time * 0.4f) * 15.dp.toPx()
                lineTo(x, y)
                x += step
            }
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(
            path = path1,
            brush = Brush.verticalGradient(
                colors = listOf(
                    PrimaryAmberYellow.copy(alpha = 0.07f),
                    Color.Transparent
                )
            )
        )

        // 2. Deep Royal Blue Wave
        val path2 = Path().apply {
            moveTo(0f, height * 0.55f)
            var x = 0f
            val step = 10.dp.toPx()
            while (x <= width) {
                val y = height * 0.55f + cos(x * 0.012f + time * 0.5f) * 40.dp.toPx() + sin(x * 0.005f + time * 0.3f) * 20.dp.toPx()
                lineTo(x, y)
                x += step
            }
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(
            path = path2,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFF3B82F6).copy(alpha = 0.08f),
                    Color.Transparent
                )
            )
        )

        // 3. Ambient Bottom Wave
        val path3 = Path().apply {
            moveTo(0f, height * 0.8f)
            var x = 0f
            val step = 10.dp.toPx()
            while (x <= width) {
                val y = height * 0.8f + sin(x * 0.018f - time * 0.6f) * 25.dp.toPx()
                lineTo(x, y)
                x += step
            }
            lineTo(width, height)
            lineTo(0f, height)
            close()
        }
        drawPath(
            path = path3,
            brush = Brush.verticalGradient(
                colors = listOf(
                    PrimaryAmberYellow.copy(alpha = 0.05f),
                    Color.Transparent
                )
            )
        )
    }
}

