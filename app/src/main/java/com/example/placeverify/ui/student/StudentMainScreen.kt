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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GridView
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
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.*
import com.example.placeverify.ui.components.DrawerMenuItem
import com.example.placeverify.ui.components.NavigationTabItem
import com.example.placeverify.ui.components.PVFloatingNavigationBar
import com.example.placeverify.ui.components.PerspectiveDrawerLayout
import com.example.placeverify.ui.theme.*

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
    object Menu : StudentTab("menu", "Menu", Icons.Default.Menu)
    object Dashboard : StudentTab("dashboard", "Dashboard", Icons.Default.GridView)
    object Home : StudentTab("home", "Drives", Icons.Default.Work)
    object Applications : StudentTab("applications", "Applications", Icons.AutoMirrored.Filled.Assignment)
    object Notifications : StudentTab("notifications", "Alerts", Icons.Default.Notifications)
    object Resume : StudentTab("resume", "Resume", Icons.Default.Description)
    object Interview : StudentTab("interview", "Interview", Icons.Default.Psychology)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentMainScreen(
    initialTab: StudentTab = StudentTab.Dashboard,
    initialDriveId: String = "",
    onNavigateToDetail: (String) -> Unit = {},
    onNavigateToProfile: () -> Unit = {},
    onLogout: () -> Unit = {},
) {
    var selectedTab by remember(initialTab) { mutableStateOf<StudentTab>(initialTab) }
    var activeNonDashboardTab by remember(initialTab) { mutableStateOf<StudentTab>(if (initialTab != StudentTab.Dashboard && initialTab != StudentTab.Menu) initialTab else StudentTab.Home) }
    var currentDriveId by remember(initialDriveId) { mutableStateOf(initialDriveId) }
    var legacyInterview by remember { mutableStateOf(value = false) }
    var showExitDialog by remember { mutableStateOf(value = false) }
    var isDrawerOpen by remember { mutableStateOf(value = false) }
    val context = LocalContext.current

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
        DrawerMenuItem("interview", "AI Interview Prep", Icons.Default.Psychology),
        DrawerMenuItem("resume", "Resume Studio", Icons.Default.Description),
        DrawerMenuItem("notifications", "Notifications", Icons.Default.Notifications)
    )

    // Dynamically track the current active non-dashboard page for the right bottom nav slot
    LaunchedEffect(selectedTab) {
        if (selectedTab != StudentTab.Dashboard && selectedTab != StudentTab.Menu) {
            activeNonDashboardTab = selectedTab
        }
    }

    val repository = remember { PlaceVerifyRepository() }
    var userProfile by remember { mutableStateOf(PlaceVerifyRepository.cachedProfile) }
    LaunchedEffect(Unit) {
        if (userProfile == null) {
            userProfile = repository.getCurrentUserProfile()
        }
    }

    val model: PortalViewModel = viewModel()
    val opportunities by model.opportunities.collectAsStateWithLifecycle()
    val applications by model.applications.collectAsStateWithLifecycle()
    val notifications by model.notifications.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val activeTab by rememberUpdatedState(selectedTab)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) when (activeTab) {
                StudentTab.Dashboard, StudentTab.Home -> model.opportunities(student = true, force = true)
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
            StudentTab.Dashboard, StudentTab.Home -> model.opportunities(student = true)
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

    val targetInitialOpportunity = remember(currentOppList, currentDriveId) {
        currentOppList.find { it.id == currentDriveId }
    }

    // Strictly 3 bottom navigation options: Left (Menu), Center (Dashboard), Right (Dynamic Active Screen)
    val bottomNavItems: List<NavigationTabItem<StudentTab>> = listOf(
        NavigationTabItem(
            tab = StudentTab.Menu,
            title = "Menu",
            icon = Icons.Default.Menu
        ),
        NavigationTabItem(
            tab = StudentTab.Dashboard,
            title = "Dashboard",
            icon = Icons.Default.GridView
        ),
        NavigationTabItem(
            tab = activeNonDashboardTab,
            title = activeNonDashboardTab.title,
            icon = activeNonDashboardTab.icon,
            badgeCount = if (activeNonDashboardTab == StudentTab.Notifications) currentNotifList.count { !it.isRead } else 0
        )
    )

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
                "interview" -> selectedTab = StudentTab.Interview
                "resume" -> selectedTab = StudentTab.Resume
                "notifications" -> selectedTab = StudentTab.Notifications
            }
        },
        drawerHeaderTitle = userProfile?.name?.ifBlank { "PlaceVerify Student" } ?: "PlaceVerify Student",
        drawerHeaderSubtitle = "Campus Placement Network",
        userName = userProfile?.name
    ) {
        Scaffold(
            modifier = Modifier.imePadding(),
            containerColor = OffWhiteBg,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "PlaceVerify",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = DarkCharcoal
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = PrimaryAmberYellow
                            ) {
                                Text(
                                    text = "STUDENT",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = DarkCharcoal
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { selectedTab = StudentTab.Notifications }) {
                            BadgedBox(
                                badge = {
                                    if (currentNotifList.any { !it.isRead }) {
                                        Badge(containerColor = ErrorRed) { Text(currentNotifList.count { !it.isRead }.toString(), color = Color.White) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Alerts",
                                    tint = DarkCharcoal
                                )
                            }
                        }
                        IconButton(onClick = onNavigateToProfile) {
                            Icon(
                                imageVector = Icons.Default.AccountCircle,
                                contentDescription = "Profile",
                                tint = DarkCharcoal
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = OffWhiteBg,
                        titleContentColor = DarkCharcoal,
                        actionIconContentColor = DarkCharcoal
                    )
                )
            },
            bottomBar = {
                PVFloatingNavigationBar(
                    items = bottomNavItems,
                    selectedTab = selectedTab,
                    onTabSelected = { tab ->
                        if (tab == StudentTab.Menu) {
                            isDrawerOpen = true
                        } else {
                            selectedTab = tab
                        }
                    }
                )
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
                        onNavigateToApplications = { selectedTab = StudentTab.Applications },
                        onNavigateToInterview = { selectedTab = StudentTab.Interview },
                        onNavigateToResume = { selectedTab = StudentTab.Resume },
                        onNavigateToNotifications = { selectedTab = StudentTab.Notifications },
                        onProfileClick = onNavigateToProfile
                    )
                    StudentTab.Home -> LoadContent(opportunities, { model.opportunities(student = true, force = true) }) { items ->
                        StudentHomeScreen(items, { opp -> onNavigateToDetail(opp.id) }, onNavigateToProfile)
                    }
                    StudentTab.Applications -> LoadContent(applications, { model.applications(force = true) }) { ApplicationTrackerScreen(it) }
                    StudentTab.Notifications -> LoadContent(notifications, { model.notifications(force = true) }) { StudentNotificationsScreen(it) }
                    StudentTab.Interview -> androidx.compose.foundation.layout.Column {
                        TextButton(onClick = { legacyInterview = !legacyInterview }) { Text(if (legacyInterview) "Open AI research" else "Open existing preparation kits") }
                        if (legacyInterview) InterviewPreparationScreen(repository) else AiInterviewResearchScreen(repository, targetInitialOpportunity)
                    }
                    StudentTab.Resume -> ResumeStudioScreen(repository, currentDriveId)
                    StudentTab.Menu -> Unit
                }
            }
        }
    }
}
