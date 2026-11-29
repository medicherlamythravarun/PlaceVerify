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
                .limit(1).get(com.google.firebase.firestore.Source.SERVER).await().documents

            if (regDocs.isEmpty()) {
                regDocs = repository.database().collection("placementRegistrations")
                    .whereEqualTo("userId", uid)
                    .whereEqualTo("driveId", opportunityId)
                    .limit(1).get(com.google.firebase.firestore.Source.SERVER).await().documents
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
            try {
                com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1")
                    .getHttpsCallable("registerForPlacement")
                    .call(mapOf("driveId" to opportunity.id)).await()

                val uid = repository.getCurrentUserId()
                if (uid != null) {
                    repository.addApplication(
                        ApplicationItem(
                            id = "${uid}_${opportunity.id}",
                            opportunityId = opportunity.id,
                            opportunityTitle = opportunity.title,
                            companyName = opportunity.companyName,
                            appliedDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()),
                            ctc = opportunity.ctc
                        )
                    )
                }
                registrationStatus = "Registered"
                applied = true
                onApply(opportunity.id)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                error = when (e.code) {
                    com.google.firebase.functions.FirebaseFunctionsException.Code.ALREADY_EXISTS -> "Already registered. Refresh to view your status."
                    com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION -> "Registration unavailable: check deadline and eligibility."
                    else -> com.example.placeverify.ui.safeError(e).message
                }
            } catch (e: Exception) {
                error = com.example.placeverify.ui.safeError(e).message
            } finally {
                busy = false
            }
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
                    Text("Unverified Drive Warning", fontWeight = FontWeight.Bold, color = DeepNavy)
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
                    colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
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
                                    com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1")
                                        .getHttpsCallable("withdrawPlacementRegistration")
                                        .call(mapOf("registrationId" to registrationId)).await()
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
                            tint = if (isSaved) DeepNavy else MaterialTheme.colorScheme.onSurface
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
                            colors = ButtonDefaults.buttonColors(containerColor = DeepNavy)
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
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            // Company & Title
            Text(
                text = opportunity.companyName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = opportunity.title,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = DeepNavy
            )

            Spacer(modifier = Modifier.height(16.dp))

            // AI Security Verification Status Card
            val secLevel = opportunity.getSecurityLevel()
            val (titleText, tintColor, containerBg) = when (secLevel) {
                "GREAT" -> Triple("Great Security (AI Verified)", SuccessGreen, SoftGreenBg)
                "MEDIUM" -> Triple("Medium Security (Caution Recommended)", WarningAmber, SoftAmberBg)
                "RISKY" -> Triple("Risky Announcement (High Risk)", ErrorRed, SoftRoseBg)
                else -> Triple("Unverified Announcement", ErrorRed, SoftRoseBg)
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = containerBg)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (secLevel == "GREAT") Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = "Trust Status",
                        tint = tintColor,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = tintColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = opportunity.verificationEvidence.ifBlank {
                                if (secLevel == "GREAT") "Official MCA Govt. Record Matched and Verified."
                                else "Verify company details independently before sharing sensitive documents."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(onClick = { onPrepare(opportunity.id) }) { Text("Prepare for interview") }
            OutlinedButton(onClick = { onResume(opportunity.id) }) { Text("Tailor resume for this drive") }

            if (opportunity.registryIdentifier.isNotBlank()) {
                Text("Company identifier: ${opportunity.registryIdentifier}")
                Text(if (opportunity.registryRecordId.isNotBlank()) "Government record linked at submission; retrieved ${opportunity.registryRetrievedAt}. Re-check the registry screen for current cached evidence." else "No government record was linked at submission. Search the registry or request manual review.")
                if (opportunity.registryRecordId.isNotBlank()) {
                    TextButton(enabled=!busy,onClick={ scope.launch { busy=true; error=null
                        try {
                            val functions=com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1")
                            val result=functions.getHttpsCallable("getPlacementCompanyEvidence").call(mapOf("driveId" to opportunity.id)).await().getData() as Map<*, *>
                            val submission=result["submission"] as? Map<*, *>; val latest=result["latest"] as? Map<*, *>; val history=result["history"] as? List<*> ?: emptyList<Any>()
                            evidenceText="Submission: ${submission?.get("registrationStatus") ?: "Unavailable"}, retrieved ${submission?.get("retrievedAt") ?: "Unavailable"}. Latest: ${latest?.get("registrationStatus") ?: "Unavailable"}, retrieved ${latest?.get("retrievedAt") ?: "Unavailable"}, dataset updated ${latest?.get("resourceUpdatedAt") ?: "Unavailable"}. ${result["state"]}. ${if(result["changed"] == true) "Status or name changed since submission." else ""} History entries: ${history.size}. Source: data.gov.in MCA.\n" + history.mapNotNull { it as? Map<*, *> }.joinToString("\n") { row -> "Status: ${row["registrationStatus"] ?: "Unavailable"}; retrieved: ${row["retrievedAt"] ?: "Unavailable"}; dataset updated: ${row["resourceUpdatedAt"] ?: "Unavailable"}; source: ${row["source"] ?: "data.gov.in MCA"}" } + ""
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message } finally { busy=false }
                    } }) { Text("View company evidence and history") }
                    TextButton(enabled=!busy,onClick={ scope.launch { busy=true; error=null
                        try { com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1").getHttpsCallable("searchCompanyRegistry").call(mapOf("mode" to "identifier", "query" to opportunity.registryRecordId, "force" to true)).await(); evidenceText="Re-check requested. Select View company evidence to see the latest stored result." }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message } finally { busy=false }
                    } }) { Text("Re-verify company") }
                    if (evidenceText.isNotBlank()) Text(evidenceText)
                }
            }
            if (opportunity.skills.isNotBlank()) Text("Required skills: ${opportunity.skills}")
            if (opportunity.hiringRounds.isNotBlank()) Text("Hiring rounds: ${opportunity.hiringRounds}")
            opportunity.criteria?.let { criteria ->
                Text("Eligible branches: ${criteria.branches.joinToString().ifBlank { "Unavailable" }}")
                Text("Minimum CGPA: ${criteria.minimumCgpa ?: "Unavailable"} | Graduation year: ${criteria.graduationYear ?: "Unavailable"} | Maximum backlogs: ${criteria.maxBacklogs ?: "Unavailable"}")
            }
            if (opportunity.companyWebsite.startsWith("https://")) TextButton(onClick = { runCatching { uriHandler.openUri(opportunity.companyWebsite) } }) { Text("Open company website") }
            if (opportunity.applicationLink.startsWith("https://")) TextButton(onClick = { runCatching { uriHandler.openUri(opportunity.applicationLink) } }) { Text("Open external application link") }
            Text("An external link and an official company record do not establish that an offer is genuine.", style = MaterialTheme.typography.bodySmall)
            Spacer(modifier = Modifier.height(12.dp))
            Text("College placement registration", style = MaterialTheme.typography.titleMedium)
            Text("Registration is a college record, not an application to the employer. Eligibility uses self-reported academic details.")
            registrationStatus?.let { Text("Status: $it") }
            TextButton(enabled = loaded && !busy, onClick = {
                scope.launch {
                    busy=true; error=null
                    try {
                        val result=com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1").getHttpsCallable("checkPlacementEligibility").call(mapOf("driveId" to opportunity.id)).await().getData() as Map<*, *>
                        val reasons=(result["reasons"] as? List<*>)?.filterIsInstance<String>().orEmpty().joinToString(" ")
                        eligibilityResult="${result["status"]}: $reasons"
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: Exception) { error=com.example.placeverify.ui.safeError(e).message }
                    finally { busy=false }
                }
            }) { Text("Check eligibility") }
            if (eligibilityResult.isNotBlank()) Text(eligibilityResult)

            Spacer(modifier = Modifier.height(20.dp))

            // Key Details Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailMetricCard(title = "CTC Offer", value = opportunity.ctc, modifier = Modifier.weight(1f))
                DetailMetricCard(title = "Job Location", value = opportunity.location, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailMetricCard(title = "Role Type", value = opportunity.roleType, modifier = Modifier.weight(1f))
                DetailMetricCard(title = "Deadline", value = opportunity.deadline, modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Job Description
            Text(
                text = "Job Description",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = DeepNavy
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = opportunity.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Eligibility Criteria
            Text(
                text = "Eligibility Criteria",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = DeepNavy
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = opportunity.eligibilityCriteria,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DetailMetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = DeepNavy
            )
        }
    }
}
