package com.example.placeverify.ui.student

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
    onProfileClick: () -> Unit = {}
) {
    val verifiedDrives = opportunities.filter { it.isLegallyVerified() }
    val savedCount = opportunities.count { it.isSaved }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Stylish Full-Width White Compact Student Header Card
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
                        text = "Placement Dashboard",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkCharcoal
                    )
                    Text(
                        text = "Verified campus drives & active applications",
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
                        text = "STUDENT",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = DarkCharcoal
                    )
                }
            }
        }

        // Quick Metrics Stat Chips Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DashboardStatChip(
                label = "Active Drives",
                value = opportunities.size.toString(),
                icon = Icons.Default.Work,
                bgColor = SoftBlueBg,
                accentColor = DarkCharcoal,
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
                    color = DarkCharcoal
                )
                Text(
                    text = "Verified company recruitment opportunities",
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
                    Text("No placement drives posted yet.", style = MaterialTheme.typography.bodyMedium, color = MutedSlateGray)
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
        modifier = modifier
            .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SoftYellowSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = DarkCharcoal, modifier = Modifier.size(18.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = DarkCharcoal
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MutedSlateGray
            )
        }
    }
}
