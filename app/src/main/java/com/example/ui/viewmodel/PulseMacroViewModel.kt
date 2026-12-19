package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PulseApplication
import com.example.data.preferences.AccountProfile
import com.example.data.preferences.AccountRoleType
import com.example.data.preferences.ActionBlockItem
import com.example.data.preferences.DashboardTool
import com.example.data.preferences.DataGroupItem
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.GlobalVarType
import com.example.data.preferences.GroupDataWorkspace
import com.example.data.preferences.HomeWidgetTileItem
import com.example.data.preferences.MacroTemplateItem
import com.example.data.preferences.MyDataBackupPayload
import com.example.data.preferences.PremiumPackage
import com.example.data.preferences.RemoteCommandItem
import com.example.data.preferences.SharedSceneItem
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.WorkspaceToolsRepository
import com.example.data.preferences.WorkspaceToolsState
import com.example.domain.model.ActionType
import com.example.domain.model.CustomScript
import com.example.domain.model.ExecutionLog
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import com.example.engine.ClearDataBackend
import com.example.engine.CsvTableParser
import com.example.engine.FieldType
import com.example.engine.GlobalRunLock
import com.example.engine.PulseAccessibilityService
import com.example.engine.PulseAutomationService
import com.example.engine.PulseOtpNotificationListenerService
import com.example.engine.PulseScriptParseResult
import com.example.engine.RecordedStep
import com.example.engine.RecorderPulseScriptCodec
import com.example.engine.RepeatFailPolicy
import com.example.engine.RepeatRunConfig
import com.example.engine.RepeatRunMode
import com.example.engine.RunningMacroBanner
import com.example.engine.ScheduleAlarmScheduler
import com.example.engine.ScheduledRunItem
import com.example.engine.ScriptExecutionResult
import com.example.engine.ShizukuBridge
import com.example.engine.ShizukuStatus
import com.example.engine.StepOnFail
import com.example.engine.SystemDiagnostics
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
data class PulseMacroBackup(
  val version: Int = 1,
  val exportedAt: Long = System.currentTimeMillis(),
  val macros: List<Macro> = emptyList(),
)

data class ScriptConsoleState(
  val isRunning: Boolean = false,
  val result: ScriptExecutionResult? = null,
)

class PulseMacroViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as PulseApplication
  private val repository = app.macroRepository
  private val prefsRepo = app.preferencesRepository
  private val accountRepo = app.accountRepository
  private val toolsRepo = app.workspaceToolsRepository
  private val engine = app.automationEngine

  private val backupJson = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val _selectedCategory = MutableStateFlow(MacroCategory.ALL)
  val selectedCategory: StateFlow<MacroCategory> = _selectedCategory.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  val allMacros: StateFlow<List<Macro>> =
    repository.macros.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredMacros: StateFlow<List<Macro>> =
    combine(allMacros, _selectedCategory, _searchQuery) { list, category, query ->
        list.filter { macro ->
          val matchesCat = category == MacroCategory.ALL || macro.category == category
          val matchesQuery =
            query.isBlank() ||
              macro.name.contains(query, ignoreCase = true) ||
              macro.description.contains(query, ignoreCase = true)
          matchesCat && matchesQuery
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val scripts: StateFlow<List<CustomScript>> =
    repository.scripts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val executionLogs: StateFlow<List<ExecutionLog>> =
    repository.executionLogs.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      emptyList(),
    )

  val macroLastLogMap: StateFlow<Map<Long, ExecutionLog>> =
    executionLogs
      .map { logs ->
        buildMap {
          logs.forEach { log ->
            val mId = log.macroId
            if (mId != null && !containsKey(mId)) {
              put(mId, log)
            }
          }
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val userPreferences: StateFlow<UserPreferences> =
    prefsRepo.preferences.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      UserPreferences(),
    )

  val onboardingCompleted: StateFlow<Boolean?> =
    prefsRepo.preferences
      .map<UserPreferences, Boolean?> { it.onboardingCompleted }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        null,
      )

  val accountProfile: StateFlow<AccountProfile> =
    accountRepo.accountFlow.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      AccountProfile(),
    )

  val workspaceTools: StateFlow<WorkspaceToolsState> =
    toolsRepo.stateFlow.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      WorkspaceToolsState(),
    )

  private val _nowMs = MutableStateFlow(System.currentTimeMillis())
  val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

  private val _stopwatchNowMs = MutableStateFlow(System.currentTimeMillis())
  val stopwatchNowMs: StateFlow<Long> = _stopwatchNowMs.asStateFlow()

  private val _showAccountSheet = MutableStateFlow(false)
  val showAccountSheet: StateFlow<Boolean> = _showAccountSheet.asStateFlow()

  private val _activeToolSheet = MutableStateFlow<DashboardTool?>(null)
  val activeToolSheet: StateFlow<DashboardTool?> = _activeToolSheet.asStateFlow()

  private val _exportedJson = MutableStateFlow("")
  val exportedJson: StateFlow<String> = _exportedJson.asStateFlow()

  val runningMacro: StateFlow<RunningMacroBanner?> = engine.runningMacro
  val lastRunOutcome: StateFlow<ExecutionLog?> = engine.lastRunOutcome
  val isServiceRunning: StateFlow<Boolean> = PulseAutomationService.isRunning
  val isAccessibilityConnected: StateFlow<Boolean> = PulseAccessibilityService.isConnected

  val recorderPhase = app.actionRecorder.phase
  val isRecordingActions: StateFlow<Boolean> = app.actionRecorder.isRecording
  val isRecorderPaused: StateFlow<Boolean> = app.actionRecorder.isPaused
  val recordedSteps = app.actionRecorder.recordedSteps
  val isReplayingRecording: StateFlow<Boolean> = app.actionRecorder.isReplaying
  val playbackCursor = app.actionRecorder.playbackCursor
  val replayFailure = app.actionRecorder.replayFailure
  val selectedRecorderProfileId = app.actionRecorder.selectedProfileId
  val pendingSavePrompt = app.actionRecorder.pendingSavePrompt
  val rowResults = app.actionRecorder.rowResults
  val lastRepeatConfig = app.actionRecorder.lastRepeatConfig

  private val _recorderSandboxText = MutableStateFlow("")
  val recorderSandboxText: StateFlow<String> = _recorderSandboxText.asStateFlow()

  private val _diagnostics = MutableStateFlow(app.actionExecutor.readDiagnostics())
  val diagnostics: StateFlow<SystemDiagnostics> = _diagnostics.asStateFlow()

  val globalRunLocked: StateFlow<Boolean> = GlobalRunLock.isLocked
  val activeRunLabel: StateFlow<String?> = GlobalRunLock.activeLabel

  private val _shizukuStatus = MutableStateFlow(ShizukuBridge.getStatus(app))
  val shizukuStatus: StateFlow<ShizukuStatus> = _shizukuStatus.asStateFlow()

  private val _clearDataBackend = MutableStateFlow(ShizukuBridge.activeClearBackend(app))
  val clearDataBackend: StateFlow<ClearDataBackend> = _clearDataBackend.asStateFlow()

  private val _otpListenerEnabled =
    MutableStateFlow(PulseOtpNotificationListenerService.isEnabledInSettings(app))
  val otpListenerEnabled: StateFlow<Boolean> = _otpListenerEnabled.asStateFlow()

  private val _scriptConsole = MutableStateFlow(ScriptConsoleState())
  val scriptConsole: StateFlow<ScriptConsoleState> = _scriptConsole.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  init {
    viewModelScope.launch {
      repository.ensureSeeded()
      accountRepo.ensureTrialInitialized()
      toolsRepo.ensureSeeded()
      prefsRepo.preferences.collect { prefs ->
        if (prefs.backgroundEngineEnabled && !PulseAutomationService.isRunning.value) {
          if (accountRepo.hasProAccess()) {
            runCatching { PulseAutomationService.start(app) }
          }
        }
      }
    }
    viewModelScope.launch {
      while (isActive) {
        val now = System.currentTimeMillis()
        _nowMs.value = now
        if (accountProfile.value.isTrialExpired(now)) {
          if (app.actionRecorder.isRecording.value) {
            stopActionRecording()
          }
          if (app.actionRecorder.isReplaying.value) {
            stopRecordingReplay()
          }
        }
        delay(30_000L)
      }
    }
    viewModelScope.launch {
      while (isActive) {
        if (
          _activeToolSheet.value == DashboardTool.STOP_WATCHES ||
            workspaceTools.value.stopwatches.any { it.isRunning }
        ) {
          _stopwatchNowMs.value = System.currentTimeMillis()
          delay(250L)
        } else {
          delay(1000L)
        }
      }
    }
  }

  fun refreshDiagnostics() {
    _diagnostics.value = app.actionExecutor.readDiagnostics()
    _shizukuStatus.value = ShizukuBridge.getStatus(app)
    _clearDataBackend.value = ShizukuBridge.activeClearBackend(app)
    _otpListenerEnabled.value = PulseOtpNotificationListenerService.isEnabledInSettings(app)
  }

  fun requestShizukuPermission() {
    ShizukuBridge.requestPermission {
      refreshDiagnostics()
      _snackbarMessage.value =
        if (ShizukuBridge.isReady()) "Shizuku permission granted"
        else "Shizuku permission denied or service unavailable"
    }
  }

  fun stopActiveGlobalRun() {
    GlobalRunLock.requestStopActiveRun()
    stopRecordingReplay()
  }

  fun selectCategory(category: MacroCategory) {
    _selectedCategory.value = category
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun toggleMacro(macro: Macro, enabled: Boolean) {
    if (enabled && !requireActiveTrialOrPremium()) return
    viewModelScope.launch { repository.toggleMacro(macro.id, enabled) }
  }

  fun toggleMacroFavorite(macro: Macro) {
    val next = !macro.isFavorite
    viewModelScope.launch {
      repository.setMacroFavorite(macro.id, next)
      _snackbarMessage.value =
        if (next) "Added '${macro.name}' to Favorites"
        else "Removed '${macro.name}' from Favorites"
    }
  }

  fun setAllMacrosEnabled(enabled: Boolean) {
    if (enabled && !requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      repository.setAllMacrosEnabled(enabled)
      _snackbarMessage.value =
        if (enabled) "Enabled all macros" else "Disabled all macros"
    }
  }

  private fun requireActiveTrialOrPremium(): Boolean {
    val now = System.currentTimeMillis()
    _nowMs.value = now
    if (accountProfile.value.isTrialExpired(now)) {
      _showAccountSheet.value = true
      _snackbarMessage.value = "Your 2-day free trial ended — unlock PulseDroid Pro to continue"
      return false
    }
    return true
  }

  fun runMacroNow(macro: Macro) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val log = engine.executeMacro(macro, triggerSummary = "Manual / Dashboard Run")
      _snackbarMessage.value = "${macro.name}: ${log.status.name.lowercase().replace('_', ' ')}"
    }
  }

  fun saveMacro(macro: Macro, onSaved: (Long) -> Unit = {}) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val id = repository.saveMacro(macro)
      onSaved(id)
    }
  }

  fun duplicateMacro(macro: Macro) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      repository.duplicateMacro(macro)
      _snackbarMessage.value = "Duplicated '${macro.name}'"
    }
  }

  fun deleteMacro(id: Long) {
    viewModelScope.launch {
      repository.deleteMacro(id)
      _snackbarMessage.value = "Macro deleted"
    }
  }

  suspend fun getMacro(id: Long): Macro? = repository.getMacroById(id)

  fun saveScript(script: CustomScript, onSaved: (Long) -> Unit = {}) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val id = repository.saveScript(script)
      onSaved(id)
      _snackbarMessage.value = "Saved script '${script.name}'"
    }
  }

  fun deleteScript(id: Long) {
    viewModelScope.launch {
      repository.deleteScript(id)
      _snackbarMessage.value = "Script deleted"
    }
  }

  fun runScriptNow(script: CustomScript) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      _scriptConsole.value = ScriptConsoleState(isRunning = true, result = null)
      val result = engine.scriptInterpreter.execute(script.code)
      _scriptConsole.value = ScriptConsoleState(isRunning = false, result = result)
      val updated =
        script.copy(
          runCount = script.runCount + 1,
          lastRunAt = System.currentTimeMillis(),
          lastStatus =
            if (result.success) "Completed in ${result.durationMs}ms"
            else "Error line ${result.errorLine}",
          lastOutput = result.logs.joinToString("\n"),
        )
      if (script.id > 0L) {
        repository.saveScript(updated)
      }
      repository.logExecution(
        ExecutionLog(
          macroId = null,
          macroName = "Script: ${script.name}",
          triggerSummary = "Script Studio Run",
          status =
            if (result.success) com.example.domain.model.ExecutionStatus.SUCCESS
            else com.example.domain.model.ExecutionStatus.FAILED,
          durationMs = result.durationMs,
          details =
            result.logs.take(4).joinToString(" • ").ifBlank {
              result.errorMessage ?: "Script finished"
            },
        )
      )
    }
  }

  fun startActionRecording(clearPrevious: Boolean = false) {
    if (!requireActiveTrialOrPremium()) return
    app.actionRecorder.startRecording(clearPrevious)
    _snackbarMessage.value = "Action recording started — interact anywhere"
  }

  fun startRecordingInApp(packageName: String) {
    if (!requireActiveTrialOrPremium()) return
    val launched =
      PulseAccessibilityService.launchAppAndRecord(
        context = app,
        targetPackage = packageName,
        recorder = app.actionRecorder,
      )
    if (!launched) {
      _snackbarMessage.value = "Enable PulseDroid Accessibility Service to record another app"
    } else {
      _snackbarMessage.value = "Recording in app — floating HUD active"
    }
  }

  fun toggleRecorderPause() {
    app.actionRecorder.togglePause()
  }

  fun stopActionRecording() {
    PulseAccessibilityService.instance?.hideRecordingHud()
    app.actionRecorder.stopRecording()
    _snackbarMessage.value = "Recorded ${recordedSteps.value.size} action step(s)"
  }

  fun clearRecordedSteps() {
    app.actionRecorder.clearSteps()
  }

  fun removeRecordedStep(id: String) {
    app.actionRecorder.removeStep(id)
  }

  fun assignRecordedStepFieldType(
    stepId: String,
    fieldType: com.example.engine.FieldType,
    customName: String,
    fixedValue: String,
  ) {
    app.actionRecorder.assignFieldType(stepId, fieldType, customName, fixedValue)
  }

  fun updateRecordedStepTimeout(stepId: String, timeoutMs: Long) {
    app.actionRecorder.updateStepTimeout(stepId, timeoutMs)
  }

  fun selectRecorderProfile(profileId: String?) {
    app.actionRecorder.setSelectedProfileId(profileId)
  }

  fun consumeRecorderSavePrompt() {
    app.actionRecorder.consumePendingSavePrompt()
  }

  fun clearReplayFailure() {
    app.actionRecorder.clearReplayFailure()
    PulseAccessibilityService.instance?.hideRecordingHud()
  }

  fun loadMacroIntoRecorder(macro: Macro) {
    val steps = app.actionRecorder.fromMacroActions(macro.actions)
    app.actionRecorder.replaceAllSteps(steps)
    if (macro.dataSourceType == "PROFILE" && macro.dataSourceId.isNotBlank()) {
      app.actionRecorder.setSelectedProfileId(macro.dataSourceId)
    }
  }

  fun convertCurrentStepsToMacroActions(includeInterStepDelays: Boolean = false): List<com.example.domain.model.MacroAction> =
    app.actionRecorder.toMacroActions(includeInterStepDelays = includeInterStepDelays)

  fun finishRecordingForEditor(): List<com.example.domain.model.MacroAction> {
    val actions = app.actionRecorder.toMacroActions(includeInterStepDelays = false)
    PulseAccessibilityService.instance?.hideRecordingHud()
    app.actionRecorder.finishSaving()
    app.actionRecorder.clearSteps()
    return actions
  }

  fun cancelRecorderForEditor() {
    PulseAccessibilityService.instance?.hideRecordingHud()
    app.actionRecorder.cancelRecording()
    app.actionRecorder.clearSteps()
  }

  fun updateRecorderSandboxText(text: String) {
    _recorderSandboxText.value = text
  }

  fun recordInAppStep(
    kind: com.example.engine.RecordedStepKind,
    label: String,
    summary: String,
    params: Map<String, String> = emptyMap(),
    normX: Float? = null,
    normY: Float? = null,
    normEndX: Float? = null,
    normEndY: Float? = null,
  ) {
    if (!requireActiveTrialOrPremium()) return
    app.actionRecorder.recordStep(
      kind = kind,
      label = label,
      summary = summary,
      params = params,
      normX = normX,
      normY = normY,
      normEndX = normEndX,
      normEndY = normEndY,
    )
  }

  fun replayRecordedActions() {
    if (!requireActiveTrialOrPremium()) return
    val profiles = workspaceTools.value.defaultDataProfiles
    val selectedId = app.actionRecorder.selectedProfileId.value
    val activeProfile =
      profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()
    val service = PulseAccessibilityService.instance
    val targetPkg =
      app.actionRecorder.targetPackage.value
        ?: recordedSteps.value.firstOrNull { it.packageName.isNotBlank() }?.packageName

    if (service != null && !targetPkg.isNullOrBlank()) {
      val launchIntent = app.packageManager.getLaunchIntentForPackage(targetPkg)
      if (launchIntent != null) {
        launchIntent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(launchIntent) }
      }
      service.showRecordingHud()
    }

    app.actionRecorder.replaySteps(
      executor = app.actionExecutor,
      profile = activeProfile,
      onLogResult = { log -> repository.logExecution(log) },
      onInteractiveTextEcho = { text -> _recorderSandboxText.value = text },
      onComplete = { msg -> _snackbarMessage.value = msg },
      nodeReplayExecutor =
        if (service != null) {
          { step, resolvedText, onHighlightBounds, isPausedCheck ->
            service.replayStepWithWait(step, resolvedText, onHighlightBounds, isPausedCheck)
          }
        } else {
          null
        },
      onHighlightBounds = { rect -> service?.highlightTargetBounds(rect) },
      context = app,
    )
  }

  fun stopRecordingReplay() {
    PulseAccessibilityService.instance?.hideRecordingHud()
    app.actionRecorder.stopReplay()
  }

  fun saveRecordingAsMacro(name: String, onSaved: (Long) -> Unit = {}) {
    if (!requireActiveTrialOrPremium()) return
    val macro = app.actionRecorder.buildMacroFromRecording(name)
    app.actionRecorder.finishSaving()
    PulseAccessibilityService.instance?.hideRecordingHud()
    saveMacro(macro) { id ->
      _snackbarMessage.value = "Saved macro '${macro.name}'"
      onSaved(id)
    }
  }

  // Phase 2: Step Editor & Repeat Runner ViewModel APIs

  fun reorderRecordedStep(fromIndex: Int, toIndex: Int) {
    app.actionRecorder.reorderStep(fromIndex, toIndex)
  }

  fun duplicateRecordedStep(stepId: String) {
    app.actionRecorder.duplicateStep(stepId)
  }

  fun insertRecordedStepAt(index: Int, step: RecordedStep) {
    app.actionRecorder.insertStepAt(index, step)
  }

  fun toggleRecordedStepEnabled(stepId: String) {
    app.actionRecorder.toggleStepEnabled(stepId)
  }

  fun replaceAllRecordedSteps(steps: List<RecordedStep>) {
    app.actionRecorder.replaceAllSteps(steps)
  }

  fun updateRecordedStepConfig(
    stepId: String,
    fieldType: FieldType,
    customFieldName: String,
    fixedValue: String,
    columnMapping: String,
    viewId: String,
    hint: String,
    waitText: String,
    fixedDelayMs: Long,
    pauseMessage: String,
    systemActionType: String,
    timeoutMs: Long,
    onFail: StepOnFail,
    onFailRetryCount: Int,
    onFailJumpStepIndex: Int,
    enabled: Boolean,
    clearAppDataPackage: String = "",
    airplaneModeEnabled: Boolean = true,
    otpPackageFilter: String = "",
    otpRegex: String = "",
    pauseTimeoutMs: Long = 0L,
    pauseOnTimeout: String = "STOP",
  ) {
    app.actionRecorder.updateStepConfig(
      stepId = stepId,
      fieldType = fieldType,
      customFieldName = customFieldName,
      fixedValue = fixedValue,
      columnMapping = columnMapping,
      viewId = viewId,
      hint = hint,
      waitText = waitText,
      fixedDelayMs = fixedDelayMs,
      pauseMessage = pauseMessage,
      systemActionType = systemActionType,
      timeoutMs = timeoutMs,
      onFail = onFail,
      onFailRetryCount = onFailRetryCount,
      onFailJumpStepIndex = onFailJumpStepIndex,
      enabled = enabled,
      clearAppDataPackage = clearAppDataPackage,
      airplaneModeEnabled = airplaneModeEnabled,
      otpPackageFilter = otpPackageFilter,
      otpRegex = otpRegex,
      pauseTimeoutMs = pauseTimeoutMs,
      pauseOnTimeout = pauseOnTimeout,
    )
  }

  fun requestLiveRepickForStep(stepId: String) {
    val service = PulseAccessibilityService.instance
    if (service == null) {
      _snackbarMessage.value = "Enable Accessibility Service to re-pick live on screen"
      return
    }
    val targetPkg =
      recordedSteps.value.firstOrNull { it.id == stepId }?.packageName?.takeIf { it.isNotBlank() }
        ?: app.actionRecorder.targetPackage.value
    app.actionRecorder.beginRepickStep(stepId)
    service.showRecordingHud()
    if (!targetPkg.isNullOrBlank()) {
      val launch = app.packageManager.getLaunchIntentForPackage(targetPkg)
      if (launch != null) {
        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(launch) }
      }
    }
    _snackbarMessage.value = "Tap the target control in the app to update its selector"
  }

  fun startRepeatRun(config: RepeatRunConfig) {
    if (!requireActiveTrialOrPremium()) return
    val profiles = workspaceTools.value.defaultDataProfiles
    val tables = workspaceTools.value.dataTables
    val profile = profiles.firstOrNull { it.id == config.profileId } ?: profiles.firstOrNull()
    val table = tables.firstOrNull { it.id == config.tableId }
    val service = PulseAccessibilityService.instance
    val targetPkg =
      app.actionRecorder.targetPackage.value
        ?: recordedSteps.value.firstOrNull { it.packageName.isNotBlank() }?.packageName

    if (service != null && !targetPkg.isNullOrBlank()) {
      service.showRecordingHud()
      service.launchPackage(targetPkg)
    }

    app.actionRecorder.runRepeatSession(
      config = config,
      executor = app.actionExecutor,
      profile = profile,
      table = table,
      generatedProfileFactory = { idx -> toolsRepo.buildGeneratedProfile("Generated #$idx") },
      screenContainsTextCheck = { needle -> service?.screenContainsText(needle) == true },
      onLogResult = { log -> repository.logExecution(log) },
      onInteractiveTextEcho = { text -> _recorderSandboxText.value = text },
      onComplete = { msg -> _snackbarMessage.value = msg },
      nodeReplayExecutor =
        if (service != null) {
          { step, resolvedText, onHighlightBounds, isPausedCheck ->
            service.replayStepWithWait(step, resolvedText, onHighlightBounds, isPausedCheck)
          }
        } else {
          null
        },
      onHighlightBounds = { rect -> service?.highlightTargetBounds(rect) },
      context = app,
    )
  }

  fun rerunFailedRowsOnly() {
    if (!requireActiveTrialOrPremium()) return
    val lastCfg = app.actionRecorder.lastRepeatConfig.value ?: return
    val failedIndices =
      app.actionRecorder.rowResults.value.filter { !it.succeeded }.map { it.rowIndex }.distinct()
    if (failedIndices.isEmpty()) {
      _snackbarMessage.value = "No failed rows to re-run"
      return
    }
    startRepeatRun(lastCfg.copy(specificRowIndices = failedIndices))
  }

  fun runSingleRecordedStep(stepIndex: Int) {
    if (!requireActiveTrialOrPremium()) return
    val profiles = workspaceTools.value.defaultDataProfiles
    val selectedId = app.actionRecorder.selectedProfileId.value
    val activeProfile = profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()
    val table = workspaceTools.value.dataTables.firstOrNull { it.id == lastRepeatConfig.value?.tableId }
    val service = PulseAccessibilityService.instance
    val targetPkg =
      recordedSteps.value.getOrNull(stepIndex)?.packageName?.takeIf { it.isNotBlank() }
        ?: app.actionRecorder.targetPackage.value
    if (service != null && !targetPkg.isNullOrBlank()) {
      val launch = app.packageManager.getLaunchIntentForPackage(targetPkg)
      if (launch != null) {
        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(launch) }
      }
      service.showRecordingHud()
    }
    app.actionRecorder.runSingleStep(
      stepIndex = stepIndex,
      executor = app.actionExecutor,
      profile = activeProfile,
      table = table,
      onLogResult = { log -> repository.logExecution(log) },
      onInteractiveTextEcho = { text -> _recorderSandboxText.value = text },
      onComplete = { msg -> _snackbarMessage.value = msg },
      nodeReplayExecutor =
        if (service != null) {
          { step, resolvedText, onHighlightBounds, isPausedCheck ->
            service.replayStepWithWait(step, resolvedText, onHighlightBounds, isPausedCheck)
          }
        } else null,
      onHighlightBounds = { rect -> service?.highlightTargetBounds(rect) },
      context = app,
    )
  }

  fun runRecordedFromStep(startIndex: Int) {
    if (!requireActiveTrialOrPremium()) return
    val profiles = workspaceTools.value.defaultDataProfiles
    val selectedId = app.actionRecorder.selectedProfileId.value
    val activeProfile = profiles.firstOrNull { it.id == selectedId } ?: profiles.firstOrNull()
    val table = workspaceTools.value.dataTables.firstOrNull { it.id == lastRepeatConfig.value?.tableId }
    val service = PulseAccessibilityService.instance
    val targetPkg =
      recordedSteps.value.getOrNull(startIndex)?.packageName?.takeIf { it.isNotBlank() }
        ?: app.actionRecorder.targetPackage.value
    if (service != null && !targetPkg.isNullOrBlank()) {
      val launch = app.packageManager.getLaunchIntentForPackage(targetPkg)
      if (launch != null) {
        launch.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(launch) }
      }
      service.showRecordingHud()
    }
    app.actionRecorder.runFromStep(
      startIndex = startIndex,
      executor = app.actionExecutor,
      profile = activeProfile,
      table = table,
      onLogResult = { log -> repository.logExecution(log) },
      onInteractiveTextEcho = { text -> _recorderSandboxText.value = text },
      onComplete = { msg -> _snackbarMessage.value = msg },
      nodeReplayExecutor =
        if (service != null) {
          { step, resolvedText, onHighlightBounds, isPausedCheck ->
            service.replayStepWithWait(step, resolvedText, onHighlightBounds, isPausedCheck)
          }
        } else null,
      onHighlightBounds = { rect -> service?.highlightTargetBounds(rect) },
      context = app,
    )
  }

  // Phase 2: Data Table CRUD

  fun createDataTable(name: String, columns: List<String>, onCreated: (DataTableItem) -> Unit) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val created = toolsRepo.createDataTable(name, columns)
      _snackbarMessage.value = "Created table '${created.name}'"
      onCreated(created)
    }
  }

  fun importDataTableFromCsv(name: String, rawText: String, onCreated: (DataTableItem) -> Unit) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val parsed = CsvTableParser.parseToTable(name, rawText, hasHeader = true)
      if (parsed == null) {
        _snackbarMessage.value = "No valid rows found in CSV/TSV"
        return@launch
      }
      val saved = toolsRepo.importDataTable(parsed)
      _snackbarMessage.value = "Imported table '${saved.name}' (${saved.rows.size} rows)"
      onCreated(saved)
    }
  }

  fun renameDataTable(tableId: String, newName: String) {
    viewModelScope.launch { toolsRepo.renameDataTable(tableId, newName) }
  }

  fun deleteDataTable(tableId: String) {
    viewModelScope.launch {
      toolsRepo.deleteDataTable(tableId)
      _snackbarMessage.value = "Deleted data table"
    }
  }

  fun addDataTableColumn(tableId: String, columnName: String) {
    viewModelScope.launch { toolsRepo.addDataTableColumn(tableId, columnName) }
  }

  fun removeDataTableColumn(tableId: String, columnName: String) {
    viewModelScope.launch { toolsRepo.removeDataTableColumn(tableId, columnName) }
  }

  fun upsertDataTableRow(tableId: String, rowId: String?, cells: Map<String, String>) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch { toolsRepo.upsertDataTableRow(tableId, rowId, cells) }
  }

  fun deleteDataTableRow(tableId: String, rowId: String) {
    viewModelScope.launch { toolsRepo.deleteDataTableRow(tableId, rowId) }
  }

  fun appendDataTableRows(tableId: String, rows: List<DataTableRow>, replaceExisting: Boolean) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch { toolsRepo.appendDataTableRows(tableId, rows, replaceExisting) }
  }

  fun appendGeneratedTableRows(tableId: String, count: Int) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.appendGeneratedTableRows(tableId, count)
      _snackbarMessage.value = "Generated $count row(s)"
    }
  }

  fun resetDataTableCursor(tableId: String) {
    viewModelScope.launch {
      toolsRepo.resetTableRowCursor(tableId)
    }
  }

  fun importMacros(macros: List<Macro>) {
    if (macros.isEmpty()) return
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      macros.forEach { m ->
        repository.saveMacro(m.copy(id = 0L))
      }
      _snackbarMessage.value = "Imported ${macros.size} macro(s)"
    }
  }

  fun clearLogs() {
    viewModelScope.launch {
      repository.clearLogs()
      _snackbarMessage.value = "Activity logs cleared"
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { prefsRepo.setThemeMode(mode) }
  }

  fun setDynamicColor(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setDynamicColor(enabled) }
  }

  fun completeOnboardingWithTrial() {
    viewModelScope.launch {
      accountRepo.ensureTrialInitialized()
      prefsRepo.setOnboardingCompleted(true)
      _nowMs.value = System.currentTimeMillis()
      _showAccountSheet.value = false
    }
  }

  fun completeOnboardingWithPro(pkg: PremiumPackage) {
    viewModelScope.launch {
      accountRepo.purchasePremium(pkg)
      prefsRepo.setOnboardingCompleted(true)
      _nowMs.value = System.currentTimeMillis()
      _showAccountSheet.value = false
      _snackbarMessage.value = "Welcome to PulseDroid Pro • ${pkg.title} unlocked!"
    }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setHapticsEnabled(enabled) }
  }

  fun setBackgroundEngineEnabled(enabled: Boolean) {
    if (enabled && !requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      prefsRepo.setBackgroundEngineEnabled(enabled)
      if (enabled) {
        runCatching { PulseAutomationService.start(app) }
      } else {
        PulseAutomationService.stop(app)
      }
    }
  }

  fun setShakeSensitivity(value: Float) {
    viewModelScope.launch { prefsRepo.setShakeSensitivity(value) }
  }

  fun testScreenTap(x: Float, y: Float, durationMs: Long) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val outcome = app.actionExecutor.performTap(x, y, durationMs)
      _snackbarMessage.value = outcome.message
    }
  }

  fun testScreenSwipe(sx: Float, sy: Float, ex: Float, ey: Float, durationMs: Long) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val outcome = app.actionExecutor.performSwipe(sx, sy, ex, ey, durationMs)
      _snackbarMessage.value = outcome.message
    }
  }

  fun openAccountSheet() {
    _nowMs.value = System.currentTimeMillis()
    _showAccountSheet.value = true
  }

  fun dismissAccountSheet() {
    _showAccountSheet.value = false
  }

  fun createOrUpdateAccount(fullName: String, email: String, roleType: AccountRoleType) {
    viewModelScope.launch {
      accountRepo.createOrUpdateAccount(fullName, email, roleType)
      _nowMs.value = System.currentTimeMillis()
      _snackbarMessage.value = "Account saved • 2-day free trial active"
    }
  }

  fun purchasePremium(pkg: PremiumPackage) {
    viewModelScope.launch {
      accountRepo.purchasePremium(pkg)
      _nowMs.value = System.currentTimeMillis()
      _showAccountSheet.value = false
      _snackbarMessage.value = "Unlocked ${pkg.title}!"
    }
  }

  fun simulateTrialExpired() {
    viewModelScope.launch {
      accountRepo.simulateTrialExpired()
      _nowMs.value = System.currentTimeMillis()
      _snackbarMessage.value = "2-day free trial expired — Premium required"
    }
  }

  fun resetTwoDayTrial() {
    viewModelScope.launch {
      accountRepo.resetTwoDayTrial()
      _nowMs.value = System.currentTimeMillis()
      _snackbarMessage.value = "2-day free trial reset (48h remaining)"
    }
  }

  fun signOutAccount() {
    viewModelScope.launch {
      accountRepo.signOutAccount()
      _nowMs.value = System.currentTimeMillis()
      _snackbarMessage.value = "Signed out of account"
    }
  }

  fun openToolSheet(tool: DashboardTool) {
    if (tool == DashboardTool.IMPORT_EXPORT) {
      refreshExportJson()
    }
    if (tool == DashboardTool.STOP_WATCHES) {
      _stopwatchNowMs.value = System.currentTimeMillis()
    }
    _activeToolSheet.value = tool
  }

  fun dismissToolSheet() {
    _activeToolSheet.value = null
  }

  fun refreshExportJson(): String {
    val payload = backupJson.encodeToString(PulseMacroBackup(macros = allMacros.value))
    _exportedJson.value = payload
    return payload
  }

  fun importMacrosFromJson(rawJson: String): Boolean {
    if (!requireActiveTrialOrPremium()) return false
    val trimmed = rawJson.trim()
    if (trimmed.isBlank()) {
      _snackbarMessage.value = "Paste or select macro JSON to import"
      return false
    }
    val parsedMacros: List<Macro> =
      runCatching { backupJson.decodeFromString<PulseMacroBackup>(trimmed).macros }
        .recoverCatching { backupJson.decodeFromString<List<Macro>>(trimmed) }
        .recoverCatching { listOf(backupJson.decodeFromString<Macro>(trimmed)) }
        .getOrElse {
          _snackbarMessage.value = "Invalid macro JSON format"
          return false
        }
    if (parsedMacros.isEmpty()) {
      _snackbarMessage.value = "No macros found in backup JSON"
      return false
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      parsedMacros.forEach { macro ->
        repository.saveMacro(
          macro.copy(id = 0L, runCount = 0, lastRunAt = null, createdAt = now, updatedAt = now)
        )
      }
      refreshExportJson()
      _snackbarMessage.value = "Imported ${parsedMacros.size} macro(s)"
    }
    return true
  }

  fun addActionBlock(name: String, description: String) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val defaultActions =
        listOf(
          MacroAction(
            id = UUID.randomUUID().toString(),
            type = ActionType.HAPTIC_VIBRATE,
            label = "Haptic Pulse (80ms)",
            summary = "80ms",
            params = mapOf("durationMs" to "80"),
          ),
          MacroAction(
            id = UUID.randomUUID().toString(),
            type = ActionType.SHOW_NOTIFICATION,
            label = "Block Alert",
            summary = name.ifBlank { "Action Block" },
            params =
              mapOf(
                "title" to name.ifBlank { "Action Block" },
                "message" to description.ifBlank { "Action block executed" },
              ),
          ),
        )
      toolsRepo.addActionBlock(name, description, defaultActions)
      _snackbarMessage.value = "Saved action block '${name.trim().ifBlank { "Action Block" }}'"
    }
  }

  fun runActionBlock(block: ActionBlockItem) {
    if (!requireActiveTrialOrPremium()) return
    val tempMacro =
      Macro(
        id = 0L,
        name = "Block: ${block.name}",
        description = block.description,
        category = MacroCategory.SYSTEM,
        triggers =
          listOf(
            MacroTrigger(
              id = UUID.randomUUID().toString(),
              type = TriggerType.MANUAL_QUICK,
              label = "Action Block Run",
              summary = "On-Demand",
            )
          ),
        actions = block.actions,
      )
    viewModelScope.launch {
      val log = engine.executeMacro(tempMacro, triggerSummary = "Action Block")
      _snackbarMessage.value = "${block.name}: ${log.status.name.lowercase().replace('_', ' ')}"
    }
  }

  fun deleteActionBlock(id: String) {
    viewModelScope.launch { toolsRepo.deleteActionBlock(id) }
  }

  fun upsertGlobalVariable(name: String, type: GlobalVarType, value: String) {
    viewModelScope.launch {
      toolsRepo.upsertVariable(name, type, value)
      _snackbarMessage.value = "Saved variable '${name.trim()}'"
    }
  }

  fun deleteGlobalVariable(id: String) {
    viewModelScope.launch { toolsRepo.deleteVariable(id) }
  }

  fun addStopwatch(name: String) {
    viewModelScope.launch { toolsRepo.addStopwatch(name) }
  }

  fun toggleStopwatch(id: String) {
    val now = System.currentTimeMillis()
    _stopwatchNowMs.value = now
    viewModelScope.launch { toolsRepo.toggleStopwatch(id, now) }
  }

  fun resetStopwatch(id: String) {
    viewModelScope.launch { toolsRepo.resetStopwatch(id) }
  }

  fun deleteStopwatch(id: String) {
    viewModelScope.launch { toolsRepo.deleteStopwatch(id) }
  }

  fun togglePlugin(id: String, enabled: Boolean) {
    viewModelScope.launch { toolsRepo.togglePlugin(id, enabled) }
  }

  fun addCellTowerGroup(name: String, cellIdsCsv: String) {
    viewModelScope.launch {
      toolsRepo.addCellTowerGroup(name, cellIdsCsv)
      _snackbarMessage.value = "Added cell tower group '${name.trim()}'"
    }
  }

  fun toggleCellTowerGroup(id: String, enabled: Boolean) {
    viewModelScope.launch { toolsRepo.toggleCellTowerGroup(id, enabled) }
  }

  fun toggleCellTowerState(id: String) {
    viewModelScope.launch { toolsRepo.toggleCellTowerState(id) }
  }

  fun deleteCellTowerGroup(id: String) {
    viewModelScope.launch { toolsRepo.deleteCellTowerGroup(id) }
  }

  fun addGeoFence(name: String, lat: Double, lng: Double, radiusMeters: Int) {
    viewModelScope.launch {
      toolsRepo.addGeoFence(name, lat, lng, radiusMeters)
      _snackbarMessage.value = "Added geofence '${name.trim()}'"
    }
  }

  fun toggleGeoFence(id: String, enabled: Boolean) {
    viewModelScope.launch { toolsRepo.toggleGeoFence(id, enabled) }
  }

  fun toggleGeoFencePresence(id: String) {
    viewModelScope.launch { toolsRepo.toggleGeoFencePresence(id) }
  }

  fun deleteGeoFence(id: String) {
    viewModelScope.launch { toolsRepo.deleteGeoFence(id) }
  }

  fun updateNotificationBarConfig(ongoing: Boolean?, compact: Boolean?, quickButtons: Boolean?) {
    viewModelScope.launch {
      toolsRepo.updateNotificationBarConfig(ongoing, compact, quickButtons)
    }
  }

  fun addNotificationBarSlot(label: String, macroName: String) {
    viewModelScope.launch {
      toolsRepo.addNotificationBarSlot(label, macroName)
      _snackbarMessage.value = "Pinned '${label.trim().ifBlank { "Quick Trigger" }}' to tray"
    }
  }

  fun toggleNotificationBarSlot(id: String, enabled: Boolean) {
    viewModelScope.launch { toolsRepo.toggleNotificationBarSlot(id, enabled) }
  }

  fun deleteNotificationBarSlot(id: String) {
    viewModelScope.launch { toolsRepo.deleteNotificationBarSlot(id) }
  }

  fun previewNotificationBar() {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val cfg = workspaceTools.value.notificationBar
      val activeLabels = cfg.slots.filter { it.isEnabled }.joinToString(" • ") { it.label }
      val summary =
        if (activeLabels.isBlank()) "Tray options active (${if (cfg.compactStyle) "Compact" else "Standard"})"
        else "Shortcuts: $activeLabels"
      val outcome =
        app.actionExecutor.executeAction(
          MacroAction(
            id = UUID.randomUUID().toString(),
            type = ActionType.SHOW_NOTIFICATION,
            label = "Notification Bar Preview",
            summary = summary,
            params = mapOf("title" to "PulseDroid Quick Tray", "message" to summary),
          )
        ) { engine.scriptInterpreter.execute(it) }
      _snackbarMessage.value = outcome.message
    }
  }

  fun setRemoteControlEnabled(enabled: Boolean) {
    viewModelScope.launch { toolsRepo.updateRemoteControl(isEnabled = enabled) }
  }

  fun setRemoteRequirePin(requirePin: Boolean) {
    viewModelScope.launch { toolsRepo.updateRemoteControl(requirePin = requirePin) }
  }

  fun regenerateRemoteToken() {
    val suffix = (1000..9999).random()
    val token = "PD-$suffix-SYNC"
    viewModelScope.launch {
      toolsRepo.updateRemoteControl(newToken = token)
      _snackbarMessage.value = "Rotated remote token to $token"
    }
  }

  fun addRemoteCommand(name: String, key: String, targetMacroName: String) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.addRemoteCommand(name, key, targetMacroName)
      _snackbarMessage.value = "Created remote trigger '${name.trim().ifBlank { "Remote Trigger" }}'"
    }
  }

  fun triggerRemoteCommand(cmd: RemoteCommandItem) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.incrementRemoteCommandCount(cmd.id)
      val matchedMacro =
        allMacros.value.firstOrNull { it.name.equals(cmd.targetMacroName, ignoreCase = true) }
      if (matchedMacro != null) {
        val log = engine.executeMacro(matchedMacro, triggerSummary = "Remote Command: ${cmd.commandKey}")
        _snackbarMessage.value = "Remote '${cmd.name}': ${log.status.name.lowercase()}"
      } else {
        val temp =
          Macro(
            name = "Remote: ${cmd.name}",
            description = "Executed remote key ${cmd.commandKey}",
            category = MacroCategory.SYSTEM,
            triggers =
              listOf(
                MacroTrigger(
                  id = UUID.randomUUID().toString(),
                  type = TriggerType.MANUAL_QUICK,
                  label = "Remote Key: ${cmd.commandKey}",
                  summary = cmd.targetMacroName,
                )
              ),
            actions =
              listOf(
                MacroAction(
                  id = UUID.randomUUID().toString(),
                  type = ActionType.SHOW_NOTIFICATION,
                  label = "Remote Triggered",
                  summary = cmd.name,
                  params = mapOf("title" to "Remote Control", "message" to "Executed ${cmd.name} (${cmd.targetMacroName})"),
                )
              ),
          )
        engine.executeMacro(temp, triggerSummary = "Remote Webhook")
        _snackbarMessage.value = "Executed remote command '${cmd.name}'"
      }
    }
  }

  fun deleteRemoteCommand(id: String) {
    viewModelScope.launch { toolsRepo.deleteRemoteCommand(id) }
  }

  fun addWidgetTile(title: String, macroName: String, styleLabel: String) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.addWidgetTile(title, macroName, styleLabel)
      _snackbarMessage.value = "Added widget tile '${title.trim().ifBlank { "Macro Tile" }}'"
    }
  }

  fun toggleWidgetTile(id: String, enabled: Boolean) {
    viewModelScope.launch { toolsRepo.toggleWidgetTile(id, enabled) }
  }

  fun triggerWidgetTile(tile: HomeWidgetTileItem) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val matchedMacro =
        allMacros.value.firstOrNull { it.name.equals(tile.macroName, ignoreCase = true) }
      if (matchedMacro != null) {
        val log = engine.executeMacro(matchedMacro, triggerSummary = "Widget Tile: ${tile.title}")
        _snackbarMessage.value = "Widget '${tile.title}': ${log.status.name.lowercase()}"
      } else {
        app.actionExecutor.executeAction(
          MacroAction(
            id = UUID.randomUUID().toString(),
            type = ActionType.HAPTIC_VIBRATE,
            label = "Widget Pulse",
            summary = "60ms",
            params = mapOf("durationMs" to "60"),
          )
        ) { engine.scriptInterpreter.execute(it) }
        _snackbarMessage.value = "Launched widget '${tile.title}'"
      }
    }
  }

  fun deleteWidgetTile(id: String) {
    viewModelScope.launch { toolsRepo.deleteWidgetTile(id) }
  }

  fun installSharedScene(scene: SharedSceneItem) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val macro =
        Macro(
          name = scene.title,
          description = "${scene.summary} (${scene.author})",
          category = MacroCategory.SYSTEM,
          triggers =
            listOf(
              MacroTrigger(
                id = UUID.randomUUID().toString(),
                type = TriggerType.MANUAL_QUICK,
                label = "Scene Trigger",
                summary = scene.category,
              )
            ),
          actions =
            scene.actions.map {
              it.copy(id = UUID.randomUUID().toString())
            },
        )
      repository.saveMacro(macro)
      toolsRepo.markSceneInstalled(scene.id)
      _snackbarMessage.value = "Installed scene '${scene.title}' to Macros"
    }
  }

  fun runSharedScenePreview(scene: SharedSceneItem) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val temp =
        Macro(
          name = "Scene: ${scene.title}",
          description = scene.summary,
          category = MacroCategory.SYSTEM,
          triggers =
            listOf(
              MacroTrigger(
                id = UUID.randomUUID().toString(),
                type = TriggerType.MANUAL_QUICK,
                label = "Scene Preview",
                summary = scene.author,
              )
            ),
          actions = scene.actions,
        )
      val log = engine.executeMacro(temp, triggerSummary = "Shared Scene Preview")
      _snackbarMessage.value = "Preview '${scene.title}': ${log.status.name.lowercase()}"
    }
  }

  fun shareMacroAsScene(macro: Macro) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.addSharedScene(
        title = macro.name,
        category = macro.category.label,
        summary = macro.description,
        actions = macro.actions,
      )
      _snackbarMessage.value = "Published '${macro.name}' to Shared Scenes"
    }
  }

  fun useTemplate(template: MacroTemplateItem, onInstalled: ((Long) -> Unit)? = null) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val macro =
        Macro(
          name = template.title,
          description = "${template.description} (${template.author})",
          category =
            if (template.category == MacroCategory.ALL) MacroCategory.SYSTEM else template.category,
          isEnabled = true,
          triggers =
            template.triggers.map {
              it.copy(id = UUID.randomUUID().toString())
            },
          constraints =
            template.constraints.map {
              it.copy(id = UUID.randomUUID().toString())
            },
          actions =
            template.actions.map {
              it.copy(id = UUID.randomUUID().toString())
            },
        )
      val savedId = repository.saveMacro(macro)
      toolsRepo.markTemplateUsed(template.id)
      _snackbarMessage.value = "Added '${template.title}' to Macros"
      onInstalled?.invoke(savedId)
    }
  }

  fun uploadMacroTemplate(
    macro: Macro,
    title: String,
    description: String,
    category: MacroCategory,
    authorName: String,
  ) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.uploadMacroAsTemplate(
        macro = macro,
        title = title,
        description = description,
        category = category,
        authorName = authorName,
      )
      val displayTitle = title.trim().ifBlank { macro.name }
      _snackbarMessage.value = "Uploaded '$displayTitle' to Templates"
    }
  }

  fun rateTemplate(templateId: String, stars: Int) {
    viewModelScope.launch {
      toolsRepo.rateTemplate(templateId, stars)
      _snackbarMessage.value = "Rated template $stars★"
    }
  }

  fun refreshTemplates() {
    _snackbarMessage.value = "Templates up to date"
  }

  fun createDefaultDataProfile(name: String, onCreated: (DefaultDataProfile) -> Unit) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val created = toolsRepo.createDefaultDataProfile(name)
      onCreated(created)
    }
  }

  fun renameDefaultDataProfile(profileId: String, newName: String) {
    viewModelScope.launch { toolsRepo.renameDefaultDataProfile(profileId, newName) }
  }

  fun deleteDefaultDataProfile(profileId: String) {
    viewModelScope.launch {
      toolsRepo.deleteDefaultDataProfile(profileId)
      _snackbarMessage.value = "Deleted default data profile"
    }
  }

  fun generateAllDefaultDataFields(profileId: String) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.generateAllDefaultDataFields(profileId)
      _snackbarMessage.value = "Generated all profile fields"
    }
  }

  fun generateDataProfileNow(onCreated: (DefaultDataProfile) -> Unit) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val nextIndex = workspaceTools.value.defaultDataProfiles.size + 1
      val created = toolsRepo.createGeneratedDataProfileNow("Generated Profile $nextIndex")
      _snackbarMessage.value = "Generated ${created.fields.size} profile fields"
      onCreated(created)
    }
  }

  fun importUploadedFile(
    fileName: String,
    rawText: String,
    onCreated: (workspaceId: String, groupId: String) -> Unit,
  ) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val trimmed = rawText.trim()
      if (trimmed.isBlank()) {
        _snackbarMessage.value = "Uploaded file is empty"
        return@launch
      }
      val backupPayload =
        runCatching { backupJson.decodeFromString<MyDataBackupPayload>(trimmed) }.getOrNull()
      if (
        backupPayload != null &&
          (backupPayload.defaultDataProfiles.isNotEmpty() ||
            backupPayload.groupDataWorkspaces.isNotEmpty())
      ) {
        toolsRepo.importMyDataPayload(backupPayload)
        _snackbarMessage.value =
          "Imported ${backupPayload.defaultDataProfiles.size} generated & ${backupPayload.groupDataWorkspaces.size} file group(s)"
        return@launch
      }

      val parsed = parseUploadedFileEntries(trimmed)
      if (parsed.isEmpty()) {
        _snackbarMessage.value = "No entries found in uploaded file"
        return@launch
      }
      val cleanName = fileName.trim().ifBlank { "Uploaded File" }
      val (wsId, groupId) = toolsRepo.createUploadedFileGroup(cleanName, parsed)
      _snackbarMessage.value =
        if (parsed.size == 1) "Uploaded '$cleanName' (1 entry)"
        else "Uploaded '$cleanName' (${parsed.size} entries)"
      onCreated(wsId, groupId)
    }
  }

  private fun parseUploadedFileEntries(raw: String): List<Pair<String, String>> {
    val jsonParsed =
      runCatching {
        val element = backupJson.parseToJsonElement(raw)
        extractJsonEntries(element)
      }.getOrNull()
    if (!jsonParsed.isNullOrEmpty()) return jsonParsed

    val result = mutableListOf<Pair<String, String>>()
    raw.lines().forEach { rawLine ->
      val line = rawLine.trim()
      if (line.isBlank()) return@forEach
      when {
        line.contains('\t') -> {
          val parts = line.split('\t').map { it.trim() }.filter { it.isNotBlank() }
          if (parts.size == 2) result += parts[1] to parts[0]
          else parts.forEach { result += it to "" }
        }
        line.contains('=') && !line.contains(',') -> {
          val idx = line.indexOf('=')
          val key = line.substring(0, idx).trim()
          val value = line.substring(idx + 1).trim()
          if (value.isNotBlank()) result += value to key
        }
        line.contains(':') && !line.startsWith("http", ignoreCase = true) && !line.contains(',') -> {
          val idx = line.indexOf(':')
          val key = line.substring(0, idx).trim()
          val value = line.substring(idx + 1).trim()
          if (key.isNotBlank() && value.isNotBlank() && !key.all { it.isDigit() }) {
            result += value to key
          } else {
            result += line to ""
          }
        }
        line.contains(',') || line.contains(';') -> {
          val delim = if (line.contains(',')) ',' else ';'
          val parts = line.split(delim).map { it.trim() }.filter { it.isNotBlank() }
          val looksLikeLabelValuePair =
            parts.size == 2 &&
              parts[0].firstOrNull()?.isLetter() == true &&
              parts[0].length <= 28
          if (looksLikeLabelValuePair) {
            result += parts[1] to parts[0]
          } else {
            parts.forEach { result += it to "" }
          }
        }
        else -> result += line to ""
      }
    }
    return result
  }

  private fun extractJsonEntries(element: JsonElement): List<Pair<String, String>> =
    when (element) {
      is JsonObject ->
        element.entries.mapNotNull { (key, value) ->
          val str =
            if (value is JsonPrimitive) value.contentOrNull ?: value.toString()
            else value.toString()
          val clean = str.trim()
          if (clean.isBlank()) null else clean to key
        }
      is JsonArray ->
        element.flatMap { item ->
          when (item) {
            is JsonPrimitive -> {
              val clean = (item.contentOrNull ?: item.toString()).trim()
              if (clean.isBlank()) emptyList() else listOf(clean to "")
            }
            is JsonObject -> {
              val explicitVal = item["value"] as? JsonPrimitive
              val explicitLabel = item["label"] as? JsonPrimitive
              if (explicitVal != null) {
                val v = (explicitVal.contentOrNull ?: "").trim()
                val l = (explicitLabel?.contentOrNull ?: "").trim()
                if (v.isBlank()) emptyList() else listOf(v to l)
              } else {
                extractJsonEntries(item)
              }
            }
            else -> emptyList()
          }
        }
      is JsonPrimitive -> {
        val clean = (element.contentOrNull ?: element.toString()).trim()
        if (clean.isBlank()) emptyList() else listOf(clean to "")
      }
    }

  fun upsertDefaultDataField(
    profileId: String,
    fieldId: String?,
    label: String,
    value: String,
    isSecret: Boolean? = null,
  ) {
    viewModelScope.launch {
      toolsRepo.upsertDefaultDataField(profileId, fieldId, label, value, isSecret)
    }
  }

  fun deleteDefaultDataField(profileId: String, fieldId: String) {
    viewModelScope.launch { toolsRepo.deleteDefaultDataField(profileId, fieldId) }
  }

  fun createGroupWorkspace(name: String, onCreated: (GroupDataWorkspace) -> Unit) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val created = toolsRepo.createGroupWorkspace(name)
      onCreated(created)
    }
  }

  fun renameGroupWorkspace(workspaceId: String, newName: String) {
    viewModelScope.launch { toolsRepo.renameGroupWorkspace(workspaceId, newName) }
  }

  fun deleteGroupWorkspace(workspaceId: String) {
    viewModelScope.launch {
      toolsRepo.deleteGroupWorkspace(workspaceId)
      _snackbarMessage.value = "Deleted group data collection"
    }
  }

  fun createDataGroup(workspaceId: String, groupName: String, onCreated: ((DataGroupItem) -> Unit)? = null) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val created = toolsRepo.createDataGroup(workspaceId, groupName)
      _snackbarMessage.value = "Saved group '${created.name}'"
      onCreated?.invoke(created)
    }
  }

  fun renameDataGroup(workspaceId: String, groupId: String, newName: String) {
    viewModelScope.launch { toolsRepo.renameDataGroup(workspaceId, groupId, newName) }
  }

  fun deleteDataGroup(workspaceId: String, groupId: String) {
    viewModelScope.launch {
      toolsRepo.deleteDataGroup(workspaceId, groupId)
      _snackbarMessage.value = "Deleted group"
    }
  }

  fun addGroupEntries(workspaceId: String, groupId: String, items: List<Pair<String, String>>) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      toolsRepo.addGroupEntries(workspaceId, groupId, items)
      val count = items.count { it.first.isNotBlank() }
      if (count > 0) {
        _snackbarMessage.value = if (count == 1) "Added 1 entry" else "Added $count entries"
      }
    }
  }

  fun updateGroupEntry(
    workspaceId: String,
    groupId: String,
    entryId: String,
    value: String,
    label: String,
  ) {
    viewModelScope.launch { toolsRepo.updateGroupEntry(workspaceId, groupId, entryId, value, label) }
  }

  fun toggleGroupEntryEnabled(workspaceId: String, groupId: String, entryId: String) {
    viewModelScope.launch { toolsRepo.toggleGroupEntryEnabled(workspaceId, groupId, entryId) }
  }

  fun moveGroupEntry(workspaceId: String, groupId: String, entryId: String, delta: Int) {
    viewModelScope.launch { toolsRepo.moveGroupEntry(workspaceId, groupId, entryId, delta) }
  }

  fun deleteGroupEntry(workspaceId: String, groupId: String, entryId: String) {
    viewModelScope.launch { toolsRepo.deleteGroupEntry(workspaceId, groupId, entryId) }
  }

  fun deduplicateGroupEntries(workspaceId: String, groupId: String) {
    viewModelScope.launch {
      toolsRepo.deduplicateGroupEntries(workspaceId, groupId)
      _snackbarMessage.value = "Removed duplicate entries"
    }
  }

  fun sortGroupEntries(workspaceId: String, groupId: String) {
    viewModelScope.launch {
      toolsRepo.sortGroupEntries(workspaceId, groupId)
      _snackbarMessage.value = "Sorted entries A–Z"
    }
  }

  fun clearGroupEntries(workspaceId: String, groupId: String) {
    viewModelScope.launch {
      toolsRepo.clearGroupEntries(workspaceId, groupId)
      _snackbarMessage.value = "Cleared all entries"
    }
  }

  fun exportMyDataJson(): String {
    val state = workspaceTools.value
    val payload =
      MyDataBackupPayload(
        defaultDataProfiles = state.defaultDataProfiles,
        groupDataWorkspaces = state.groupDataWorkspaces,
        dataTables = state.dataTables,
      )
    val sanitized = WorkspaceToolsRepository.sanitizeBackupPayloadForExport(payload)
    return backupJson.encodeToString(sanitized)
  }

  fun importMyDataJson(rawJson: String) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val parsed =
        runCatching { backupJson.decodeFromString<MyDataBackupPayload>(rawJson.trim()) }
      parsed
        .onSuccess { payload ->
          toolsRepo.importMyDataPayload(payload)
          _snackbarMessage.value =
            "Imported ${payload.defaultDataProfiles.size} default & ${payload.groupDataWorkspaces.size} group data set(s)"
        }
        .onFailure {
          _snackbarMessage.value = "Invalid My Data JSON format"
        }
    }
  }

  // Phase 3: Schedule CRUD & Alarm Sync

  fun saveSchedule(item: ScheduledRunItem) {
    if (!requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val result =
        if (item.isEnabled) ScheduleAlarmScheduler.scheduleWithExactness(app, item)
        else {
          ScheduleAlarmScheduler.cancel(app, item.id)
          null
        }
      toolsRepo.upsertSchedule(
        item.copy(
          nextTriggerAtMs = result?.triggerAtMs,
          isInexactAlarm = result != null && !result.isExact,
        )
      )
      _snackbarMessage.value =
        when {
          !item.isEnabled -> "Saved '${item.name}' (disabled)"
          result != null && !result.isExact -> "Scheduled '${item.name}' (may run late)"
          result != null -> "Scheduled '${item.name}'"
          else -> "Saved '${item.name}'"
        }
    }
  }

  fun toggleSchedule(scheduleId: String, enabled: Boolean) {
    if (enabled && !requireActiveTrialOrPremium()) return
    viewModelScope.launch {
      val item = workspaceTools.value.schedules.firstOrNull { it.id == scheduleId } ?: return@launch
      val result =
        if (enabled) ScheduleAlarmScheduler.scheduleWithExactness(app, item.copy(isEnabled = true))
        else {
          ScheduleAlarmScheduler.cancel(app, scheduleId)
          null
        }
      toolsRepo.upsertSchedule(
        item.copy(
          isEnabled = enabled,
          nextTriggerAtMs = result?.triggerAtMs,
          isInexactAlarm = result != null && !result.isExact,
        )
      )
    }
  }

  fun deleteSchedule(scheduleId: String) {
    viewModelScope.launch {
      ScheduleAlarmScheduler.cancel(app, scheduleId)
      toolsRepo.deleteSchedule(scheduleId)
      _snackbarMessage.value = "Deleted schedule"
    }
  }

  fun runScheduleNow(item: ScheduledRunItem) {
    if (!requireActiveTrialOrPremium()) return
    when (val parsed = RecorderPulseScriptCodec.parseFromPulseScript(item.scriptPulseText)) {
      is PulseScriptParseResult.Failure -> {
        _snackbarMessage.value = "Schedule script error: ${parsed.errors.firstOrNull()?.message.orEmpty()}"
        return
      }
      is PulseScriptParseResult.Success -> {
        if (parsed.steps.isEmpty()) {
          _snackbarMessage.value = "Schedule has no steps to run"
          return
        }
        app.actionRecorder.replaceAllSteps(parsed.steps)
        val parsedMode =
          RepeatRunMode.entries.firstOrNull { it.name.equals(item.runMode, ignoreCase = true) }
            ?: if (item.tableId != null) RepeatRunMode.TABLE_ROWS else RepeatRunMode.ONCE_PROFILE
        val parsedFailPolicy =
          RepeatFailPolicy.entries.firstOrNull {
            it.name.equals(item.failPolicy, ignoreCase = true)
          } ?: RepeatFailPolicy.SKIP
        val cfg =
          RepeatRunConfig(
            mode = parsedMode,
            profileId = item.profileId,
            tableId = item.tableId,
            startRow = item.startRow,
            endRow = item.endRow,
            generatedCount = item.generatedCount,
            untilText = item.untilText,
            failPolicy = parsedFailPolicy,
            retryCount = item.retryCount,
            clearAppDataBeforeRow = item.clearAppDataBeforeRow,
            clearAppDataPackage = item.clearAppDataPackage,
          )
        startRepeatRun(cfg)
      }
    }
  }

  fun showMessage(msg: String) {
    _snackbarMessage.value = msg
  }

  fun consumeSnackbar() {
    _snackbarMessage.value = null
  }
}
