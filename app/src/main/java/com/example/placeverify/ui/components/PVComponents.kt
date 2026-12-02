package com.example.placeverify.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import kotlinx.coroutines.delay
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.getSecurityLevel
import com.example.placeverify.data.isDeadlineExpired
import com.example.placeverify.ui.theme.*

@Composable
fun PVSquareLoader(
    modifier: Modifier = Modifier,
    message: String = "Loading..."
) {
    val infiniteTransition = rememberInfiniteTransition(label = "PVSquareLoader")

    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tracerProgress"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OffWhiteBg.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.size(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 8.dp.toPx()
                        val side = size.width - strokeWidth
                        val frameColor = Color(0xFFE2E8F0)

                        drawRect(
                            color = frameColor,
                            topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
                            size = Size(side, side),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Square)
                        )

                        val tracerSize = side / 3.5f
                        val currentPos = progress % 4f

                        val offset = when {
                            currentPos < 1f -> {
                                val ratio = currentPos
                                Offset(strokeWidth / 2 + ratio * (side - tracerSize), strokeWidth / 2)
                            }
                            currentPos < 2f -> {
                                val ratio = currentPos - 1f
                                Offset(strokeWidth / 2 + side - tracerSize, strokeWidth / 2 + ratio * (side - tracerSize))
                            }
                            currentPos < 3f -> {
                                val ratio = currentPos - 2f
                                Offset(strokeWidth / 2 + (1f - ratio) * (side - tracerSize), strokeWidth / 2 + side - tracerSize)
                            }
                            else -> {
                                val ratio = currentPos - 3f
                                Offset(strokeWidth / 2, strokeWidth / 2 + (1f - ratio) * (side - tracerSize))
                            }
                        }

                        drawRect(
                            color = DarkCharcoal,
                            topLeft = offset,
                            size = Size(tracerSize, tracerSize)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = message,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DarkCharcoal
                )
            }
        }
    }
}

@Composable
fun PVPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(Spacing.buttonHeight),
        enabled = enabled && !loading,
        shape = ButtonCornerShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = DarkCharcoal,
            contentColor = PureWhite,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = MutedSlateGray
        )
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = PrimaryAmberYellow,
                strokeWidth = 2.dp
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = PureWhite
            )
        }
    }
}

@Composable
fun PVSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(Spacing.buttonHeight),
        enabled = enabled,
        shape = ButtonCornerShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = PrimaryAmberYellow,
            contentColor = DarkCharcoal,
            disabledContainerColor = DisabledSurface,
            disabledContentColor = MutedSlateGray
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = DarkCharcoal
        )
    }
}

@Composable
fun PVOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = DarkCharcoal
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(48.dp),
        enabled = enabled,
        shape = ButtonCornerShape,
        border = ButtonDefaults.outlinedButtonBorder.copy(brush = androidx.compose.ui.graphics.SolidColor(color)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = color)
    }
}

@Composable
fun PVTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    errorMessage: String? = null,
    readOnly: Boolean = false,
    singleLine: Boolean = true
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(label) },
            placeholder = { if (placeholder.isNotBlank()) Text(placeholder) },
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            isError = isError,
            readOnly = readOnly,
            singleLine = singleLine,
            shape = InputCornerShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = DarkCharcoal,
                unfocusedBorderColor = BorderColor,
                focusedLabelColor = DarkCharcoal,
                unfocusedLabelColor = MutedSlateGray,
                focusedContainerColor = PureWhite,
                unfocusedContainerColor = PureWhite
            )
        )
        if (isError && !errorMessage.isNullOrBlank()) {
            Text(text = errorMessage, style = MaterialTheme.typography.bodySmall, color = UnverifiedText)
        }
    }
}

@Composable
fun PVSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String = "Search placement drives, companies...",
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MutedSlateGray) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search", tint = DarkCharcoal) },
        singleLine = true,
        shape = InputCornerShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = DarkCharcoal,
            unfocusedBorderColor = BorderColor,
            focusedContainerColor = PureWhite,
            unfocusedContainerColor = PureWhite
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PVTopAppBar(
    title: String,
    onMenuClick: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = DarkCharcoal
            )
        },
        navigationIcon = {
            IconButton(onClick = onMenuClick) {
                Icon(Icons.Default.Menu, contentDescription = "Menu", tint = DarkCharcoal)
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = PrimaryAmberYellow)
    )
}

@Composable
fun PVCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    backgroundColor: Color = PureWhite,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardMod = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, CardCornerShape)
            .clickable(onClick = onClick)
    } else {
        modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, CardCornerShape)
    }

    Card(
        modifier = cardMod,
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = backgroundColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun PVStatusChip(
    opportunity: PlacementOpportunity,
    modifier: Modifier = Modifier
) {
    val secLevel = opportunity.getSecurityLevel()
    val isExpired = opportunity.isDeadlineExpired()

    val label = when {
        isExpired -> "Closed"
        secLevel == "GREAT" -> "Great Security"
        secLevel == "MEDIUM" -> "Medium Risk"
        secLevel == "RISKY" -> "Risky"
        else -> "Unverified"
    }

    val bg = when {
        isExpired -> UnverifiedBg
        secLevel == "GREAT" -> VerifiedBg
        secLevel == "MEDIUM" -> RiskyBg
        secLevel == "RISKY" -> UnverifiedBg
        else -> UnverifiedBg
    }

    val color = when {
        isExpired -> UnverifiedText
        secLevel == "GREAT" -> VerifiedText
        secLevel == "MEDIUM" -> RiskyText
        secLevel == "RISKY" -> UnverifiedText
        else -> UnverifiedText
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    isExpired -> Icons.Default.Info
                    secLevel == "GREAT" -> Icons.Default.CheckCircle
                    secLevel == "MEDIUM" -> Icons.Default.Warning
                    else -> Icons.Default.ReportProblem
                },
                contentDescription = label,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

@Composable
fun ModernDashboardCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .height(132.dp)
            .fillMaxWidth()
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
        ) {
            // Faded Large Watermark Icon in Bottom-Right
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor.copy(alpha = 0.09f),
                modifier = Modifier
                    .size(92.dp)
                    .align(Alignment.BottomEnd)
                    .offset(x = 16.dp, y = 16.dp)
            )

            // Card Foreground Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.Start
            ) {
                // Top-Left Circular Badge Icon
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.12f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = title,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Title & Subtitle at Bottom
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        ),
                        color = TextCharcoal
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = MutedSlateGray
                    )
                }
            }
        }
    }
}

@Composable
fun RecentDrivesPagerCard(
    opportunities: List<PlacementOpportunity>,
    onNavigateToDrives: () -> Unit,
    modifier: Modifier = Modifier
) {
    val recentDrives = remember(opportunities) { opportunities.take(4) }

    if (recentDrives.isEmpty()) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .border(1.dp, CardBorder, RoundedCornerShape(22.dp)),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No drives yet",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MutedSlateGray
                )
            }
        }
    } else {
        val pagerState = rememberPagerState(pageCount = { recentDrives.size })

        // Auto-animate horizontally every 4 seconds
        LaunchedEffect(recentDrives.size) {
            if (recentDrives.size > 1) {
                while (true) {
                    delay(4000L)
                    val nextPage = (pagerState.currentPage + 1) % recentDrives.size
                    pagerState.animateScrollToPage(nextPage)
                }
            }
        }

        Card(
            modifier = modifier
                .fillMaxWidth()
                .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
                .clickable(onClick = onNavigateToDrives),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { pageIndex ->
                    val opp = recentDrives[pageIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left Circular Icon Badge
                        Surface(
                            shape = CircleShape,
                            color = SoftBlueBg,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Work,
                                    contentDescription = null,
                                    tint = DarkCharcoal,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        // Drive Info
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = opp.companyName,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = TextCharcoal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${opp.title} · ${opp.ctc}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MutedSlateGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        // Status Tag
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SoftGreenBg
                        ) {
                            Text(
                                text = "Open",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = SuccessGreen
                            )
                        }
                    }
                }

                if (recentDrives.size > 1) {
                    Spacer(modifier = Modifier.height(14.dp))

                    // Pager Page Indicators
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(recentDrives.size) { iteration ->
                            val isSelected = pagerState.currentPage == iteration
                            val width by animateDpAsState(
                                targetValue = if (isSelected) 18.dp else 6.dp,
                                label = "indicator_width"
                            )
                            Box(
                                modifier = Modifier
                                    .height(6.dp)
                                    .width(width)
                                    .clip(CircleShape)
                                    .background(if (isSelected) DarkCharcoal else Color(0xFFE2E8F0))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PVStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .border(1.dp, BorderColor, CardCornerShape)
            .clickable(onClick = onClick),
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(SoftYellowSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = DarkCharcoal, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = DarkCharcoal
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MutedSlateGray
            )
        }
    }
}

@Composable
fun PVSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = DarkCharcoal
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlateGray
                )
            }
        }

        if (!actionText.isNullOrBlank() && onActionClick != null) {
            TextButton(onClick = onActionClick) {
                Text(text = actionText, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = DarkCharcoal)
            }
        }
    }
}

@Composable
fun PVEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Default.Info,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, BorderColor, CardCornerShape),
        shape = CardCornerShape,
        colors = CardDefaults.cardColors(containerColor = PureWhite)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(SoftYellowSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(28.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MutedSlateGray
            )
            if (!actionLabel.isNullOrBlank() && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                PVSecondaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.width(180.dp))
            }
        }
    }
}

@Composable
fun PVConfirmationDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        containerColor = PureWhite,
        titleContentColor = DarkCharcoal,
        textContentColor = DarkCharcoal,
        title = { Text(text = title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)) },
        text = { Text(text = message, style = MaterialTheme.typography.bodyMedium, color = MutedSlateGray) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = ButtonCornerShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (destructive) UnverifiedText else DarkCharcoal,
                    contentColor = PureWhite
                )
            ) {
                Text(text = confirmText, fontWeight = FontWeight.Bold, color = PureWhite)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                shape = ButtonCornerShape,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkCharcoal)
            ) {
                Text(text = "Cancel", fontWeight = FontWeight.Bold, color = DarkCharcoal)
            }
        }
    )
}

data class NavigationTabItem<T>(
    val tab: T,
    val title: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@Composable
fun <T> PVFloatingNavigationBar(
    items: List<NavigationTabItem<T>>,
    selectedTab: T,
    onTabSelected: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .navigationBarsPadding(),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = CircleShape,
            color = PureWhite,
            shadowElevation = 12.dp,
            tonalElevation = 0.dp,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE5E7EB))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isSelected = selectedTab == item.tab
                    val activeColor = Color(0xFFEA580C)
                    val inactiveColor = Color(0xFF6B7280)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onTabSelected(item.tab) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = if (isSelected) activeColor else inactiveColor,
                                modifier = Modifier.size(22.dp)
                            )
                            if (item.badgeCount > 0) {
                                Surface(
                                    modifier = Modifier.offset(x = 6.dp, y = (-4).dp),
                                    shape = CircleShape,
                                    color = UnverifiedText
                                ) {
                                    Text(
                                        text = if (item.badgeCount > 99) "99+" else item.badgeCount.toString(),
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = PureWhite
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = if (isSelected) activeColor else inactiveColor
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun RecentDrivesPagerPreview() {
    val sampleDrives = remember {
        listOf(
            PlacementOpportunity("1", "Amazon", "SDE-1", "18-24 LPA", "15 Oct", "Active"),
            PlacementOpportunity("2", "Google", "SWE Intern", "1.2L/month", "20 Oct", "Active"),
            PlacementOpportunity("3", "Microsoft", "Data Engineer", "16 LPA", "22 Oct", "Active"),
            PlacementOpportunity("4", "Goldman Sachs", "Analyst", "22 LPA", "25 Oct", "Active")
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(OffWhiteBg)
            .padding(16.dp)
    ) {
        RecentDrivesPagerCard(
            opportunities = sampleDrives,
            onNavigateToDrives = {}
        )
    }
}

@androidx.compose.ui.tooling.preview.Preview(showBackground = true)
@Composable
private fun ModernDashboardGridPreview() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(OffWhiteBg)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModernDashboardCard(
                title = "Appointments",
                subtitle = "Check",
                icon = Icons.Default.Info,
                accentColor = Color(0xFF6366F1),
                onClick = {},
                modifier = Modifier.weight(1f)
            )
            ModernDashboardCard(
                title = "Records",
                subtitle = "Upload",
                icon = Icons.Default.Search,
                accentColor = Color(0xFF10B981),
                onClick = {},
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModernDashboardCard(
                title = "Prescriptions",
                subtitle = "Create",
                icon = Icons.Default.Warning,
                accentColor = Color(0xFFF59E0B),
                onClick = {},
                modifier = Modifier.weight(1f)
            )
            ModernDashboardCard(
                title = "Symptoms",
                subtitle = "Checker",
                icon = Icons.Default.CheckCircle,
                accentColor = Color(0xFF8B5CF6),
                onClick = {},
                modifier = Modifier.weight(1f)
            )
        }
    }
}

