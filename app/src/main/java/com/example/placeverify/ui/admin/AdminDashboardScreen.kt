package com.example.placeverify.ui.admin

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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.*
import com.google.firebase.firestore.AggregateSource
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class DashboardCounts(val approved: String = "Unavailable", val users: String = "Unavailable", val pending: String = "Unavailable", val reports: String = "Unavailable", val loading: Boolean = false, val error: String? = null)

class DashboardViewModel : ViewModel() {
    private val repo = PlaceVerifyRepository()
    private val mutable = kotlinx.coroutines.flow.MutableStateFlow(DashboardCounts())
    val state = mutable
    fun load() {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = DashboardCounts(loading=true)
            try {
                val college=repo.collegeId(); val db=repo.database()
                val approved=db.collection("opportunities").whereEqualTo("collegeId",college).whereEqualTo("isVerified",true).count().get(AggregateSource.SERVER).await().count
                val users=db.collection("users").whereEqualTo("collegeId",college).count().get(AggregateSource.SERVER).await().count
                val pending=db.collection("verificationRequests").whereEqualTo("collegeId",college).whereEqualTo("status","Pending").count().get(AggregateSource.SERVER).await().count
                val reports=db.collection("misinformationReports").whereEqualTo("collegeId",college).count().get(AggregateSource.SERVER).await().count
                mutable.value=DashboardCounts(approved.toString(),users.toString(),pending.toString(),reports.toString())
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { mutable.value=DashboardCounts(error=com.example.placeverify.ui.safeError(e).message) }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    onProfileClick: () -> Unit,
    onNavigateToVerifications: () -> Unit = {},
    onNavigateToUsers: () -> Unit = {},
    onNavigateToMembership: () -> Unit = {},
    onNavigateToRegistry: () -> Unit = {},
    onNavigateToMisinformation: () -> Unit = {}
) {
    val model: DashboardViewModel = viewModel()
    val counts by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { model.load() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OffWhiteBg)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Admin Hero Banner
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
                                text = "Super Admin Administration",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = PureWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Admin Control Hub",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = PureWhite
                        )
                        Text(
                            text = "System integrity, verification approvals & user management",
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

        // Analytics Metric Cards Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricBox(title = "Approved Drives", value = counts.approved, icon = Icons.Default.VerifiedUser, modifier = Modifier.weight(1f), onClick = onNavigateToVerifications)
            MetricBox(title = "College Users", value = counts.users, icon = Icons.Default.People, modifier = Modifier.weight(1f), onClick = onNavigateToUsers)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricBox(title = "Pending Approvals", value = counts.pending, icon = Icons.Default.HourglassTop, modifier = Modifier.weight(1f), onClick = onNavigateToVerifications)
            MetricBox(title = "Scam Shield Reports", value = counts.reports, icon = Icons.Default.GppBad, modifier = Modifier.weight(1f), onClick = onNavigateToMisinformation)
        }

        counts.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(enabled = !counts.loading, onClick = { model.load() }) { Text("Refresh analytics") }

        // Admin Tools & Features Hub
        Text(
            text = "Admin Management Tools",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = DeepNavy
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminActionCard(
                    title = "Drive Verifications",
                    subtitle = "Review & approve officer placement drives",
                    icon = Icons.Default.VerifiedUser,
                    bgColor = SoftBlueBg,
                    accentColor = RoyalBlue,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToVerifications
                )
                AdminActionCard(
                    title = "User Management",
                    subtitle = "Manage campus student & officer accounts",
                    icon = Icons.Default.People,
                    bgColor = SoftPurpleBg,
                    accentColor = Color(0xFF7C3AED),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToUsers
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AdminActionCard(
                    title = "Membership Admin",
                    subtitle = "Assign college IDs & officer custom claims",
                    icon = Icons.Default.AdminPanelSettings,
                    bgColor = SoftGreenBg,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToMembership
                )
                AdminActionCard(
                    title = "Company Registry",
                    subtitle = "Manage verified corporate hiring registry",
                    icon = Icons.Default.Domain,
                    bgColor = SoftAmberBg,
                    accentColor = Color(0xFFD97706),
                    modifier = Modifier.weight(1f),
                    onClick = onNavigateToRegistry
                )
            }

            AdminActionCard(
                title = "Scam Shield Reports",
                subtitle = "Investigate student misinformation flags & audit recruitment safety",
                icon = Icons.Default.GppBad,
                bgColor = SoftRoseBg,
                accentColor = Color(0xFFE11D48),
                modifier = Modifier.fillMaxWidth(),
                onClick = onNavigateToMisinformation
            )
        }

        // System Health Section
        Text(
            text = "System Health & Security Status",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = DeepNavy
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PureWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SystemStatRow(label = "Domain Authentication Engine", status = "Operational")
                SystemStatRow(label = "AI Credibility Verification Model", status = "Active (v2.4)")
                SystemStatRow(label = "TPO Verification Gateway", status = "Connected")
            }
        }
    }
}

@Composable
fun MetricBox(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = RoyalBlue.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = DeepNavy
            )
        }
    }
}

@Composable
fun SystemStatRow(label: String, status: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = SoftGreenBg
        ) {
            Text(
                text = status,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = SuccessGreen
            )
        }
    }
}

@Composable
private fun AdminActionCard(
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
