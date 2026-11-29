package com.example.placeverify.ui.student

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.HowToReg
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.*
import com.example.placeverify.ui.components.DrawerMenuItem
import com.example.placeverify.ui.components.PerspectiveDrawerLayout
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.ErrorRed
import com.example.placeverify.ui.theme.RoyalBlue

internal fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        val base = current.baseContext ?: break
        if (base === current) break
        current = base
    }
    return null
}

sealed class StudentTab(val route: String, val title: String, val icon: ImageVector) {
    object Dashboard : StudentTab("dashboard", "Dashboard", Icons.Default.GridView)
    object Home : StudentTab("home", "Drives", Icons.Default.Work)
    object Saved : StudentTab("saved", "Saved", Icons.Default.Bookmark)
    object Applications : StudentTab("applications", "Applications", Icons.AutoMirrored.Filled.Assignment)
    object Notifications : StudentTab("notifications", "Alerts", Icons.Default.Notifications)
    object Resume : StudentTab("resume", "Resume", Icons.Default.Description)
    object Registrations : StudentTab("registrations", "Registrations", Icons.Default.HowToReg)
    object Company : StudentTab("company", "Company", Icons.Default.Apartment)
    object Interview : StudentTab("interview", "Interview", Icons.Default.Psychology)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentMainScreen(
    onNavigateToDetail: (String) -> Unit,
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit = {},
) {
    var selectedTab by remember { mutableStateOf<StudentTab>(StudentTab.Dashboard) }
    var legacyInterview by remember { mutableStateOf(value = false) }
    var showExitDialog by remember { mutableStateOf(value = false) }
    var isDrawerOpen by remember { mutableStateOf(value = false) }
    val context = LocalContext.current

    // Intercept Back button inside StudentMainScreen:
    // 1. If drawer is open -> close drawer
    // 2. If not on Dashboard -> return to Dashboard
    // 3. If on Dashboard -> show exit confirmation dialog
    BackHandler(enabled = true) {
        if (isDrawerOpen) {
            isDrawerOpen = false
        } else if (selectedTab != StudentTab.Dashboard) {
            selectedTab = StudentTab.Dashboard
        } else {
            showExitDialog = true
        }
    }

    val drawerMenuItems = listOf(
        DrawerMenuItem("dashboard", "Dashboard Hub", Icons.Default.GridView),
        DrawerMenuItem("home", "Placement Drives", Icons.Default.Work),
        DrawerMenuItem("applications", "My Applications", Icons.AutoMirrored.Filled.Assignment),
        DrawerMenuItem("saved", "Saved Opportunities", Icons.Default.Bookmark),
        DrawerMenuItem("interview", "AI Interview Prep", Icons.Default.Psychology),
        DrawerMenuItem("resume", "Resume Studio", Icons.Default.Description),
        DrawerMenuItem("company", "Company Registry", Icons.Default.Apartment),
        DrawerMenuItem("registrations", "Campus Registrations", Icons.Default.HowToReg),
        DrawerMenuItem("notifications", "Notifications", Icons.Default.Notifications)
    )

    // Clean 3-item Bottom Navigation Bar
    val bottomTabs = listOf(
        StudentTab.Dashboard,
        StudentTab.Home,
        StudentTab.Applications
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
                StudentTab.Dashboard, StudentTab.Home, StudentTab.Saved -> model.opportunities(student = true, force = true)
                StudentTab.Applications -> model.applications(force = true)
                StudentTab.Notifications -> model.notifications(force = true)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            StudentTab.Dashboard, StudentTab.Home, StudentTab.Saved -> model.opportunities(student = true)
            StudentTab.Applications -> model.applications()
            StudentTab.Notifications -> model.notifications()
            else -> Unit
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text("Exit PlaceVerify") },
            text = { Text("Are you sure you want to exit the application?") },
            confirmButton = {
                Button(
                    onClick = {
                        showExitDialog = false
                        val activity = context.findActivity()
                        if (activity != null) {
                            activity.moveTaskToBack(true)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ErrorRed)
                ) {
                    Text("Exit", color = Color.White)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showExitDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val currentOppList = (opportunities as? LoadState.Success)?.data.orEmpty()
    val currentAppList = (applications as? LoadState.Success)?.data.orEmpty()
    val currentNotifList = (notifications as? LoadState.Success)?.data.orEmpty()

    PerspectiveDrawerLayout(
        isOpen = isDrawerOpen,
        onClose = { isDrawerOpen = false },
        onProfileClick = onNavigateToProfile,
        menuItems = drawerMenuItems,
        selectedItemId = selectedTab.route,
        onMenuItemClick = { route ->
            when (route) {
                "dashboard" -> selectedTab = StudentTab.Dashboard
                "home" -> selectedTab = StudentTab.Home
                "applications" -> selectedTab = StudentTab.Applications
                "saved" -> selectedTab = StudentTab.Saved
                "interview" -> selectedTab = StudentTab.Interview
                "resume" -> selectedTab = StudentTab.Resume
                "company" -> selectedTab = StudentTab.Company
                "registrations" -> selectedTab = StudentTab.Registrations
                "notifications" -> selectedTab = StudentTab.Notifications
            }
        },
        drawerHeaderTitle = "PlaceVerify Student",
        drawerHeaderSubtitle = "Campus Placement Network"
    ) {
        Scaffold(
            modifier = Modifier.imePadding(),
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // Left Menu Drawer Button (3D Slide/Scale Trigger)
                            Surface(
                                shape = CircleShape,
                                color = DeepNavy.copy(alpha = 0.08f),
                                modifier = Modifier
                                    .size(38.dp)
                                    .clickable { isDrawerOpen = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Menu,
                                        contentDescription = "Open Drawer Menu",
                                        tint = DeepNavy,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Text(
                                text = "PlaceVerify",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = DeepNavy
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { selectedTab = StudentTab.Notifications }) {
                            BadgedBox(
                                badge = {
                                    if (currentNotifList.any { !it.isRead }) {
                                        Badge { Text(currentNotifList.count { !it.isRead }.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Alerts",
                                    tint = DeepNavy
                                )
                            }
                        }
                        // Profile Avatar Button in Top App Bar
                        IconButton(onClick = onNavigateToProfile) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Profile",
                                tint = RoyalBlue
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
                    bottomTabs.forEach { tab ->
                        NavigationBarItem(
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
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (selectedTab) {
                    StudentTab.Dashboard -> StudentDashboardScreen(
                        opportunities = currentOppList,
                        applicationsCount = currentAppList.size,
                        notificationsCount = currentNotifList.size,
                        onNavigateToDrives = { selectedTab = StudentTab.Home },
                        onNavigateToDetail = onNavigateToDetail,
                        onNavigateToSaved = { selectedTab = StudentTab.Saved },
                        onNavigateToApplications = { selectedTab = StudentTab.Applications },
                        onNavigateToInterview = { selectedTab = StudentTab.Interview },
                        onNavigateToResume = { selectedTab = StudentTab.Resume },
                        onNavigateToCompany = { selectedTab = StudentTab.Company },
                        onNavigateToRegistrations = { selectedTab = StudentTab.Registrations },
                        onNavigateToNotifications = { selectedTab = StudentTab.Notifications },
                        onProfileClick = onNavigateToProfile
                    )
                    StudentTab.Home -> LoadContent(opportunities, { model.opportunities(student = true, force = true) }) { items ->
                        StudentHomeScreen(items, { opp -> onNavigateToDetail(opp.id) }, onNavigateToProfile)
                    }
                    StudentTab.Saved -> LoadContent(opportunities, { model.opportunities(student = true, force = true) }) { items ->
                        SavedOpportunitiesScreen(items.filter { it.isSaved }) { opp -> onNavigateToDetail(opp.id) }
                    }
                    StudentTab.Applications -> LoadContent(applications, { model.applications(force = true) }) { ApplicationTrackerScreen(it) }
                    StudentTab.Notifications -> LoadContent(notifications, { model.notifications(force = true) }) { StudentNotificationsScreen(it) }
                    StudentTab.Interview -> androidx.compose.foundation.layout.Column {
                        TextButton(onClick = { legacyInterview = !legacyInterview }) { Text(if (legacyInterview) "Open AI research" else "Open existing preparation kits") }
                        if (legacyInterview) InterviewPreparationScreen(repository) else AiInterviewResearchScreen(repository)
                    }
                    StudentTab.Company -> CompanyRegistryScreen()
                    StudentTab.Registrations -> PlacementRegistrationsScreen()
                    StudentTab.Resume -> ResumeStudioScreen(repository)
                }
            }
        }
    }
}
