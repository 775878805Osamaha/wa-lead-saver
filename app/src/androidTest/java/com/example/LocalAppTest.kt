package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import org.junit.Rule
import org.junit.Test

class LocalAppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @Test fun openAndSaveWithoutAccount() {
        ui.onNodeWithTag("dashboard_pull_to_refresh").assertIsDisplayed()
        ui.onNodeWithTag("login_screen").assertDoesNotExist()
        ui.onNodeWithTag("nav_tab_settings").performClick()
        ui.onNodeWithTag("setting_auto_save_switch").assertExists()
        ui.onNodeWithText("تسجيل الدخول").assertDoesNotExist()
        ui.onNodeWithTag("nav_tab_leads").performClick()
        ui.onNodeWithTag("fab_add_lead").performClick()
        val name = "عميل اختبار"
        ui.onNodeWithTag("input_lead_phone").performTextReplacement("+12025550123")
        ui.onNodeWithTag("input_lead_name").performTextReplacement(name)
        ui.onNodeWithTag("button_confirm_add_lead").performClick()
        ui.onNodeWithTag("input_lead_phone").assertDoesNotExist()
        ui.waitUntil(10_000L) { ui.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(name).assertIsDisplayed()
        ui.activityRule.scenario.recreate()
        ui.onNodeWithTag("nav_tab_leads").performClick()
        ui.waitUntil(10_000L) { ui.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText(name).assertIsDisplayed()
        ui.onNodeWithTag("login_screen").assertDoesNotExist()
        ui.onNodeWithTag("license_status_banner").assertDoesNotExist()
    }
}
