package com.example.placeverify.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.ui.theme.*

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
    content: @Composable () -> Unit
) {
    val progress by animateFloatAsState(
        targetValue = if (isOpen) 1f else 0f,
        animationSpec = spring(stiffness = 250f, dampingRatio = 0.85f),
        label = "drawerProgress"
    )

    val scale = 1f - (progress * 0.18f)
    val translationX = (progress * 260.dp.value).dp
    val roundedCorners = (progress.coerceAtLeast(0f) * 28.dp.value).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PrimaryWhite)
    ) {
        // Background Fixed Navigation Drawer Content
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(260.dp)
                .clipToBounds()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Top
        ) {
            // Drawer Top Header: Close X Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PrimaryYellow
                ) {
                    Text(
                        text = "PV",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = PrimaryText
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = DisabledSurface,
                    modifier = Modifier
                        .size(36.dp)
                        .clickable(onClick = onClose)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Menu",
                            tint = PrimaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = drawerHeaderTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = PrimaryText
            )
            Text(
                text = drawerHeaderSubtitle,
                style = MaterialTheme.typography.labelMedium,
                color = SecondaryText
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Drawer Navigation Menu Items (Fixed in position and alignment without scale/staggered motion)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                menuItems.forEach { item ->
                    val isSelected = selectedItemId == item.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) SoftYellow else Color.Transparent,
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
                                    tint = PrimaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = PrimaryText
                                )
                            }

                            item.badge?.let { badgeText ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = PrimaryYellow
                                ) {
                                    Text(
                                        text = badgeText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = PrimaryText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Dedicated Profile Item (Fixed in position and alignment)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = DisabledSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onClose()
                        onProfileClick()
                    }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "My Profile",
                        tint = PrimaryText,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = "My Account Profile",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryText
                    )
                }
            }
        }

        // Main Foreground Perspective Panel (Shifts & scales into right-side peek strip)
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.scaleX = scale
                    this.scaleY = scale
                    this.translationX = translationX.toPx()
                }
                .border(
                    width = if (isOpen) 1.dp else 0.dp,
                    color = BorderColor,
                    shape = RoundedCornerShape(roundedCorners)
                )
                .clip(RoundedCornerShape(roundedCorners)),
            shape = RoundedCornerShape(roundedCorners),
            color = PrimaryWhite,
            shadowElevation = if (isOpen) 10.dp else 0.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()

                // Overlay & drag gesture handling over right-side peek strip when drawer is open
                if (isOpen || progress > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(PrimaryText.copy(alpha = (progress * 0.12f)))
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
