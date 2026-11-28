package com.example.placeverify.ui.admin

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.placeverify.data.MisinformationReport
import com.example.placeverify.data.VerificationRequest
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

sealed class AdminTab(val route: String, val title: String, val icon: ImageVector) {
    object Membership : AdminTab("membership", "Membership", Icons.Default.People)
    object Registry : AdminTab("registry", "Registry", Icons.Default.VerifiedUser)
    object Analytics : AdminTab("analytics", "Analytics", Icons.Default.Analytics)
    object Verifications : AdminTab("verifications", "Verifications", Icons.Default.VerifiedUser)
    object Users : AdminTab("users", "Users", Icons.Default.People)
    object Misinformation : AdminTab("misinformation", "Scam Shield", Icons.Default.GppBad)
}

@Composable
fun AdminMainScreen(
    onNavigateToProfile: () -> Unit
) {
    var selectedTab by remember { mutableStateOf<AdminTab>(AdminTab.Analytics) }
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

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = DeepNavy
            ) {
                Row(androidx.compose.ui.Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        modifier = androidx.compose.ui.Modifier.width(88.dp),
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
        Box(modifier = androidx.compose.ui.Modifier.padding(innerPadding)) {
            when (selectedTab) {
                is AdminTab.Analytics -> AdminDashboardScreen(onProfileClick = onNavigateToProfile)
                is AdminTab.Verifications -> LoadContent(verificationRequests, { model.requests(true) }) { AdminVerificationScreen(it) { model.requests(true) } }
                is AdminTab.Users -> AdminUserManagementScreen()
                is AdminTab.Membership -> com.example.placeverify.ui.auth.MembershipScreen(admin = true)
                is AdminTab.Registry -> com.example.placeverify.ui.student.CompanyRegistryScreen(admin = true)
                is AdminTab.Misinformation -> LoadContent(reports, { model.reports(true) }) { AdminMisinformationScreen(it) }
            }
        }
    }
}
