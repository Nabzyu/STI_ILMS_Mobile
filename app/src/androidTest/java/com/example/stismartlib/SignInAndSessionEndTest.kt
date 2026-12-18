package com.example.stismartlib

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.stismartlib.data.models.LibrarySession
import com.example.stismartlib.ui.theme.ThemeMode
import com.example.stismartlib.ui.theme.ThemePrefs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

private fun clickLabel(label: String) = SemanticsMatcher("OnClick label is $label") {
    it.config.getOrNull(SemanticsActions.OnClick)?.label == label
}

@RunWith(AndroidJUnit4::class)
class SignInAndSessionEndTest {
    private val fake = FakeLibraryServer()
    private val composeRule = createEmptyComposeRule()

    // The fake wraps everything: its override exists before the app launches and is cleared last.
    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(fake).around(composeRule)

    private var scenario: ActivityScenario<MainActivity>? = null

    private val app get() = STIOrmocLibraryApp.instance

    private fun launchApp() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun closeApp() {
        scenario?.close()
    }

    private fun signIn() {
        composeRule.waitUntil(10_000) { composeRule.onAllNodes(hasText("WELCOME BACK")).fetchSemanticsNodes().isNotEmpty() }
        composeRule.onAllNodes(hasSetTextAction())[0].performTextInput("TEST0001")
        composeRule.onAllNodes(hasSetTextAction())[1].performTextInput("test-password")
        composeRule.onNode(hasText("Sign in") and hasClickAction()).performClick()
        composeRule.waitUntil(10_000) { composeRule.onAllNodes(clickLabel("Notifications")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun signInReachesDashboard() {
        launchApp()
        signIn()
        assertEquals("test-token", app.sessionStore.getToken())
        assertTrue(app.libraryRepository.session.isAuthenticated)
        assertEquals("TEST0001", app.libraryRepository.session.schoolId)
    }

    // CLN-06 guard: one Notifications button and no Messages button in the top bar (D-05, D-06).
    @Test
    fun topBarHasOneNotificationsAndNoMessages() {
        launchApp()
        signIn()
        // Click label only: the drawer's Notifications row also carries that content description, so it would count twice.
        val notifications = clickLabel("Notifications")
        val messages = clickLabel("Messages") or hasContentDescription("Messages") or hasText("Messages")
        assertEquals(1, composeRule.onAllNodes(notifications).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodes(messages).fetchSemanticsNodes().size)
    }

    @Test
    fun sessionEndReturnsToSignIn() {
        val themePrefs = ThemePrefs(app)
        try {
            themePrefs.set(ThemeMode.DARK)
            launchApp()
            signIn()
            // The drawer toggle is labelled from the resolved theme, so this reads the mode the controller started with.
            assertTrue(composeRule.onAllNodes(hasContentDescription("Switch to light mode"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
            assertEquals(0, composeRule.onAllNodes(hasContentDescription("Switch to dark mode"), useUnmergedTree = true).fetchSemanticsNodes().size)

            // The session can only end because the request carried the stored bearer token, so this also proves the auth interceptor ran.
            fake.expireSession.set(true)
            composeRule.onAllNodes(hasText("Books") and hasClickAction())[0].performClick()
            composeRule.waitUntil(15_000) {
                composeRule.onAllNodes(hasText("Your session has ended. Please sign in again.")).fetchSemanticsNodes().isNotEmpty()
            }
            assertTrue(composeRule.onAllNodes(hasText("Sign in") and hasClickAction()).fetchSemanticsNodes().isNotEmpty())
            assertNull(app.sessionStore.getToken())
            assertNull(app.sessionStore.getSession())
            assertEquals(LibrarySession(), app.libraryRepository.session)
            assertTrue("sign-in screen should still be drawn dark", meanLuminance() < 0.5f)
            assertEquals(ThemeMode.DARK, themePrefs.get())
        } finally {
            themePrefs.set(ThemeMode.SYSTEM)
        }
    }

    private fun meanLuminance(): Float {
        val bitmap = composeRule.onRoot().captureToImage().asAndroidBitmap()
        var sum = 0f
        var count = 0
        for (y in 0 until bitmap.height step 8) {
            for (x in 0 until bitmap.width step 8) {
                val pixel = bitmap.getPixel(x, y)
                sum += (android.graphics.Color.red(pixel) + android.graphics.Color.green(pixel) + android.graphics.Color.blue(pixel)) / (3f * 255f)
                count++
            }
        }
        return sum / count
    }
}
