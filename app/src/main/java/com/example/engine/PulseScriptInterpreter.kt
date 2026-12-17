package com.example.engine

import android.accessibilityservice.AccessibilityService
import kotlinx.coroutines.delay

data class ScriptExecutionResult(
  val success: Boolean,
  val logs: List<String>,
  val durationMs: Long,
  val errorLine: Int? = null,
  val errorMessage: String? = null,
)

class PulseScriptInterpreter(private val executor: SystemActionExecutor) {

  suspend fun execute(code: String): ScriptExecutionResult {
    val start = System.currentTimeMillis()
    val logs = mutableListOf<String>()
    val vars = mutableMapOf<String, Any?>()
    val lines = code.lines()

    return try {
      val ctx = ExecutionContext(vars = vars, logs = logs, stepBudget = 2000)
      executeBlock(lines, 0, lines.size, ctx)
      ScriptExecutionResult(
        success = true,
        logs = logs,
        durationMs = System.currentTimeMillis() - start,
      )
    } catch (e: ScriptException) {
      logs += "[ERR line ${e.line}] ${e.message}"
      ScriptExecutionResult(
        success = false,
        logs = logs,
        durationMs = System.currentTimeMillis() - start,
        errorLine = e.line,
        errorMessage = e.message,
      )
    } catch (e: Throwable) {
      logs += "[ERR] ${e.message ?: "Execution failed"}"
      ScriptExecutionResult(
        success = false,
        logs = logs,
        durationMs = System.currentTimeMillis() - start,
        errorLine = 1,
        errorMessage = e.message ?: "Execution failed",
      )
    }
  }

  private class ExecutionContext(
    val vars: MutableMap<String, Any?>,
    val logs: MutableList<String>,
    var stepBudget: Int,
  ) {
    fun tick(lineNum: Int) {
      stepBudget -= 1
      if (stepBudget <= 0) {
        throw ScriptException(lineNum, "Execution step limit exceeded (possible infinite loop)")
      }
    }
  }

  private class ScriptException(val line: Int, message: String) : RuntimeException(message)

  private suspend fun executeBlock(
    lines: List<String>,
    startIdx: Int,
    endIdx: Int,
    ctx: ExecutionContext,
  ) {
    var i = startIdx
    while (i < endIdx) {
      val raw = lines[i].trim()
      val lineNum = i + 1
      if (raw.isEmpty() || raw.startsWith("//") || raw.startsWith("#") || raw == "}") {
        i++
        continue
      }
      ctx.tick(lineNum)

      if (raw.startsWith("repeat")) {
        val countExpr = extractParenContent(raw, lineNum)
        val count = (evalExpr(countExpr, ctx, lineNum) as? Number)?.toInt()?.coerceIn(0, 100)
          ?: throw ScriptException(lineNum, "repeat() count must be a number")
        val blockEnd = findMatchingBrace(lines, i, endIdx, lineNum)
        repeat(count) { iter ->
          ctx.vars["index"] = iter
          executeBlock(lines, i + 1, blockEnd, ctx)
        }
        i = blockEnd + 1
        continue
      }

      if (raw.startsWith("if")) {
        val condExpr = extractParenContent(raw, lineNum)
        val condResult = toBoolean(evalExpr(condExpr, ctx, lineNum))
        val ifEnd = findMatchingBrace(lines, i, endIdx, lineNum)
        val hasElse = lines[ifEnd].trim().contains("else")
        if (hasElse) {
          val elseEnd = findMatchingBrace(lines, ifEnd, endIdx, ifEnd + 1)
          if (condResult) {
            executeBlock(lines, i + 1, ifEnd, ctx)
          } else {
            executeBlock(lines, ifEnd + 1, elseEnd, ctx)
          }
          i = elseEnd + 1
        } else {
          if (condResult) {
            executeBlock(lines, i + 1, ifEnd, ctx)
          }
          i = ifEnd + 1
        }
        continue
      }

      executeStatement(raw.removeSuffix(";"), ctx, lineNum)
      i++
    }
  }

  private fun findMatchingBrace(
    lines: List<String>,
    openLineIdx: Int,
    endIdx: Int,
    lineNum: Int,
  ): Int {
    var depth = 0
    var started = false
    for (idx in openLineIdx until endIdx) {
      val text = stripStrings(lines[idx])
      for (ch in text) {
        if (ch == '{') {
          depth++
          started = true
        } else if (ch == '}' && started) {
          depth--
          if (depth == 0) return idx
        }
      }
    }
    throw ScriptException(lineNum, "Missing closing '}'")
  }

  private fun stripStrings(s: String): String {
    val sb = StringBuilder()
    var inQuotes = false
    var escaped = false
    for (ch in s) {
      if (escaped) {
        escaped = false
      } else if (ch == '\\') {
        escaped = true
      } else if (ch == '"') {
        inQuotes = !inQuotes
      } else if (!inQuotes) {
        sb.append(ch)
      }
    }
    return sb.toString()
  }

  private fun extractParenContent(stmt: String, lineNum: Int): String {
    val open = stmt.indexOf('(')
    val close = stmt.lastIndexOf(')')
    if (open == -1 || close <= open) {
      throw ScriptException(lineNum, "Expected '(...)' in '$stmt'")
    }
    return stmt.substring(open + 1, close).trim()
  }

  private suspend fun executeStatement(stmt: String, ctx: ExecutionContext, lineNum: Int) {
    if (stmt.startsWith("let ") || stmt.startsWith("var ")) {
      val rest = stmt.substring(4).trim()
      val eq = rest.indexOf('=')
      if (eq <= 0) throw ScriptException(lineNum, "Invalid variable declaration: $stmt")
      val name = rest.substring(0, eq).trim()
      val valueExpr = rest.substring(eq + 1).trim()
      ctx.vars[name] = evalExpr(valueExpr, ctx, lineNum)
      return
    }

    val eqIdx = findTopLevelEquals(stmt)
    if (eqIdx > 0) {
      val name = stmt.substring(0, eqIdx).trim()
      val valueExpr = stmt.substring(eqIdx + 1).trim()
      ctx.vars[name] = evalExpr(valueExpr, ctx, lineNum)
      return
    }

    evalExpr(stmt, ctx, lineNum)
  }

  private fun findTopLevelEquals(s: String): Int {
    var inQuotes = false
    var depth = 0
    for (i in s.indices) {
      val c = s[i]
      if (c == '"' && (i == 0 || s[i - 1] != '\\')) inQuotes = !inQuotes
      if (inQuotes) continue
      if (c == '(') depth++
      if (c == ')') depth--
      if (c == '=' && depth == 0) {
        val prev = s.getOrNull(i - 1)
        val next = s.getOrNull(i + 1)
        if (prev !in listOf('=', '!', '<', '>') && next != '=') return i
      }
    }
    return -1
  }

  private suspend fun evalExpr(exprRaw: String, ctx: ExecutionContext, lineNum: Int): Any? {
    val expr = exprRaw.trim()
    if (expr.isEmpty()) return null
    if (expr == "true") return true
    if (expr == "false") return false

    // String literal
    if (expr.startsWith("\"") && expr.endsWith("\"") && isSingleStringLiteral(expr)) {
      return expr.substring(1, expr.length - 1).replace("\\\"", "\"").replace("\\n", "\n")
    }

    // Comparison operators (lowest precedence)
    for (op in listOf("==", "!=", ">=", "<=", ">", "<")) {
      val idx = findTopLevelOperator(expr, op)
      if (idx > 0) {
        val left = evalExpr(expr.substring(0, idx), ctx, lineNum)
        val right = evalExpr(expr.substring(idx + op.length), ctx, lineNum)
        return compareValues(left, right, op, lineNum)
      }
    }

    // Addition / Subtraction (outside quotes and parens)
    val addIdx = findTopLevelAdditive(expr)
    if (addIdx > 0) {
      val op = expr[addIdx]
      val left = evalExpr(expr.substring(0, addIdx), ctx, lineNum)
      val right = evalExpr(expr.substring(addIdx + 1), ctx, lineNum)
      return if (op == '+') {
        if (left is String || right is String) {
          "${formatVal(left)}${formatVal(right)}"
        } else {
          toDouble(left, lineNum) + toDouble(right, lineNum)
        }
      } else {
        toDouble(left, lineNum) - toDouble(right, lineNum)
      }
    }

    // Multiplication / Division / Modulo
    val mulIdx = findTopLevelMultiplicative(expr)
    if (mulIdx > 0) {
      val op = expr[mulIdx]
      val left = toDouble(evalExpr(expr.substring(0, mulIdx), ctx, lineNum), lineNum)
      val right = toDouble(evalExpr(expr.substring(mulIdx + 1), ctx, lineNum), lineNum)
      return when (op) {
        '*' -> left * right
        '/' -> if (right == 0.0) throw ScriptException(lineNum, "Division by zero") else left / right
        else -> left % right
      }
    }

    // Parenthesized expression
    if (expr.startsWith("(") && expr.endsWith(")")) {
      return evalExpr(expr.substring(1, expr.length - 1), ctx, lineNum)
    }

    // Function call
    val parenIdx = expr.indexOf('(')
    if (parenIdx > 0 && expr.endsWith(")")) {
      val fnName = expr.substring(0, parenIdx).trim()
      val argsRaw = expr.substring(parenIdx + 1, expr.length - 1)
      val args = splitArgs(argsRaw).map { evalExpr(it, ctx, lineNum) }
      return invokeBuiltin(fnName, args, ctx, lineNum)
    }

    // Numeric literal
    expr.toLongOrNull()?.let { return it }
    expr.toDoubleOrNull()?.let { return it }

    // Variable lookup
    if (ctx.vars.containsKey(expr)) return ctx.vars[expr]

    throw ScriptException(lineNum, "Unknown identifier or expression: '$expr'")
  }

  private suspend fun invokeBuiltin(
    name: String,
    args: List<Any?>,
    ctx: ExecutionContext,
    lineNum: Int,
  ): Any? {
    return when (name) {
      "log" -> {
        val msg = args.joinToString(" ") { formatVal(it) }
        ctx.logs += msg
        msg
      }
      "wait", "delay" -> {
        val ms = (args.firstOrNull() as? Number)?.toLong()?.coerceIn(10L, 30_000L) ?: 300L
        delay(ms)
        ms
      }
      "tap" -> {
        val x = (args.getOrNull(0) as? Number)?.toFloat() ?: 540f
        val y = (args.getOrNull(1) as? Number)?.toFloat() ?: 1100f
        val outcome = executor.performTap(x, y, 60L)
        ctx.logs += outcome.message
        outcome.executed
      }
      "longPress" -> {
        val x = (args.getOrNull(0) as? Number)?.toFloat() ?: 540f
        val y = (args.getOrNull(1) as? Number)?.toFloat() ?: 1100f
        val ms = (args.getOrNull(2) as? Number)?.toLong() ?: 750L
        val outcome = executor.performTap(x, y, ms)
        ctx.logs += outcome.message
        outcome.executed
      }
      "swipe" -> {
        val x1 = (args.getOrNull(0) as? Number)?.toFloat() ?: 540f
        val y1 = (args.getOrNull(1) as? Number)?.toFloat() ?: 1550f
        val x2 = (args.getOrNull(2) as? Number)?.toFloat() ?: 540f
        val y2 = (args.getOrNull(3) as? Number)?.toFloat() ?: 600f
        val ms = (args.getOrNull(4) as? Number)?.toLong() ?: 320L
        val outcome = executor.performSwipe(x1, y1, x2, y2, ms)
        ctx.logs += outcome.message
        outcome.executed
      }
      "clickText" -> {
        val txt = args.firstOrNull()?.toString().orEmpty()
        val svc = PulseAccessibilityService.instance
        val ok = svc?.clickNodeByText(txt) ?: false
        ctx.logs += if (ok) "Clicked '$txt'" else "Click '$txt' unavailable or not found"
        ok
      }
      "inputText" -> {
        val txt = args.firstOrNull()?.toString().orEmpty()
        val svc = PulseAccessibilityService.instance
        val ok = svc?.inputTextIntoFocusedNode(txt) ?: false
        ctx.logs += if (ok) "Typed text" else "No active editable field"
        ok
      }
      "pressBack" -> {
        val outcome = executor.performGlobal(AccessibilityService.GLOBAL_ACTION_BACK, "Back")
        ctx.logs += outcome.message
        outcome.executed
      }
      "pressHome" -> {
        val outcome = executor.performGlobal(AccessibilityService.GLOBAL_ACTION_HOME, "Home")
        ctx.logs += outcome.message
        outcome.executed
      }
      "openQuickSettings" -> {
        val outcome =
          executor.performGlobal(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS, "Quick Settings")
        ctx.logs += outcome.message
        outcome.executed
      }
      "setBrightness" -> {
        val pct = (args.firstOrNull() as? Number)?.toInt() ?: 50
        val outcome = executor.setBrightness(pct)
        ctx.logs += outcome.message
        outcome.executed
      }
      "setAutoRotate" -> {
        val on = toBoolean(args.firstOrNull())
        val outcome = executor.setAutoRotate(on)
        ctx.logs += outcome.message
        outcome.executed
      }
      "setDnd" -> {
        val on = toBoolean(args.firstOrNull())
        val outcome = executor.setDndMode(on)
        ctx.logs += outcome.message
        outcome.executed
      }
      "setVolume" -> {
        val stream = args.getOrNull(0)?.toString() ?: "MEDIA"
        val pct = (args.getOrNull(1) as? Number)?.toInt() ?: 60
        val outcome = executor.setVolume(stream, pct)
        ctx.logs += outcome.message
        outcome.executed
      }
      "flashlight" -> {
        val mode =
          when (args.firstOrNull()) {
            true -> "ON"
            false -> "OFF"
            else -> args.firstOrNull()?.toString()?.uppercase() ?: "TOGGLE"
          }
        val outcome = executor.setFlashlight(mode)
        ctx.logs += outcome.message
        outcome.executed
      }
      "vibrate" -> {
        val ms = (args.firstOrNull() as? Number)?.toLong() ?: 80L
        val outcome = executor.vibrate(ms)
        ctx.logs += outcome.message
        outcome.executed
      }
      "notify" -> {
        val title = args.getOrNull(0)?.toString() ?: "PulseScript"
        val body = args.getOrNull(1)?.toString() ?: "Executed successfully"
        val outcome = executor.showNotification(title, body)
        ctx.logs += outcome.message
        outcome.executed
      }
      "launchApp" -> {
        val pkg = args.firstOrNull()?.toString().orEmpty()
        val outcome = executor.launchApp(pkg)
        ctx.logs += outcome.message
        outcome.executed
      }
      "battery" -> executor.readDiagnostics().batteryPercent
      "isCharging" -> executor.readDiagnostics().isCharging
      "isWifi" -> executor.readDiagnostics().isWifiConnected
      "httpGet" -> {
        val url = args.firstOrNull()?.toString().orEmpty()
        val (_, message) = executor.httpGet(url)
        message
      }
      else -> throw ScriptException(lineNum, "Unknown function '$name()'")
    }
  }

  private fun formatVal(v: Any?): String =
    when (v) {
      is Double -> if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
      else -> v?.toString() ?: "null"
    }

  private fun toBoolean(v: Any?): Boolean =
    when (v) {
      is Boolean -> v
      is Number -> v.toDouble() != 0.0
      is String -> v.equals("true", ignoreCase = true)
      else -> false
    }

  private fun toDouble(v: Any?, lineNum: Int): Double =
    (v as? Number)?.toDouble() ?: throw ScriptException(lineNum, "Expected number, got '$v'")

  private fun compareValues(left: Any?, right: Any?, op: String, lineNum: Int): Boolean {
    if (left is Number && right is Number) {
      val l = left.toDouble()
      val r = right.toDouble()
      return when (op) {
        "==" -> l == r
        "!=" -> l != r
        ">" -> l > r
        "<" -> l < r
        ">=" -> l >= r
        "<=" -> l <= r
        else -> false
      }
    }
    return when (op) {
      "==" -> left?.toString() == right?.toString()
      "!=" -> left?.toString() != right?.toString()
      else -> throw ScriptException(lineNum, "Operator '$op' requires numbers")
    }
  }

  private fun isSingleStringLiteral(expr: String): Boolean {
    var inQuotes = false
    for (i in expr.indices) {
      val c = expr[i]
      if (c == '"' && (i == 0 || expr[i - 1] != '\\')) {
        inQuotes = !inQuotes
        if (!inQuotes && i < expr.lastIndex) return false
      }
    }
    return true
  }

  private fun splitArgs(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val result = mutableListOf<String>()
    val current = StringBuilder()
    var inQuotes = false
    var depth = 0
    for (i in raw.indices) {
      val c = raw[i]
      if (c == '"' && (i == 0 || raw[i - 1] != '\\')) inQuotes = !inQuotes
      if (!inQuotes) {
        if (c == '(') depth++
        else if (c == ')') depth--
        else if (c == ',' && depth == 0) {
          result += current.toString().trim()
          current.clear()
          continue
        }
      }
      current.append(c)
    }
    if (current.isNotEmpty()) result += current.toString().trim()
    return result
  }

  private fun findTopLevelOperator(expr: String, op: String): Int {
    var inQuotes = false
    var depth = 0
    for (i in 0..(expr.length - op.length)) {
      val c = expr[i]
      if (c == '"' && (i == 0 || expr[i - 1] != '\\')) inQuotes = !inQuotes
      if (inQuotes) continue
      if (c == '(') depth++
      if (c == ')') depth--
      if (depth == 0 && expr.startsWith(op, i)) return i
    }
    return -1
  }

  private fun findTopLevelAdditive(expr: String): Int {
    var inQuotes = false
    var depth = 0
    for (i in expr.indices.reversed()) {
      val c = expr[i]
      if (c == '"' && (i == 0 || expr[i - 1] != '\\')) inQuotes = !inQuotes
      if (inQuotes) continue
      if (c == ')') depth++
      if (c == '(') depth--
      if (depth == 0 && i > 0 && (c == '+' || c == '-')) {
        val prev = expr[i - 1]
        if (prev !in listOf('+', '-', '*', '/', '=', '!', '<', '>')) return i
      }
    }
    return -1
  }

  private fun findTopLevelMultiplicative(expr: String): Int {
    var inQuotes = false
    var depth = 0
    for (i in expr.indices.reversed()) {
      val c = expr[i]
      if (c == '"' && (i == 0 || expr[i - 1] != '\\')) inQuotes = !inQuotes
      if (inQuotes) continue
      if (c == ')') depth++
      if (c == '(') depth--
      if (depth == 0 && (c == '*' || c == '/' || c == '%')) return i
    }
    return -1
  }
}
