package com.example.stismartlib

import com.example.stismartlib.navigation.Screen
import com.example.stismartlib.navigation.shouldReturnToSignIn
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRoutingTest {
    @Test
    fun signedOutOnAnAccountScreenReturnsToSignIn() {
        assertTrue(shouldReturnToSignIn(false, Screen.Dashboard.route))
        assertTrue(shouldReturnToSignIn(false, Screen.StaffHome.route))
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
}
