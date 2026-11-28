package com.example.placeverify.ui.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.AggregateSource
import com.example.placeverify.data.repository.PlaceVerifyRepository
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.ui.theme.DeepNavy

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
    onProfileClick: () -> Unit
) {
    val model: DashboardViewModel = viewModel()
    val counts by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { model.load() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Super Admin Analytics",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = DeepNavy
                )
                Text(
                    text = "Counts for your college; legacy profiles without a college ID are excluded",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Surface(
                shape = CircleShape,
                color = DeepNavy.copy(alpha = 0.1f),
                modifier = Modifier
                    .size(42.dp)
                    .clickable(onClick = onProfileClick)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Profile",
                        tint = DeepNavy,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricBox(title = "Approved drives", value = counts.approved, modifier = Modifier.weight(1f))
            MetricBox(title = "College profiles", value = counts.users, modifier = Modifier.weight(1f))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricBox(title = "Reports", value = counts.reports, modifier = Modifier.weight(1f))
            MetricBox(title = "Pending queue", value = counts.pending, modifier = Modifier.weight(1f))
        }

        counts.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        TextButton(enabled = !counts.loading, onClick = { model.load() }) { Text("Refresh counts") }
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "System Health & Integrity",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = DeepNavy
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SystemStatRow(label = "Domain Authentication Engine", status = "Unavailable")
                SystemStatRow(label = "AI Credibility Scorer", status = "Unavailable")
                SystemStatRow(label = "TPO Handshake Gateway", status = "Unavailable")
            }
        }
    }
}

@Composable
fun MetricBox(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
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
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold
            ),
            color = com.example.placeverify.ui.theme.SuccessGreen
        )
    }
}
