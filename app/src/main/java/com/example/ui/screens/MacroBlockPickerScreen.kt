package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ActionType
import com.example.domain.model.ConstraintType
import com.example.domain.model.TriggerType
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PulseTopAppBar
import com.example.ui.components.resolveActionIcon
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.LocalPulseColors

enum class BlockPickerSection {
  TRIGGER,
  CONSTRAINT,
  ACTION,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MacroBlockPickerScreen(
  section: BlockPickerSection,
  initialQuery: String = "",
  onSelectTrigger: (TriggerType) -> Unit,
  onSelectConstraint: (ConstraintType) -> Unit,
  onSelectAction: (ActionType) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  val pulseColors = LocalPulseColors.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var query by rememberSaveable(section) { mutableStateOf(initialQuery) }

  val allowedTriggers = remember {
    listOf(TriggerType.TIME_INTERVAL, TriggerType.MANUAL_QUICK) +
      TriggerType.entries.filter {
        it != TriggerType.TIME_INTERVAL && it != TriggerType.MANUAL_QUICK
      }
  }

  val allowedActions = remember {
    listOf(
      // Clicks & UI Interaction
      ActionType.SCREEN_TAP,
      ActionType.LONG_PRESS,
      ActionType.CONTEXT_CLICK,
      ActionType.CLICK_NODE_BY_TEXT,
      ActionType.IF_EXISTS_CLICK,
      // Text & Key Input
      ActionType.INPUT_TEXT,
      ActionType.WAIT_FOR_OTP,
      ActionType.SELECT_ALL,
      ActionType.CLEAR_FIELD,
      ActionType.DISMISS_KEYBOARD,
      ActionType.PRESS_ENTER,
      ActionType.PRESS_KEY,
      // Clipboard
      ActionType.COPY_TEXT,
      ActionType.CUT_TEXT,
      ActionType.PASTE_TEXT,
      ActionType.CLEAR_SELECTION,
      ActionType.SET_CLIPBOARD,
      ActionType.GET_CLIPBOARD,
      // Gestures & Scroll
      ActionType.SCREEN_SWIPE,
      ActionType.SCROLL,
      ActionType.SCROLL_UNTIL_FOUND,
      ActionType.GESTURE_SEQUENCE,
      ActionType.PINCH_ZOOM,
      ActionType.TWO_FINGER_ROTATE,
      // Control Flow & Waits
      ActionType.IF_CONDITION,
      ActionType.LOOP_REPEAT,
      ActionType.RUN_MACRO,
      ActionType.STOP_MACRO,
      ActionType.WAIT_DELAY,
      ActionType.WAIT_FOR_ELEMENT,
      ActionType.WAIT_ELEMENT_GONE,
      ActionType.PAUSE_FOR_USER,
      ActionType.WAIT_FOR_NETWORK,
      // Data & Variables
      ActionType.READ_AND_FILL_MY_DATA,
      ActionType.READ_SCREEN_TEXT,
      ActionType.SCREEN_TEXT_OCR,
      ActionType.SET_VARIABLE,
      // Apps & Navigation
      ActionType.LAUNCH_APP,
      ActionType.FORCE_STOP_APP,
      ActionType.OPEN_URL_INTENT,
      ActionType.CLEAR_APP_DATA,
      ActionType.SHARE_OR_SEND,
      ActionType.GLOBAL_BACK,
      ActionType.GLOBAL_HOME,
      ActionType.GLOBAL_RECENTS,
      ActionType.GLOBAL_NOTIFICATIONS,
      ActionType.OPEN_QUICK_SETTINGS,
      ActionType.GLOBAL_LOCK_SCREEN,
      ActionType.GLOBAL_SPLIT_SCREEN,
      // System & Device Control
      ActionType.DEVICE_TOGGLE,
      ActionType.AIRPLANE_MODE,
      ActionType.MEDIA_CONTROL,
      ActionType.SET_RINGER_MODE,
      ActionType.KEEP_SCREEN_ON,
      ActionType.SET_BRIGHTNESS,
      ActionType.SET_VOLUME,
      ActionType.SET_AUTO_ROTATE,
      ActionType.SET_DND_MODE,
      ActionType.TOGGLE_FLASHLIGHT,
      // Alerts, Network, Files & Code
      ActionType.SHOW_NOTIFICATION,
      ActionType.HAPTIC_VIBRATE,
      ActionType.HTTP_WEBHOOK,
      ActionType.HTTP_REQUEST,
      ActionType.FILE_OPERATION,
      ActionType.RUN_CUSTOM_SCRIPT,
    )
  }

  val screenTitle =
    when (section) {
      BlockPickerSection.TRIGGER -> "Add Trigger"
      BlockPickerSection.CONSTRAINT -> "Add Constraint"
      BlockPickerSection.ACTION -> "Add Action"
    }

  val sectionSubtitle =
    when (section) {
      BlockPickerSection.TRIGGER -> "Choose what triggers this macro to run"
      BlockPickerSection.CONSTRAINT -> "Add optional rules that must pass before running"
      BlockPickerSection.ACTION -> "Choose an action to add to this macro"
    }

  val accentColor: Color
  val containerColor: Color
  val sectionIcon: ImageVector
  when (section) {
    BlockPickerSection.TRIGGER -> {
      accentColor = pulseColors.triggerAccent
      containerColor = pulseColors.triggerContainer
      sectionIcon = Icons.Filled.Bolt
    }
    BlockPickerSection.CONSTRAINT -> {
      accentColor = pulseColors.constraintAccent
      containerColor = pulseColors.constraintContainer
      sectionIcon = Icons.Filled.Shield
    }
    BlockPickerSection.ACTION -> {
      accentColor = pulseColors.actionAccent
      containerColor = pulseColors.actionContainer
      sectionIcon = Icons.Filled.PlayArrow
    }
  }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = screenTitle,
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("picker_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        placeholder = { Text("Search ${screenTitle.removePrefix("Add ").lowercase()}s...") },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Filled.Close, contentDescription = "Clear search")
            }
          }
        },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("picker_search_input"),
      )

      HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
      )

      LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("picker_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        item(key = "picker_subtitle") {
          Text(
            text = sectionSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp),
          )
        }

        when (section) {
          BlockPickerSection.TRIGGER -> {
            val q = query.trim()
            val matchingTriggers =
              if (q.isBlank()) allowedTriggers
              else
                allowedTriggers.filter {
                  it.title.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true) ||
                    it.category.contains(q, ignoreCase = true)
                }
            items(items = matchingTriggers, key = { it.name }) { type ->
              PickerOptionCard(
                title = "${type.category} • ${type.title}",
                subtitle = type.subtitle,
                icon = sectionIcon,
                accentColor = accentColor,
                containerColor = containerColor,
                onClick = {
                  haptics.click()
                  onSelectTrigger(type)
                },
                modifier = Modifier.testTag("trigger_option_${type.name}"),
              )
            }
          }

          BlockPickerSection.CONSTRAINT -> {
            val q = query.trim()
            val matchingConstraints =
              if (q.isBlank()) ConstraintType.entries
              else
                ConstraintType.entries.filter {
                  it.title.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true)
                }
            items(items = matchingConstraints, key = { it.name }) { type ->
              PickerOptionCard(
                title = type.title,
                subtitle = type.subtitle,
                icon = sectionIcon,
                accentColor = accentColor,
                containerColor = containerColor,
                onClick = {
                  haptics.click()
                  onSelectConstraint(type)
                },
                modifier = Modifier.testTag("constraint_option_${type.name}"),
              )
            }
          }

          BlockPickerSection.ACTION -> {
            val q = query.trim()
            val matchingActions =
              if (q.isBlank()) allowedActions
              else
                allowedActions.filter {
                  it.title.contains(q, ignoreCase = true) ||
                    it.subtitle.contains(q, ignoreCase = true) ||
                    it.category.contains(q, ignoreCase = true)
                }
            items(items = matchingActions, key = { it.name }) { type ->
              PickerOptionCard(
                title = type.title,
                subtitle = "${type.category} • ${type.subtitle}",
                icon = resolveActionIcon(type),
                accentColor = accentColor,
                containerColor = containerColor,
                onClick = {
                  haptics.click()
                  onSelectAction(type)
                },
                modifier = Modifier.testTag("action_option_${type.name}"),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PickerOptionCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  containerColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  PhysicsPressableCard(
    onClick = onClick,
    modifier = modifier,
    contentPadding = PaddingValues(16.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(15.dp),
        color = containerColor,
        modifier = Modifier.size(40.dp),
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.padding(9.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
