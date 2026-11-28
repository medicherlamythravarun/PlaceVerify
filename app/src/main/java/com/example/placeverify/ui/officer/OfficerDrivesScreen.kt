package com.example.placeverify.ui.officer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.google.firebase.functions.FirebaseFunctions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.ui.theme.DeepNavy

@Composable
fun OfficerDrivesScreen(
    opportunities: List<PlacementOpportunity>,
    onProfileClick: () -> Unit,
    onEdit: (String) -> Unit,
    onRefresh: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var cancelTarget by remember { mutableStateOf<PlacementOpportunity?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    cancelTarget?.let { target ->
        AlertDialog(onDismissRequest = { cancelTarget = null }, title = { Text("Confirm drive action") }, text = { Text(if (target.approvalStatus == "APPROVED") "Close this drive?" else "Cancel this drive?") }, confirmButton = { TextButton(onClick = { cancelTarget = null; scope.launch { busy = true; try { FirebaseFunctions.getInstance("us-central1").getHttpsCallable("managePlacementDrive").call(mapOf("driveId" to target.id, "action" to if (target.approvalStatus == "APPROVED") "CLOSE" else "CANCEL")).await(); onRefresh() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message } finally { busy = false } } }) { Text("Confirm") } }, dismissButton = { TextButton(onClick = { cancelTarget = null }) { Text("Back") } })
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Campus Placement Drives",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = DeepNavy
                )
                Text(
                    text = "Submitted recruitment announcements and review status",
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

        Spacer(modifier = Modifier.height(16.dp))

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (opportunities.isEmpty()) Text("No submitted drives.")

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(opportunities) { opp ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = opp.companyName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = DeepNavy
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = opp.title,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Review: ${opp.approvalStatus.ifBlank { "Unavailable" }}")
                        if (opp.approvalStatus == "REJECTED" && opp.verificationEvidence.isNotBlank()) Text("Reason: ${opp.verificationEvidence}")
                        Row {
                            if (opp.approvalStatus in listOf("DRAFT", "REJECTED")) TextButton(enabled = !busy, onClick = { onEdit(opp.id) }) { Text("Edit") }
                            if (opp.approvalStatus in listOf("DRAFT", "REJECTED")) TextButton(enabled = !busy, onClick = { scope.launch { busy = true; try { FirebaseFunctions.getInstance("us-central1").getHttpsCallable("managePlacementDrive").call(mapOf("driveId" to opp.id, "action" to "SUBMIT")).await(); onRefresh() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message } finally { busy = false } } }) { Text("Submit") }
                            if (opp.approvalStatus in listOf("DRAFT", "PENDING", "REJECTED", "APPROVED")) TextButton(enabled = !busy, onClick = { cancelTarget = opp }) { Text(if (opp.approvalStatus == "APPROVED") "Close" else "Cancel") }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "CTC: ${opp.ctc}",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Deadline: ${opp.deadline}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
