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
import com.example.placeverify.ui.auth.LoginScreen
import com.example.placeverify.ui.auth.RegisterScreen
import com.example.placeverify.ui.auth.RoleSelectionScreen
import com.example.placeverify.ui.auth.SplashScreen
import com.example.placeverify.ui.officer.OfficerMainScreen
import com.example.placeverify.ui.profile.UserProfileScreen
import com.example.placeverify.ui.student.OpportunityDetailScreen
import com.example.placeverify.ui.student.ReportSuspiciousScreen
import com.example.placeverify.ui.student.StudentMainScreen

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

        composable("student_main") {
            SessionGate(repository, "STUDENT", { repository.signOut(); navController.navigate("login") { popUpTo(0) { inclusive = true } } }, redirectToRole) {
                StudentMainScreen(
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
                OpportunityDetailScreen(opportunityId, opps, { navController.popBackStack() }, { id -> navController.navigate("interview_research/$id") }, { }, { id -> navController.navigate("resume_studio/$id") })
            }
        }

        composable("interview_research/{opportunityId}", arguments = listOf(navArgument("opportunityId") { type = NavType.StringType })) { entry ->
            val id = entry.arguments?.getString("opportunityId").orEmpty()
            var items by remember(id) { mutableStateOf<List<PlacementOpportunity>?>(null) }
            var loadError by remember(id) { mutableStateOf<String?>(null) }
            LaunchedEffect(id) { try { items = repository.getOpportunities() } catch(e: kotlinx.coroutines.CancellationException) { throw e } catch(e: Exception) { loadError = com.example.placeverify.ui.safeError(e).message } }
            Column {
                TextButton(onClick = { navController.popBackStack() }) { Text("Back") }
                val currentItems = items
                if (loadError != null) Text(loadError!!)
                else if (currentItems == null) CircularProgressIndicator()
                else {
                    val opportunity = currentItems.find { it.id == id }
                    if (opportunity == null) Text("Drive unavailable.") else com.example.placeverify.ui.student.AiInterviewResearchScreen(repository, opportunity)
                }
            }
        }

        composable("resume_studio/{opportunityId}", arguments = listOf(navArgument("opportunityId") { type = NavType.StringType })) { entry ->
            val id = entry.arguments?.getString("opportunityId").orEmpty()
            SessionGate(repository, "STUDENT", { repository.signOut(); navController.navigate("login") { popUpTo(0) { inclusive = true } } }, redirectToRole) {
                com.example.placeverify.ui.student.ResumeStudioScreen(repository, id) { navController.popBackStack() }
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
    if (authorized) content() else if (missingCollege) com.example.placeverify.ui.auth.MembershipScreen(admin = false, onRefreshClaims = { attempt++ }, onSignOut = onSignOut) else Column(Modifier.padding(24.dp)) {
        if (message == null) CircularProgressIndicator() else {
            Text(message!!)
            Button(onClick = { attempt++ }) { Text("Retry") }
            TextButton(onClick = onSignOut) { Text("Sign out") }
        }
    }
}
