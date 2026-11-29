package com.example.placeverify.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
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
        animationSpec = spring(stiffness = 300f, dampingRatio = 0.82f),
        label = "drawerProgress"
    )

    val scale = 1f - (progress * 0.15f)
    val translationX = (progress * 260.dp.value).dp
    val roundedCorners = (progress.coerceAtLeast(0f) * 28.dp.value).dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF172554))
                )
            )
    ) {
        // Background Perspective Drawer Menu Content
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(260.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.Top
        ) {
            // Drawer Top Header: Close X Button (Right)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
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

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = drawerHeaderTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = PureWhite
            )
            Text(
                text = drawerHeaderSubtitle,
                style = MaterialTheme.typography.labelMedium,
                color = PureWhite.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Drawer Navigation Menu Items
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                menuItems.forEach { item ->
                    val isSelected = selectedItemId == item.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) PureWhite.copy(alpha = 0.18f) else Color.Transparent,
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
                                    tint = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.8f),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = if (isSelected) PureWhite else PureWhite.copy(alpha = 0.9f)
                                )
                            }

                            item.badge?.let { badgeText ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = RoyalBlue
                                ) {
                                    Text(
                                        text = badgeText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = PureWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Dedicated Profile Item at the bottom vertically in the drawer menu
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PureWhite.copy(alpha = 0.15f),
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
                        contentDescription = "Profile",
                        tint = PureWhite,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Text(
                        text = "My Profile",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = PureWhite
                    )
                }
            }
        }

        // Main Animated Scaling Content Panel
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    this.translationX = translationX.toPx()
                    this.scaleX = scale
                    this.scaleY = scale
                }
                .clip(RoundedCornerShape(roundedCorners)),
            shape = RoundedCornerShape(roundedCorners),
            color = OffWhiteBg,
            shadowElevation = if (isOpen) 10.dp else 0.dp
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                content()

                // Non-intrusive Overlay Scrim when drawer is open
                if (isOpen) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.15f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onClose
                            )
                    )
                }
            }
        }
    }
}
