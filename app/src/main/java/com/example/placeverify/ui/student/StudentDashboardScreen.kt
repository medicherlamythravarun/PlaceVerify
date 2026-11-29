package com.example.placeverify.ui.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.isLegallyVerified
import com.example.placeverify.ui.theme.*


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentDashboardScreen(
    opportunities: List<PlacementOpportunity>,
    applicationsCount: Int,
    notificationsCount: Int,
    onNavigateToDrives: () -> Unit,
    onNavigateToDetail: (String) -> Unit,
    onNavigateToSaved: () -> Unit,
    onNavigateToApplications: () -> Unit,
    onNavigateToInterview: () -> Unit,
    onNavigateToResume: () -> Unit,
    onNavigateToCompany: () -> Unit,
    onNavigateToRegistrations: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onProfileClick: () -> Unit
) {
    val verifiedDrives = opportunities.filter { it.isLegallyVerified() }
    val savedCount = opportunities.count { it.isSaved }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Hero Banner Header
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = DeepNavy),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = RoyalBlue.copy(alpha = 0.25f)
                        ) {
                            Text(
                                text = "Campus Student Hub",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Placement Dashboard",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                        Text(
                            text = "Verified recruitment intelligence & active placement drives",
                            style = MaterialTheme.typography.bodySmall,
                            color = PureWhite.copy(alpha = 0.8f)
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = PureWhite.copy(alpha = 0.15f),
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(onClick = onProfileClick)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = "Profile",
                                tint = PureWhite,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick Metrics Carousel / Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardStatChip(
                label = "Active Drives",
                value = opportunities.size.toString(),
                icon = Icons.Default.Work,
                bgColor = SoftBlueBg,
                accentColor = RoyalBlue,
                modifier = Modifier.weight(1f),
                onClick = onNavigateToDrives
            )
            DashboardStatChip(
                label = "Applications",
                value = applicationsCount.toString(),
                icon = Icons.AutoMirrored.Filled.Assignment,
                bgColor = SoftPurpleBg,
                accentColor = Color(0xFF7C3AED),
                modifier = Modifier.weight(1f),
                onClick = onNavigateToApplications
            )
            DashboardStatChip(
                label = "Saved",
                value = savedCount.toString(),
                icon = Icons.Default.Bookmark,
                bgColor = SoftRoseBg,
                accentColor = Color(0xFFE11D48),
                modifier = Modifier.weight(1f),
                onClick = onNavigateToSaved
            )
            DashboardStatChip(
                label = "Alerts",
                value = notificationsCount.toString(),
                icon = Icons.Default.Notifications,
                bgColor = SoftAmberBg,
                accentColor = WarningAmber,
                modifier = Modifier.weight(1f),
                onClick = onNavigateToNotifications
            )
        }

        // Feature Action Hub Grid
        Text(
            text = "Explore Feature Tools",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = DeepNavy
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FeatureHubCard(
                    title = "AI Interview Prep",
                    subtitle = "Grounded practice questions & answer keys",
                    icon = Icons.Default.Psychology,
                    bgColor = SoftBlueBg,
                    accentColor = RoyalBlue,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToInterview
                )
                FeatureHubCard(
                    title = "Resume Studio",
                    subtitle = "Build ATS-friendly profile resumes",
                    icon = Icons.Default.Description,
                    bgColor = SoftPurpleBg,
                    accentColor = Color(0xFF7C3AED),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToResume
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FeatureHubCard(
                    title = "Company Registry",
                    subtitle = "Explore verified corporate partners",
                    icon = Icons.Default.Apartment,
                    bgColor = SoftGreenBg,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToCompany
                )
                FeatureHubCard(
                    title = "Registrations",
                    subtitle = "View drive enrollment status",
                    icon = Icons.Default.HowToReg,
                    bgColor = SoftAmberBg,
                    accentColor = Color(0xFFD97706),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToRegistrations
                )
            }
        }

        // Recent Verified Drives Section
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Featured Campus Drives",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )
                Text(
                    text = "Verified company recruitment opportunities",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            TextButton(onClick = onNavigateToDrives) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("View All", color = RoyalBlue, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = RoyalBlue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        if (opportunities.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite)
            ) {
                Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("No placement drives posted yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        } else {
            opportunities.take(4).forEach { opp ->
                OpportunityCard(opportunity = opp, onClick = { onNavigateToDetail(opp.id) })
            }
        }
    }
}

@Composable
private fun DashboardStatChip(
    label: String,
    value: String,
    icon: ImageVector,
    bgColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(bgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = accentColor, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = DeepNavy
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun FeatureHubCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    bgColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(22.dp))
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = TextSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = DeepNavy
            )

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2
            )
        }
    }
}
