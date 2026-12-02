package com.example.placeverify.ui.admin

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VerifiedUser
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
import com.example.placeverify.ui.components.NavigationTabItem
import com.example.placeverify.ui.components.PVFloatingNavigationBar
import com.example.placeverify.ui.components.PerspectiveDrawerLayout
import com.example.placeverify.ui.student.findActivity
import com.example.placeverify.ui.theme.*

sealed class AdminTab(val route: String, val title: String, val icon: ImageVector) {
    object Menu : AdminTab("menu", "Menu", Icons.Default.Menu)
    object Dashboard : AdminTab("dashboard", "Dashboard", Icons.Default.GridView)
    object Verifications : AdminTab("verifications", "Drives", Icons.Default.Work)
    object Users : AdminTab("users", "Users", Icons.Default.People)
    object Misinformation : AdminTab("misinformation", "Scam Shield", Icons.Default.GppBad)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMainScreen(
    onNavigateToProfile: () -> Unit,
    onNavigateToUniversityStudents: () -> Unit = {},
    onLogout: () -> Unit = {},
) {
    var selectedTab by remember { mutableStateOf<AdminTab>(AdminTab.Dashboard) }
    var activeNonDashboardTab by remember { mutableStateOf<AdminTab>(AdminTab.Verifications) }
    var showExitDialog by remember { mutableStateOf(value = false) }
    var isDrawerOpen by remember { mutableStateOf(value = false) }
    val context = LocalContext.current

    BackHandler(enabled = true) {
        if (isDrawerOpen) {
            isDrawerOpen = false
        } else if (selectedTab != AdminTab.Dashboard) {
            selectedTab = AdminTab.Dashboard
        } else {
            showExitDialog = true
        }
    }

    val drawerMenuItems = listOf(
        DrawerMenuItem("dashboard", "Admin Analytics", Icons.Default.GridView),
        DrawerMenuItem("verifications", "Drive Verifications", Icons.Default.VerifiedUser),
        DrawerMenuItem("users", "User Management", Icons.Default.People),
        DrawerMenuItem("misinformation", "Scam Shield Reports", Icons.Default.GppBad)
    )

    // Dynamically track the current active non-dashboard page for the right bottom nav slot
    LaunchedEffect(selectedTab) {
        if (selectedTab != AdminTab.Dashboard && selectedTab != AdminTab.Menu) {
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
    val verificationRequests by model.requests.collectAsStateWithLifecycle()
    val reports by model.reports.collectAsStateWithLifecycle()

    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            AdminTab.Verifications -> model.requests()
            AdminTab.Misinformation -> model.reports()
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

    // Strictly 3 bottom navigation options: Left (Menu), Center (Dashboard), Right (Dynamic Active Screen)
    val bottomNavItems: List<NavigationTabItem<AdminTab>> = listOf(
        NavigationTabItem(
            tab = AdminTab.Menu,
            title = "Menu",
            icon = Icons.Default.Menu
        ),
        NavigationTabItem(
            tab = AdminTab.Dashboard,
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
                "dashboard" -> selectedTab = AdminTab.Dashboard
                "verifications" -> selectedTab = AdminTab.Verifications
                "users" -> selectedTab = AdminTab.Users
                "misinformation" -> selectedTab = AdminTab.Misinformation
            }
        },
        drawerHeaderTitle = userProfile?.name?.ifBlank { "PlaceVerify Admin" } ?: "PlaceVerify Admin",
        drawerHeaderSubtitle = "Super Admin Portal",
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
                                    text = "ADMIN",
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
                        if (tab == AdminTab.Menu) {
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
                    is AdminTab.Dashboard -> AdminDashboardScreen(
                        onProfileClick = onNavigateToProfile,
                        onNavigateToVerifications = { selectedTab = AdminTab.Verifications },
                        onNavigateToUsers = onNavigateToUniversityStudents,
                        onNavigateToMisinformation = { selectedTab = AdminTab.Misinformation }
                    )
                    is AdminTab.Verifications -> LoadContent(verificationRequests, { model.requests(force = true) }) { AdminVerificationScreen(it) { model.requests(force = true) } }
                    is AdminTab.Users -> UniversityStudentsScreen(onBack = { selectedTab = AdminTab.Dashboard })
                    is AdminTab.Misinformation -> LoadContent(reports, { model.reports(force = true) }) { AdminMisinformationScreen(it) }
                    is AdminTab.Menu -> Unit
                }
            }
        }
    }
}
