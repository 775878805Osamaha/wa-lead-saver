package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "ar-rYE-w411dp-h891dp")
class LocalLaunchTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun assertNoLogin() {
        ui.onNodeWithTag("login_screen").assertDoesNotExist()
        ui.onNodeWithTag("license_status_banner").assertDoesNotExist()
        ui.onNodeWithText("تسجيل الدخول").assertDoesNotExist()
    }

    @Test
    fun dashboardOpensAndCustomersAreAvailableAfterResume() {
        ui.onNodeWithTag("dashboard_pull_to_refresh").assertIsDisplayed()
        assertNoLogin()
        ui.onNodeWithTag("nav_tab_settings").performClick()
        ui.onNodeWithTag("setting_auto_save_switch").assertExists()
        ui.onNodeWithText("الحساب والترخيص").assertDoesNotExist()
        assertNoLogin()

        ui.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        ui.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        ui.onNodeWithTag("nav_tab_leads").performClick()
        ui.onNodeWithTag("fab_add_lead").assertIsDisplayed()
        assertNoLogin()
    }

    @Test
    fun createCustomerFromTheSignedOutActivity() {
        ui.onNodeWithTag("nav_tab_leads").performClick()
        ui.onNodeWithTag("fab_add_lead").assertIsDisplayed()
        // Advance dialog animations explicitly. SetText uses the actual fields
        // and their onValueChange handlers without requiring a software IME.
        ui.mainClock.autoAdvance = false
        try {
            ui.onNodeWithTag("fab_add_lead").performClick()
            ui.mainClock.advanceTimeBy(500)
            ui.onNodeWithTag("input_lead_phone").performTextReplacement("+12025550123")
            ui.mainClock.advanceTimeBy(300)
            ui.onNodeWithTag("input_lead_name").performTextReplacement("عميل تجريبي")
            ui.mainClock.advanceTimeBy(300)
            ui.onNodeWithTag("button_confirm_add_lead").performClick()
            ui.mainClock.advanceTimeBy(500)
        } finally {
            ui.mainClock.autoAdvance = true
        }
        ui.onNodeWithTag("input_lead_phone").assertDoesNotExist()
        ui.waitUntil(timeoutMillis = 10_000) {
            ui.onAllNodesWithText("عميل تجريبي").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("عميل تجريبي").assertIsDisplayed()
        assertNoLogin()
    }
}
