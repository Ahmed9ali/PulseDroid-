package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.PulseApplication
import com.example.data.preferences.AccountProfile
import com.example.data.preferences.AccountRoleType
import com.example.data.preferences.PremiumPackage
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.domain.model.CustomScript
import com.example.domain.model.ExecutionLog
import com.example.domain.model.Macro
import com.example.domain.model.MacroCategory
import com.example.engine.PulseAccessibilityService
import com.example.engine.PulseAutomationService
import com.example.engine.RunningMacroBanner
import com.example.engine.ScriptExecutionResult
import com.example.engine.SystemDiagnostics
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ScriptConsoleState(
  val isRunning: Boolean = false,
  val result: ScriptExecutionResult? = null,
)

class PulseMacroViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as PulseApplication
  private val repository = app.macroRepository
  private val prefsRepo = app.preferencesRepository
  private val accountRepo = app.accountRepository
  private val engine = app.automationEngine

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

  val userPreferences: StateFlow<UserPreferences> =
    prefsRepo.preferences.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      UserPreferences(),
    )

  val accountProfile: StateFlow<AccountProfile> =
    accountRepo.accountFlow.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      AccountProfile(),
    )

  private val _nowMs = MutableStateFlow(System.currentTimeMillis())
  val nowMs: StateFlow<Long> = _nowMs.asStateFlow()

  private val _showAccountSheet = MutableStateFlow(false)
  val showAccountSheet: StateFlow<Boolean> = _showAccountSheet.asStateFlow()

  val runningMacro: StateFlow<RunningMacroBanner?> = engine.runningMacro
  val lastRunOutcome: StateFlow<ExecutionLog?> = engine.lastRunOutcome
  val isServiceRunning: StateFlow<Boolean> = PulseAutomationService.isRunning
  val isAccessibilityConnected: StateFlow<Boolean> = PulseAccessibilityService.isConnected

  val isRecordingActions: StateFlow<Boolean> = app.actionRecorder.isRecording
  val recordedSteps = app.actionRecorder.recordedSteps
  val isReplayingRecording: StateFlow<Boolean> = app.actionRecorder.isReplaying
  val playbackCursor = app.actionRecorder.playbackCursor

  private val _recorderSandboxText = MutableStateFlow("")
  val recorderSandboxText: StateFlow<String> = _recorderSandboxText.asStateFlow()

  private val _diagnostics = MutableStateFlow(app.actionExecutor.readDiagnostics())
  val diagnostics: StateFlow<SystemDiagnostics> = _diagnostics.asStateFlow()

  private val _scriptConsole = MutableStateFlow(ScriptConsoleState())
  val scriptConsole: StateFlow<ScriptConsoleState> = _scriptConsole.asStateFlow()

  private val _snackbarMessage = MutableStateFlow<String?>(null)
  val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

  init {
    viewModelScope.launch {
      repository.ensureSeeded()
      accountRepo.ensureTrialInitialized()
      prefsRepo.preferences.collect { prefs ->
        if (prefs.backgroundEngineEnabled && !PulseAutomationService.isRunning.value) {
          runCatching { PulseAutomationService.start(app) }
        }
      }
    }
    viewModelScope.launch {
      while (isActive) {
        _nowMs.value = System.currentTimeMillis()
        delay(30_000L)
      }
    }
  }

  fun refreshDiagnostics() {
    _diagnostics.value = app.actionExecutor.readDiagnostics()
  }

  fun selectCategory(category: MacroCategory) {
    _selectedCategory.value = category
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun toggleMacro(macro: Macro, enabled: Boolean) {
    viewModelScope.launch { repository.toggleMacro(macro.id, enabled) }
  }

  private fun requireActiveTrialOrPremium(): Boolean {
    val now = System.currentTimeMillis()
    _nowMs.value = now
    if (accountProfile.value.isTrialExpired(now)) {
      _showAccountSheet.value = true
      _snackbarMessage.value = "2-day free trial ended — purchase Premium to continue"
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
    viewModelScope.launch {
      val id = repository.saveMacro(macro)
      onSaved(id)
    }
  }

  fun duplicateMacro(macro: Macro) {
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
    app.actionRecorder.startRecording(clearPrevious)
    _snackbarMessage.value = "Action recording started — interact anywhere"
  }

  fun stopActionRecording() {
    app.actionRecorder.stopRecording()
    _snackbarMessage.value = "Recorded ${recordedSteps.value.size} action step(s)"
  }

  fun clearRecordedSteps() {
    app.actionRecorder.clearSteps()
  }

  fun removeRecordedStep(id: String) {
    app.actionRecorder.removeStep(id)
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
    app.actionRecorder.replaySteps(
      executor = app.actionExecutor,
      onLogResult = { log -> repository.logExecution(log) },
      onInteractiveTextEcho = { text -> _recorderSandboxText.value = text },
      onComplete = { msg -> _snackbarMessage.value = msg },
    )
  }

  fun stopRecordingReplay() {
    app.actionRecorder.stopReplay()
  }

  fun saveRecordingAsMacro(name: String, onSaved: (Long) -> Unit = {}) {
    val macro = app.actionRecorder.buildMacroFromRecording(name)
    saveMacro(macro) { id ->
      _snackbarMessage.value = "Saved macro '${macro.name}'"
      onSaved(id)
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

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setHapticsEnabled(enabled) }
  }

  fun setBackgroundEngineEnabled(enabled: Boolean) {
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
    viewModelScope.launch {
      val outcome = app.actionExecutor.performTap(x, y, durationMs)
      _snackbarMessage.value = outcome.message
    }
  }

  fun testScreenSwipe(sx: Float, sy: Float, ex: Float, ey: Float, durationMs: Long) {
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

  fun consumeSnackbar() {
    _snackbarMessage.value = null
  }
}
