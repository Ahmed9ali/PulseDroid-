package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.ActionType
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import com.example.ui.components.AccountAndPremiumSheet
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.haptics.rememberHapticEngine
import com.example.ui.screens.ActionRecorderScreen
import com.example.ui.screens.GesturePickerScreen
import com.example.ui.screens.GestureStudioMode
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.MacroEditorScreen
import com.example.ui.screens.MacrosScreen
import com.example.ui.screens.ScriptsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PulseMacroTheme
import com.example.ui.viewmodel.PulseMacroViewModel
import java.util.UUID
import kotlinx.serialization.Serializable

sealed interface PulseRoute {
  @Serializable data object Macros : PulseRoute

  @Serializable data object Recorder : PulseRoute

  @Serializable data object Scripts : PulseRoute

  @Serializable data object Logs : PulseRoute

  @Serializable data object Settings : PulseRoute

  @Serializable data class MacroEditor(val macroId: Long = -1L) : PulseRoute

  @Serializable
  data class GestureStudio(val returnToEditor: Boolean = false, val mode: String = "TAP") :
    PulseRoute
}

private data class TopTab(
  val route: PulseRoute,
  val label: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val TOP_TABS =
  listOf(
    TopTab(PulseRoute.Macros, "Macros", Icons.Filled.Bolt, Icons.Outlined.Bolt, "nav_macros"),
    TopTab(
      PulseRoute.Recorder,
      "Record",
      Icons.Filled.FiberManualRecord,
      Icons.Outlined.FiberManualRecord,
      "nav_recorder",
    ),
    TopTab(PulseRoute.Scripts, "Scripts", Icons.Filled.Code, Icons.Outlined.Code, "nav_scripts"),
    TopTab(PulseRoute.Logs, "Logs", Icons.Filled.History, Icons.Outlined.History, "nav_logs"),
    TopTab(
      PulseRoute.Settings,
      "Engine",
      Icons.Filled.Settings,
      Icons.Outlined.Settings,
      "nav_settings",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { PulseMacroRoot() }
  }
}

@Composable
fun PulseMacroRoot(viewModel: PulseMacroViewModel = viewModel()) {
  val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
  val haptics = rememberHapticEngine(enabled = prefs.hapticsEnabled)

  val allMacros by viewModel.allMacros.collectAsStateWithLifecycle()
  val filteredMacros by viewModel.filteredMacros.collectAsStateWithLifecycle()
  val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val scripts by viewModel.scripts.collectAsStateWithLifecycle()
  val logs by viewModel.executionLogs.collectAsStateWithLifecycle()
  val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
  val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
  val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
  val runningMacro by viewModel.runningMacro.collectAsStateWithLifecycle()
  val scriptConsole by viewModel.scriptConsole.collectAsStateWithLifecycle()
  val isRecordingActions by viewModel.isRecordingActions.collectAsStateWithLifecycle()
  val recordedSteps by viewModel.recordedSteps.collectAsStateWithLifecycle()
  val isReplayingRecording by viewModel.isReplayingRecording.collectAsStateWithLifecycle()
  val playbackCursor by viewModel.playbackCursor.collectAsStateWithLifecycle()
  val recorderSandboxText by viewModel.recorderSandboxText.collectAsStateWithLifecycle()
  val accountProfile by viewModel.accountProfile.collectAsStateWithLifecycle()
  val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()
  val showAccountSheet by viewModel.showAccountSheet.collectAsStateWithLifecycle()
  val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val snackbarHostState = remember { SnackbarHostState() }

  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      viewModel.refreshDiagnostics()
    }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDiagnostics()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(snackbarMsg) {
    snackbarMsg?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.consumeSnackbar()
    }
  }

  PulseMacroTheme(themeMode = prefs.themeMode, dynamicColor = prefs.dynamicColor) {
    CompositionLocalProvider(LocalHapticEngine provides haptics) {
      val navController = rememberNavController()
      val navBackStackEntry by navController.currentBackStackEntryAsState()
      val currentDestination = navBackStackEntry?.destination
      var pickedCoordinates by remember { mutableStateOf<Map<String, String>?>(null) }

      val isTopTab =
        currentDestination?.let { dest ->
          dest.hasRoute<PulseRoute.Macros>() ||
            dest.hasRoute<PulseRoute.Recorder>() ||
            dest.hasRoute<PulseRoute.Scripts>() ||
            dest.hasRoute<PulseRoute.Logs>() ||
            dest.hasRoute<PulseRoute.Settings>()
        } ?: true

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
          snackbarHost = {
            SnackbarHost(
              hostState = snackbarHostState,
              modifier =
                Modifier.padding(
                  bottom =
                    if (
                      currentDestination?.hasRoute<PulseRoute.Macros>() == true ||
                        currentDestination?.hasRoute<PulseRoute.Scripts>() == true
                    )
                      84.dp
                    else 0.dp
                ),
            )
          },
          bottomBar = {
            if (isTopTab && !useRail) {
              NavigationBar {
                TOP_TABS.forEach { tab ->
                  val selected = currentDestination?.hasRoute(tab.route::class) == true
                  NavigationBarItem(
                    selected = selected,
                    onClick = {
                      haptics.tick()
                      navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    },
                    icon = {
                      Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                      )
                    },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag(tab.testTag),
                  )
                }
              }
            }
          },
        ) { outerPadding ->
          Row(modifier = Modifier.fillMaxSize().padding(outerPadding)) {
            if (isTopTab && useRail) {
              NavigationRail {
                TOP_TABS.forEach { tab ->
                  val selected = currentDestination?.hasRoute(tab.route::class) == true
                  NavigationRailItem(
                    selected = selected,
                    onClick = {
                      haptics.tick()
                      navController.navigate(tab.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    },
                    icon = {
                      Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label,
                      )
                    },
                    label = { Text(tab.label) },
                    modifier = Modifier.testTag(tab.testTag),
                  )
                }
              }
            }

            NavHost(
              navController = navController,
              startDestination = PulseRoute.Macros,
              modifier = Modifier.weight(1f).fillMaxSize(),
              enterTransition = {
                slideIntoContainer(
                  AnimatedContentTransitionScope.SlideDirection.Start,
                  animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                ) + fadeIn()
              },
              exitTransition = { fadeOut() },
              popEnterTransition = { fadeIn() },
              popExitTransition = {
                slideOutOfContainer(
                  AnimatedContentTransitionScope.SlideDirection.End,
                  animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                ) + fadeOut()
              },
            ) {
              composable<PulseRoute.Macros> {
                MacrosScreen(
                  macros = filteredMacros,
                  allMacrosCount = allMacros.size,
                  enabledCount = allMacros.count { it.isEnabled },
                  selectedCategory = selectedCategory,
                  searchQuery = searchQuery,
                  isServiceRunning = isServiceRunning,
                  isAccessibilityConnected =
                    isAccessibilityConnected || diagnostics.isAccessibilityActive,
                  diagnostics = diagnostics,
                  runningMacro = runningMacro,
                  account = accountProfile,
                  nowMs = nowMs,
                  onOpenAccountSheet = viewModel::openAccountSheet,
                  onSelectCategory = viewModel::selectCategory,
                  onSearchQueryChange = viewModel::updateSearchQuery,
                  onToggleMacro = viewModel::toggleMacro,
                  onRunMacro = viewModel::runMacroNow,
                  onEditMacro = { id -> navController.navigate(PulseRoute.MacroEditor(id)) },
                  onCreateMacro = {
                    if (accountProfile.isTrialExpired(nowMs)) {
                      viewModel.openAccountSheet()
                    } else {
                      navController.navigate(PulseRoute.MacroEditor(-1L))
                    }
                  },
                  onDuplicateMacro = viewModel::duplicateMacro,
                  onDeleteMacro = viewModel::deleteMacro,
                  onToggleEngineService = viewModel::setBackgroundEngineEnabled,
                  onOpenAccessibilitySettings = {
                    runCatching {
                      context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                      )
                    }
                  },
                  onOpenRecorderTab = {
                    navController.navigate(PulseRoute.Recorder) {
                      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                  onOpenGestureStudio = {
                    navController.navigate(PulseRoute.GestureStudio(returnToEditor = false))
                  },
                  onOpenScriptsTab = {
                    navController.navigate(PulseRoute.Scripts) {
                      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  },
                )
              }

              composable<PulseRoute.Recorder> {
                ActionRecorderScreen(
                  isRecording = isRecordingActions,
                  isReplaying = isReplayingRecording,
                  recordedSteps = recordedSteps,
                  playbackCursor = playbackCursor,
                  sandboxText = recorderSandboxText,
                  isAccessibilityConnected =
                    isAccessibilityConnected || diagnostics.isAccessibilityActive,
                  onStartRecording = { viewModel.startActionRecording() },
                  onStopRecording = viewModel::stopActionRecording,
                  onClearRecording = viewModel::clearRecordedSteps,
                  onRemoveStep = viewModel::removeRecordedStep,
                  onReplay = viewModel::replayRecordedActions,
                  onStopReplay = viewModel::stopRecordingReplay,
                  onSaveAsMacro = { name ->
                    viewModel.saveRecordingAsMacro(name) {
                      navController.navigate(PulseRoute.Macros) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    }
                  },
                  onSandboxTextChange = viewModel::updateRecorderSandboxText,
                  onRecordInAppStep = viewModel::recordInAppStep,
                  onOpenAccessibilitySettings = {
                    runCatching {
                      context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                      )
                    }
                  },
                )
              }

              composable<PulseRoute.Scripts> {
                ScriptsScreen(
                  scripts = scripts,
                  consoleState = scriptConsole,
                  onRunScript = viewModel::runScriptNow,
                  onSaveScript = { script -> viewModel.saveScript(script) },
                  onDeleteScript = viewModel::deleteScript,
                )
              }

              composable<PulseRoute.Logs> {
                LogsScreen(logs = logs, onClearLogs = viewModel::clearLogs)
              }

              composable<PulseRoute.Settings> {
                SettingsScreen(
                  preferences = prefs,
                  account = accountProfile,
                  nowMs = nowMs,
                  diagnostics = diagnostics,
                  isServiceRunning = isServiceRunning,
                  isAccessibilityConnected = isAccessibilityConnected,
                  onOpenAccountSheet = viewModel::openAccountSheet,
                  onToggleBackgroundEngine = viewModel::setBackgroundEngineEnabled,
                  onSetThemeMode = viewModel::setThemeMode,
                  onSetDynamicColor = viewModel::setDynamicColor,
                  onSetHapticsEnabled = viewModel::setHapticsEnabled,
                  onSetShakeSensitivity = viewModel::setShakeSensitivity,
                  onRefreshDiagnostics = viewModel::refreshDiagnostics,
                )
              }

              composable<PulseRoute.MacroEditor> { entry ->
                val args = entry.toRoute<PulseRoute.MacroEditor>()
                var loadedMacro by remember(args.macroId) { mutableStateOf<Macro?>(null) }
                LaunchedEffect(args.macroId) {
                  loadedMacro = if (args.macroId > 0L) viewModel.getMacro(args.macroId) else null
                }
                MacroEditorScreen(
                  initialMacro = loadedMacro,
                  availableScripts = scripts,
                  pickedCoordinates = pickedCoordinates,
                  onClearPickedCoordinates = { pickedCoordinates = null },
                  onOpenGestureStudioForAction = { actionType ->
                    val modeName =
                      when (actionType) {
                        ActionType.SCREEN_SWIPE -> GestureStudioMode.SWIPE.name
                        ActionType.LONG_PRESS -> GestureStudioMode.LONG_PRESS.name
                        else -> GestureStudioMode.TAP.name
                      }
                    navController.navigate(
                      PulseRoute.GestureStudio(returnToEditor = true, mode = modeName)
                    )
                  },
                  onSaveMacro = { macro ->
                    viewModel.saveMacro(macro) { navController.popBackStack() }
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.GestureStudio> { entry ->
                val args = entry.toRoute<PulseRoute.GestureStudio>()
                val mode =
                  runCatching { GestureStudioMode.valueOf(args.mode) }
                    .getOrDefault(GestureStudioMode.TAP)
                GesturePickerScreen(
                  initialMode = mode,
                  showApplyToMacro = args.returnToEditor,
                  onTestTap = viewModel::testScreenTap,
                  onTestSwipe = viewModel::testScreenSwipe,
                  onApplyToMacro = { coords ->
                    if (args.returnToEditor) {
                      pickedCoordinates = coords
                      navController.popBackStack()
                    } else {
                      val gMode = coords["gestureMode"] ?: "TAP"
                      val action =
                        when (gMode) {
                          "SWIPE" -> {
                            val sx = coords["startX"] ?: "540"
                            val sy = coords["startY"] ?: "1500"
                            val ex = coords["endX"] ?: "540"
                            val ey = coords["endY"] ?: "600"
                            val dur = coords["durationMs"] ?: "320"
                            MacroAction(
                              id = UUID.randomUUID().toString(),
                              type = ActionType.SCREEN_SWIPE,
                              label = "Swipe ($sx,$sy) → ($ex,$ey)",
                              summary = "Duration: ${dur}ms",
                              params = coords,
                            )
                          }
                          "LONG_PRESS" -> {
                            val x = coords["x"] ?: "540"
                            val y = coords["y"] ?: "1100"
                            MacroAction(
                              id = UUID.randomUUID().toString(),
                              type = ActionType.LONG_PRESS,
                              label = "Long Press ($x, $y)",
                              summary = "Hold: ${coords["durationMs"]}ms",
                              params = coords,
                            )
                          }
                          else -> {
                            val x = coords["x"] ?: "540"
                            val y = coords["y"] ?: "1100"
                            MacroAction(
                              id = UUID.randomUUID().toString(),
                              type = ActionType.SCREEN_TAP,
                              label = "Tap ($x, $y)",
                              summary = "X: $x, Y: $y",
                              params = coords,
                            )
                          }
                        }
                      val quickMacro =
                        Macro(
                          name = "Quick ${action.label}",
                          description = "Created in Gesture & Tap Studio",
                          category = MacroCategory.UI_GESTURE,
                          triggers =
                            listOf(
                              MacroTrigger(
                                id = UUID.randomUUID().toString(),
                                type = TriggerType.MANUAL_QUICK,
                                label = "Manual / Quick Run",
                                summary = "On-Demand",
                              )
                            ),
                          actions = listOf(action),
                        )
                      viewModel.saveMacro(quickMacro) { navController.popBackStack() }
                    }
                  },
                  onBack = { navController.popBackStack() },
                )
              }
            }
          }
        }

        if (showAccountSheet) {
          AccountAndPremiumSheet(
            account = accountProfile,
            nowMs = nowMs,
            onCreateOrUpdateAccount = viewModel::createOrUpdateAccount,
            onPurchasePremium = viewModel::purchasePremium,
            onSimulateTrialExpired = viewModel::simulateTrialExpired,
            onResetTrial = viewModel::resetTwoDayTrial,
            onSignOut = viewModel::signOutAccount,
            onDismiss = viewModel::dismissAccountSheet,
          )
        }
      }
    }
  }
}
