package com.example

import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.data.preferences.DefaultDataField
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.WorkspaceToolsState
import com.example.domain.model.ActionType
import com.example.engine.MyDataFieldPair
import com.example.engine.MyDataFillHelper
import com.example.ui.components.EXTENDED_ACTION_TYPES
import com.example.ui.components.ExtendedActionConfigState
import com.example.ui.components.buildExtendedMacroAction
import com.example.ui.components.isExtendedActionValid
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MyDataFillTest {

  private fun sampleState(): WorkspaceToolsState {
    val table =
      DataTableItem(
        id = "tbl_1",
        name = "Signups",
        columns = listOf("Full Name", "Email", "Password"),
        secretColumns = setOf("Password"),
        rows =
          listOf(
            DataTableRow(
              id = "r1",
              cells = mapOf("Full Name" to "Ava Patel", "Email" to "ava@example.com", "Password" to "s3cr3t1"),
            ),
            DataTableRow(
              id = "r2",
              cells = mapOf("Full Name" to "Leo Park", "Email" to "leo@example.com", "Password" to "s3cr3t2"),
            ),
          ),
      )
    val profile =
      DefaultDataProfile(
        id = "prof_1",
        name = "Work",
        fields =
          listOf(
            DefaultDataField(label = "Email", value = "work@example.com", isSecret = false),
            DefaultDataField(label = "API Key", value = "ak_123", isSecret = true),
          ),
      )
    return WorkspaceToolsState(dataTables = listOf(table), defaultDataProfiles = listOf(profile))
  }

  @Test
  fun resolveRow_supportsFirstLastIndexAndRandom() {
    val table = sampleState().dataTables.first()
    assertEquals(1, MyDataFillHelper.resolveRow(table, "FIRST")!!.second)
    assertEquals(2, MyDataFillHelper.resolveRow(table, "LAST")!!.second)
    assertEquals("leo@example.com", MyDataFillHelper.resolveRow(table, "INDEX", 2)!!.first.cells["Email"])
    assertEquals(2, MyDataFillHelper.resolveRow(table, "INDEX", 99)!!.second)
    val rnd = MyDataFillHelper.resolveRow(table, "RANDOM", random = Random(42))
    assertNotNull(rnd)
    assertTrue(rnd!!.second in 1..2)
  }

  @Test
  fun resolveSingleEntry_fetchesTableAndProfileAndFlagsSecrets() {
    val state = sampleState()
    val emailEntry = MyDataFillHelper.resolveSingleEntry(state, "TABLE", "tbl_1", "email", "INDEX", 2)
    assertNotNull(emailEntry)
    assertEquals("leo@example.com", emailEntry!!.rawValue)
    assertFalse(emailEntry.isSecret)
    assertEquals(2, emailEntry.rowNumberOneBased)

    val pwdEntry = MyDataFillHelper.resolveSingleEntry(state, "TABLE", "tbl_1", "Password", "FIRST")
    assertNotNull(pwdEntry)
    assertTrue(pwdEntry!!.isSecret)

    val profSecret = MyDataFillHelper.resolveSingleEntry(state, "PROFILE", "prof_1", "API Key")
    assertNotNull(profSecret)
    assertEquals("ak_123", profSecret!!.rawValue)
    assertTrue(profSecret.isSecret)

    assertNull(MyDataFillHelper.resolveSingleEntry(state, "TABLE", "missing", "Email"))
  }

  @Test
  fun matchFieldForPlaceholder_matchesExactContainsAndSemanticHints() {
    val fields =
      listOf(
        MyDataFieldPair("Full Name", "Ava Patel", false),
        MyDataFieldPair("Email", "ava@example.com", false),
        MyDataFieldPair("Password", "secret", true),
      )
    assertEquals(
      "Email",
      MyDataFillHelper.matchFieldForPlaceholder(listOf("Email"), fields)?.label,
    )
    assertEquals(
      "Email",
      MyDataFillHelper.matchFieldForPlaceholder(listOf("Enter your email address"), fields)?.label,
    )
    assertEquals(
      "Password",
      MyDataFillHelper.matchFieldForPlaceholder(listOf("Passcode"), fields, isPasswordNode = true)?.label,
    )
    assertEquals(
      "Full Name",
      MyDataFillHelper.matchFieldForPlaceholder(listOf("Your name"), fields)?.label,
    )
    assertNull(MyDataFillHelper.matchFieldForPlaceholder(listOf("Favorite color"), fields))
  }

  @Test
  fun configValidationAndBuilder_handlesPlaceholderAndAutoMatch() {
    assertTrue(ActionType.READ_AND_FILL_MY_DATA in EXTENDED_ACTION_TYPES)
    val state = ExtendedActionConfigState()
    assertFalse(isExtendedActionValid(ActionType.READ_AND_FILL_MY_DATA, state))

    state.myDataSourceType = "TABLE"
    state.myDataSourceId = "tbl_1"
    state.myDataSourceName = "Signups"
    state.myDataTargetMode = "PLACEHOLDER"
    state.myDataFieldName = "Email"
    state.myDataPlaceholder = "Enter email"
    state.myDataRowMode = "INDEX"
    state.myDataRowIndex = "2"

    assertTrue(isExtendedActionValid(ActionType.READ_AND_FILL_MY_DATA, state))
    val built = buildExtendedMacroAction("act_1", ActionType.READ_AND_FILL_MY_DATA, state)
    assertEquals("tbl_1", built.params["sourceId"])
    assertEquals("Email", built.params["fieldName"])
    assertEquals("Enter email", built.params["placeholder"])
    assertEquals("2", built.params["rowIndex"])

    state.myDataTargetMode = "AUTO_MATCH"
    state.myDataFieldName = ""
    state.myDataPlaceholder = ""
    assertTrue(isExtendedActionValid(ActionType.READ_AND_FILL_MY_DATA, state))
  }

  @Test
  fun clipboardSourceAndFallback_validateAndBuildExpectedParams() {
    val clipState = ExtendedActionConfigState().apply {
      myDataSourceType = "CLIPBOARD"
      myDataTargetMode = "PLACEHOLDER"
      myDataPlaceholder = ""
    }
    assertFalse(isExtendedActionValid(ActionType.READ_AND_FILL_MY_DATA, clipState))

    clipState.myDataPlaceholder = "Verification code"
    assertTrue(isExtendedActionValid(ActionType.READ_AND_FILL_MY_DATA, clipState))
    val clipAction = buildExtendedMacroAction("act_clip", ActionType.READ_AND_FILL_MY_DATA, clipState)
    assertEquals("CLIPBOARD", clipAction.params["sourceType"])
    assertEquals("Verification code", clipAction.params["placeholder"])
    assertEquals("Fill 'Verification code' ← Clipboard", clipAction.label)

    clipState.myDataTargetMode = "FOCUSED"
    clipState.myDataPlaceholder = ""
    assertTrue(isExtendedActionValid(ActionType.READ_AND_FILL_MY_DATA, clipState))

    val fallbackState = ExtendedActionConfigState().apply {
      myDataSourceType = "TABLE"
      myDataSourceId = "tbl_1"
      myDataSourceName = "Signups"
      myDataTargetMode = "PLACEHOLDER"
      myDataFieldName = "Email"
      myDataPlaceholder = "Enter email"
      fallbackToClipboard = true
    }
    val fallbackAction = buildExtendedMacroAction("act_fb", ActionType.READ_AND_FILL_MY_DATA, fallbackState)
    assertEquals("true", fallbackAction.params["fallbackToClipboard"])
    assertTrue(fallbackAction.summary.contains("Clipboard"))
  }
}
