package com.example

import com.example.domain.model.ActionType
import com.example.engine.ExtendedActionHelpers
import com.example.ui.components.EXTENDED_ACTION_TYPES
import com.example.ui.components.ExtendedActionConfigState
import com.example.ui.components.buildExtendedMacroAction
import com.example.ui.components.isExtendedActionValid
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtendedActionsTest {

  @Test
  fun interpolateVariables_replacesKnownAndPreservesUnknown() {
    val vars = mapOf("user" to "Ava", "count" to "3")
    assertEquals("Hello Ava (3) {{missing}}", ExtendedActionHelpers.interpolateVariables("Hello {{user}} ({{count}}) {{missing}}", vars))
    assertEquals("Plain text", ExtendedActionHelpers.interpolateVariables("Plain text", vars))
    assertEquals("{{user}}", ExtendedActionHelpers.interpolateVariables("{{user}}", emptyMap()))
  }

  @Test
  fun applyVariableOperation_supportsAllOpsAndSafeDivByZero() {
    assertEquals("hello", ExtendedActionHelpers.applyVariableOperation("old", "SET", "hello"))
    assertEquals("15", ExtendedActionHelpers.applyVariableOperation("10", "ADD", "5"))
    assertEquals("7", ExtendedActionHelpers.applyVariableOperation("10", "SUB", "3"))
    assertEquals("20", ExtendedActionHelpers.applyVariableOperation("4", "MUL", "5"))
    assertEquals("2.5", ExtendedActionHelpers.applyVariableOperation("5", "DIV", "2"))
    assertEquals("5", ExtendedActionHelpers.applyVariableOperation("5", "DIV", "0"))
    assertEquals("abc123", ExtendedActionHelpers.applyVariableOperation("abc", "APPEND", "123"))
    assertEquals("hi world", ExtendedActionHelpers.applyVariableOperation("hello world", "REPLACE", "hello", "hi"))
    assertEquals("ABC", ExtendedActionHelpers.applyVariableOperation("aBc", "UPPER", ""))
    assertEquals("abc", ExtendedActionHelpers.applyVariableOperation("aBc", "LOWER", ""))
    assertEquals("trimmed", ExtendedActionHelpers.applyVariableOperation("  trimmed  ", "TRIM", ""))
    assertEquals("4829", ExtendedActionHelpers.applyVariableOperation("Code: 4829 ok", "REGEX", "(\\d{4})"))
  }

  @Test
  fun resolveSafeMacroFile_blocksTraversalAndAbsolutePaths() {
    val tempRoot = Files.createTempDirectory("pulse_ext_test").toFile()
    try {
      val simple = ExtendedActionHelpers.resolveSafeMacroFile(tempRoot, "notes.txt")
      assertNotNull(simple)
      assertTrue(simple!!.canonicalPath.startsWith(File(tempRoot, "macros").canonicalPath))

      val nested = ExtendedActionHelpers.resolveSafeMacroFile(tempRoot, "sub/log.txt")
      assertNotNull(nested)

      assertNull(ExtendedActionHelpers.resolveSafeMacroFile(tempRoot, "../secret.txt"))
      assertNull(ExtendedActionHelpers.resolveSafeMacroFile(tempRoot, "sub/../../secret.txt"))
      assertNull(ExtendedActionHelpers.resolveSafeMacroFile(tempRoot, "/etc/passwd"))
      assertNull(ExtendedActionHelpers.resolveSafeMacroFile(tempRoot, "   "))
    } finally {
      tempRoot.deleteRecursively()
    }
  }

  @Test
  fun extendedActionConfig_validatesAndBuildsExpectedParams() {
    assertTrue(ActionType.IF_CONDITION in EXTENDED_ACTION_TYPES)
    assertTrue(ActionType.HTTP_REQUEST in EXTENDED_ACTION_TYPES)
    assertTrue(ActionType.FILE_OPERATION in EXTENDED_ACTION_TYPES)
    assertFalse(ActionType.FORCE_STOP_APP in EXTENDED_ACTION_TYPES)

    val fileState = ExtendedActionConfigState().apply {
      fileMode = "READ"
      fileName = "../bad.txt"
    }
    assertFalse(isExtendedActionValid(ActionType.FILE_OPERATION, fileState))
    fileState.fileName = "data.txt"
    fileState.saveToVar = "loaded"
    fileState.persistGlobal = true
    assertTrue(isExtendedActionValid(ActionType.FILE_OPERATION, fileState))
    val action = buildExtendedMacroAction("id1", ActionType.FILE_OPERATION, fileState)
    assertEquals("true", action.params["persistGlobal"])
    assertEquals("loaded", action.params["saveToVar"])
  }
}
