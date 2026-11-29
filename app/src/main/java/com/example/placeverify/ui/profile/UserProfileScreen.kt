package com.example.placeverify.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.*
import com.example.placeverify.ui.theme.CardBorder
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.ErrorRed
import com.example.placeverify.ui.theme.PureWhite
import com.example.placeverify.ui.theme.RoyalBlue
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserProfileScreen(
    onLogout: () -> Unit,
    onBack: (() -> Unit)? = null,
    onReportSuspicious: (() -> Unit)? = null
) {
    val repository = remember { PlaceVerifyRepository() }
    val model: PortalViewModel = viewModel()
    val profileState by model.profile.collectAsStateWithLifecycle()
    val userProfile = (profileState as? LoadState.Success)?.data
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showDeletionDialog by remember { mutableStateOf(false) }
    var deletionMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { model.profile() }

    BackHandler(enabled = true) {
        if (onBack != null) {
            onBack()
        }
    }


    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign Out") },
            text = { Text("Are you sure you want to log out of PlaceVerify?") },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutDialog = false
                        repository.signOut()
                        onLogout()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text("Sign Out", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeletionDialog) {
        AlertDialog(
            onDismissRequest = { showDeletionDialog = false },
            title = { Text("Request account deletion") },
            text = { Text("Submit a request to delete your account and associated personal data. An administrator must complete the request.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeletionDialog = false
                        scope.launch {
                            try {
                                FirebaseFunctions.getInstance("us-central1").getHttpsCallable("requestAccountDeletion").call().await()
                                deletionMessage = "Deletion request submitted. Contact your college administrator for completion."
                            } catch (e: Exception) {
                                deletionMessage = safeError(e).message
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text("Submit request", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeletionDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text("Account Profile", fontWeight = FontWeight.Bold, color = DeepNavy) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepNavy)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        if (userProfile == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                when (val state = profileState) {
                    is LoadState.Error -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.message, color = ErrorRed)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { model.profile(true) }) { Text("Retry") }
                        TextButton(onClick = { repository.signOut(); onLogout() }) { Text("Sign out") }
                    }
                    else -> CircularProgressIndicator(color = DeepNavy)
                }
            }
        } else {
            val profile = userProfile
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Avatar Circle
                Surface(
                    shape = CircleShape,
                    color = DeepNavy,
                    modifier = Modifier.size(90.dp),
                    shadowElevation = 4.dp
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = profile.name.take(1).uppercase(),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = profile.name,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = DeepNavy
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Role Badge
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = RoyalBlue.copy(alpha = 0.12f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Verified,
                            contentDescription = "Role",
                            tint = RoyalBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = profile.role.replace("_", " "),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = RoyalBlue
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Profile Details Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (profile.email.isNotBlank()) {
                            ProfileDetailRow(
                                icon = Icons.Default.Email,
                                label = "Email Address",
                                value = profile.email
                            )
                        }

                        if (profile.phoneNumber.isNotBlank()) {
                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.Phone,
                                label = "Phone Number",
                                value = profile.phoneNumber
                            )
                        }

                        HorizontalDivider(color = CardBorder)
                        ProfileDetailRow(
                            icon = Icons.Default.School,
                            label = "Institution / Campus",
                            value = profile.institution.ifBlank { "Campus Member" }
                        )

                        if (profile.registrationNumber.isNotBlank()) {
                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.Badge,
                                label = "Registration / Roll Number",
                                value = profile.registrationNumber
                            )
                        }

                        if (profile.branch.isNotBlank()) {
                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.School,
                                label = "Academic Branch / Major",
                                value = profile.branch
                            )
                        }

                        if (profile.graduationYear > 0) {
                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.School,
                                label = "Graduation Year",
                                value = profile.graduationYear.toString()
                            )
                        }

                        if (profile.cgpa > 0.0) {
                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.Grade,
                                label = "CGPA Score",
                                value = String.format("%.2f", profile.cgpa)
                            )
                        }

                        if (profile.activeBacklogs >= 0 && profile.role == "STUDENT") {
                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.Warning,
                                label = "Active Backlogs",
                                value = profile.activeBacklogs.toString()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                onReportSuspicious?.let { onReport ->
                    OutlinedButton(
                        onClick = onReport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ReportProblem,
                            contentDescription = "Report Scam",
                            tint = ErrorRed
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Report Suspicious Announcement / Scam",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = ErrorRed
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                deletionMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                TextButton(onClick = { showDeletionDialog = true }) {
                    Text("Request Account & Personal Data Deletion", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Exclusive Sign Out / Log Out Button
                Button(
                    onClick = { showLogoutDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = "Logout",
                        tint = Color.White
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Log Out of PlaceVerify",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
fun ProfileDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = DeepNavy.copy(alpha = 0.08f),
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = DeepNavy,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = DeepNavy
            )
        }
    }
}
