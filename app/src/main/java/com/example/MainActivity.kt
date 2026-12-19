package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.Alignment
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
import com.example.data.preferences.DashboardTool
import com.example.domain.model.ActionType
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import com.example.ui.components.AccountAndPremiumSheet
import com.example.ui.components.AccountStatusCard
import com.example.ui.components.ActionBlockSheet
import com.example.ui.components.CellTowersSheet
import com.example.ui.components.GeoFencesSheet
import com.example.ui.components.GlobalVariablesSheet
import com.example.ui.components.ImportExportSheet
import com.example.ui.components.NotificationBarSheet
import com.example.ui.components.PluginsSheet
import com.example.ui.components.RemoteControlSheet
import com.example.ui.components.SharedScenesSheet
import com.example.ui.components.StopWatchesSheet
import com.example.ui.components.WidgetsSheet
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.haptics.rememberHapticEngine
import com.example.ui.screens.ActionRecorderScreen
import com.example.ui.screens.DefaultDataScreen
import com.example.ui.screens.GesturePickerScreen
import com.example.ui.screens.GestureStudioMode
import com.example.ui.screens.GroupEntriesDetailScreen
import com.example.ui.screens.DataTableDetailScreen
import com.example.ui.screens.GroupWorkspaceScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.MacroEditorScreen
import com.example.ui.screens.MacroLibraryScreen
import com.example.ui.screens.MacrosScreen
import com.example.ui.screens.MyDataScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SchedulesScreen
import com.example.ui.screens.ScriptsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StepEditorScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.PulseMacroTheme
import com.example.ui.viewmodel.PulseMacroViewModel
import java.util.UUID
import kotlinx.serialization.Serializable

sealed interface PulseRoute {
  @Serializable data object Macros : PulseRoute

  @Serializable data object MacroLibrary : PulseRoute

  @Serializable data class Recorder(val returnToEditor: Boolean = false) : PulseRoute

  @Serializable data object Scripts : PulseRoute

  @Serializable data object MyData : PulseRoute

  @Serializable data class DefaultDataDetail(val profileId: String) : PulseRoute

  @Serializable data class DataTableDetail(val tableId: String) : PulseRoute

  @Serializable data class StepEditor(val openRepeat: Boolean = false) : PulseRoute

  @Serializable data object Schedules : PulseRoute

  @Serializable data class GroupWorkspaceDetail(val workspaceId: String) : PulseRoute

  @Serializable
  data class GroupEntriesDetail(val workspaceId: String, val groupId: String) : PulseRoute

  @Serializable data object Logs : PulseRoute

  @Serializable data object Templates : PulseRoute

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
    TopTab(PulseRoute.Macros, "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_macros"),
    TopTab(
      PulseRoute.MacroLibrary,
      "Macros",
      Icons.Filled.Bolt,
      Icons.Outlined.Bolt,
      "nav_macro_library",
    ),
    TopTab(
      PulseRoute.Templates,
      "Templates",
      Icons.Filled.Style,
      Icons.Outlined.Style,
      "nav_templates",
    ),
    TopTab(
      PulseRoute.Settings,
      "Settings",
      Icons.Filled.Settings,
      Icons.Outlined.Settings,
      "nav_settings",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.auto(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
    )
    setContent { PulseMacroRoot() }
  }
}

@Composable
fun PulseMacroRoot(viewModel: PulseMacroViewModel = viewModel()) {
  val prefs by viewModel.userPreferences.collectAsStateWithLifecycle()
  val haptics = rememberHapticEngine(enabled = prefs.hapticsEnabled)

  val allMacros by viewModel.allMacros.collectAsStateWithLifecycle()
  val macroLastLogs by viewModel.macroLastLogMap.collectAsStateWithLifecycle()
  val scripts by viewModel.scripts.collectAsStateWithLifecycle()
  val logs by viewModel.executionLogs.collectAsStateWithLifecycle()
  val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
  val isServiceRunning by viewModel.isServiceRunning.collectAsStateWithLifecycle()
  val isAccessibilityConnected by viewModel.isAccessibilityConnected.collectAsStateWithLifecycle()
  val runningMacro by viewModel.runningMacro.collectAsStateWithLifecycle()
  val scriptConsole by viewModel.scriptConsole.collectAsStateWithLifecycle()
  val recorderPhase by viewModel.recorderPhase.collectAsStateWithLifecycle()
  val isRecordingActions by viewModel.isRecordingActions.collectAsStateWithLifecycle()
  val isRecorderPaused by viewModel.isRecorderPaused.collectAsStateWithLifecycle()
  val recordedSteps by viewModel.recordedSteps.collectAsStateWithLifecycle()
  val isReplayingRecording by viewModel.isReplayingRecording.collectAsStateWithLifecycle()
  val playbackCursor by viewModel.playbackCursor.collectAsStateWithLifecycle()
  val replayFailure by viewModel.replayFailure.collectAsStateWithLifecycle()
  val selectedRecorderProfileId by viewModel.selectedRecorderProfileId.collectAsStateWithLifecycle()
  val pendingSavePrompt by viewModel.pendingSavePrompt.collectAsStateWithLifecycle()
  val rowResults by viewModel.rowResults.collectAsStateWithLifecycle()
  val lastRepeatConfig by viewModel.lastRepeatConfig.collectAsStateWithLifecycle()
  val shizukuStatus by viewModel.shizukuStatus.collectAsStateWithLifecycle()
  val clearDataBackend by viewModel.clearDataBackend.collectAsStateWithLifecycle()
  val otpListenerEnabled by viewModel.otpListenerEnabled.collectAsStateWithLifecycle()
  val recorderSandboxText by viewModel.recorderSandboxText.collectAsStateWithLifecycle()
  val accountProfile by viewModel.accountProfile.collectAsStateWithLifecycle()
  val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()
  val nowMs by viewModel.nowMs.collectAsStateWithLifecycle()
  val showAccountSheet by viewModel.showAccountSheet.collectAsStateWithLifecycle()
  val workspaceTools by viewModel.workspaceTools.collectAsStateWithLifecycle()
  val stopwatchNowMs by viewModel.stopwatchNowMs.collectAsStateWithLifecycle()
  val activeToolSheet by viewModel.activeToolSheet.collectAsStateWithLifecycle()
  val exportedJson by viewModel.exportedJson.collectAsStateWithLifecycle()
  val snackbarMsg by viewModel.snackbarMessage.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val snackbarHostState = remember { SnackbarHostState() }

  val notifLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      viewModel.refreshDiagnostics()
    }

  LaunchedEffect(onboardingCompleted) {
    if (onboardingCompleted == true &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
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
      when (onboardingCompleted) {
        null -> {
          Box(
            modifier =
              Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
          )
        }
        false -> {
          OnboardingScreen(
            onContinueFreeTrial = viewModel::completeOnboardingWithTrial,
            onPurchasePro = viewModel::completeOnboardingWithPro,
          )
        }
        true -> {
      val navController = rememberNavController()
      val navBackStackEntry by navController.currentBackStackEntryAsState()
      val currentDestination = navBackStackEntry?.destination
      var pickedCoordinates by remember { mutableStateOf<Map<String, String>?>(null) }
      var pendingRecordedActions by remember { mutableStateOf<List<MacroAction>?>(null) }
      var replacedActionsFromStepEditor by remember { mutableStateOf<List<MacroAction>?>(null) }
      var editorDraftMacro by remember { mutableStateOf<Macro?>(null) }
      var editingMacroStepsInStepEditor by remember { mutableStateOf(false) }
      var stepEditorSourceMacro by remember { mutableStateOf<Macro?>(null) }

      val isTopTab =
        currentDestination?.let { dest ->
          dest.hasRoute<PulseRoute.Macros>() ||
            dest.hasRoute<PulseRoute.MacroLibrary>() ||
            dest.hasRoute<PulseRoute.Templates>() ||
            dest.hasRoute<PulseRoute.Settings>()
        } ?: true

      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          snackbarHost = {
            val hasFabOnRoute =
              currentDestination?.let { dest ->
                dest.hasRoute<PulseRoute.MacroLibrary>() ||
                  dest.hasRoute<PulseRoute.MyData>() ||
                  dest.hasRoute<PulseRoute.DefaultDataDetail>() ||
                  dest.hasRoute<PulseRoute.GroupWorkspaceDetail>() ||
                  dest.hasRoute<PulseRoute.GroupEntriesDetail>() ||
                  dest.hasRoute<PulseRoute.Scripts>()
              } ?: false
            SnackbarHost(
              hostState = snackbarHostState,
              modifier =
                Modifier
                  .then(if (!isTopTab || useRail) Modifier.navigationBarsPadding() else Modifier)
                  .padding(bottom = if (hasFabOnRoute) 84.dp else 0.dp),
            )
          },
          bottomBar = {
            if (isTopTab) {
              Column(modifier = Modifier.fillMaxWidth()) {
                AnimatedVisibility(
                  visible = !accountProfile.isPremium,
                  enter = expandVertically() + fadeIn(),
                  exit = shrinkVertically() + fadeOut(),
                ) {
                  Box(
                    modifier =
                      Modifier.fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .then(if (useRail) Modifier.navigationBarsPadding() else Modifier)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                  ) {
                    AccountStatusCard(
                      account = accountProfile,
                      nowMs = nowMs,
                      onOpenAccountSheet = viewModel::openAccountSheet,
                    )
                  }
                }
                if (!useRail) {
                  HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                  )
                  NavigationBar {
                    TOP_TABS.forEach { tab ->
                      val selected = currentDestination?.hasRoute(tab.route::class) == true
                      NavigationBarItem(
                        selected = selected,
                        onClick = {
                          haptics.tick()
                          navController.navigate(tab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                              saveState = true
                            }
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
              }
            }
          },
        ) { outerPadding ->
          Row(
            modifier =
              Modifier.fillMaxSize().padding(outerPadding).consumeWindowInsets(outerPadding)
          ) {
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
                val openCreateMacro = {
                  if (accountProfile.isTrialExpired(nowMs)) {
                    viewModel.openAccountSheet()
                  } else {
                    navController.navigate(PulseRoute.MacroEditor(-1L))
                  }
                }
                MacrosScreen(
                  macroCount = allMacros.size,
                  scriptsCount = scripts.size,
                  isServiceRunning = isServiceRunning,
                  isAccessibilityActive =
                    isAccessibilityConnected || diagnostics.isAccessibilityActive,
                  runningMacro = runningMacro,
                  workspaceTools = workspaceTools,
                  onToggleEngineService = viewModel::setBackgroundEngineEnabled,
                  onOpenAccessibilitySettings = {
                    runCatching {
                      context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                      )
                    }
                  },
                  onOpenTool = { tool ->
                    when (tool) {
                      DashboardTool.ADD_MACRO -> openCreateMacro()
                      DashboardTool.MY_DATA -> navController.navigate(PulseRoute.MyData)
                      DashboardTool.MY_SCRIPTS -> navController.navigate(PulseRoute.Scripts)
                      DashboardTool.ACTION_RECORDER -> {
                        if (accountProfile.isTrialExpired(nowMs)) {
                          viewModel.openAccountSheet()
                        } else {
                          navController.navigate(PulseRoute.Recorder(returnToEditor = false))
                        }
                      }
                      DashboardTool.LOGS -> navController.navigate(PulseRoute.Logs)
                      else -> viewModel.openToolSheet(tool)
                    }
                  },
                )
              }

              composable<PulseRoute.Recorder> { entry ->
                val args = entry.toRoute<PulseRoute.Recorder>()
                ActionRecorderScreen(
                  recorderPhase = recorderPhase,
                  isRecording = isRecordingActions,
                  isPaused = isRecorderPaused,
                  isReplaying = isReplayingRecording,
                  recordedSteps = recordedSteps,
                  playbackCursor = playbackCursor,
                  replayFailure = replayFailure,
                  pendingSavePrompt = pendingSavePrompt,
                  defaultProfiles = workspaceTools.defaultDataProfiles,
                  selectedProfileId = selectedRecorderProfileId,
                  sandboxText = recorderSandboxText,
                  isAccessibilityConnected =
                    isAccessibilityConnected || diagnostics.isAccessibilityActive,
                  onStartRecording = { viewModel.startActionRecording() },
                  onStartRecordingInApp = viewModel::startRecordingInApp,
                  onTogglePause = viewModel::toggleRecorderPause,
                  onStopRecording = viewModel::stopActionRecording,
                  onClearRecording = viewModel::clearRecordedSteps,
                  onRemoveStep = viewModel::removeRecordedStep,
                  onAssignFieldType = viewModel::assignRecordedStepFieldType,
                  onUpdateStepTimeout = viewModel::updateRecordedStepTimeout,
                  onSelectProfile = viewModel::selectRecorderProfile,
                  onConsumePendingSavePrompt = viewModel::consumeRecorderSavePrompt,
                  onClearReplayFailure = viewModel::clearReplayFailure,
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
                  onOpenStepEditor = { navController.navigate(PulseRoute.StepEditor(openRepeat = false)) },
                  onOpenRepeatRunner = { navController.navigate(PulseRoute.StepEditor(openRepeat = true)) },
                  onOpenSchedules = { navController.navigate(PulseRoute.Schedules) },
                  returnToEditor = args.returnToEditor,
                  onApplyToMacro = { actions ->
                    pendingRecordedActions = actions
                    viewModel.finishRecordingForEditor()
                    navController.popBackStack()
                  },
                  onCancelReturnToEditor = {
                    viewModel.cancelRecorderForEditor()
                    navController.popBackStack()
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.StepEditor> { entry ->
                val args = entry.toRoute<PulseRoute.StepEditor>()
                StepEditorScreen(
                  initialOpenRepeat = args.openRepeat,
                  steps = recordedSteps,
                  profiles = workspaceTools.defaultDataProfiles,
                  tables = workspaceTools.dataTables,
                  selectedProfileId = selectedRecorderProfileId,
                  lastResults = rowResults,
                  lastRepeatConfig = lastRepeatConfig,
                  isAccessibilityConnected =
                    isAccessibilityConnected || diagnostics.isAccessibilityActive,
                  onReorderStep = viewModel::reorderRecordedStep,
                  onDuplicateStep = viewModel::duplicateRecordedStep,
                  onDeleteStep = viewModel::removeRecordedStep,
                  onInsertStepAt = viewModel::insertRecordedStepAt,
                  onToggleStepEnabled = viewModel::toggleRecordedStepEnabled,
                  onUpdateStep = viewModel::updateRecordedStepConfig,
                  onReplaceAllSteps = viewModel::replaceAllRecordedSteps,
                  onRequestRepickLive = viewModel::requestLiveRepickForStep,
                  onRunSingleStep = viewModel::runSingleRecordedStep,
                  onRunFromStep = viewModel::runRecordedFromStep,
                  onStartRepeatRun = viewModel::startRepeatRun,
                  onRerunFailedRows = viewModel::rerunFailedRowsOnly,
                  onOpenTableToFix = { tableId ->
                    navController.navigate(PulseRoute.DataTableDetail(tableId))
                  },
                  onNotifyMessage = viewModel::showMessage,
                  onBack = {
                    if (editingMacroStepsInStepEditor) {
                      replacedActionsFromStepEditor =
                        viewModel.convertCurrentStepsToMacroActions(includeInterStepDelays = false)
                      editingMacroStepsInStepEditor = false
                    } else {
                      val src = stepEditorSourceMacro
                      if (src != null && !args.openRepeat) {
                        val updatedActions =
                          viewModel.convertCurrentStepsToMacroActions(includeInterStepDelays = false)
                        val changed =
                          updatedActions.map { it.copy(id = "") } !=
                            src.actions.map { it.copy(id = "") }
                        if (changed) {
                          viewModel.saveMacro(src.copy(actions = updatedActions))
                        }
                      }
                      stepEditorSourceMacro = null
                    }
                    navController.popBackStack()
                  },
                )
              }

              composable<PulseRoute.Schedules> {
                SchedulesScreen(
                  schedules = workspaceTools.schedules,
                  currentSteps = recordedSteps,
                  profiles = workspaceTools.defaultDataProfiles,
                  tables = workspaceTools.dataTables,
                  onSaveSchedule = viewModel::saveSchedule,
                  onToggleSchedule = viewModel::toggleSchedule,
                  onDeleteSchedule = viewModel::deleteSchedule,
                  onRunNow = viewModel::runScheduleNow,
                  onOpenAccessibilitySettings = {
                    runCatching {
                      context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                      )
                    }
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.MacroLibrary> {
                val openCreateMacro = {
                  if (accountProfile.isTrialExpired(nowMs)) {
                    viewModel.openAccountSheet()
                  } else {
                    navController.navigate(PulseRoute.MacroEditor(-1L))
                  }
                }
                MacroLibraryScreen(
                  macros = allMacros,
                  macroLastLogs = macroLastLogs,
                  runningMacro = runningMacro,
                  onToggleMacro = viewModel::toggleMacro,
                  onToggleFavorite = viewModel::toggleMacroFavorite,
                  onRunMacro = viewModel::runMacroNow,
                  onEditMacro = { id -> navController.navigate(PulseRoute.MacroEditor(id)) },
                  onCreateMacro = openCreateMacro,
                  onDuplicateMacro = viewModel::duplicateMacro,
                  onDeleteMacro = viewModel::deleteMacro,
                  onSetAllMacrosEnabled = viewModel::setAllMacrosEnabled,
                  onOpenImportExport = { viewModel.openToolSheet(DashboardTool.IMPORT_EXPORT) },
                  onOpenScriptsStudio = { navController.navigate(PulseRoute.Scripts) },
                  onEditSteps = { macro ->
                    editingMacroStepsInStepEditor = false
                    stepEditorSourceMacro = macro
                    viewModel.loadMacroIntoRecorder(macro)
                    navController.navigate(PulseRoute.StepEditor(openRepeat = false))
                  },
                  onRepeatRun = { macro ->
                    editingMacroStepsInStepEditor = false
                    stepEditorSourceMacro = macro
                    viewModel.loadMacroIntoRecorder(macro)
                    navController.navigate(PulseRoute.StepEditor(openRepeat = true))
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
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.MyData> {
                MyDataScreen(
                  defaultProfiles = workspaceTools.defaultDataProfiles,
                  groupWorkspaces = workspaceTools.groupDataWorkspaces,
                  dataTables = workspaceTools.dataTables,
                  onGenerateNow = {
                    viewModel.generateDataProfileNow { created ->
                      navController.navigate(PulseRoute.DefaultDataDetail(created.id))
                    }
                  },
                  onUploadFileContent = { fileName, rawText ->
                    viewModel.importUploadedFile(fileName, rawText) { workspaceId, groupId ->
                      navController.navigate(
                        PulseRoute.GroupEntriesDetail(
                          workspaceId = workspaceId,
                          groupId = groupId,
                        )
                      )
                    }
                  },
                  onCreateTable = { name, cols ->
                    viewModel.createDataTable(name, cols) { created ->
                      navController.navigate(PulseRoute.DataTableDetail(created.id))
                    }
                  },
                  onImportTableCsv = { name, rawCsv ->
                    viewModel.importDataTableFromCsv(name, rawCsv) { created ->
                      navController.navigate(PulseRoute.DataTableDetail(created.id))
                    }
                  },
                  onOpenTable = { tableId ->
                    navController.navigate(PulseRoute.DataTableDetail(tableId))
                  },
                  onRenameTable = viewModel::renameDataTable,
                  onDeleteTable = viewModel::deleteDataTable,
                  onOpenDefaultProfile = { profileId ->
                    navController.navigate(PulseRoute.DefaultDataDetail(profileId))
                  },
                  onRenameDefaultProfile = viewModel::renameDefaultDataProfile,
                  onDeleteDefaultProfile = viewModel::deleteDefaultDataProfile,
                  onOpenUploadedFile = { workspaceId, groupId ->
                    navController.navigate(
                      PulseRoute.GroupEntriesDetail(
                        workspaceId = workspaceId,
                        groupId = groupId,
                      )
                    )
                  },
                  onRenameUploadedFile = viewModel::renameDataGroup,
                  onDeleteUploadedFile = viewModel::deleteDataGroup,
                  onNotifyMessage = viewModel::showMessage,
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.DataTableDetail> { entry ->
                val args = entry.toRoute<PulseRoute.DataTableDetail>()
                val table = workspaceTools.dataTables.firstOrNull { it.id == args.tableId }
                DataTableDetailScreen(
                  table = table,
                  onAddColumn = { col -> viewModel.addDataTableColumn(args.tableId, col) },
                  onRemoveColumn = { col -> viewModel.removeDataTableColumn(args.tableId, col) },
                  onUpsertRow = { rowId, cells ->
                    viewModel.upsertDataTableRow(args.tableId, rowId, cells)
                  },
                  onDeleteRow = { rowId -> viewModel.deleteDataTableRow(args.tableId, rowId) },
                  onImportRows = { rows, replace ->
                    viewModel.appendDataTableRows(args.tableId, rows, replace)
                  },
                  onGenerateRows = { count ->
                    viewModel.appendGeneratedTableRows(args.tableId, count)
                  },
                  nextRowCursor = workspaceTools.tableRowCursors[args.tableId] ?: 1,
                  onResetRowCursor = { viewModel.resetDataTableCursor(args.tableId) },
                  onNotifyMessage = viewModel::showMessage,
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.DefaultDataDetail> { entry ->
                val args = entry.toRoute<PulseRoute.DefaultDataDetail>()
                val profile =
                  workspaceTools.defaultDataProfiles.firstOrNull { it.id == args.profileId }
                DefaultDataScreen(
                  profile = profile,
                  onGenerateAll = { viewModel.generateAllDefaultDataFields(args.profileId) },
                  onUpsertField = { fieldId, label, value, isSecret ->
                    viewModel.upsertDefaultDataField(args.profileId, fieldId, label, value, isSecret)
                  },
                  onDeleteField = { fieldId ->
                    viewModel.deleteDefaultDataField(args.profileId, fieldId)
                  },
                  onCopiedField = viewModel::showMessage,
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.GroupWorkspaceDetail> { entry ->
                val args = entry.toRoute<PulseRoute.GroupWorkspaceDetail>()
                val workspace =
                  workspaceTools.groupDataWorkspaces.firstOrNull { it.id == args.workspaceId }
                GroupWorkspaceScreen(
                  workspace = workspace,
                  onCreateGroup = { groupName ->
                    viewModel.createDataGroup(args.workspaceId, groupName)
                  },
                  onRenameGroup = { groupId, newName ->
                    viewModel.renameDataGroup(args.workspaceId, groupId, newName)
                  },
                  onDeleteGroup = { groupId ->
                    viewModel.deleteDataGroup(args.workspaceId, groupId)
                  },
                  onOpenGroup = { groupId ->
                    navController.navigate(
                      PulseRoute.GroupEntriesDetail(
                        workspaceId = args.workspaceId,
                        groupId = groupId,
                      )
                    )
                  },
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.GroupEntriesDetail> { entry ->
                val args = entry.toRoute<PulseRoute.GroupEntriesDetail>()
                val workspace =
                  workspaceTools.groupDataWorkspaces.firstOrNull { it.id == args.workspaceId }
                val group = workspace?.groups?.firstOrNull { it.id == args.groupId }
                GroupEntriesDetailScreen(
                  group = group,
                  onAddEntries = { items ->
                    viewModel.addGroupEntries(args.workspaceId, args.groupId, items)
                  },
                  onUpdateEntry = { entryId, value, label ->
                    viewModel.updateGroupEntry(args.workspaceId, args.groupId, entryId, value, label)
                  },
                  onToggleEntryEnabled = { entryId ->
                    viewModel.toggleGroupEntryEnabled(args.workspaceId, args.groupId, entryId)
                  },
                  onMoveEntry = { entryId, delta ->
                    viewModel.moveGroupEntry(args.workspaceId, args.groupId, entryId, delta)
                  },
                  onDeleteEntry = { entryId ->
                    viewModel.deleteGroupEntry(args.workspaceId, args.groupId, entryId)
                  },
                  onDeduplicate = {
                    viewModel.deduplicateGroupEntries(args.workspaceId, args.groupId)
                  },
                  onSort = { viewModel.sortGroupEntries(args.workspaceId, args.groupId) },
                  onClearAll = { viewModel.clearGroupEntries(args.workspaceId, args.groupId) },
                  onNotifyMessage = viewModel::showMessage,
                  onBack = { navController.popBackStack() },
                )
              }

              composable<PulseRoute.Templates> {
                TemplatesScreen(
                  templates = workspaceTools.templates,
                  userMacros = allMacros,
                  accountDisplayName = accountProfile.fullName,
                  onUseTemplate = { template ->
                    if (accountProfile.isTrialExpired(nowMs)) {
                      viewModel.openAccountSheet()
                    } else {
                      viewModel.useTemplate(template)
                    }
                  },
                  onCustomizeTemplate = { template ->
                    if (accountProfile.isTrialExpired(nowMs)) {
                      viewModel.openAccountSheet()
                    } else {
                      viewModel.useTemplate(template) { newId ->
                        navController.navigate(PulseRoute.MacroEditor(newId))
                      }
                    }
                  },
                  onRateTemplate = viewModel::rateTemplate,
                  onUploadTemplate = viewModel::uploadMacroTemplate,
                  onRefreshTemplates = viewModel::refreshTemplates,
                )
              }

              composable<PulseRoute.Logs> {
                LogsScreen(
                  logs = logs,
                  onClearLogs = viewModel::clearLogs,
                  onBack = { navController.popBackStack() },
                )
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
                  shizukuStatus = shizukuStatus,
                  clearDataBackend = clearDataBackend,
                  otpListenerEnabled = otpListenerEnabled,
                  onRequestShizukuPermission = viewModel::requestShizukuPermission,
                  onOpenSchedules = { navController.navigate(PulseRoute.Schedules) },
                  allMacros = allMacros,
                  onImportMacros = viewModel::importMacros,
                  onNotifyMessage = viewModel::showMessage,
                )
              }

              composable<PulseRoute.MacroEditor> { entry ->
                val args = entry.toRoute<PulseRoute.MacroEditor>()
                var loadedMacro by remember(args.macroId) { mutableStateOf<Macro?>(null) }
                var isLoadingMacro by remember(args.macroId) { mutableStateOf(args.macroId > 0L) }
                LaunchedEffect(args.macroId) {
                  if (args.macroId > 0L) {
                    loadedMacro = viewModel.getMacro(args.macroId)
                    isLoadingMacro = false
                  } else {
                    loadedMacro = null
                    isLoadingMacro = false
                  }
                }
                if (isLoadingMacro) {
                  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                  }
                } else {
                  val draftMatchesRoute =
                    editorDraftMacro?.let { draft ->
                      if (args.macroId > 0L) draft.id == args.macroId else draft.id <= 0L
                    } == true
                  MacroEditorScreen(
                    initialMacro = if (draftMatchesRoute) editorDraftMacro else loadedMacro,
                    availableScripts = scripts,
                    existingMacros = allMacros,
                    actionBlocks = workspaceTools.actionBlocks,
                    sharedScenes = workspaceTools.sharedScenes,
                    globalVariables = workspaceTools.globalVariables,
                    onSaveGlobalVariable = viewModel::upsertGlobalVariable,
                    onDeleteGlobalVariable = viewModel::deleteGlobalVariable,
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
                    recordedActionsToAppend = pendingRecordedActions,
                    onClearRecordedActionsToAppend = { pendingRecordedActions = null },
                    replacedActionsFromStepEditor = replacedActionsFromStepEditor,
                    onClearReplacedActionsFromStepEditor = { replacedActionsFromStepEditor = null },
                    defaultProfiles = workspaceTools.defaultDataProfiles,
                    dataTables = workspaceTools.dataTables,
                    onOpenStepEditorForMacro = { draft, openRepeat ->
                      editorDraftMacro = draft
                      editingMacroStepsInStepEditor = true
                      stepEditorSourceMacro = null
                      viewModel.loadMacroIntoRecorder(draft)
                      navController.navigate(PulseRoute.StepEditor(openRepeat = openRepeat))
                    },
                    onTestRunMacro = { draft -> viewModel.runMacroNow(draft) },
                    onSaveMacro = { macro ->
                      editorDraftMacro = null
                      pendingRecordedActions = null
                      replacedActionsFromStepEditor = null
                      viewModel.saveMacro(macro) { navController.popBackStack() }
                    },
                    onBack = {
                      editorDraftMacro = null
                      pendingRecordedActions = null
                      replacedActionsFromStepEditor = null
                      navController.popBackStack()
                    },
                  )
                }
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
            onPurchasePremium = viewModel::purchasePremium,
            onDismiss = viewModel::dismissAccountSheet,
          )
        }

        when (activeToolSheet) {
          DashboardTool.ACTION_BLOCK -> {
            ActionBlockSheet(
              blocks = workspaceTools.actionBlocks,
              onRunBlock = viewModel::runActionBlock,
              onAddBlock = viewModel::addActionBlock,
              onDeleteBlock = viewModel::deleteActionBlock,
              onOpenRecorder = {
                navController.navigate(PulseRoute.Recorder(returnToEditor = false))
              },
              onOpenGestureStudio = {
                navController.navigate(PulseRoute.GestureStudio(returnToEditor = false))
              },
              onOpenScripts = {
                navController.navigate(PulseRoute.Scripts)
              },
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.IMPORT_EXPORT -> {
            ImportExportSheet(
              macroCount = allMacros.size,
              exportedJson = exportedJson,
              onRefreshExport = viewModel::refreshExportJson,
              onImportJson = viewModel::importMacrosFromJson,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.GLOBAL_VARIABLES -> {
            GlobalVariablesSheet(
              variables = workspaceTools.globalVariables,
              onSaveVariable = viewModel::upsertGlobalVariable,
              onDeleteVariable = viewModel::deleteGlobalVariable,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.STOP_WATCHES -> {
            StopWatchesSheet(
              stopwatches = workspaceTools.stopwatches,
              nowMs = stopwatchNowMs,
              onAddStopwatch = viewModel::addStopwatch,
              onToggleStopwatch = viewModel::toggleStopwatch,
              onResetStopwatch = viewModel::resetStopwatch,
              onDeleteStopwatch = viewModel::deleteStopwatch,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.PLUGINS -> {
            PluginsSheet(
              plugins = workspaceTools.plugins,
              onTogglePlugin = viewModel::togglePlugin,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.CELL_TOWERS -> {
            CellTowersSheet(
              groups = workspaceTools.cellTowers,
              onAddGroup = viewModel::addCellTowerGroup,
              onToggleEnabled = viewModel::toggleCellTowerGroup,
              onToggleZoneState = viewModel::toggleCellTowerState,
              onDeleteGroup = viewModel::deleteCellTowerGroup,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.GEO_FENCES -> {
            GeoFencesSheet(
              zones = workspaceTools.geoFences,
              onAddZone = viewModel::addGeoFence,
              onToggleEnabled = viewModel::toggleGeoFence,
              onTogglePresence = viewModel::toggleGeoFencePresence,
              onDeleteZone = viewModel::deleteGeoFence,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.NOTIFICATION_BAR -> {
            NotificationBarSheet(
              config = workspaceTools.notificationBar,
              macros = allMacros,
              onUpdateConfig = viewModel::updateNotificationBarConfig,
              onAddSlot = viewModel::addNotificationBarSlot,
              onToggleSlot = viewModel::toggleNotificationBarSlot,
              onDeleteSlot = viewModel::deleteNotificationBarSlot,
              onPreviewNotification = viewModel::previewNotificationBar,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.REMOTE_CONTROL -> {
            RemoteControlSheet(
              config = workspaceTools.remoteControl,
              macros = allMacros,
              onToggleEnabled = viewModel::setRemoteControlEnabled,
              onTogglePin = viewModel::setRemoteRequirePin,
              onRegenerateToken = viewModel::regenerateRemoteToken,
              onAddCommand = viewModel::addRemoteCommand,
              onTriggerCommand = viewModel::triggerRemoteCommand,
              onDeleteCommand = viewModel::deleteRemoteCommand,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.WIDGETS -> {
            WidgetsSheet(
              tiles = workspaceTools.widgetTiles,
              macros = allMacros,
              onAddTile = viewModel::addWidgetTile,
              onToggleTile = viewModel::toggleWidgetTile,
              onTriggerTile = viewModel::triggerWidgetTile,
              onDeleteTile = viewModel::deleteWidgetTile,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.SHARED_SCENES -> {
            SharedScenesSheet(
              scenes = workspaceTools.sharedScenes,
              macros = allMacros,
              onInstallScene = viewModel::installSharedScene,
              onRunScenePreview = viewModel::runSharedScenePreview,
              onShareMacroAsScene = viewModel::shareMacroAsScene,
              onDismiss = viewModel::dismissToolSheet,
            )
          }
          DashboardTool.ADD_MACRO,
          DashboardTool.ACTION_RECORDER,
          DashboardTool.LOGS,
          DashboardTool.MY_DATA,
          DashboardTool.MY_SCRIPTS,
          null -> Unit
        }
        }
      }
      }
    }
  }
}
