package com.example.placeverify.ui.admin

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.*
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.ErrorRed
import com.example.placeverify.ui.theme.RoyalBlue

sealed class AdminTab(val route: String, val title: String, val icon: ImageVector) {
    object Membership : AdminTab("membership", "Membership", Icons.Default.People)
    object Registry : AdminTab("registry", "Registry", Icons.Default.VerifiedUser)
    object Analytics : AdminTab("analytics", "Analytics", Icons.Default.Analytics)
    object Verifications : AdminTab("verifications", "Verifications", Icons.Default.VerifiedUser)
    object Users : AdminTab("users", "Users", Icons.Default.People)
    object Misinformation : AdminTab("misinformation", "Scam Shield", Icons.Default.GppBad)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMainScreen(
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit = {},
) {
    var selectedTab by remember { mutableStateOf<AdminTab>(AdminTab.Analytics) }
    var showLogoutDialog by remember { mutableStateOf(value = false) }

    val tabs = listOf(
        AdminTab.Analytics,
        AdminTab.Verifications,
        AdminTab.Users,
        AdminTab.Membership,
        AdminTab.Registry,
        AdminTab.Misinformation
    )

    val repository = remember { PlaceVerifyRepository() }
    val model: PortalViewModel = viewModel()
    val verificationRequests by model.requests.collectAsStateWithLifecycle()
    val reports by model.reports.collectAsStateWithLifecycle()

    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            AdminTab.Verifications -> model.requests()
            AdminTab.Misinformation -> model.reports()
            else -> Unit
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "PlaceVerify Admin",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = DeepNavy
                    )
                },
                actions = {
                    IconButton(onClick = onNavigateToProfile) {
                        Icon(
                            imageVector = Icons.Default.AccountCircle,
                            contentDescription = "Profile",
                            tint = RoyalBlue
                        )
                    }
                    IconButton(onClick = { showLogoutDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign Out",
                            tint = ErrorRed
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = DeepNavy
            ) {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            modifier = Modifier.width(88.dp),
                            icon = { Icon(tab.icon, contentDescription = tab.title) },
                            label = { Text(tab.title) },
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = DeepNavy,
                                selectedTextColor = DeepNavy,
                                indicatorColor = DeepNavy.copy(alpha = 0.12f)
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                is AdminTab.Analytics -> AdminDashboardScreen(onProfileClick = onNavigateToProfile)
                is AdminTab.Verifications -> LoadContent(verificationRequests, { model.requests(force = true) }) { AdminVerificationScreen(it) { model.requests(force = true) } }
                is AdminTab.Users -> AdminUserManagementScreen()
                is AdminTab.Membership -> com.example.placeverify.ui.auth.MembershipScreen(admin = true)
                is AdminTab.Registry -> com.example.placeverify.ui.student.CompanyRegistryScreen(admin = true)
                is AdminTab.Misinformation -> LoadContent(reports, { model.reports(force = true) }) { AdminMisinformationScreen(it) }
            }
        }
    }
}
