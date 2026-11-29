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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.ApplicationItem
import com.example.placeverify.data.repository.PlaceVerifyRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.SuccessGreen
import com.example.placeverify.ui.theme.WarningAmber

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
    var busy by remember { mutableStateOf(false) }
    var loaded by remember(opportunityId) { mutableStateOf(false) }
    var retryLoad by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) {
        onBack()
    }

    LaunchedEffect(opportunityId, retryLoad) {
        loaded = false
        try {
            isSaved = opportunityId in repository.savedPlacementIds()
            applied = repository.getApplications().any { it.opportunityId == opportunityId }
            val uid = repository.getCurrentUserId() ?: throw IllegalStateException("Please sign in.")
            val registrations = repository.database().collection("placementRegistrations")
                .whereEqualTo("collegeId", repository.collegeId()).whereEqualTo("userId", uid).whereEqualTo("driveId", opportunityId)
                .limit(1).get(com.google.firebase.firestore.Source.SERVER).await()
            registrationStatus = registrations.documents.firstOrNull()?.getString("status")
            loaded = true
            error = null
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message }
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Button(
                        onClick = {
                            scope.launch {
                                busy = true; error = null
                                try {
                                    val uid = repository.getCurrentUserId() ?: throw IllegalStateException("Please sign in.")
                                    repository.addApplication(ApplicationItem(id = "${uid}_${opportunity.id}", opportunityId = opportunity.id,
                                        opportunityTitle = opportunity.title, companyName = opportunity.companyName,
                                        appliedDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()), ctc = opportunity.ctc))
                                    applied = true
                                    onApply(opportunity.id)
                                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message }
                                finally { busy = false }
                            }
                        },
                        enabled = loaded && !applied && !busy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = DeepNavy,
                            disabledContainerColor = SuccessGreen
                        )
                    ) {
                        Text(
                            text = if (applied) "Application Submitted Successfully ✓" else "Record an application",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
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

            // Credibility Score & Trust Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (opportunity.legalVerificationStatus == "VERIFIED") SuccessGreen.copy(alpha = 0.1f) else WarningAmber.copy(alpha = 0.1f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (opportunity.legalVerificationStatus == "VERIFIED") Icons.Default.CheckCircle else Icons.Default.Warning,
                        contentDescription = "Trust Status",
                        tint = if (opportunity.legalVerificationStatus == "VERIFIED") SuccessGreen else WarningAmber,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(
                            text = if (opportunity.legalVerificationStatus == "VERIFIED") "Company verification: verified" else "Company verification: unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (opportunity.legalVerificationStatus == "VERIFIED") SuccessGreen else WarningAmber
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = opportunity.verificationEvidence,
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
                        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error=com.example.placeverify.ui.safeError(e).message } finally { busy=false }
                    } }) { Text("View company evidence and history") }
                    TextButton(enabled=!busy,onClick={ scope.launch { busy=true; error=null
                        try { com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1").getHttpsCallable("searchCompanyRegistry").call(mapOf("mode" to "identifier", "query" to opportunity.registryRecordId, "force" to true)).await(); evidenceText="Re-check requested. Select View company evidence to see the latest stored result." }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { error=com.example.placeverify.ui.safeError(e).message } finally { busy=false }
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
            Button(enabled = loaded && !busy && (registrationStatus == null || registrationStatus == "Withdrawn"), onClick = {
                scope.launch {
                    busy = true; error = null
                    try {
                        com.google.firebase.functions.FirebaseFunctions.getInstance("us-central1").getHttpsCallable("registerForPlacement").call(mapOf("driveId" to opportunity.id)).await()
                        registrationStatus = "Registered"
                    } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                    catch (e: com.google.firebase.functions.FirebaseFunctionsException) {
                        error = when (e.code) {
                            com.google.firebase.functions.FirebaseFunctionsException.Code.ALREADY_EXISTS -> "Already registered. Refresh to see your status."
                            com.google.firebase.functions.FirebaseFunctionsException.Code.FAILED_PRECONDITION -> "Registration is unavailable: check the deadline and eligibility requirements."
                            else -> com.example.placeverify.ui.safeError(e).message
                        }
                    } catch (e: Exception) { error = com.example.placeverify.ui.safeError(e).message }
                    finally { busy = false }
                }
            }) { Text(if (registrationStatus == "Withdrawn") "Register again" else "Register with college") }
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
