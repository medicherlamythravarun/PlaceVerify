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
import androidx.compose.ui.unit.sp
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
        // Professional Executive Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Placement Administration",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        ),
                        color = DarkCharcoal
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Campus recruitment management & drive verification",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlateGray
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = DarkCharcoal
                ) {
                    Text(
                        text = "TPO OFFICER",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryAmberYellow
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

        // Active Drives Overview Header (without View All)
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Recent Campus Drives",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = DarkCharcoal
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Published recruitment announcements",
                style = MaterialTheme.typography.bodySmall,
                color = MutedSlateGray
            )
        }

        // Animated Auto-play Pager Card
        com.example.placeverify.ui.components.RecentDrivesPagerCard(
            opportunities = opportunities,
            onNavigateToDrives = onNavigateToDrives
        )
    }
}


