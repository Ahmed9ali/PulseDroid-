package com.example

import com.example.domain.model.ActionType
import com.example.domain.model.Macro
import com.example.domain.model.MacroTrigger
import com.example.domain.model.TriggerType
import com.example.engine.ActionRecorderEngine
import com.example.engine.FieldType
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.engine.StepOnFail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecorderToMacroRoundTripTest {

  @Test
  fun threeRecordedStepsConvertToThreeActionsAndRoundTripMetadata() {
    val engine = ActionRecorderEngine()
    val steps =
      listOf(
        RecordedStep(
          id = "s1",
          kind = RecordedStepKind.INPUT_TEXT,
          label = "Type Email",
          summary = "email field",
          params = mapOf("viewId" to "com.example:id/email", "text" to "plain@example.com"),
          delayBeforeMs = 1_200L,
          fieldType = FieldType.EMAIL.key,
          viewId = "com.example:id/email",
          hint = "Email address",
          contentDescription = "Email input",
          editableIndex = 0,
          timeoutMs = 12_000L,
          onFail = StepOnFail.RETRY.name,
          onFailRetryCount = 3,
          columnMapping = "email",
        ),
        RecordedStep(
          id = "s2",
          kind = RecordedStepKind.INPUT_TEXT,
          label = "Type Password",
          summary = "password field",
          params = mapOf("viewId" to "com.example:id/pw", "text" to "TopSecret123!"),
          delayBeforeMs = 900L,
          fieldType = FieldType.PASSWORD.key,
          viewId = "com.example:id/pw",
          hint = "Password",
          contentDescription = "Password input",
          editableIndex = 1,
          isSecret = true,
          fixedValue = "TopSecret123!",
          timeoutMs = 15_000L,
          onFail = StepOnFail.JUMP.name,
          onFailJumpStepIndex = 2,
        ),
        RecordedStep(
          id = "s3",
          kind = RecordedStepKind.CLICK_TEXT,
          label = "Click Sign In",
          summary = "Sign In button",
          params = mapOf("targetText" to "Sign In"),
          delayBeforeMs = 800L,
          timeoutMs = 6_000L,
          onFail = StepOnFail.SKIP.name,
        ),
      )

    val actions = engine.toMacroActions(steps, includeInterStepDelays = false)
    assertEquals("3 recorded steps must produce exactly 3 macro actions", 3, actions.size)

    // Verify secret text and fixedValue are never stored in MacroAction params
    val secretParams = actions[1].params
    assertEquals("true", secretParams["isSecret"])
    assertNull(secretParams["text"])
    assertNull(secretParams["fixedValue"])
    assertFalse(actions[1].label.contains("TopSecret123!"))

    // Round-trip back into RecordedStep list for Step Editor / Repeat Runner
    val roundTripped = engine.fromMacroActions(actions)
    assertEquals(3, roundTripped.size)

    val emailStep = roundTripped[0]
    assertEquals(RecordedStepKind.INPUT_TEXT, emailStep.kind)
    assertEquals(FieldType.EMAIL.key, emailStep.fieldType)
    assertEquals("com.example:id/email", emailStep.viewId)
    assertEquals("Email address", emailStep.hint)
    assertEquals("Email input", emailStep.contentDescription)
    assertEquals(0, emailStep.editableIndex)
    assertEquals(12_000L, emailStep.timeoutMs)
    assertEquals(StepOnFail.RETRY.name, emailStep.onFail)
    assertEquals(3, emailStep.onFailRetryCount)
    assertEquals("email", emailStep.columnMapping)

    val pwStep = roundTripped[1]
    assertTrue(pwStep.isSecret)
    assertEquals(FieldType.PASSWORD.key, pwStep.fieldType)
    assertEquals(15_000L, pwStep.timeoutMs)
    assertEquals(StepOnFail.JUMP.name, pwStep.onFail)
    assertEquals(2, pwStep.onFailJumpStepIndex)
    assertEquals("", pwStep.fixedValue)

    val clickStep = roundTripped[2]
    assertEquals(RecordedStepKind.CLICK_TEXT, clickStep.kind)
    assertEquals(6_000L, clickStep.timeoutMs)
    assertEquals(StepOnFail.SKIP.name, clickStep.onFail)
    assertEquals(ActionType.CLICK_NODE_BY_TEXT, actions[2].type)
  }

  @Test
  fun legacyTimeIntervalTriggerMacroRemainsValid() {
    val macro =
      Macro(
        name = "Morning Routine",
        description = "Old saved schedule trigger macro",
        triggers =
          listOf(
            MacroTrigger(
              id = "t1",
              type = TriggerType.TIME_INTERVAL,
              label = "At 08:00:00 AM",
              summary = "Daily schedule (08:00:00)",
              params = mapOf("scheduleMode" to "CLOCK", "hour" to "8", "minute" to "0", "second" to "0"),
            )
          ),
        actions = emptyList(),
      )
    assertEquals(TriggerType.TIME_INTERVAL, macro.triggers.single().type)
    assertEquals("", macro.dataSourceType)
    assertEquals("", macro.dataSourceId)
  }
}
