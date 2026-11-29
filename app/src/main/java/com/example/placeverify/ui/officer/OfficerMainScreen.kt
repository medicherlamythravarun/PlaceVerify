package com.example.placeverify.ui.officer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import com.example.placeverify.ui.components.DrawerMenuItem
import com.example.placeverify.ui.components.PerspectiveDrawerLayout
import com.example.placeverify.ui.student.findActivity
import com.example.placeverify.ui.theme.DeepNavy
import com.example.placeverify.ui.theme.ErrorRed
import com.example.placeverify.ui.theme.RoyalBlue

sealed class OfficerTab(val route: String, val title: String, val icon: ImageVector) {
    object Dashboard : OfficerTab("dashboard", "Dashboard", Icons.Default.GridView)
    object Drives : OfficerTab("drives", "Drives", Icons.Default.Work)
    object Post : OfficerTab("post", "Post Drive", Icons.Default.AddCircle)
    object Registrations : OfficerTab("registrations", "Registrations", Icons.Default.People)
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
    var showExitDialog by remember { mutableStateOf(value = false) }
    var isDrawerOpen by remember { mutableStateOf(value = false) }
    val context = LocalContext.current

    // Intercept Back button inside OfficerMainScreen:
    // 1. If drawer is open -> close drawer
    // 2. If not on Dashboard -> return to Dashboard
    // 3. If on Dashboard -> show exit confirmation dialog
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
        DrawerMenuItem("registrations", "Student Registrations", Icons.Default.People),
        DrawerMenuItem("reports", "Misinformation Reports", Icons.Default.Report),
        DrawerMenuItem("eligibility", "Student Eligibility", Icons.Default.School)
    )

    // Clean 3-item Bottom Navigation Bar
    val bottomTabs = listOf(
        OfficerTab.Dashboard,
        OfficerTab.Drives,
        OfficerTab.Post
    )

    val repository = remember { PlaceVerifyRepository() }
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
    val currentReportList = (reports as? LoadState.Success)?.data.orEmpty()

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
                "registrations" -> selectedTab = OfficerTab.Registrations
                "reports" -> selectedTab = OfficerTab.Reports
                "eligibility" -> selectedTab = OfficerTab.Eligibility
            }
        },
        drawerHeaderTitle = "PlaceVerify Officer",
        drawerHeaderSubtitle = "Placement Control Portal"
    ) {
        Scaffold(
            modifier = Modifier.imePadding(),
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                                text = "PlaceVerify Officer",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = DeepNavy
                            )
                        }
                    },
                    actions = {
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
                            onClick = {
                                if (tab == OfficerTab.Post) editingDraftId = null
                                selectedTab = tab
                            },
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
                    is OfficerTab.Dashboard -> OfficerDashboardScreen(
                        opportunities = currentOppList,
                        reports = currentReportList,
                        onNavigateToDrives = { selectedTab = OfficerTab.Drives },
                        onNavigateToPostDrive = { editingDraftId = null; selectedTab = OfficerTab.Post },
                        onNavigateToRegistrations = { selectedTab = OfficerTab.Registrations },
                        onNavigateToReports = { selectedTab = OfficerTab.Reports },
                        onNavigateToEligibility = { selectedTab = OfficerTab.Eligibility },
                        onProfileClick = onNavigateToProfile
                    )
                    is OfficerTab.Drives -> LoadContent(opportunities, { model.opportunities(student = false, force = true) }) { OfficerDrivesScreen(it, onNavigateToProfile, onEdit = { id -> editingDraftId = id; selectedTab = OfficerTab.Post }, onRefresh = { model.opportunities(student = false, force = true) }) }
                    is OfficerTab.Registrations -> com.example.placeverify.ui.student.PlacementRegistrationsScreen(staff = true)
                    is OfficerTab.Post -> key(editingDraftId) { CreateAnnouncementScreen(draftId = editingDraftId, onPostSuccess = { editingDraftId = null; model.opportunities(student = false, force = true); selectedTab = OfficerTab.Drives }) }
                    is OfficerTab.Reports -> LoadContent(reports, { model.reports(force = true) }) { OfficerReportsScreen(it) }
                    is OfficerTab.Eligibility -> StudentEligibilityScreen()
                }
            }
        }
    }
}
