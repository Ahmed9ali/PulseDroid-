package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MainActivitySmokeTest {
  @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun launchesAndNavigatesAllTabsIncludingRecorderAndAccountFlow() {
    composeRule.waitForIdle()
    composeRule.onNodeWithText("PulseDroid").assertIsDisplayed()
    composeRule.onNodeWithText("Home").assertIsDisplayed()
    composeRule.onNodeWithTag("appbar_accessibility_button").assertIsDisplayed()
    composeRule.onNodeWithTag("account_summary_card").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("simulate_expiry_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("purchase_premium_button").performScrollTo().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("account_summary_card").assertDoesNotExist()
    composeRule.onNodeWithTag("tool_card_add_macro").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("tool_card_geo_fences").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("tool_card_notification_bar").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("tool_card_shared_scenes").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("tool_card_logs").performScrollTo().assertIsDisplayed()

    composeRule.onNodeWithTag("tool_card_action_recorder").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("record_toggle_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("recorder_capture_pad").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("record_toggle_button").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("replay_recording_button").assertIsEnabled()
    composeRule.onNodeWithTag("recorder_back_button").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("nav_macro_library").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("macros_search_button").assertIsDisplayed()
    composeRule.onNodeWithTag("macros_filter_button").assertIsDisplayed()
    composeRule.onNodeWithTag("macros_more_button").assertIsDisplayed()
    composeRule.onNodeWithTag("macros_sliding_filters").assertIsDisplayed()
    composeRule.onNodeWithTag("macros_empty_state").assertIsDisplayed()
    composeRule.onNodeWithTag("macro_library_fab").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("macro_editor_bottom_nav").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_nav_load").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_nav_variable").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_nav_create").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("nav_templates").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("templates_list_dropdown").assertIsDisplayed()
    composeRule.onNodeWithTag("templates_search_button").assertIsDisplayed()
    composeRule.onNodeWithTag("templates_upload_button").assertIsDisplayed()
    composeRule.onNodeWithTag("templates_more_button").assertIsDisplayed()
    composeRule.onNodeWithTag("templates_sliding_tabs").assertIsDisplayed()
    composeRule.onNodeWithTag("template_tab_top_new").assertIsDisplayed()
    composeRule.onNodeWithTag("template_tab_top_rated").assertIsDisplayed()
    composeRule.onNodeWithTag("template_tab_latest").assertIsDisplayed()
    composeRule.onNodeWithTag("template_tab_top_user").assertIsDisplayed()

    composeRule.onNodeWithTag("nav_settings").performClick()
    composeRule.waitForIdle()
    composeRule
      .onNodeWithTag("settings_account_item", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
    composeRule
      .onNodeWithTag("settings_appearance_item", useUnmergedTree = true)
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    composeRule.waitForIdle()
    composeRule
      .onNodeWithTag("theme_mode_group", useUnmergedTree = true)
      .assertIsDisplayed()
    composeRule.onNodeWithContentDescription("Close Appearance").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("nav_macros").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("tool_card_action_block").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("toolbar_gesture_studio").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("gesture_canvas").assertIsDisplayed()
  }
}
