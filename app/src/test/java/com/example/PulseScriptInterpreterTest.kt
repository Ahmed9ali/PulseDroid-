package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.engine.PulseScriptInterpreter
import com.example.engine.SystemActionExecutor
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PulseScriptInterpreterTest {
  @Test
  fun executesVariablesConditionalsAndRepeatLoops() = runTest {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val interpreter = PulseScriptInterpreter(SystemActionExecutor(context))
    val script =
      """
      let base = 10
      let doubled = base * 2 + 5
      if (doubled > 20) {
          log("high=" + doubled)
      } else {
          log("low")
      }
      repeat(3) {
          log("iter=" + index)
      }
      """
        .trimIndent()

    val result = interpreter.execute(script)
    assertTrue(result.success)
    assertEquals(listOf("high=25", "iter=0", "iter=1", "iter=2"), result.logs)
  }

  @Test
  fun reportsUnknownFunctionWithLineNumber() = runTest {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val interpreter = PulseScriptInterpreter(SystemActionExecutor(context))
    val result =
      interpreter.execute(
        """
        let x = 1
        unknownCmd(42)
        """
          .trimIndent()
      )
    assertFalse(result.success)
    assertEquals(2, result.errorLine)
  }
}
