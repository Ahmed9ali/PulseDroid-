package com.example

import com.example.engine.FieldTypeMapper
import com.example.engine.OtpExtractor
import com.example.engine.PulseScriptParseResult
import com.example.engine.RecordedStep
import com.example.engine.RecordedStepKind
import com.example.engine.RecorderPulseScriptCodec
import com.example.engine.ScheduleCalculator
import com.example.engine.ScheduleFrequency
import com.example.engine.ScheduledRunItem
import com.example.engine.ShizukuBridge
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase3AutomationTest {

  @Test
  fun pulseScript_roundTrip_phase3Steps_andNeverSerializesOtp() {
    val steps =
      listOf(
        RecordedStep(
          id = "s1",
          kind = RecordedStepKind.CLEAR_APP_DATA,
          label = "Clear App Data",
          summary = "com.example.target",
          packageName = "com.example.target",
          clearAppDataPackage = "com.example.target",
        ),
        RecordedStep(
          id = "s2",
          kind = RecordedStepKind.IF_EXISTS_CLICK,
          label = "If Exists Click 'Allow'",
          summary = "Allow",
          waitText = "Allow",
          timeoutMs = 3_000L,
        ),
        RecordedStep(
          id = "s3",
          kind = RecordedStepKind.AIRPLANE_MODE,
          label = "Airplane Mode ON",
          summary = "Enable",
          airplaneModeEnabled = true,
        ),
        RecordedStep(
          id = "s4",
          kind = RecordedStepKind.WAIT_FOR_NETWORK,
          label = "Wait for Network",
          summary = "Wait",
          timeoutMs = 25_000L,
        ),
        RecordedStep(
          id = "s5",
          kind = RecordedStepKind.WAIT_FOR_OTP,
          label = "Wait for OTP",
          summary = "OTP",
          isSecret = true,
          fixedValue = "987654",
          otpPackageFilter = "com.google.android.apps.messaging",
          otpRegex = """(?<!\d)\d{6}(?!\d)""",
          viewId = "com.example.target:id/otp_input",
          timeoutMs = 45_000L,
        ),
        RecordedStep(
          id = "s6",
          kind = RecordedStepKind.PAUSE_FOR_USER,
          label = "Pause for User",
          summary = "Solve captcha",
          pauseMessage = "Solve captcha",
          pauseTimeoutMs = 30_000L,
          pauseOnTimeout = "SKIP",
        ),
      )

    val script = RecorderPulseScriptCodec.serializeToPulseScript(steps)
    assertFalse("OTP value must never appear in serialized script", script.contains("987654"))
    assertTrue(script.contains("clearappdata \"com.example.target\""))
    assertTrue(script.contains("ifexistsclick \"Allow\""))
    assertTrue(script.contains("airplanemode on"))
    assertTrue(script.contains("waitfornetwork 25s"))
    assertTrue(script.contains("waitforotp"))
    assertTrue(script.contains("timeout=30s ontimeout=skip"))

    val parsed = RecorderPulseScriptCodec.parseFromPulseScript(script)
    assertTrue("Expected parse success, got: $parsed", parsed is PulseScriptParseResult.Success)
    val resultSteps = (parsed as PulseScriptParseResult.Success).steps
    assertEquals(6, resultSteps.size)
    assertEquals(RecordedStepKind.CLEAR_APP_DATA, resultSteps[0].kind)
    assertEquals("com.example.target", resultSteps[0].clearAppDataPackage)
    assertEquals(RecordedStepKind.IF_EXISTS_CLICK, resultSteps[1].kind)
    assertEquals("Allow", resultSteps[1].waitText)
    assertEquals(3_000L, resultSteps[1].timeoutMs)
    assertEquals(RecordedStepKind.AIRPLANE_MODE, resultSteps[2].kind)
    assertTrue(resultSteps[2].airplaneModeEnabled)
    assertEquals(RecordedStepKind.WAIT_FOR_NETWORK, resultSteps[3].kind)
    assertEquals(25_000L, resultSteps[3].timeoutMs)
    assertEquals(RecordedStepKind.WAIT_FOR_OTP, resultSteps[4].kind)
    assertEquals("com.google.android.apps.messaging", resultSteps[4].otpPackageFilter)
    assertEquals("com.example.target:id/otp_input", resultSteps[4].viewId)
    assertTrue(resultSteps[4].isSecret)
    assertEquals(RecordedStepKind.PAUSE_FOR_USER, resultSteps[5].kind)
    assertEquals(30_000L, resultSteps[5].pauseTimeoutMs)
    assertEquals("SKIP", resultSteps[5].pauseOnTimeout)
  }

  @Test
  fun pulseScript_reportsLineNumberErrors_forInvalidPhase3Commands() {
    val badScript =
      """
      // header
      clearappdata
      airplanemode maybe
      pause "Verify" timeout=10s ontimeout=invalid
      """.trimIndent()

    val result = RecorderPulseScriptCodec.parseFromPulseScript(badScript)
    assertTrue(result is PulseScriptParseResult.Failure)
    val errors = (result as PulseScriptParseResult.Failure).errors
    assertEquals(3, errors.size)
    assertEquals(2, errors[0].lineNumber)
    assertEquals(3, errors[1].lineNumber)
    assertEquals(4, errors[2].lineNumber)
  }

  @Test
  fun shizukuBridge_validatesPackageNames_andBlocksInjection() {
    assertTrue(ShizukuBridge.isValidPackageName("com.example.app"))
    assertTrue(ShizukuBridge.isValidPackageName("org.mozilla.firefox_beta"))
    assertFalse(ShizukuBridge.isValidPackageName("com.example; rm -rf /"))
    assertFalse(ShizukuBridge.isValidPackageName("com.example && id"))
    assertFalse(ShizukuBridge.isValidPackageName("invalid"))
    assertFalse(ShizukuBridge.isValidPackageName(""))
  }

  @Test
  fun otpExtractor_extractsDefaultAndCustomRegex() {
    assertEquals("482910", OtpExtractor.extractOtp("Your login code is 482910. Do not share."))
    assertEquals("1234", OtpExtractor.extractOtp("Code: 1234"))
    assertEquals("87654321", OtpExtractor.extractOtp("OTP=87654321"))
    assertNull(OtpExtractor.extractOtp("Order #123456789 shipped"))
    assertEquals(
      "9911",
      OtpExtractor.extractOtp("Token [9911] valid for 5m", """\[(\d{4})\]"""),
    )
  }

  @Test
  fun maskValue_masksSecretsAndOtps() {
    assertTrue(FieldTypeMapper.maskValue("482910", isSecret = true).contains('•'))
    assertFalse(FieldTypeMapper.maskValue("482910", isSecret = true).contains("482910"))
    assertEquals("hello", FieldTypeMapper.maskValue("hello", isSecret = false))
  }

  @Test
  fun scheduleCalculator_computesNextTriggersCorrectly() {
    val utc = TimeZone.getTimeZone("UTC")
    // Friday 2026-01-02 10:00 UTC
    val base =
      Calendar.getInstance(utc).apply {
        set(2026, Calendar.JANUARY, 2, 10, 0, 0)
        set(Calendar.MILLISECOND, 0)
      }

    // Future today (11:30)
    val futureDaily =
      ScheduledRunItem(
        name = "Daily",
        frequency = ScheduleFrequency.DAILY,
        hour = 11,
        minute = 30,
      )
    val nextFuture = ScheduleCalculator.computeNextTriggerMs(futureDaily, base.timeInMillis, utc)
    assertNotNull(nextFuture)
    val calFuture = Calendar.getInstance(utc).apply { timeInMillis = nextFuture!! }
    assertEquals(2, calFuture.get(Calendar.DAY_OF_MONTH))
    assertEquals(11, calFuture.get(Calendar.HOUR_OF_DAY))
    assertEquals(30, calFuture.get(Calendar.MINUTE))

    // Past today (09:00) -> next day
    val pastOnce =
      ScheduledRunItem(
        name = "Once",
        frequency = ScheduleFrequency.ONCE,
        hour = 9,
        minute = 0,
      )
    val nextPast = ScheduleCalculator.computeNextTriggerMs(pastOnce, base.timeInMillis, utc)
    val calPast = Calendar.getInstance(utc).apply { timeInMillis = nextPast!! }
    assertEquals(3, calPast.get(Calendar.DAY_OF_MONTH))

    // Weekdays Mon-Fri after Fri 10:00 at 09:00 -> jumps over weekend to Monday Jan 5
    val weekdayOnly =
      ScheduledRunItem(
        name = "Workdays",
        frequency = ScheduleFrequency.WEEKDAYS,
        hour = 9,
        minute = 0,
        weekdays = setOf(Calendar.MONDAY, Calendar.WEDNESDAY, Calendar.FRIDAY),
      )
    val nextWeekday = ScheduleCalculator.computeNextTriggerMs(weekdayOnly, base.timeInMillis, utc)
    val calWeekday = Calendar.getInstance(utc).apply { timeInMillis = nextWeekday!! }
    assertEquals(5, calWeekday.get(Calendar.DAY_OF_MONTH))
    assertEquals(Calendar.MONDAY, calWeekday.get(Calendar.DAY_OF_WEEK))

    // Empty weekdays -> null
    val noDays = weekdayOnly.copy(weekdays = emptySet())
    assertNull(ScheduleCalculator.computeNextTriggerMs(noDays, base.timeInMillis, utc))

    // Disabled -> null
    val disabled = futureDaily.copy(isEnabled = false)
    assertNull(ScheduleCalculator.computeNextTriggerMs(disabled, base.timeInMillis, utc))
  }

  @Test
  fun shizukuShellUserService_drainsLargeStdoutAndStderrConcurrently() {
    val script =
      "for i in \$(seq 1 2500); do echo \"out-\$i\"; echo \"err-\$i\" >&2; done"
    val result =
      com.example.engine.ShizukuShellUserService.executeCommandConcurrently(
        command = arrayOf("sh", "-c", script),
        timeoutMs = 10_000L,
      )
    assertTrue("Expected exit 0, got: $result", result.succeeded)
    assertEquals(0, result.exitCode)
    assertTrue(result.output.contains("out-2500"))
    assertTrue(result.error.contains("err-2500"))
  }

  @Test
  fun shizukuShellUserService_timesOutCleanly() {
    val result =
      com.example.engine.ShizukuShellUserService.executeCommandConcurrently(
        command = arrayOf("sh", "-c", "sleep 5"),
        timeoutMs = 1_000L,
      )
    assertFalse(result.succeeded)
    assertTrue(result.error.contains("timed out", ignoreCase = true))
  }

  @Test
  fun scheduledRunItem_defaultsInexactAlarmToFalse() {
    val item = ScheduledRunItem(name = "Morning Run")
    assertFalse(item.isInexactAlarm)
    assertTrue(item.copy(isInexactAlarm = true).isInexactAlarm)
  }
}
