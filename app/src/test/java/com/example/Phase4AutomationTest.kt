package com.example

import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.domain.model.ActionType
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import com.example.engine.MacroBackupCodec
import com.example.engine.MacroCodeParseResult
import com.example.engine.MyDataFillHelper
import com.example.engine.SecretVault
import com.example.ui.components.ExtendedActionConfigState
import com.example.ui.components.buildExtendedMacroAction
import com.example.ui.components.populateExtendedActionConfigState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase4AutomationTest {

  @Test
  fun nextRowCursor_selectsAndWrapsAround() {
    val table =
      DataTableItem(
        id = "tbl_seq",
        name = "Users",
        columns = listOf("Email"),
        rows =
          listOf(
            DataTableRow(id = "r1", cells = mapOf("Email" to "one@example.com")),
            DataTableRow(id = "r2", cells = mapOf("Email" to "two@example.com")),
            DataTableRow(id = "r3", cells = mapOf("Email" to "three@example.com")),
          ),
      )

    val row1 = MyDataFillHelper.resolveRow(table, "NEXT_ROW", cursorOneBased = 1)!!
    assertEquals(1, row1.second)
    assertEquals("one@example.com", row1.first.cells["Email"])
    assertEquals(2, MyDataFillHelper.nextCursorAfter(table, row1.second))

    val row3 = MyDataFillHelper.resolveRow(table, "NEXT_ROW", cursorOneBased = 3)!!
    assertEquals(3, row3.second)
    assertEquals("three@example.com", row3.first.cells["Email"])
    assertEquals(1, MyDataFillHelper.nextCursorAfter(table, row3.second))

    val clamped = MyDataFillHelper.resolveRow(table, "NEXT_ROW", cursorOneBased = 99)!!
    assertEquals(3, clamped.second)
    assertEquals(1, MyDataFillHelper.nextCursorAfter(table, clamped.second))
  }

  @Test
  fun backupCodec_exportRedactsSecretsAndRoundTripsJson() {
    val macro =
      Macro(
        name = "Login & Webhook",
        description = "Test backup",
        actions =
          listOf(
            MacroAction(
              id = "a1",
              type = ActionType.INPUT_TEXT,
              label = "Type Password",
              summary = "Secret",
              params = mapOf("text" to "super-secret-pw", "isSecret" to "true"),
            ),
            MacroAction(
              id = "a2",
              type = ActionType.HTTP_REQUEST,
              label = "POST Event",
              summary = "https://example.com/hook",
              params =
                mapOf(
                  "method" to "POST",
                  "url" to "https://example.com/hook",
                  "headers" to "Authorization: Bearer tok_12345",
                  "body" to "{\"ok\":true}",
                ),
            ),
            MacroAction(
              id = "a3",
              type = ActionType.READ_AND_FILL_MY_DATA,
              label = "Fill Email",
              summary = "Next Row",
              params =
                mapOf(
                  "sourceType" to "TABLE",
                  "sourceId" to "tbl_seq",
                  "rowMode" to "NEXT_ROW",
                  "placeholder" to "Enter email",
                ),
            ),
          ),
      )

    val exported = MacroBackupCodec.exportMacroJson(macro)
    assertFalse(exported.contains("super-secret-pw"))
    assertFalse(exported.contains("tok_12345"))
    assertTrue(exported.contains(SecretVault.EXPORT_PLACEHOLDER))

    val imported = MacroBackupCodec.importMacrosJson(exported).getOrThrow()
    assertEquals(1, imported.size)
    assertEquals("Login & Webhook", imported.first().name)
    assertEquals(3, imported.first().actions.size)
    assertEquals("NEXT_ROW", imported.first().actions[2].params["rowMode"])
  }

  @Test
  fun codeView_roundTripsDisabledAndEscapedParams_andReportsLineErrors() {
    val actions =
      listOf(
        MacroAction(
          id = "1",
          type = ActionType.CLICK_NODE_BY_TEXT,
          label = "Tap A | B",
          summary = "Match",
          params = mapOf("targetText" to "Yes; Confirm"),
          isEnabled = true,
        ),
        MacroAction(
          id = "2",
          type = ActionType.WAIT_DELAY,
          label = "Pause",
          summary = "1s",
          params = mapOf("delayMs" to "1000"),
          isEnabled = false,
        ),
      )

    val code = MacroBackupCodec.actionsToCode(actions)
    val parsed = MacroBackupCodec.parseCodeToActions(code)
    assertTrue(parsed is MacroCodeParseResult.Success)
    val list = (parsed as MacroCodeParseResult.Success).actions
    assertEquals(2, list.size)
    assertEquals("Tap A | B", list[0].label)
    assertEquals("Yes; Confirm", list[0].params["targetText"])
    assertTrue(list[0].isEnabled)
    assertEquals(ActionType.WAIT_DELAY, list[1].type)
    assertFalse(list[1].isEnabled)

    val badType =
      MacroBackupCodec.parseCodeToActions("# comment\nWAIT_DELAY | ok | delayMs=500\nNO_SUCH_ACTION | x\n")
    assertTrue(badType is MacroCodeParseResult.Failure)
    assertEquals(3, (badType as MacroCodeParseResult.Failure).lineNumber)

    val badParam = MacroBackupCodec.parseCodeToActions("WAIT_DELAY | ok | missingEquals")
    assertTrue(badParam is MacroCodeParseResult.Failure)
    assertEquals(1, (badParam as MacroCodeParseResult.Failure).lineNumber)
  }

  @Test
  fun populateExtendedActionConfigState_hydratesCoreExtendedActions() {
    val myDataState = ExtendedActionConfigState().apply {
      myDataSourceType = "TABLE"
      myDataSourceId = "tbl_1"
      myDataSourceName = "Signups"
      myDataTargetMode = "PLACEHOLDER"
      myDataRowMode = "NEXT_ROW"
      myDataFieldName = "Email"
      myDataPlaceholder = "Work email"
      fallbackToClipboard = true
      saveToVar = "last_email"
      persistGlobal = true
    }
    val myDataAction = buildExtendedMacroAction("m1", ActionType.READ_AND_FILL_MY_DATA, myDataState)
    val restoredMyData = ExtendedActionConfigState()
    populateExtendedActionConfigState(restoredMyData, myDataAction)
    assertEquals("NEXT_ROW", restoredMyData.myDataRowMode)
    assertEquals("Work email", restoredMyData.myDataPlaceholder)
    assertTrue(restoredMyData.fallbackToClipboard)
    assertEquals("last_email", restoredMyData.saveToVar)
    assertTrue(restoredMyData.persistGlobal)

    val ocrState = ExtendedActionConfigState().apply {
      ocrMode = "ACCESSIBILITY"
      saveToVar = "screen_dump"
      persistGlobal = true
    }
    val ocrAction = buildExtendedMacroAction("o1", ActionType.SCREEN_TEXT_OCR, ocrState)
    val restoredOcr = ExtendedActionConfigState()
    populateExtendedActionConfigState(restoredOcr, ocrAction)
    assertEquals("ACCESSIBILITY", restoredOcr.ocrMode)
    assertEquals("screen_dump", restoredOcr.saveToVar)
    assertTrue(restoredOcr.persistGlobal)

    val ifAction =
      MacroAction(
        id = "i1",
        type = ActionType.IF_CONDITION,
        label = "If",
        summary = "",
        params =
          mapOf(
            "conditionType" to "VAR_EQUALS",
            "operandA" to "status",
            "operandB" to "done",
            "skipCount" to "3",
          ),
      )
    val restoredIf = ExtendedActionConfigState()
    populateExtendedActionConfigState(restoredIf, ifAction)
    assertEquals("VAR_EQUALS", restoredIf.conditionType)
    assertEquals("status", restoredIf.opA)
    assertEquals("done", restoredIf.opB)
    assertEquals("3", restoredIf.skipCount)

    val httpAction =
      MacroAction(
        id = "h1",
        type = ActionType.HTTP_REQUEST,
        label = "HTTP",
        summary = "",
        params =
          mapOf(
            "method" to "PUT",
            "url" to "https://api.example.com/item",
            "headers" to "X-Test: 1",
            "body" to "{\"v\":2}",
            "saveToVar" to "resp",
          ),
      )
    val restoredHttp = ExtendedActionConfigState()
    populateExtendedActionConfigState(restoredHttp, httpAction)
    assertEquals("PUT", restoredHttp.httpMethod)
    assertEquals("https://api.example.com/item", restoredHttp.httpUrl)
    assertEquals("resp", restoredHttp.saveToVar)

    val fileAction =
      MacroAction(
        id = "f1",
        type = ActionType.FILE_OPERATION,
        label = "File",
        summary = "",
        params =
          mapOf(
            "fileMode" to "APPEND",
            "fileName" to "log.txt",
            "content" to "hello",
            "saveToVar" to "out",
          ),
      )
    val restoredFile = ExtendedActionConfigState()
    populateExtendedActionConfigState(restoredFile, fileAction)
    assertEquals("APPEND", restoredFile.fileMode)
    assertEquals("log.txt", restoredFile.fileName)
    assertEquals("hello", restoredFile.fileContent)
  }
}
