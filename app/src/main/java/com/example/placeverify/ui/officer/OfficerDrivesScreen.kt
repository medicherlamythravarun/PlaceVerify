package com.example.placeverify.ui.officer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.isDeadlineExpired
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.*
import com.google.firebase.firestore.Source
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun OfficerDrivesScreen(
    opportunities: List<PlacementOpportunity>,
    onProfileClick: () -> Unit,
    onEdit: (String) -> Unit,
    onRefresh: () -> Unit = {},
    onNavigateToPostDrive: () -> Unit = {}
) {
    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var cancelTarget by remember { mutableStateOf<PlacementOpportunity?>(null) }
    var deleteTarget by remember { mutableStateOf<PlacementOpportunity?>(null) }
    var selectedDriveForRegistrations by remember { mutableStateOf<PlacementOpportunity?>(null) }
    var registeredStudents by remember { mutableStateOf<List<Map<String, String>>>(emptyList()) }
    var loadingRegistrations by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Fetch registered students when a drive is selected
    LaunchedEffect(selectedDriveForRegistrations) {
        val drive = selectedDriveForRegistrations ?: return@LaunchedEffect
        loadingRegistrations = true
        registeredStudents = emptyList()
        try {
            var docs = repository.database().collection("placementRegistrations")
                .whereEqualTo("placementDriveId", drive.id)
                .get(Source.SERVER).await().documents

            if (docs.isEmpty()) {
                docs = repository.database().collection("placementRegistrations")
                    .whereEqualTo("companyName", drive.companyName)
                    .get(Source.SERVER).await().documents
            }

            val list = mutableListOf<Map<String, String>>()
            for (doc in docs) {
                val userId = doc.getString("userId").orEmpty()
                val status = doc.getString("status") ?: "Registered"
                var name = doc.getString("studentName").orEmpty().ifBlank { doc.getString("name").orEmpty() }
                var email = doc.getString("studentEmail").orEmpty().ifBlank { doc.getString("email").orEmpty() }
                var regNum = doc.getString("registrationNumber").orEmpty()
                var branch = doc.getString("branch").orEmpty()

                if (userId.isNotBlank() && name.isBlank()) {
                    val userDoc = repository.database().collection("users").document(userId).get().await()
                    if (userDoc.exists()) {
                        name = userDoc.getString("name").orEmpty()
                        email = userDoc.getString("email").orEmpty()
                        regNum = userDoc.getString("registrationNumber").orEmpty()
                        branch = userDoc.getString("branch").orEmpty()
                    }
                }

                list.add(
                    mapOf(
                        "name" to name.ifBlank { "Student (${userId.take(6)})" },
                        "email" to email,
                        "regNum" to regNum,
                        "branch" to branch,
                        "status" to status
                    )
                )
            }
            registeredStudents = list
        } catch (e: Exception) {
            error = com.example.placeverify.ui.safeError(e).message
        } finally {
            loadingRegistrations = false
        }
    }

    // Cancel Drive Dialog
    cancelTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text("Confirm drive action") },
            text = { Text("Cancel this drive submission?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        cancelTarget = null
                        scope.launch {
                            busy = true
                            try {
                                FirebaseFunctions.getInstance("us-central1")
                                    .getHttpsCallable("managePlacementDrive")
                                    .call(mapOf("driveId" to target.id, "action" to "CANCEL")).await()
                                onRefresh()
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = com.example.placeverify.ui.safeError(e).message
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("Confirm Cancel") }
            },
            dismissButton = {
                TextButton(onClick = { cancelTarget = null }) { Text("Back") }
            }
        )
    }

    // Delete Drive Dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Placement Drive?") },
            text = { Text("Are you sure you want to delete '${target.companyName} - ${target.title}' permanently? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteTarget = null
                        scope.launch {
                            busy = true
                            try {
                                repository.deleteDrive(target.id)
                                onRefresh()
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = com.example.placeverify.ui.safeError(e).message
                            } finally {
                                busy = false
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text("Delete Drive", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Registered Students View Dialog
    selectedDriveForRegistrations?.let { drive ->
        AlertDialog(
            onDismissRequest = { selectedDriveForRegistrations = null },
            title = {
                Column {
                    Text(
                        text = "Registered Students",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DeepNavy
                    )
                    Text(
                        text = "${drive.companyName} — ${drive.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (loadingRegistrations) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = DeepNavy)
                        }
                    } else if (registeredStudents.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No students have registered for this drive yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    } else {
                        Text(
                            text = "Total Registrations: ${registeredStudents.size}",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = RoyalBlue
                        )

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(registeredStudents) { student ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = CardDefaults.cardColors(containerColor = OffWhiteBg)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = student["name"].orEmpty(),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = DeepNavy
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = SoftBlueBg
                                            ) {
                                                Text(
                                                    text = student["status"].orEmpty().ifBlank { "Registered" },
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = RoyalBlue
                                                )
                                            }
                                        }

                                        if (student["email"].orEmpty().isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = student["email"].orEmpty(),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }

                                        if (student["regNum"].orEmpty().isNotBlank() || student["branch"].orEmpty().isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = "Roll: ${student["regNum"].orEmpty().ifBlank { "N/A" }} · Branch: ${student["branch"].orEmpty().ifBlank { "N/A" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { selectedDriveForRegistrations = null }) {
                    Text("Close")
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                        text = "Submitted recruitment announcements & review status",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (opportunities.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("No submitted drives. Tap '+ Post Drive' below to post a drive.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(opportunities) { opp ->
                    val isExpired = opp.isDeadlineExpired()
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDriveForRegistrations = opp },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = opp.companyName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = DeepNavy
                                )

                                // Auto-Closed or Active Status Badge
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when {
                                        isExpired || opp.approvalStatus == "CLOSED" -> SoftRoseBg
                                        opp.approvalStatus == "APPROVED" -> SoftGreenBg
                                        opp.approvalStatus == "PENDING" -> SoftAmberBg
                                        else -> SoftBlueBg
                                    }
                                ) {
                                    Text(
                                        text = when {
                                            isExpired -> "Closed (Deadline Ended)"
                                            opp.approvalStatus == "CLOSED" -> "Closed"
                                            opp.approvalStatus == "APPROVED" -> "Active / Approved"
                                            opp.approvalStatus == "PENDING" -> "Pending Review"
                                            opp.approvalStatus == "REJECTED" -> "Rejected"
                                            else -> "Draft"
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = when {
                                            isExpired || opp.approvalStatus == "CLOSED" -> ErrorRed
                                            opp.approvalStatus == "APPROVED" -> SuccessGreen
                                            opp.approvalStatus == "PENDING" -> WarningAmber
                                            else -> RoyalBlue
                                        }
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = opp.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (opp.approvalStatus == "REJECTED" && opp.verificationEvidence.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Reason: ${opp.verificationEvidence}", style = MaterialTheme.typography.bodySmall, color = ErrorRed)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(
                                        onClick = { selectedDriveForRegistrations = opp }
                                    ) {
                                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Registrations")
                                    }

                                    if (opp.approvalStatus in listOf("DRAFT", "REJECTED") && !isExpired) {
                                        TextButton(enabled = !busy, onClick = { onEdit(opp.id) }) { Text("Edit") }
                                        TextButton(enabled = !busy, onClick = { scope.launch { busy = true; try { FirebaseFunctions.getInstance("us-central1").getHttpsCallable("managePlacementDrive").call(mapOf("driveId" to opp.id, "action" to "SUBMIT")).await(); onRefresh() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message } finally { busy = false } } }) { Text("Submit") }
                                    }

                                    if (opp.approvalStatus in listOf("DRAFT", "PENDING", "REJECTED") && !isExpired) {
                                        TextButton(enabled = !busy, onClick = { cancelTarget = opp }) { Text("Cancel") }
                                    }
                                }

                                // Delete Drive Button
                                IconButton(
                                    enabled = !busy,
                                    onClick = { deleteTarget = opp }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete Drive",
                                        tint = ErrorRed
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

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
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isExpired) ErrorRed else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Action Button for Adding / Posting Drives
        ExtendedFloatingActionButton(
            onClick = onNavigateToPostDrive,
            icon = { Icon(Icons.Default.Add, contentDescription = "Post Drive", tint = Color.White) },
            text = { Text("Post Drive", fontWeight = FontWeight.Bold, color = Color.White) },
            containerColor = DeepNavy,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        )
    }
}
