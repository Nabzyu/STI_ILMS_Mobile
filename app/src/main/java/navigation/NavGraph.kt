package com.example.stismartlib.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.rememberLibraryRepository
import com.example.stismartlib.ui.auth.ActivateAccountScreen
import com.example.stismartlib.ui.auth.ChangePasswordScreen
import com.example.stismartlib.ui.auth.ForgotPasswordScreen
import com.example.stismartlib.ui.auth.LoginScreen
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.ui.dashboard.DashboardScreen
import com.example.stismartlib.ui.dashboard.qr.AttendanceConfirmationPrompt

/** True when the session has ended and the student is on a screen that needs one. */
fun shouldReturnToSignIn(isAuthenticated: Boolean, route: String?): Boolean =
    !isAuthenticated && route != null && route != Screen.Login.route &&
        route != Screen.ActivateAccount.route && route != Screen.ForgotPassword.route

/**
 * Where a signed-in session lands: the forced Change password screen while the server requires a new
 * password (D-09), else the dashboard.
 */
fun homeRouteFor(session: LibrarySession): String =
    if (session.mustChangePassword) Screen.ChangePassword.route else Screen.Dashboard.create(session.userType)

/**
 * True when a signed-in student on the dashboard has just learned the server needs a new password; sign-in
 * and launch already go straight to the forced screen through [homeRouteFor].
 */
fun shouldOpenForcedChange(session: LibrarySession, route: String?): Boolean =
    session.isAuthenticated && session.mustChangePassword && route == Screen.Dashboard.route

@Composable
fun AppNavGraph(startDestination: String = Screen.Login.route) {

    val navController = rememberNavController()
    val sessionRepository = rememberLibraryRepository()
    val isAuthenticated = sessionRepository.session.isAuthenticated
    val mustChangePassword = sessionRepository.session.mustChangePassword

    // The session can end outside a screen's control (server code, 10-minute idle limit).
    // Send the user back to sign-in; the login screen shows the reason.
    LaunchedEffect(isAuthenticated) {
        if (shouldReturnToSignIn(isAuthenticated, navController.currentDestination?.route)) {
            navController.navigate(Screen.Login.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // A 403 PASSWORD_CHANGE_REQUIRED can arrive on the dashboard (offline start, or the library set a temporary password meanwhile).
    LaunchedEffect(isAuthenticated, mustChangePassword) {
        if (shouldOpenForcedChange(sessionRepository.session, navController.currentDestination?.route)) {
            navController.navigate(Screen.ChangePassword.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {

        composable(Screen.Login.route) {
            LoginScreen(navController)
        }

        composable(Screen.ActivateAccount.route) {
            ActivateAccountScreen(navController)
        }

        composable(Screen.ForgotPassword.route) {
            ForgotPasswordScreen(navController = navController)
        }

        composable(Screen.ChangePassword.route) {
            ChangePasswordScreen(navController)
        }

        composable(
            route = Screen.Dashboard.route,
            arguments = listOf(
                navArgument("userType") {
                    type = NavType.StringType
                    defaultValue = UserType.STUDENT.name
                }
            )
        ) { backStackEntry ->
            val userTypeName = backStackEntry.arguments?.getString("userType") ?: UserType.STUDENT.name
            val userType = UserType.entries.find { it.name == userTypeName } ?: UserType.STUDENT
            val repository = rememberLibraryRepository()
            DashboardScreen(
                userType = userType,
                onLogout = {
                    repository.logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onChangePassword = { navController.navigate(Screen.ChangePassword.route) }
            )
            // Lets the user confirm a librarian's QR scan from the phone, like the web portal prompt.
            AttendanceConfirmationPrompt(
                accountKey = repository.session.accountId,
                onConfirmed = { repository.loadAttendancePass() },
            )
        }

    }

}
