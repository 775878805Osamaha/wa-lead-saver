package com.example

import android.os.Looper
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsConfiguration
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.AnnotatedString
import androidx.core.view.allViews
import androidx.lifecycle.Lifecycle
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowDialog
import java.util.concurrent.TimeUnit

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

    // The dialog owns its own Android window. Robolectric may keep reporting
    // pending layout for that window, so target its live Compose controls directly.
    private fun dialogControl(tag: String): SemanticsConfiguration {
        val dialog = checkNotNull(ShadowDialog.getLatestDialog())
        check(dialog.isShowing)
        val root = checkNotNull(dialog.window).decorView.allViews
            .filterIsInstance<ViewRootForTest>().single()
        return root.semanticsOwner.getAllSemanticsNodes(mergingEnabled = true)
            .single { it.config.getOrNull(SemanticsProperties.TestTag) == tag }.config
    }

    private fun advanceDialog() {
        ui.mainClock.advanceTimeBy(350)
        shadowOf(Looper.getMainLooper()).idleFor(50, TimeUnit.MILLISECONDS)
    }

    @Test
    fun createCustomerFromTheSignedOutActivity() {
        ui.onNodeWithTag("nav_tab_leads").performClick()
        ui.onNodeWithTag("fab_add_lead").assertIsDisplayed().performClick()
        advanceDialog()
        for ((tag, value) in listOf(
            "input_lead_phone" to "+12025550123", "input_lead_name" to "عميل تجريبي"
        )) {
            ui.runOnUiThread {
                val setText = checkNotNull(dialogControl(tag)[SemanticsActions.SetText].action)
                check(setText(AnnotatedString(value)))
            }
            advanceDialog()
            ui.runOnUiThread {
                check(dialogControl(tag)[SemanticsProperties.EditableText].text == value)
            }
        }
        ui.runOnUiThread {
            val save = dialogControl("button_confirm_add_lead")[SemanticsActions.OnClick]
            check(checkNotNull(save.action).invoke())
        }
        advanceDialog()
        ui.onNodeWithTag("input_lead_phone").assertDoesNotExist()
        ui.waitUntil(timeoutMillis = 10_000) {
            ui.onAllNodesWithText("عميل تجريبي").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("عميل تجريبي").assertIsDisplayed()
        assertNoLogin()
    }
}
