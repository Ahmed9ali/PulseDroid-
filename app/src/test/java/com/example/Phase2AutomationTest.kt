package com.example

import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.data.preferences.DefaultDataField
import com.example.data.preferences.DefaultDataProfile
import com.example.engine.CsvTableParser
import com.example.engine.FieldType
import com.example.engine.FieldTypeMapper
import com.example.engine.PulseScriptParseResult
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.engine.RecorderPulseScriptCodec
import com.example.engine.RepeatRunConfig
import com.example.engine.RepeatRunMode
import com.example.engine.RepeatRunnerValidator
import com.example.engine.StepOnFail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase2AutomationTest {

  @Test
  fun csvParser_handlesQuotedFieldsAndTsv() {
    val csv = "dob,email,note\n1994-05-12,a@example.com,\"hello, \"\"world\"\"\"\n1996-08-20,b@example.com,simple"
    val table = CsvTableParser.parseToTable("Signups", csv, hasHeader = true)!!
    assertEquals(listOf("dob", "email", "note"), table.columns)
    assertEquals(2, table.rows.size)
    assertEquals("hello, \"world\"", table.rows[0].cells["note"])

    val roundTrip = CsvTableParser.tableToCsv(table)
    val reparsed = CsvTableParser.parseToTable("Copy", roundTrip, hasHeader = true)!!
    assertEquals(table.rows[0].cells["note"], reparsed.rows[0].cells["note"])

    val tsv = "email\tphone\ntest@example.com\t5550199"
    val tsvTable = CsvTableParser.parseToTable("TsvTest", tsv, hasHeader = true)!!
    assertEquals(listOf("email", "phone"), tsvTable.columns)
    assertEquals("5550199", tsvTable.rows[0].cells["phone"])
  }

  @Test
  fun fieldTypeMapper_mapsColumnsAndProtectsSecrets() {
    assertEquals(FieldType.EMAIL, FieldTypeMapper.classifyColumnName("Email Address"))
    assertTrue(FieldTypeMapper.isSecretColumn("Password"))
    assertTrue(FieldTypeMapper.isSecretColumn("OTP Code"))
    assertFalse(FieldTypeMapper.isSecretColumn("Phone Number"))

    val step =
      RecordedStep(
        kind = RecordedStepKind.INPUT_TEXT,
        label = "Type Email",
        summary = "",
        fieldType = FieldType.EMAIL.key,
        columnMapping = "work_mail",
      )
    val row = DataTableRow(cells = mapOf("email" to "fallback@example.com", "work_mail" to "work@example.com"))
    assertEquals("work_mail", FieldTypeMapper.findMatchingColumn(step, listOf("email", "work_mail")))
    assertEquals(
      "work@example.com",
      FieldTypeMapper.resolveValueFromRow(step, row, listOf("email", "work_mail")),
    )

    // Mapped column with blank cell returns null rather than silently using profile fallback
    val blankRow = DataTableRow(cells = mapOf("work_mail" to ""))
    val profile = DefaultDataProfile(name = "P", fields = listOf(DefaultDataField(label = "Email", value = "p@x.com")))
    assertNull(FieldTypeMapper.resolveValueFromRow(step, blankRow, listOf("work_mail"), profile))
  }

  @Test
  fun repeatRunnerValidator_flagsMissingRowsAndSupportsRanges() {
    val table =
      DataTableItem(
        name = "Signups",
        columns = listOf("email", "phone"),
        rows =
          listOf(
            DataTableRow(id = "r1", cells = mapOf("email" to "one@x.com", "phone" to "111")),
            DataTableRow(id = "r2", cells = mapOf("email" to "two@x.com", "phone" to "")),
            DataTableRow(id = "r3", cells = mapOf("email" to "", "phone" to "333")),
          ),
      )
    val steps =
      listOf(
        RecordedStep(
          kind = RecordedStepKind.INPUT_TEXT,
          label = "Type Email",
          summary = "",
          fieldType = FieldType.EMAIL.key,
        ),
        RecordedStep(
          kind = RecordedStepKind.INPUT_TEXT,
          label = "Type Phone",
          summary = "",
          fieldType = FieldType.PHONE.key,
        ),
      )

    val allIndices =
      RepeatRunnerValidator.selectedRowIndices(
        table,
        RepeatRunConfig(mode = RepeatRunMode.TABLE_ROWS),
      )
    assertEquals(listOf(0, 1, 2), allIndices)

    val issues = RepeatRunnerValidator.validateTableRows(steps, table, allIndices)
    assertEquals(2, issues.size)
    assertEquals(1, issues[0].rowIndex)
    assertEquals(listOf("phone"), issues[0].missingColumns)
    assertEquals(2, issues[1].rowIndex)
    assertEquals(listOf("email"), issues[1].missingColumns)
  }

  @Test
  fun pulseScriptCodec_roundTripsAndMasksSecretsAndReportsLineNumbers() {
    val steps =
      listOf(
        RecordedStep(
          kind = RecordedStepKind.APP_SWITCH,
          label = "Open app",
          summary = "",
          packageName = "com.example.target",
        ),
        RecordedStep(
          kind = RecordedStepKind.INPUT_TEXT,
          label = "Type Email",
          summary = "",
          fieldType = FieldType.EMAIL.key,
          columnMapping = "email",
          viewId = "com.example.target:id/email",
          timeoutMs = 10_000L,
        ),
        RecordedStep(
          kind = RecordedStepKind.INPUT_TEXT,
          label = "Password field",
          summary = "",
          fieldType = FieldType.PASSWORD.key,
          isSecret = true,
          fixedValue = "SuperSecret123!",
          onFail = StepOnFail.RETRY.name,
          onFailRetryCount = 3,
        ),
        RecordedStep(
          kind = RecordedStepKind.WAIT_FOR_ELEMENT,
          label = "Wait Welcome",
          summary = "",
          waitText = "Welcome",
          onFail = StepOnFail.SKIP.name,
        ),
        RecordedStep(
          kind = RecordedStepKind.FIXED_DELAY,
          label = "Delay 1500ms",
          summary = "",
          fixedDelayMs = 1_500L,
        ),
        RecordedStep(
          kind = RecordedStepKind.PAUSE_FOR_USER,
          label = "Pause for User",
          summary = "",
          pauseMessage = "Solve captcha",
        ),
        RecordedStep(
          kind = RecordedStepKind.SYSTEM_ACTION,
          label = "Press Enter",
          summary = "",
          systemActionType = "PRESS_ENTER",
          enabled = false,
        ),
      )

    val script = RecorderPulseScriptCodec.serializeToPulseScript(steps)
    // Secret must NEVER appear in PulseScript Code View
    assertFalse(script.contains("SuperSecret123!"))
    assertTrue(script.contains("secret"))
    assertTrue(script.contains("onfail=retry(3)"))
    assertTrue(script.contains("onfail=skip"))
    assertTrue(script.contains("disabled"))

    val parsed = RecorderPulseScriptCodec.parseFromPulseScript(script, steps)
    assertTrue(parsed is PulseScriptParseResult.Success)
    val resultSteps = (parsed as PulseScriptParseResult.Success).steps
    assertEquals(steps.size, resultSteps.size)
    assertEquals("com.example.target", resultSteps[0].packageName)
    assertEquals("email", resultSteps[1].columnMapping)
    assertEquals(10_000L, resultSteps[1].timeoutMs)
    assertTrue(resultSteps[2].isSecret)
    assertEquals("", resultSteps[2].fixedValue)
    assertEquals(StepOnFail.RETRY, resultSteps[2].resolvedOnFail)
    assertEquals(3, resultSteps[2].onFailRetryCount)
    assertEquals(1_500L, resultSteps[4].fixedDelayMs)
    assertEquals("Solve captcha", resultSteps[5].pauseMessage)
    assertFalse(resultSteps[6].enabled)

    // Verify exact 1-based line number error reporting
    val bad = "open \"com.app\"\n// comment\nbadcmd something\ndelay nope"
    val fail = RecorderPulseScriptCodec.parseFromPulseScript(bad)
    assertTrue(fail is PulseScriptParseResult.Failure)
    val errs = (fail as PulseScriptParseResult.Failure).errors
    assertEquals(2, errs.size)
    assertEquals(3, errs[0].lineNumber)
    assertEquals(4, errs[1].lineNumber)
  }
}
