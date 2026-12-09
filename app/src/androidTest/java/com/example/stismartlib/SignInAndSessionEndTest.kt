package com.example.stismartlib

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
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
}
