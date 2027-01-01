package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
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
        ui.onNodeWithTag("fab_add_lead").performClick()
        ui.onNodeWithTag("input_lead_phone").performTextInput("+12025550123")
        ui.onNodeWithTag("input_lead_name").performTextInput("عميل تجريبي")
        ui.onNodeWithTag("button_confirm_add_lead").performClick()
        ui.onNodeWithTag("input_lead_phone").assertDoesNotExist()
        ui.waitUntil(timeoutMillis = 10_000) {
            ui.onAllNodesWithText("عميل تجريبي").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("عميل تجريبي").assertIsDisplayed()
        assertNoLogin()
    }
}
