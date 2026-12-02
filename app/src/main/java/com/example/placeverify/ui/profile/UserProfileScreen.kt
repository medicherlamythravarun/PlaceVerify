package com.example.placeverify.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Grade
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.*
import com.example.placeverify.ui.theme.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale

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

    var cardVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        model.profile()
    }

    LaunchedEffect(userProfile) {
        if (userProfile != null) {
            cardVisible = true
        }
    }

    val cardAlpha by animateFloatAsState(
        targetValue = if (cardVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "cardAlpha"
    )

    val cardScale by animateFloatAsState(
        targetValue = if (cardVisible) 1f else 0.92f,
        animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "cardScale"
    )

    BackHandler(enabled = true) {
        if (onBack != null) {
            onBack()
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign Out", fontWeight = FontWeight.Bold) },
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
                    Text("Sign Out", color = Color.White, fontWeight = FontWeight.Bold)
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
            title = { Text("Request Account Deletion", fontWeight = FontWeight.Bold) },
            text = { Text("Submit a request to delete your account and personal data. An administrator will process the request.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeletionDialog = false
                        scope.launch {
                            try {
                                FirebaseFunctions.getInstance("us-central1").getHttpsCallable("requestAccountDeletion").call().await()
                                deletionMessage = "Deletion request submitted. Contact your administrator for completion."
                            } catch (e: Exception) {
                                deletionMessage = safeError(e).message
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text("Submit Request", color = Color.White, fontWeight = FontWeight.Bold)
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
                    else -> com.example.placeverify.ui.components.PVSquareLoader(message = "Loading user profile...")
                }
            }
        } else {
            val profile = userProfile

            // Resolve name and initial letter for circle avatar
            val officerName = profile.name.trim().ifBlank {
                FirebaseAuth.getInstance().currentUser?.displayName?.ifBlank { null }
                    ?: FirebaseAuth.getInstance().currentUser?.email?.substringBefore("@")?.replace(".", " ")?.replace("_", " ")?.split(" ")?.joinToString(" ") { word -> word.replaceFirstChar { char -> if (char.isLowerCase()) char.titlecase(Locale.ROOT) else char.toString() } }
                    ?: if (profile.role == "PLACEMENT_OFFICER") "Placement Officer" else if (profile.role == "SUPER_ADMIN") "Super Admin" else "Student User"
            }

            val avatarInitial = officerName.trim().takeIf { it.isNotBlank() }?.take(1)?.uppercase()
                ?: FirebaseAuth.getInstance().currentUser?.email?.take(1)?.uppercase()
                ?: "P"

            val formattedRole = when (profile.role) {
                "PLACEMENT_OFFICER" -> "PLACEMENT OFFICER"
                "SUPER_ADMIN" -> "SUPER ADMIN"
                else -> profile.role.replace("_", " ")
            }

            val roleBadgeColor = when (profile.role) {
                "PLACEMENT_OFFICER" -> RoyalBlue
                "SUPER_ADMIN" -> DeepNavy
                else -> SuccessGreen
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OffWhiteBg)
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glassmorphism Profile Header Card with Scale/Fade Entrance Animation
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = cardAlpha
                            scaleX = cardScale
                            scaleY = cardScale
                        },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Glowing Avatar Circle with First Character Initial
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(RoyalBlue, DeepNavy)
                                    )
                                )
                                .border(3.dp, PureWhite.copy(alpha = 0.8f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = avatarInitial,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = PureWhite
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Officer / User Name
                        Text(
                            text = officerName,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = DeepNavy
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Role Badge Pill
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = roleBadgeColor.copy(alpha = 0.15f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Verified,
                                    contentDescription = "Role",
                                    tint = roleBadgeColor,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = formattedRole,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = roleBadgeColor
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Overview Quick Stat Chips Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProfileStatBox(
                                label = "Account Role",
                                value = if (profile.role == "PLACEMENT_OFFICER") "Officer" else if (profile.role == "SUPER_ADMIN") "Admin" else "Student",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatBox(
                                label = "Portal Status",
                                value = "Verified",
                                modifier = Modifier.weight(1f)
                            )
                            ProfileStatBox(
                                label = "Campus Access",
                                value = "Active",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Profile Details Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = cardAlpha
                        },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Account Information",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DeepNavy
                        )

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
                            value = profile.institution.ifBlank { "University Campus Member" }
                        )

                        if (profile.role in listOf("PLACEMENT_OFFICER", "SUPER_ADMIN")) {
                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.Apartment,
                                label = "Department / Office",
                                value = "Training & Placement Cell (TPO)"
                            )

                            HorizontalDivider(color = CardBorder)
                            ProfileDetailRow(
                                icon = Icons.Default.Security,
                                label = "Access Privileges",
                                value = if (profile.role == "PLACEMENT_OFFICER") "Drive Management & Student Registrations" else "System Super Administration & Approvals"
                            )
                        } else {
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
                                    label = "Academic Branch",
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

                            if (profile.activeBacklogs >= 0) {
                                HorizontalDivider(color = CardBorder)
                                ProfileDetailRow(
                                    icon = Icons.Default.Warning,
                                    label = "Active Backlogs",
                                    value = profile.activeBacklogs.toString()
                                )
                            }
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
                    Text("Request Account & Personal Data Deletion", color = TextSecondary)
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Log Out Button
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
private fun ProfileStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = SoftBlueBg
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = DeepNavy
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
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
                color = TextSecondary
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
