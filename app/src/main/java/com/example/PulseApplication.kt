package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.preferences.AccountRepository
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.preferences.WorkspaceToolsRepository
import com.example.data.repository.MacroRepository
import com.example.engine.ActionRecorderEngine
import com.example.engine.AutomationEngine
import com.example.engine.SystemActionExecutor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PulseApplication : Application() {
  private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
  val macroRepository: MacroRepository by lazy { MacroRepository(database, this) }
  val preferencesRepository: UserPreferencesRepository by lazy {
    UserPreferencesRepository(this)
  }
  val accountRepository: AccountRepository by lazy { AccountRepository(this) }
  val workspaceToolsRepository: WorkspaceToolsRepository by lazy {
    WorkspaceToolsRepository(this)
  }
  val actionExecutor: SystemActionExecutor by lazy { SystemActionExecutor(this) }
  val actionRecorder: ActionRecorderEngine by lazy { ActionRecorderEngine() }
  val automationEngine: AutomationEngine by lazy {
    AutomationEngine(
      repository = macroRepository,
      executor = actionExecutor,
      workspaceToolsRepository = workspaceToolsRepository,
      accountAccessCheck = { accountRepository.hasProAccess() },
    )
  }

  override fun onCreate() {
    super.onCreate()
    com.example.engine.ShizukuBridge.init(this)
    actionExecutor.ensureNotificationChannels()
    appScope.launch {
      accountRepository.ensureTrialInitialized()
      macroRepository.ensureSeeded()
    }
    appScope.launch {
      accountRepository.accountFlow.collect {}
    }
  }
}
