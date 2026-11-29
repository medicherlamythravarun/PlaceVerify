package com.example.placeverify.ui.officer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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
import com.example.placeverify.data.MisinformationReport
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.ui.theme.*

@Composable
fun OfficerDashboardScreen(
    opportunities: List<PlacementOpportunity>,
    reports: List<MisinformationReport>,
    onNavigateToDrives: () -> Unit,
    onNavigateToPostDrive: () -> Unit,
    onNavigateToRegistrations: () -> Unit,
    onNavigateToReports: () -> Unit,
    onNavigateToEligibility: () -> Unit,
    onProfileClick: () -> Unit
) {
    val pendingReportsCount = reports.count { it.status.lowercase() == "pending" }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Officer Hero Header Banner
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
                                text = "Placement Officer Portal",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Officer Control Hub",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                        Text(
                            text = "Manage campus placement drives, registrations & verification requests",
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

        // Metrics Summary Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricStatChip(
                label = "Active Drives",
                value = opportunities.size.toString(),
                icon = Icons.Default.Work,
                bgColor = SoftBlueBg,
                accentColor = RoyalBlue,
                modifier = Modifier.weight(1f),
                onClick = onNavigateToDrives
            )
            MetricStatChip(
                label = "Open Reports",
                value = reports.size.toString(),
                icon = Icons.Default.Report,
                bgColor = SoftRoseBg,
                accentColor = Color(0xFFE11D48),
                modifier = Modifier.weight(1f),
                onClick = onNavigateToReports
            )
            MetricStatChip(
                label = "Eligibility",
                value = "Active",
                icon = Icons.Default.School,
                bgColor = SoftGreenBg,
                accentColor = SuccessGreen,
                modifier = Modifier.weight(1f),
                onClick = onNavigateToEligibility
            )
        }

        // Action Hub Grid
        Text(
            text = "Officer Tools & Actions",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = DeepNavy
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OfficerActionCard(
                    title = "Post Placement Drive",
                    subtitle = "Create & submit verified drive announcement",
                    icon = Icons.Default.AddCircle,
                    bgColor = SoftBlueBg,
                    accentColor = RoyalBlue,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToPostDrive
                )
                OfficerActionCard(
                    title = "Manage Drives",
                    subtitle = "Edit active drives & review status",
                    icon = Icons.Default.Work,
                    bgColor = SoftPurpleBg,
                    accentColor = Color(0xFF7C3AED),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToDrives
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OfficerActionCard(
                    title = "Student Registrations",
                    subtitle = "Track student drive registrations",
                    icon = Icons.Default.People,
                    bgColor = SoftGreenBg,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToRegistrations
                )
                OfficerActionCard(
                    title = "Misinformation Reports",
                    subtitle = "Review reported drives & scam alerts",
                    icon = Icons.Default.Report,
                    bgColor = SoftRoseBg,
                    accentColor = Color(0xFFE11D48),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToReports
                )
            }

            OfficerActionCard(
                title = "Student Eligibility Criteria",
                subtitle = "Set minimum CGPA, backlog thresholds & branch requirements",
                icon = Icons.Default.School,
                bgColor = SoftAmberBg,
                accentColor = Color(0xFFD97706),
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToEligibility
            )
        }

        // Active Drives Overview
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Recent Campus Drives",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DeepNavy
                )
                Text(
                    text = "Published recruitment announcements",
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
                    Text("No drives currently posted.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                }
            }
        } else {
            opportunities.take(3).forEach { opp ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onNavigateToDrives),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = opp.companyName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = DeepNavy
                            )
                            Text(
                                text = opp.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Package: ${opp.ctc} · Deadline: ${opp.deadline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (opp.isVerified) SoftGreenBg else SoftAmberBg
                        ) {
                            Text(
                                text = if (opp.isVerified) "Verified" else "Pending",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (opp.isVerified) SuccessGreen else WarningAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricStatChip(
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
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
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
private fun OfficerActionCard(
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
