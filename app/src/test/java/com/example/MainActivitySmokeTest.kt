package com.example

import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.engine.SecretVault
import javax.crypto.KeyGenerator
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp-xhdpi")
class MainActivitySmokeTest {
  @get:Rule val composeRule = createAndroidComposeRule<MainActivity>()

  @Before
  fun setUpVault() {
    val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    SecretVault.overrideCipherForTesting(SecretVault.createKeyCipher(key))
  }

  @After
  fun tearDownVault() {
    SecretVault.overrideCipherForTesting(null)
  }

  @Test
  fun launchesAndNavigatesAllTabsIncludingRecorderAndAccountFlow() {
    composeRule.waitForIdle()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule
        .onAllNodes(hasTestTag("onboarding_screen"))
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    composeRule.onNodeWithTag("onboarding_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("onboarding_next_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("onboarding_skip_button").assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule
        .onAllNodes(hasTestTag("onboarding_subscribe_button"))
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    composeRule.onNodeWithTag("onboarding_subscribe_button").assertIsDisplayed()
    composeRule.onNodeWithTag("onboarding_plan_MONTHLY").performScrollTo().performClick()
    composeRule.onNodeWithTag("onboarding_plan_LIFETIME").performScrollTo().performClick()
    composeRule.onNodeWithTag("onboarding_continue_free_button").assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule
        .onAllNodes(hasTestTag("account_summary_card"))
        .fetchSemanticsNodes()
        .isNotEmpty()
    }
    composeRule.onNodeWithText("PulseDroid").assertIsDisplayed()
    composeRule.onNodeWithText("Home").assertIsDisplayed()
    composeRule.onNodeWithTag("appbar_accessibility_button").assertIsDisplayed()
    composeRule.onNodeWithTag("account_summary_card").assertIsDisplayed().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("pro_subscription_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("plan_card_MONTHLY").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("plan_card_LIFETIME").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("purchase_premium_button").assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      composeRule
        .onAllNodes(hasTestTag("account_summary_card"))
        .fetchSemanticsNodes()
        .isEmpty()
    }
    composeRule.onNodeWithTag("account_summary_card").assertDoesNotExist()
    composeRule.onNodeWithTag("home_add_macro_card").assertIsDisplayed()
    composeRule.onNodeWithTag("home_my_data_card").assertIsDisplayed()
    composeRule.onNodeWithTag("home_my_scripts_card").assertIsDisplayed()
    composeRule.onNodeWithTag("tool_card_geo_fences").assertDoesNotExist()

    composeRule.onNodeWithTag("home_my_data_card").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("my_data_back_button").assertIsDisplayed()
    composeRule.onNodeWithTag("my_data_generate_button").assertIsDisplayed()
    composeRule.onNodeWithTag("my_data_empty_state").assertIsDisplayed()
    composeRule.onNodeWithTag("my_data_upload_fab").assertIsDisplayed()
    composeRule.onNodeWithTag("my_data_generate_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("default_data_generate_button").assertDoesNotExist()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      runCatching {
        composeRule
          .onNodeWithTag("default_data_list")
          .performScrollToNode(hasText("Date of Birth"))
        true
      }.getOrDefault(false)
    }
    composeRule.onNodeWithText("Date of Birth").assertIsDisplayed()
    composeRule
      .onNodeWithTag("default_data_list")
      .performScrollToNode(hasText("Email"))
    composeRule.onNodeWithText("Email").assertIsDisplayed()
    composeRule
      .onNodeWithTag("default_data_list")
      .performScrollToNode(hasText("OTP Code"))
    composeRule.onNodeWithText("OTP Code").assertIsDisplayed()
    composeRule.onNodeWithTag("default_data_back_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("my_data_back_button").performClick()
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
    composeRule.onNodeWithTag("editor_back_button").assertIsDisplayed()
    composeRule.onNodeWithTag("macro_name_input").assertIsDisplayed()
    composeRule.onNodeWithTag("macro_desc_input").assertDoesNotExist()
    composeRule.onNodeWithTag("editor_description_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("macro_desc_input").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_search_button").assertIsDisplayed().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("macro_desc_input").assertDoesNotExist()
    composeRule.onNodeWithTag("editor_search_input").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_quick_blocks_row").assertDoesNotExist()
    composeRule.onNodeWithTag("editor_search_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("trigger_section_card").assertIsDisplayed()
    composeRule.onNodeWithTag("constraint_section_card").assertIsDisplayed()
    composeRule.onNodeWithTag("action_section_card").assertIsDisplayed()
    composeRule.onNodeWithText("Add").assertDoesNotExist()
    composeRule.onNodeWithTag("add_trigger_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("picker_back_button").assertIsDisplayed()
    composeRule.onNodeWithTag("trigger_option_TIME_INTERVAL").assertIsDisplayed()
    composeRule.onNodeWithTag("trigger_option_MANUAL_QUICK").assertIsDisplayed()
    composeRule
      .onNodeWithTag("picker_list")
      .performScrollToNode(hasTestTag("trigger_option_BATTERY_LEVEL"))
    composeRule.onNodeWithTag("trigger_option_BATTERY_LEVEL").assertIsDisplayed()
    composeRule
      .onNodeWithTag("picker_list")
      .performScrollToNode(hasTestTag("trigger_option_MANUAL_QUICK"))
    composeRule.onNodeWithTag("trigger_option_MANUAL_QUICK").performClick()
    composeRule.waitForIdle()
    composeRule.onNode(hasText("Add Trigger") and hasClickAction()).performClick()
    composeRule.waitForIdle()
    composeRule
      .onNodeWithTag("trigger_section_card")
      .assert(hasAnyDescendant(hasText("Manual / Quick Run")))
    composeRule.onNodeWithContentDescription("Remove block").assertDoesNotExist()
    composeRule.onNodeWithContentDescription("Remove action").assertDoesNotExist()
    composeRule.onNodeWithText("Manual / Quick Run").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("subordinate_options_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("block_dialog_delete").assertIsDisplayed()
    composeRule.onNodeWithTag("block_dialog_cut").assertIsDisplayed()
    composeRule.onNodeWithTag("block_dialog_copy").assertIsDisplayed()
    composeRule.onNodeWithTag("block_dialog_disable").assertIsDisplayed()
    composeRule.onNodeWithTag("block_dialog_help").assertIsDisplayed()
    composeRule.onNodeWithTag("block_dialog_disable").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("Disabled • On-Demand").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_more_button").assertIsDisplayed()
    composeRule.onNodeWithTag("macro_editor_bottom_nav").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_nav_load").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_nav_variable").assertIsDisplayed()
    composeRule.onNodeWithTag("editor_nav_create").assertIsDisplayed().performClick()
    composeRule.waitUntil(timeoutMillis = 5_000) {
      runCatching {
        composeRule.onNodeWithTag("nav_templates").assertIsDisplayed()
        true
      }.getOrDefault(false)
    }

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
    composeRule.onNodeWithTag("home_my_scripts_card").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithText("My Scripts").assertIsDisplayed()
    composeRule.onNodeWithTag("scripts_back_button").performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("home_add_macro_card").assertIsDisplayed()
  }
}
