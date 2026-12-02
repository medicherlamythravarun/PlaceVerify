package com.example.placeverify.ui.student

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onNavigateToApplications: () -> Unit,
    onNavigateToInterview: () -> Unit,
    onNavigateToResume: () -> Unit,
    onNavigateToNotifications: () -> Unit,
    onProfileClick: () -> Unit = {}
) {
    val verifiedDrives = opportunities.filter { it.isLegallyVerified() }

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
                        text = "Placement Portal",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        ),
                        color = DarkCharcoal
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Verified campus recruitment feed & application status",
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
                        text = "STUDENT",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryAmberYellow
                    )
                }
            }
        }

        // 2x2 Grid of Modern Action Dashboard Cards
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Active Drives",
                    subtitle = "${opportunities.size} Available",
                    icon = Icons.Default.Work,
                    accentColor = Color(0xFF6366F1),
                    onClick = onNavigateToDrives,
                    modifier = Modifier.weight(1f)
                )
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Applications",
                    subtitle = "$applicationsCount Submitted",
                    icon = Icons.AutoMirrored.Filled.Assignment,
                    accentColor = Color(0xFF10B981),
                    onClick = onNavigateToApplications,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Resume Studio",
                    subtitle = "AI Resume Builder",
                    icon = Icons.Default.Description,
                    accentColor = Color(0xFFF59E0B),
                    onClick = onNavigateToResume,
                    modifier = Modifier.weight(1f)
                )
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Alerts & Info",
                    subtitle = "$notificationsCount Unread",
                    icon = Icons.Default.Notifications,
                    accentColor = Color(0xFF8B5CF6),
                    onClick = onNavigateToNotifications,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Recent Verified Drives Section (Header without View All)
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Featured Campus Drives",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = DarkCharcoal
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Verified company recruitment opportunities",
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
