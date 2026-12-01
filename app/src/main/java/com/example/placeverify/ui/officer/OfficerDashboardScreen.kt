package com.example.placeverify.ui.officer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import com.example.placeverify.data.getSecurityLevel
import com.example.placeverify.ui.theme.*

@Composable
fun OfficerDashboardScreen(
    opportunities: List<PlacementOpportunity>,
    reports: List<MisinformationReport>,
    onNavigateToDrives: () -> Unit,
    onNavigateToPostDrive: () -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Stylish Full-Width White Compact Hero Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Officer Control Hub",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkCharcoal
                    )
                    Text(
                        text = "Manage campus placement drives & verification requests",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlateGray
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PrimaryAmberYellow
                ) {
                    Text(
                        text = "OFFICER",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = DarkCharcoal
                    )
                }
            }
        }

        // 2x2 Grid of Officer Action Cards
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Active Drives",
                    subtitle = "${opportunities.size} Posted",
                    icon = Icons.Default.Work,
                    accentColor = Color(0xFF6366F1),
                    onClick = onNavigateToDrives,
                    modifier = Modifier.weight(1f)
                )
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Post Drive",
                    subtitle = "Create Drive",
                    icon = Icons.Default.AddCircle,
                    accentColor = Color(0xFF10B981),
                    onClick = onNavigateToPostDrive,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Open Reports",
                    subtitle = "${reports.size} Flagged",
                    icon = Icons.Default.Report,
                    accentColor = Color(0xFFEF4444),
                    onClick = onNavigateToReports,
                    modifier = Modifier.weight(1f)
                )
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Student Directory",
                    subtitle = "Active Roster",
                    icon = Icons.Default.School,
                    accentColor = Color(0xFF8B5CF6),
                    onClick = onNavigateToEligibility,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Active Drives Overview Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Recent Campus Drives",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DarkCharcoal
                )
                Text(
                    text = "Published recruitment announcements",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlateGray
                )
            }

            TextButton(onClick = onNavigateToDrives) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("View All", color = DarkCharcoal, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = DarkCharcoal,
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
                    Text("No drives currently posted.", style = MaterialTheme.typography.bodyMedium, color = MutedSlateGray)
                }
            }
        } else {
            opportunities.take(3).forEach { opp ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                        .clickable(onClick = onNavigateToDrives),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = opp.companyName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = DarkCharcoal
                            )
                            Text(
                                text = opp.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = DarkCharcoal
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Package: ${opp.ctc} · Deadline: ${opp.deadline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedSlateGray
                            )
                        }

                        val secLevel = opp.getSecurityLevel()
                        val label = when (secLevel) {
                            "GREAT" -> "Great Security"
                            "MEDIUM" -> "Medium Risk"
                            "RISKY" -> "Risky"
                            else -> "Unverified"
                        }
                        val bg = when (secLevel) {
                            "GREAT" -> SoftGreenBg
                            "MEDIUM" -> SoftAmberBg
                            else -> SoftRoseBg
                        }
                        val color = when (secLevel) {
                            "GREAT" -> SuccessGreen
                            "MEDIUM" -> WarningAmber
                            else -> ErrorRed
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = bg
                        ) {
                            Text(
                                text = label,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }
}


