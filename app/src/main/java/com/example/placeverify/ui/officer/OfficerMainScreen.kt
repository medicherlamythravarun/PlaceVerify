package com.example.placeverify.ui.officer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.placeverify.data.MisinformationReport
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

sealed class OfficerTab(val route: String, val title: String, val icon: ImageVector) {
    object Drives : OfficerTab("drives", "Drives", Icons.Default.Work)
    object Registrations : OfficerTab("registrations", "Registrations", Icons.Default.People)
    object Post : OfficerTab("post", "Post Drive", Icons.Default.AddCircle)
    object Reports : OfficerTab("reports", "Reports", Icons.Default.Report)
    object Eligibility : OfficerTab("eligibility", "Students", Icons.Default.People)
}

@Composable
fun OfficerMainScreen(
    onNavigateToProfile: () -> Unit
) {
    var editingDraftId by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf<OfficerTab>(OfficerTab.Drives) }
    val tabs = listOf(
        OfficerTab.Drives,
        OfficerTab.Post,
        OfficerTab.Registrations,
        OfficerTab.Reports,
        OfficerTab.Eligibility
    )
    val repository = remember { PlaceVerifyRepository() }

    val model: PortalViewModel = viewModel()
    val opportunities by model.opportunities.collectAsStateWithLifecycle()
    val reports by model.reports.collectAsStateWithLifecycle()
    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            OfficerTab.Drives -> model.opportunities(false)
            OfficerTab.Reports -> model.reports()
            else -> Unit
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = DeepNavy
            ) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        icon = { Icon(tab.icon, contentDescription = tab.title) },
                        label = { Text(tab.title) },
                        selected = selectedTab == tab,
                        onClick = { if (tab == OfficerTab.Post) editingDraftId = null; selectedTab = tab },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = DeepNavy,
                            selectedTextColor = DeepNavy,
                            indicatorColor = DeepNavy.copy(alpha = 0.12f)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = androidx.compose.ui.Modifier.padding(innerPadding)) {
            when (selectedTab) {
                is OfficerTab.Drives -> LoadContent(opportunities, { model.opportunities(false, true) }) { OfficerDrivesScreen(it, onNavigateToProfile, onEdit = { id -> editingDraftId = id; selectedTab = OfficerTab.Post }, onRefresh = { model.opportunities(false, true) }) }
                is OfficerTab.Registrations -> com.example.placeverify.ui.student.PlacementRegistrationsScreen(staff = true)
                is OfficerTab.Post -> key(editingDraftId) { CreateAnnouncementScreen(draftId = editingDraftId, onPostSuccess = { editingDraftId = null; model.opportunities(false, true); selectedTab = OfficerTab.Drives }) }
                is OfficerTab.Reports -> LoadContent(reports, { model.reports(true) }) { OfficerReportsScreen(it) }
                is OfficerTab.Eligibility -> StudentEligibilityScreen()
            }
        }
    }
}
