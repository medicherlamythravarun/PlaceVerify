package com.example.placeverify.ui.admin

import androidx.compose.foundation.background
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.*
import com.google.firebase.firestore.AggregateSource
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class DashboardCounts(
    val approved: String = "Unavailable",
    val users: String = "Unavailable",
    val pending: String = "Unavailable",
    val reports: String = "Unavailable",
    val loading: Boolean = false,
    val error: String? = null
)

class DashboardViewModel : ViewModel() {
    private val repo = PlaceVerifyRepository()
    private val mutable = kotlinx.coroutines.flow.MutableStateFlow(DashboardCounts())
    val state = mutable
    fun load() {
        if (mutable.value.loading) return
        viewModelScope.launch {
            mutable.value = DashboardCounts(loading = true)
            try {
                val college = repo.collegeId()
                val db = repo.database()
                val approved = db.collection("opportunities").whereEqualTo("collegeId", college).whereEqualTo("isVerified", true).count().get(AggregateSource.SERVER).await().count
                val adminCount = db.collection("admins").whereEqualTo("collegeId", college).count().get(AggregateSource.SERVER).await().count
                val officerCount = db.collection("PlacementOfficers").whereEqualTo("collegeId", college).count().get(AggregateSource.SERVER).await().count
                val studentCount = db.collection("students").whereEqualTo("collegeId", college).count().get(AggregateSource.SERVER).await().count
                val users = adminCount + officerCount + studentCount
                val pending = db.collection("verificationRequests").whereEqualTo("collegeId", college).whereEqualTo("status", "Pending").count().get(AggregateSource.SERVER).await().count
                val reports = db.collection("misinformationReports").whereEqualTo("collegeId", college).count().get(AggregateSource.SERVER).await().count
                mutable.value = DashboardCounts(approved.toString(), users.toString(), pending.toString(), reports.toString())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                mutable.value = DashboardCounts(error = com.example.placeverify.ui.safeError(e).message)
            }
        }
    }
}

@Composable
fun AdminDashboardScreen(
    onProfileClick: () -> Unit,
    onNavigateToVerifications: () -> Unit = {},
    onNavigateToUsers: () -> Unit = {},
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
                        text = "University Administration",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        ),
                        color = DarkCharcoal
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Institutional governance, approvals & system analytics",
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
                        text = "ADMINISTRATION",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = PrimaryAmberYellow
                    )
                }
            }
        }

        // Analytics Metric Cards Grid (2x2)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Approved Drives",
                    subtitle = "${counts.approved} Verified",
                    icon = Icons.Default.VerifiedUser,
                    accentColor = Color(0xFF6366F1),
                    onClick = onNavigateToVerifications,
                    modifier = Modifier.weight(1f)
                )
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "College Users",
                    subtitle = "${counts.users} Accounts",
                    icon = Icons.Default.People,
                    accentColor = Color(0xFF10B981),
                    onClick = onNavigateToUsers,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Pending Queue",
                    subtitle = "${counts.pending} Approvals",
                    icon = Icons.Default.HourglassTop,
                    accentColor = Color(0xFFF59E0B),
                    onClick = onNavigateToVerifications,
                    modifier = Modifier.weight(1f)
                )
                com.example.placeverify.ui.components.ModernDashboardCard(
                    title = "Scam Shield",
                    subtitle = "${counts.reports} Reports",
                    icon = Icons.Default.GppBad,
                    accentColor = Color(0xFFEF4444),
                    onClick = onNavigateToMisinformation,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        counts.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(enabled = !counts.loading, onClick = { model.load() }) {
            Text("Refresh analytics", color = DarkCharcoal, fontWeight = FontWeight.Bold)
        }

        // System Health Section
        Text(
            text = "System Health & Security Status",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = DarkCharcoal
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
