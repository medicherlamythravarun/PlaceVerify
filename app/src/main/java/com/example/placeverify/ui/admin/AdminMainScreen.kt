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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.VerifiedUser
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

sealed class AdminTab(val route: String, val title: String, val icon: ImageVector) {
    object Dashboard : AdminTab("dashboard", "Dashboard", Icons.Default.GridView)
    object Verifications : AdminTab("verifications", "Verifications", Icons.Default.VerifiedUser)
    object Users : AdminTab("users", "Users", Icons.Default.People)
    object Membership : AdminTab("membership", "Membership", Icons.Default.AdminPanelSettings)
    object Registry : AdminTab("registry", "Registry", Icons.Default.Domain)
    object Misinformation : AdminTab("misinformation", "Scam Shield", Icons.Default.GppBad)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminMainScreen(
    onNavigateToProfile: () -> Unit,
    onLogout: () -> Unit = {},
) {
    var selectedTab by remember { mutableStateOf<AdminTab>(AdminTab.Dashboard) }
    var showExitDialog by remember { mutableStateOf(value = false) }
    var isDrawerOpen by remember { mutableStateOf(value = false) }
    val context = LocalContext.current

    // Intercept Back button inside AdminMainScreen:
    // 1. If drawer is open -> close drawer
    // 2. If not on Dashboard -> return to Dashboard
    // 3. If on Dashboard -> show exit confirmation dialog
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
        DrawerMenuItem("membership", "Membership Claims", Icons.Default.AdminPanelSettings),
        DrawerMenuItem("registry", "Company Registry", Icons.Default.Domain),
        DrawerMenuItem("misinformation", "Scam Shield Reports", Icons.Default.GppBad)
    )

    // Clean 3-item Bottom Navigation Bar
    val bottomTabs = listOf(
        AdminTab.Dashboard,
        AdminTab.Verifications,
        AdminTab.Users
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
                "membership" -> selectedTab = AdminTab.Membership
                "registry" -> selectedTab = AdminTab.Registry
                "misinformation" -> selectedTab = AdminTab.Misinformation
            }
        },
        drawerHeaderTitle = "PlaceVerify Admin",
        drawerHeaderSubtitle = "Super Admin Portal"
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
                                text = "PlaceVerify Admin",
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
                    is AdminTab.Dashboard -> AdminDashboardScreen(
                        onProfileClick = onNavigateToProfile,
                        onNavigateToVerifications = { selectedTab = AdminTab.Verifications },
                        onNavigateToUsers = { selectedTab = AdminTab.Users },
                        onNavigateToMembership = { selectedTab = AdminTab.Membership },
                        onNavigateToRegistry = { selectedTab = AdminTab.Registry },
                        onNavigateToMisinformation = { selectedTab = AdminTab.Misinformation }
                    )
                    is AdminTab.Verifications -> LoadContent(verificationRequests, { model.requests(force = true) }) { AdminVerificationScreen(it) { model.requests(force = true) } }
                    is AdminTab.Users -> AdminUserManagementScreen()
                    is AdminTab.Membership -> com.example.placeverify.ui.auth.MembershipScreen(admin = true)
                    is AdminTab.Registry -> com.example.placeverify.ui.student.CompanyRegistryScreen(admin = true)
                    is AdminTab.Misinformation -> LoadContent(reports, { model.reports(force = true) }) { AdminMisinformationScreen(it) }
                }
            }
        }
    }
}
