package com.example.placeverify.ui.student

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.placeverify.data.ApplicationItem
import com.example.placeverify.data.NotificationItem
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel

sealed class StudentTab(val route: String, val title: String, val icon: ImageVector) {
    object Home : StudentTab("home", "Drives", Icons.Default.Home)
    object Saved : StudentTab("saved", "Saved", Icons.Default.Bookmark)
    object Applications : StudentTab("applications", "Applications", Icons.AutoMirrored.Filled.Assignment)
    object Notifications : StudentTab("notifications", "Alerts", Icons.Default.Notifications)
    object Resume : StudentTab("resume", "Resume", Icons.AutoMirrored.Filled.Assignment)
    object Registrations : StudentTab("registrations", "Registrations", Icons.AutoMirrored.Filled.Assignment)
    object Company : StudentTab("company", "Company", Icons.Default.School)
    object Interview : StudentTab("interview", "Interview", Icons.Default.School)
}

@Composable
fun StudentMainScreen(
    onNavigateToDetail: (String) -> Unit,
    onNavigateToProfile: () -> Unit
) {
    var selectedTab by remember { mutableStateOf<StudentTab>(StudentTab.Home) }
    var legacyInterview by remember { mutableStateOf(false) }
    val tabs = listOf(
        StudentTab.Home,
        StudentTab.Saved,
        StudentTab.Applications,
        StudentTab.Registrations,
        StudentTab.Interview,
        StudentTab.Company,
        StudentTab.Resume,
        StudentTab.Notifications
    )
    val repository = remember { PlaceVerifyRepository() }

    val model: PortalViewModel = viewModel()
    val opportunities by model.opportunities.collectAsStateWithLifecycle()
    val applications by model.applications.collectAsStateWithLifecycle()
    val notifications by model.notifications.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val activeTab by rememberUpdatedState(selectedTab)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) when (activeTab) {
                StudentTab.Home, StudentTab.Saved -> model.opportunities(true, true)
                StudentTab.Applications -> model.applications(true)
                StudentTab.Notifications -> model.notifications(true)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            StudentTab.Home, StudentTab.Saved -> model.opportunities(true)
            StudentTab.Applications -> model.applications()
            StudentTab.Notifications -> model.notifications()
            else -> Unit
        }
    }

    Scaffold(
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
                StudentTab.Home -> LoadContent(opportunities, { model.opportunities(true, true) }) { items ->
                    StudentHomeScreen(items, { onNavigateToDetail(it.id) }, onNavigateToProfile)
                }
                StudentTab.Saved -> LoadContent(opportunities, { model.opportunities(true, true) }) { items ->
                    SavedOpportunitiesScreen(items.filter { it.isSaved }) { onNavigateToDetail(it.id) }
                }
                StudentTab.Applications -> LoadContent(applications, { model.applications(true) }) { ApplicationTrackerScreen(it) }
                StudentTab.Notifications -> LoadContent(notifications, { model.notifications(true) }) { StudentNotificationsScreen(it) }
                StudentTab.Interview -> androidx.compose.foundation.layout.Column {
                    TextButton(onClick={ legacyInterview=!legacyInterview }) { Text(if (legacyInterview) "Open AI research" else "Open existing preparation kits") }
                    if (legacyInterview) InterviewPreparationScreen(repository) else AiInterviewResearchScreen(repository)
                }
                StudentTab.Company -> CompanyRegistryScreen()
                StudentTab.Registrations -> PlacementRegistrationsScreen()
                StudentTab.Resume -> ResumeStudioScreen(repository)
            }
        }
    }
}
