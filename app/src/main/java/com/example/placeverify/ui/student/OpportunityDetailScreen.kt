package com.example.placeverify.ui.student

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.placeverify.ui.components.Card3DBorderBrush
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Announcement is unavailable or still loading.", style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = DarkCharcoal)) {
                Text("Back to Drives", color = Color.White)
            }
        }
        return
    }

    val repository = remember { PlaceVerifyRepository() }
    val scope = rememberCoroutineScope()
    var applied by remember(opportunityId) { mutableStateOf(false) }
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
            shape = RoundedCornerShape(22.dp),
            containerColor = PureWhite,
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
                    Text("Cancel", color = DarkCharcoal)
                }
            }
        )
    }

    // Deregister Confirmation Dialog
    if (showDeregisterDialog) {
        AlertDialog(
            onDismissRequest = { showDeregisterDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = PureWhite,
            title = { Text("Deregister from Drive?", fontWeight = FontWeight.Bold, color = DarkCharcoal) },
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
                    Text("Cancel", color = DarkCharcoal)
                }
            }
        )
    }

    val shape3D = RoundedCornerShape(22.dp)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Opportunity Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DarkCharcoal)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PrimaryAmberYellow,
                    titleContentColor = DarkCharcoal,
                    navigationIconContentColor = DarkCharcoal
                )
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = PureWhite,
                shadowElevation = 14.dp,
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Card3DBorderBrush)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isRegistered) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SoftGreenBg,
                                modifier = Modifier.weight(1f),
                                shadowElevation = 2.dp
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
                                com.example.placeverify.ui.components.PVSquareLoader(message = "Processing placement registration...")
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
                .background(OffWhiteBg)
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            error?.let { err ->
                Surface(
                    color = ErrorRed.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(err, color = ErrorRed, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { retryLoad++ }) { Text("Retry", color = ErrorRed, fontWeight = FontWeight.Bold) }
                    }
                }
            }

            // 1. 3D MAIN COMPANY HEADER CARD
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Card3DBorderBrush, shape3D),
                shape = shape3D,
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp, pressedElevation = 10.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = CircleShape,
                                color = SoftYellowSurface,
                                shadowElevation = 3.dp
                            ) {
                                Box(
                                    modifier = Modifier.size(46.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Business, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(24.dp))
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = opportunity.companyName,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = DarkCharcoal
                                )
                                Text(
                                    text = opportunity.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSlateGray
                                )
                            }
                        }

                        val secLevel = opportunity.getSecurityLevel()
                        val (badgeBg, badgeColor, badgeText) = when {
                            isVerifiedDrive -> Triple(SoftGreenBg, SuccessGreen, "VERIFIED")
                            secLevel == "RISKY" -> Triple(SoftRoseBg, ErrorRed, "RISKY")
                            else -> Triple(SoftAmberBg, WarningAmber, "UNVERIFIED")
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = badgeBg,
                            shadowElevation = 2.dp
                        ) {
                            Text(
                                text = badgeText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                color = badgeColor
                            )
                        }
                    }

                    if (opportunity.location.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = MutedSlateGray, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(opportunity.location, style = MaterialTheme.typography.bodySmall, color = MutedSlateGray)
                        }
                    }
                }
            }

            // 2. 3D QUICK DETAILS STAT GRID
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.5.dp, Card3DBorderBrush, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Surface(shape = CircleShape, color = SoftYellowSurface, shadowElevation = 2.dp) {
                            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Payments, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Package (CTC)", style = MaterialTheme.typography.labelSmall, color = MutedSlateGray)
                        Text(
                            text = opportunity.ctc.ifBlank { "Not Disclosed" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkCharcoal
                        )
                    }
                }

                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(1.5.dp, Card3DBorderBrush, RoundedCornerShape(20.dp)),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Surface(shape = CircleShape, color = SoftYellowSurface, shadowElevation = 2.dp) {
                            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Event, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("Deadline", style = MaterialTheme.typography.labelSmall, color = MutedSlateGray)
                        Text(
                            text = opportunity.deadline.ifBlank { "Ongoing" },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (isExpired) ErrorRed else DarkCharcoal
                        )
                    }
                }
            }

            // 3. 3D JOB DESCRIPTION & DETAILS CARD
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Card3DBorderBrush, shape3D),
                shape = shape3D,
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Job Description & Requirements",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkCharcoal
                    )

                    Text(
                        text = opportunity.description.ifBlank { "No detailed job description provided for this campus announcement." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextCharcoal
                    )

                    if (opportunity.skills.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Required Skills & Competencies:",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkCharcoal
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            opportunity.skills.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { skill ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = SoftYellowSurface,
                                    shadowElevation = 2.dp
                                ) {
                                    Text(
                                        text = skill,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = DarkCharcoal
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. 3D ACTION SHORTCUTS CARD
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, Card3DBorderBrush, shape3D),
                shape = shape3D,
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "AI Preparation Shortcuts",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = DarkCharcoal
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onPrepare(opportunity.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, DarkCharcoal)
                        ) {
                            Icon(Icons.Default.Psychology, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("AI Prep Kit", color = DarkCharcoal, fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { onResume(opportunity.id) },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, DarkCharcoal)
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = DarkCharcoal, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tailor Resume", color = DarkCharcoal, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
