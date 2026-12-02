package com.example.placeverify.ui.officer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.School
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.*
import com.example.placeverify.ui.admin.UniversityStudentsScreen
import com.example.placeverify.ui.components.DrawerMenuItem
import com.example.placeverify.ui.components.NavigationTabItem
import com.example.placeverify.ui.components.PVFloatingNavigationBar
import com.example.placeverify.ui.components.PerspectiveDrawerLayout
import com.example.placeverify.ui.student.findActivity
import com.example.placeverify.ui.theme.*

sealed class OfficerTab(val route: String, val title: String, val icon: ImageVector) {
    object Menu : OfficerTab("menu", "Menu", Icons.Default.Menu)
    object Dashboard : OfficerTab("dashboard", "Dashboard", Icons.Default.GridView)
    object Drives : OfficerTab("drives", "Drives", Icons.Default.Work)
    object Post : OfficerTab("post", "Post Drive", Icons.Default.AddCircle)
    object Reports : OfficerTab("reports", "Reports", Icons.Default.Report)
    object Eligibility : OfficerTab("eligibility", "Students", Icons.Default.School)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficerMainScreen(
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit = {},
) {
    var editingDraftId by remember { mutableStateOf<String?>(null) }
    var selectedTab by remember { mutableStateOf<OfficerTab>(OfficerTab.Dashboard) }
    var activeNonDashboardTab by remember { mutableStateOf<OfficerTab>(OfficerTab.Drives) }
    var showExitDialog by remember { mutableStateOf(value = false) }
    var isDrawerOpen by remember { mutableStateOf(value = false) }
    val context = LocalContext.current

    BackHandler(enabled = true) {
        if (isDrawerOpen) {
            isDrawerOpen = false
        } else if (selectedTab != OfficerTab.Dashboard) {
            selectedTab = OfficerTab.Dashboard
        } else {
            showExitDialog = true
        }
    }

    val drawerMenuItems = listOf(
        DrawerMenuItem("dashboard", "Officer Dashboard", Icons.Default.GridView),
        DrawerMenuItem("drives", "Manage Active Drives", Icons.Default.Work),
        DrawerMenuItem("post", "Post Placement Drive", Icons.Default.AddCircle),
        DrawerMenuItem("reports", "Misinformation Reports", Icons.Default.Report),
        DrawerMenuItem("eligibility", "Student Directory", Icons.Default.School)
    )

    // Dynamically track the current active non-dashboard page for the right bottom nav slot
    LaunchedEffect(selectedTab) {
        if (selectedTab != OfficerTab.Dashboard && selectedTab != OfficerTab.Menu) {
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
    val reports by model.reports.collectAsStateWithLifecycle()

    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            OfficerTab.Dashboard, OfficerTab.Drives -> model.opportunities(student = false)
            OfficerTab.Reports -> model.reports()
            else -> Unit
        }
    }

    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            shape = RoundedCornerShape(22.dp),
            containerColor = PureWhite,
            titleContentColor = DarkCharcoal,
            textContentColor = TextCharcoal,
            title = { Text("Exit PlaceVerify", fontWeight = FontWeight.Bold) },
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
                    colors = ButtonDefaults.buttonColors(containerColor = UnverifiedText)
                ) {
                    Text("Exit", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showExitDialog = false }) {
                    Text("Cancel", color = DarkCharcoal)
                }
            }
        )
    }

    val currentOppList = (opportunities as? LoadState.Success)?.data.orEmpty()
    val currentReportList = (reports as? LoadState.Success)?.data.orEmpty()

    // Strictly 3 bottom navigation options: Left (Menu), Center (Dashboard), Right (Dynamic Active Screen)
    val bottomNavItems: List<NavigationTabItem<OfficerTab>> = listOf(
        NavigationTabItem(
            tab = OfficerTab.Menu,
            title = "Menu",
            icon = Icons.Default.Menu
        ),
        NavigationTabItem(
            tab = OfficerTab.Dashboard,
            title = "Dashboard",
            icon = Icons.Default.GridView
        ),
        NavigationTabItem(
            tab = activeNonDashboardTab,
            title = activeNonDashboardTab.title,
            icon = activeNonDashboardTab.icon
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
                "dashboard" -> selectedTab = OfficerTab.Dashboard
                "drives" -> selectedTab = OfficerTab.Drives
                "post" -> { editingDraftId = null; selectedTab = OfficerTab.Post }
                "reports" -> selectedTab = OfficerTab.Reports
                "eligibility" -> selectedTab = OfficerTab.Eligibility
            }
        },
        drawerHeaderTitle = userProfile?.name?.ifBlank { "PlaceVerify Officer" } ?: "PlaceVerify Officer",
        drawerHeaderSubtitle = "Placement Control Portal",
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
                                    text = "OFFICER",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = DarkCharcoal
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = onNavigateToProfile) {
                            Icon(Icons.Default.AccountCircle, contentDescription = "Profile", tint = DarkCharcoal)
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
                        if (tab == OfficerTab.Menu) {
                            isDrawerOpen = true
                        } else {
                            if (tab == OfficerTab.Post) editingDraftId = null
                            selectedTab = tab
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                when (selectedTab) {
                    is OfficerTab.Dashboard -> OfficerDashboardScreen(
                        opportunities = currentOppList,
                        reports = currentReportList,
                        onNavigateToDrives = { selectedTab = OfficerTab.Drives },
                        onNavigateToPostDrive = { editingDraftId = null; selectedTab = OfficerTab.Post },
                        onNavigateToReports = { selectedTab = OfficerTab.Reports },
                        onNavigateToEligibility = { selectedTab = OfficerTab.Eligibility },
                        onProfileClick = onNavigateToProfile
                    )
                    is OfficerTab.Drives -> LoadContent(opportunities, { model.opportunities(student = false, force = true) }) { OfficerDrivesScreen(it, onNavigateToProfile, onEdit = { id -> editingDraftId = id; selectedTab = OfficerTab.Post }, onRefresh = { model.opportunities(student = false, force = true) }, onNavigateToPostDrive = { editingDraftId = null; selectedTab = OfficerTab.Post }) }
                    is OfficerTab.Post -> key(editingDraftId) { CreateAnnouncementScreen(draftId = editingDraftId, onPostSuccess = { editingDraftId = null; model.opportunities(student = false, force = true); selectedTab = OfficerTab.Drives }) }
                    is OfficerTab.Reports -> LoadContent(reports, { model.reports(force = true) }) { OfficerReportsScreen(it) }
                    is OfficerTab.Eligibility -> UniversityStudentsScreen(onBack = { selectedTab = OfficerTab.Dashboard })
                    is OfficerTab.Menu -> Unit
                }
            }
        }
    }
}
