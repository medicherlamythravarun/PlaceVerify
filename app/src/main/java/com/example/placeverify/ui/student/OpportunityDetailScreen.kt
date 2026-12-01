package com.example.placeverify.ui.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.placeverify.data.ApplicationItem
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.getSecurityLevel
import com.example.placeverify.data.isDeadlineExpired
import com.example.placeverify.data.isLegallyVerified
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpportunityDetailScreen(
    opportunityId: String,
    opportunities: List<PlacementOpportunity>,
    onBack: () -> Unit,
    onPrepare: (String) -> Unit,
    onApply: (String) -> Unit,
    onResume: (String) -> Unit = {}
) {
    val uriHandler = LocalUriHandler.current
    val opportunity = opportunities.find { it.id == opportunityId }
    if (opportunity == null) {
        Column { Text("Announcement is unavailable or still loading."); TextButton(onClick = onBack) { Text("Back") } }
        return
    }
    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()
    var isSaved by remember(opportunityId) { mutableStateOf(false) }
    var applied by remember(opportunityId) { mutableStateOf(false) }
    var evidenceText by remember(opportunityId) { mutableStateOf("") }
    var eligibilityResult by remember(opportunityId) { mutableStateOf("") }
    var registrationStatus by remember(opportunityId) { mutableStateOf<String?>(null) }
    var registrationId by remember(opportunityId) { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var loaded by remember(opportunityId) { mutableStateOf(false) }
    var retryLoad by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDeregisterDialog by remember { mutableStateOf(false) }
    var showUnverifiedWarningDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        onBack()
    }

    LaunchedEffect(opportunityId, retryLoad) {
        loaded = false
        try {
            isSaved = opportunityId in repository.savedPlacementIds()
            applied = repository.getApplications().any { it.opportunityId == opportunityId }
            val uid = repository.getCurrentUserId() ?: throw IllegalStateException("Please sign in.")
            
            var regDocs = repository.database().collection("placementRegistrations")
                .whereEqualTo("userId", uid)
                .whereEqualTo("placementDriveId", opportunityId)
                .limit(1).get(com.google.firebase.firestore.Source.DEFAULT).await().documents

            if (regDocs.isEmpty()) {
                regDocs = repository.database().collection("placementRegistrations")
                    .whereEqualTo("userId", uid)
                    .whereEqualTo("driveId", opportunityId)
                    .limit(1).get(com.google.firebase.firestore.Source.DEFAULT).await().documents
            }

            if (regDocs.isNotEmpty()) {
                val doc = regDocs.first()
                registrationId = doc.id
                registrationStatus = doc.getString("status")
            } else {
                registrationId = null
                registrationStatus = null
            }

            loaded = true
            error = null
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message }
    }

    val isRegistered = registrationStatus != null && registrationStatus != "Withdrawn"
    val isExpired = opportunity.isDeadlineExpired()
    val isVerifiedDrive = opportunity.isLegallyVerified() || opportunity.isVerified

    fun executeRegistration() {
        scope.launch {
            busy = true
            error = null
            val res = repository.registerStudentForDrive(opportunity)
            busy = false
            res.fold(
                onSuccess = { regId ->
                    registrationId = regId
                    registrationStatus = "Registered"
                    applied = true
                    onApply(opportunity.id)
                },
                onFailure = { err ->
                    error = com.example.placeverify.ui.safeError(err).message
                }
            )
        }
    }

    // Unverified Drive Registration Warning Dialog
    if (showUnverifiedWarningDialog) {
        AlertDialog(
            onDismissRequest = { showUnverifiedWarningDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Unverified Drive Warning", fontWeight = FontWeight.Bold, color = DarkCharcoal)
                }
            },
            text = {
                Text("This placement drive is unverified by official company registry records. Please verify details independently before sharing sensitive documents.\n\nDo you still wish to register for this drive?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUnverifiedWarningDialog = false
                        executeRegistration()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)
                ) {
                    Text("Proceed & Register", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showUnverifiedWarningDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Deregister Confirmation Dialog
    if (showDeregisterDialog) {
        AlertDialog(
            onDismissRequest = { showDeregisterDialog = false },
            title = { Text("Deregister from Drive?") },
            text = { Text("Are you sure you want to deregister from ${opportunity.companyName}? You can register again anytime before the deadline.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeregisterDialog = false
                        scope.launch {
                            busy = true
                            error = null
                            try {
                                if (registrationId != null) {
                                    try {
                                        com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1")
                                            .getHttpsCallable("withdrawPlacementRegistration")
                                            .call(mapOf("registrationId" to registrationId)).await()
                                    } catch (_: Exception) {
                                        repository.database().collection("placementRegistrations")
                                            .document(registrationId!!).update("status", "Withdrawn").await()
                                    }
                                }
                                registrationStatus = "Withdrawn"
                                applied = false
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
                    Text("Deregister", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeregisterDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Opportunity Details") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(enabled = !busy && loaded, onClick = {
                        scope.launch {
                            busy = true; error = null
                            try { repository.setPlacementSaved(opportunity.id, !isSaved); isSaved = !isSaved }
                            catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message }
                            finally { busy = false }
                        }
                    }) {
                        Icon(
                            imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = "Save",
                            tint = if (isSaved) DarkCharcoal else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isRegistered) {
                        // Registered State Banner + Deregister Option
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftGreenBg,
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Registered for this drive ✓",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = SuccessGreen
                                    )
                                }
                            }

                            if (!isExpired) {
                                Spacer(modifier = Modifier.width(10.dp))
                                OutlinedButton(
                                    onClick = { showDeregisterDialog = true },
                                    enabled = loaded && !busy,
                                    modifier = Modifier.height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
                                ) {
                                    Text("Deregister", fontWeight = FontWeight.Bold, color = ErrorRed)
                                }
                            }
                        }
                    } else {
                        // Not Registered / Withdrawn -> Register Button
                        Button(
                            onClick = {
                                if (!isVerifiedDrive) {
                                    showUnverifiedWarningDialog = true
                                } else {
                                    executeRegistration()
                                }
                            },
                            enabled = loaded && !busy && !isExpired,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)
                        ) {
                            if (busy) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Text(
                                    text = when {
                                        isExpired -> "Registration Closed (Deadline Passed)"
                                        registrationStatus == "Withdrawn" -> "Register again for this drive"
                                        else -> "Register for this drive"
                                    },
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (!loaded && error != null) TextButton(onClick = { retryLoad++ }) { Text("Retry loading saved status") }
        }
    }
}
