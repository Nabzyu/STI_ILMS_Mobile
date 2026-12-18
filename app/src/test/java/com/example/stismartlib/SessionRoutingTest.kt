package com.example.stismartlib

import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.data.models.UserType
import com.example.stismartlib.navigation.Screen
import com.example.stismartlib.navigation.homeRouteFor
import com.example.stismartlib.navigation.shouldOpenForcedChange
import com.example.stismartlib.navigation.shouldReturnToSignIn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRoutingTest {
    @Test
    fun signedOutOnAnAccountScreenReturnsToSignIn() {
        assertTrue(shouldReturnToSignIn(false, Screen.Dashboard.route))
    }

    @Test
    fun signedInStaysPut() {
        assertFalse(shouldReturnToSignIn(true, Screen.Dashboard.route))
    }

    @Test
    fun signedOutOnAPreSignInScreenStaysPut() {
        listOf(Screen.Login.route, Screen.ActivateAccount.route, Screen.ForgotPassword.route)
            .forEach { assertFalse(it, shouldReturnToSignIn(false, it)) }
    }

    @Test
    fun noDestinationYetMeansNoRedirect() {
        assertFalse(shouldReturnToSignIn(false, null))
    }

    @Test
    fun homeRouteForAnOrdinarySessionIsTheDashboard() {
        assertEquals("dashboard/STUDENT", homeRouteFor(LibrarySession(userType = UserType.STUDENT, isAuthenticated = true)))
        assertEquals("dashboard/FACULTY", homeRouteFor(LibrarySession(userType = UserType.FACULTY, isAuthenticated = true)))
    }

    @Test
    fun homeRouteForATemporaryPasswordIsTheChangeScreen() {
        listOf(UserType.STUDENT, UserType.FACULTY).forEach { role ->
            val session = LibrarySession(userType = role, isAuthenticated = true, mustChangePassword = true)
            assertEquals(Screen.ChangePassword.route, homeRouteFor(session))
        }
    }

    @Test
    fun endingTheSessionOnTheChangeScreenReturnsToSignIn() {
        assertTrue(shouldReturnToSignIn(false, Screen.ChangePassword.route))
    }

    @Test
    fun aDashboardSessionThatMustChangeOpensTheForcedScreen() {
        val session = LibrarySession(isAuthenticated = true, mustChangePassword = true)
        assertTrue(shouldOpenForcedChange(session, Screen.Dashboard.route))
    }

    @Test
    fun noForcedRedirectElsewhereOrWithoutTheFlag() {
        val forced = LibrarySession(isAuthenticated = true, mustChangePassword = true)
        assertFalse(shouldOpenForcedChange(forced, Screen.ChangePassword.route))
        assertFalse(shouldOpenForcedChange(forced, Screen.Login.route))
        assertFalse(shouldOpenForcedChange(forced, null))
        assertFalse(shouldOpenForcedChange(LibrarySession(isAuthenticated = true), Screen.Dashboard.route))
        assertFalse(shouldOpenForcedChange(LibrarySession(mustChangePassword = true), Screen.Dashboard.route))
    }
}
