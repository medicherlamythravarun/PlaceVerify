package com.example.placeverify.navigation

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.placeverify.data.PlacementOpportunity
import com.example.placeverify.data.UserRole
import com.example.placeverify.data.repository.PlaceVerifyRepository
import com.example.placeverify.ui.admin.AdminMainScreen
import com.example.placeverify.ui.admin.UniversityStudentsScreen
import com.example.placeverify.ui.auth.LoginScreen
import com.example.placeverify.ui.auth.RegisterScreen
import com.example.placeverify.ui.auth.RoleSelectionScreen
import com.example.placeverify.ui.auth.SplashScreen
import com.example.placeverify.ui.officer.DriveApplicantManagementScreen
import com.example.placeverify.ui.officer.OfficerMainScreen
import com.example.placeverify.ui.profile.UserProfileScreen
import com.example.placeverify.ui.student.OpportunityDetailScreen
import com.example.placeverify.ui.student.ReportSuspiciousScreen
import com.example.placeverify.ui.student.StudentMainScreen
import com.example.placeverify.ui.student.StudentTab

@Composable
fun PlaceVerifyNavGraph(notificationRoute: String? = null, onNotificationRouteConsumed: () -> Unit = {}) {
    val navController = rememberNavController()
    val repository = remember { PlaceVerifyRepository() }
    LaunchedEffect(notificationRoute) {
        if (notificationRoute == "notifications") {
            navController.navigate("notifications") { launchSingleTop = true }
            onNotificationRouteConsumed()
        }
    }
    val redirectToRole: (String) -> Unit = { role ->
        val destination = when (role) { "PLACEMENT_OFFICER" -> "officer_main"; "SUPER_ADMIN" -> "admin_main"; else -> "student_main" }
        navController.navigate(destination) { popUpTo(0) { inclusive = true } }
    }

    NavHost(
        navController = navController,
        startDestination = "splash",
    ) {
        composable("notifications") {
            var state by remember { mutableStateOf<com.example.placeverify.ui.LoadState<List<com.example.placeverify.data.NotificationItem>>>(com.example.placeverify.ui.LoadState.Loading) }
            var attempt by remember { mutableIntStateOf(0) }
            LaunchedEffect(attempt) {
                state = com.example.placeverify.ui.LoadState.Loading
                try {
                    repository.sessionClaims().second ?: throw IllegalStateException("College membership is required.")
                    val items = repository.getNotifications()
                    state = if (items.isEmpty()) com.example.placeverify.ui.LoadState.Empty else com.example.placeverify.ui.LoadState.Success(items)
                } catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { state = com.example.placeverify.ui.safeError(e) }
            }
            Column {
                TextButton(onClick = { navController.popBackStack() }) { Text("Back") }
                com.example.placeverify.ui.LoadContent(state, { attempt++ }) { items ->
                    com.example.placeverify.ui.student.StudentNotificationsScreen(items)
                }
            }
        }
        composable("splash") {
            SplashScreen(
                onNavigateToDashboard = { role ->
                    val destination = when (role.uppercase()) {
                        "PLACEMENT_OFFICER" -> "officer_main"
                        "SUPER_ADMIN" -> "admin_main"
                        else -> "student_main"
                    }
                    navController.navigate(destination) {
                        popUpTo("splash") { inclusive = true }
                    }
                },
                onNavigateToRoleSelection = {
                    navController.navigate("login") {
                        popUpTo("splash") { inclusive = true }
                    }
                }
            )
        }

        composable("login") {
            LoginScreen(
                onLoginSuccess = { userRole ->
                    val destination = when (userRole.uppercase()) {
                        "PLACEMENT_OFFICER" -> "officer_main"
                        "SUPER_ADMIN" -> "admin_main"
                        else -> "student_main"
                    }
                    navController.navigate(destination) {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onNavigateToRegisterRoleSelection = {
                    navController.navigate("register_role_selection")
                }
            )
        }

        composable("register_role_selection") {
            RoleSelectionScreen(
                onRoleSelected = { role ->
                    navController.navigate("register/${role.name}")
                },
                onBackToLogin = {
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = "register/{role}",
            arguments = listOf(navArgument("role") { type = NavType.StringType }),
        ) { backStackEntry ->
            val roleStr = backStackEntry.arguments?.getString("role")
            val role = roleStr?.let { runCatching { UserRole.valueOf(it) }.getOrNull() } ?: UserRole.STUDENT

            RegisterScreen(
                role = role,
                onRegisterSuccess = { regRole ->
                    val destination = when (regRole) {
                        UserRole.PLACEMENT_OFFICER -> "officer_main"
                        UserRole.SUPER_ADMIN -> "admin_main"
                        else -> "student_main"
                    }
                    navController.navigate(destination) {
                        popUpTo("login") { inclusive = true }
                    }
                },
                onBackToLogin = { navController.navigate("login") { popUpTo("login") { inclusive = true } } }
            )
        }

        composable(
            route = "student_main?tab={tab}&id={id}",
            arguments = listOf(
                navArgument("tab") { type = NavType.StringType; defaultValue = "dashboard" },
                navArgument("id") { type = NavType.StringType; defaultValue = "" }
            )
        ) { backStackEntry ->
            val tabStr = backStackEntry.arguments?.getString("tab") ?: "dashboard"
            val driveId = backStackEntry.arguments?.getString("id") ?: ""
            val initialTab = when (tabStr) {
                "interview" -> StudentTab.Interview
                "resume" -> StudentTab.Resume
                "home" -> StudentTab.Home
                "applications" -> StudentTab.Applications
                "notifications" -> StudentTab.Notifications
                else -> StudentTab.Dashboard
            }

            SessionGate(repository, "STUDENT", { repository.signOut(); navController.navigate("login") { popUpTo(0) { inclusive = true } } }, redirectToRole) {
                StudentMainScreen(
                    initialTab = initialTab,
                    initialDriveId = driveId,
                    onNavigateToDetail = { oppId ->
                        navController.navigate("opportunity_detail/$oppId")
                    },
                    onNavigateToProfile = {
                        navController.navigate("user_profile")
                    },
                    onLogout = {
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                )
            }
        }

        composable("officer_main") {
            SessionGate(repository, "PLACEMENT_OFFICER", { repository.signOut(); navController.navigate("login") { popUpTo(0) { inclusive = true } } }, redirectToRole) {
                OfficerMainScreen(
                    onNavigateToProfile = {
                        navController.navigate("user_profile")
                    },
                    onLogout = {
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                )
            }
        }

        composable("admin_main") {
            SessionGate(repository, "SUPER_ADMIN", { repository.signOut(); navController.navigate("login") { popUpTo(0) { inclusive = true } } }, redirectToRole) {
                AdminMainScreen(
                    onNavigateToProfile = {
                        navController.navigate("user_profile")
                    },
                    onNavigateToUniversityStudents = {
                        navController.navigate("university_students")
                    },
                    onLogout = {
                        navController.navigate("login") { popUpTo(0) { inclusive = true } }
                    }
                )
            }
        }

        composable("user_profile") {
            UserProfileScreen(
                onLogout = {
                    navController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onBack = { navController.popBackStack() },
                onReportSuspicious = {
                    navController.navigate("report_suspicious")
                }
            )
        }

        composable(
            route = "opportunity_detail/{opportunityId}",
            arguments = listOf(navArgument("opportunityId") { type = NavType.StringType })
        ) { backStackEntry ->
            val opportunityId = backStackEntry.arguments?.getString("opportunityId") ?: ""
            var state by remember(opportunityId) { mutableStateOf<com.example.placeverify.ui.LoadState<List<PlacementOpportunity>>>(com.example.placeverify.ui.LoadState.Loading) }
            var attempt by remember { mutableIntStateOf(0) }
            LaunchedEffect(opportunityId, attempt) {
                state = com.example.placeverify.ui.LoadState.Loading
                try { state = com.example.placeverify.ui.LoadState.Success(repository.getOpportunities()) }
                catch (e: kotlinx.coroutines.CancellationException) { throw e }
                catch (e: Exception) { state = com.example.placeverify.ui.safeError(e) }
            }
            com.example.placeverify.ui.LoadContent(state, { attempt++ }) { opps ->
                OpportunityDetailScreen(
                    opportunityId = opportunityId,
                    opportunities = opps,
                    onBack = { navController.popBackStack() },
                    onPrepare = { id -> navController.navigate("student_main?tab=interview&id=$id") },
                    onApply = { },
                    onResume = { id -> navController.navigate("student_main?tab=resume&id=$id") }
                )
            }
        }

        composable("report_suspicious") {
            ReportSuspiciousScreen(
                onBack = { navController.popBackStack() },
                onSubmitSuccess = {
                    navController.popBackStack()
                }
            )
        }

        composable("university_students") {
            UniversityStudentsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "drive_applicants/{driveId}/{driveTitle}/{companyName}",
            arguments = listOf(
                navArgument("driveId") { type = NavType.StringType },
                navArgument("driveTitle") { type = NavType.StringType },
                navArgument("companyName") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val driveId = backStackEntry.arguments?.getString("driveId") ?: ""
            val driveTitle = backStackEntry.arguments?.getString("driveTitle") ?: ""
            val companyName = backStackEntry.arguments?.getString("companyName") ?: ""
            DriveApplicantManagementScreen(
                driveId = driveId,
                driveTitle = driveTitle,
                companyName = companyName,
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun SessionGate(repository: PlaceVerifyRepository, role: String, onSignOut: () -> Unit, onRoleChanged: (String) -> Unit, content: @Composable () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var message by remember { mutableStateOf<String?>(null) }
    var authorized by remember { mutableStateOf(false) }
    var missingCollege by remember { mutableStateOf(false) }
    LaunchedEffect(attempt, role) {
        authorized = false
        missingCollege = false
        message = null
        try {
            val (actualRole, college) = repository.sessionClaims()
            if (actualRole != role) { onRoleChanged(actualRole); return@LaunchedEffect }
            missingCollege = college == null
            message = if (college == null) "Your college membership is pending. Ask an administrator to assign it, then retry." else null
            authorized = message == null
        } catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (e: Exception) { message = com.example.placeverify.ui.safeError(e).message }
    }
    if (authorized) content() else if (missingCollege) com.example.placeverify.ui.auth.MembershipScreen(admin = false, onRefreshClaims = { attempt++ }, onSignOut = onSignOut) else {
        if (message == null) com.example.placeverify.ui.components.PVSquareLoader(message = "Syncing session...") else Column(Modifier.padding(24.dp)) {
            Text(message!!)
            Button(onClick = { attempt++ }) { Text("Retry") }
            TextButton(onClick = onSignOut) { Text("Sign out") }
        }
    }
}
