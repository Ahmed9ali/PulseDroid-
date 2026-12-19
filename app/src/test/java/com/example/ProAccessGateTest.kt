package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.AccountPlanStatus
import com.example.data.preferences.AccountProfile
import com.example.data.preferences.TWO_DAYS_MILLIS
import com.example.domain.model.ActionType
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.domain.model.MacroCategory
import com.example.engine.AutomationEngine
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProAccessGateTest {

  @Test
  fun accountProfile_expiresAfterTwoDaysUnlessPremium() {
    val startMs = 1_000_000L
    val active = AccountProfile(trialStartedAtMs = startMs, isPremium = false)
    assertFalse(active.isTrialExpired(startMs + TWO_DAYS_MILLIS - 1_000L))
    assertEquals(AccountPlanStatus.FREE_TRIAL, active.status(startMs + TWO_DAYS_MILLIS - 1_000L))

    assertTrue(active.isTrialExpired(startMs + TWO_DAYS_MILLIS))
    assertEquals(AccountPlanStatus.TRIAL_EXPIRED, active.status(startMs + TWO_DAYS_MILLIS))

    val pro = AccountProfile(trialStartedAtMs = startMs, isPremium = true)
    assertFalse(pro.isTrialExpired(startMs + TWO_DAYS_MILLIS * 100L))
    assertEquals(AccountPlanStatus.PREMIUM, pro.status(startMs + TWO_DAYS_MILLIS * 100L))
  }

  @Test
  fun automationEngine_blocksMacroExecutionWhenProAccessDenied() = runTest {
    val app = ApplicationProvider.getApplicationContext<PulseApplication>()
    val blockedEngine =
      AutomationEngine(
        repository = app.macroRepository,
        executor = app.actionExecutor,
        workspaceToolsRepository = app.workspaceToolsRepository,
        accountAccessCheck = { false },
      )
    val macro =
      Macro(
        id = 999L,
        name = "Test Pro Gate Macro",
        description = "Should be blocked after trial expiry",
        category = MacroCategory.SYSTEM,
        actions =
          listOf(
            MacroAction(
              id = "a1",
              type = ActionType.SET_VARIABLE,
              label = "Set Var",
              summary = "x=1",
              params = mapOf("varName" to "x", "op" to "SET", "value" to "1"),
            )
          ),
      )

    val log = blockedEngine.executeMacro(macro, triggerSummary = "Unit Test")
    assertEquals(ExecutionStatus.SKIPPED_CONSTRAINT, log.status)
    assertTrue(log.details.contains("PulseDroid Pro required"))
  }

  @Test
  fun automationEngine_allowsMacroExecutionWhenProAccessGranted() = runTest {
    val app = ApplicationProvider.getApplicationContext<PulseApplication>()
    val allowedEngine =
      AutomationEngine(
        repository = app.macroRepository,
        executor = app.actionExecutor,
        workspaceToolsRepository = app.workspaceToolsRepository,
        accountAccessCheck = { true },
      )
    val macro =
      Macro(
        id = 0L,
        name = "Test Allowed Macro",
        description = "Should run when trial or Pro is active",
        category = MacroCategory.SYSTEM,
        actions =
          listOf(
            MacroAction(
              id = "a1",
              type = ActionType.SET_VARIABLE,
              label = "Set Var",
              summary = "x=1",
              params = mapOf("varName" to "x", "op" to "SET", "value" to "1"),
            )
          ),
      )

    val log = allowedEngine.executeMacro(macro, triggerSummary = "Unit Test")
    assertEquals(ExecutionStatus.SUCCESS, log.status)
  }
}
