package com.example.engine

import com.example.domain.model.ActionType
import com.example.domain.model.Macro
import com.example.domain.model.MacroAction
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class MacroBackupBundle(
  val version: Int = 1,
  val exportedAtMs: Long = System.currentTimeMillis(),
  val macros: List<Macro> = emptyList(),
)

sealed interface MacroCodeParseResult {
  data class Success(val actions: List<MacroAction>) : MacroCodeParseResult
  data class Failure(val lineNumber: Int, val message: String) : MacroCodeParseResult
}

/**
 * Full-fidelity JSON backup/restore (with automatic secret redaction on export) and line-based
 * Code View codec supporting ALL [ActionType] entries including control flow, HTTP, OCR, and My Data.
 */
object MacroBackupCodec {

  private val json =
    Json {
      ignoreUnknownKeys = true
      prettyPrint = true
      encodeDefaults = true
    }

  private val SECRET_PARAM_KEYS =
    setOf("password", "otp", "pin", "secret", "apikey", "api_key", "token", "authorization")

  /** Redacts any secret action parameter values before writing backups or displaying Code View. */
  fun redactSecrets(macro: Macro): Macro {
    val cleanActions =
      macro.actions.map { action ->
        val actionMarkedSecret = action.params["isSecret"]?.toBooleanStrictOrNull() == true
        val safeParams =
          action.params.mapValues { (k, v) ->
            val keyLower = k.lowercase()
            val sensitiveKey =
              keyLower in SECRET_PARAM_KEYS ||
                (actionMarkedSecret && (k == "text" || k == "customText")) ||
                (k.equals("headers", ignoreCase = true) && v.contains("authorization", ignoreCase = true))
            if (sensitiveKey && v.isNotBlank() && !SecretVault.isExportPlaceholder(v)) {
              SecretVault.EXPORT_PLACEHOLDER
            } else {
              v
            }
          }
        action.copy(params = safeParams)
      }
    return macro.copy(actions = cleanActions)
  }

  fun exportMacroJson(macro: Macro): String =
    json.encodeToString(MacroBackupBundle(macros = listOf(redactSecrets(macro))))

  fun exportMacrosJson(macros: List<Macro>): String =
    json.encodeToString(MacroBackupBundle(macros = macros.map(::redactSecrets)))

  fun importMacrosJson(rawJson: String): Result<List<Macro>> =
    runCatching {
      val trimmed = rawJson.trim()
      require(trimmed.isNotEmpty()) { "Backup JSON is empty" }
      if (trimmed.startsWith("[")) {
        json.decodeFromString<List<Macro>>(trimmed)
      } else {
        val bundle = runCatching { json.decodeFromString<MacroBackupBundle>(trimmed) }.getOrNull()
        if (bundle != null && bundle.macros.isNotEmpty()) {
          bundle.macros
        } else {
          listOf(json.decodeFromString<Macro>(trimmed))
        }
      }
    }

  /**
   * Serializes all macro actions into a readable, editable line format:
   * `ACTION_TYPE | label | key=val; key2=val2` (prefix with `//DISABLED ` if disabled).
   */
  fun actionsToCode(actions: List<MacroAction>): String {
    if (actions.isEmpty()) return "# No actions yet. Format: ACTION_TYPE | Label | key=value; key2=value2\n"
    val sb = StringBuilder()
    sb.appendLine("# PulseDroid Macro Code View (prefix a line with '//DISABLED ' to disable)")
    for (action in actions) {
      val disabledPrefix = if (action.isEnabled) "" else "//DISABLED "
      val safeLabel = escapeField(action.label)
      val safeParams =
        action.params.entries.joinToString("; ") { (k, v) ->
          val redacted =
            if (k.lowercase() in SECRET_PARAM_KEYS && v.isNotBlank()) SecretVault.EXPORT_PLACEHOLDER
            else v
          "$k=${escapeValue(redacted)}"
        }
      sb.append(disabledPrefix)
        .append(action.type.name)
        .append(" | ")
        .append(safeLabel)
        .append(if (safeParams.isNotEmpty()) " | $safeParams" else "")
        .append('\n')
    }
    return sb.toString()
  }

  /** Parses Code View text back into [MacroAction] items with exact 1-based line-numbered errors. */
  fun parseCodeToActions(code: String): MacroCodeParseResult {
    val result = mutableListOf<MacroAction>()
    code.lines().forEachIndexed { idx, rawLine ->
      val lineNo = idx + 1
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty() || trimmed.startsWith("#")) return@forEachIndexed
      val isEnabled = !trimmed.startsWith("//DISABLED ")
      val body = trimmed.removePrefix("//DISABLED ").trim()
      val parts = splitUnescaped(body, '|')
      val rawType = parts.getOrNull(0)?.trim().orEmpty()
      val actionType = ActionType.entries.firstOrNull { it.name.equals(rawType, ignoreCase = true) }
        ?: return MacroCodeParseResult.Failure(
          lineNumber = lineNo,
          message = "Unknown action type '$rawType'",
        )
      val label =
        parts.getOrNull(1)?.trim()?.let(::unescapeField)?.takeIf { it.isNotEmpty() }
          ?: actionType.title
      val params = linkedMapOf<String, String>()
      val rawParams = parts.getOrNull(2)?.trim().orEmpty()
      if (rawParams.isNotEmpty()) {
        for (pair in splitUnescaped(rawParams, ';')) {
          val cleanPair = pair.trim()
          if (cleanPair.isEmpty()) continue
          val eqIdx = cleanPair.indexOf('=')
          if (eqIdx <= 0) {
            return MacroCodeParseResult.Failure(
              lineNumber = lineNo,
              message = "Invalid parameter '$cleanPair' (expected key=value)",
            )
          }
          val k = cleanPair.substring(0, eqIdx).trim()
          val v = unescapeValue(cleanPair.substring(eqIdx + 1).trim())
          params[k] = v
        }
      }
      val summary =
        params["placeholder"]?.takeIf { it.isNotBlank() }
          ?: params["targetText"]?.takeIf { it.isNotBlank() }
          ?: params["url"]?.takeIf { it.isNotBlank() }
          ?: params["packageName"]?.takeIf { it.isNotBlank() }
          ?: actionType.subtitle
      result +=
        MacroAction(
          id = UUID.randomUUID().toString(),
          type = actionType,
          label = label,
          summary = summary,
          params = params,
          isEnabled = isEnabled,
        )
    }
    return MacroCodeParseResult.Success(result)
  }

  private fun escapeField(s: String): String =
    s.replace("\\", "\\\\").replace("|", "\\|").replace("\n", "\\n")

  private fun unescapeField(s: String): String =
    s.replace("\\n", "\n").replace("\\|", "|").replace("\\\\", "\\")

  private fun escapeValue(s: String): String =
    s.replace("\\", "\\\\")
      .replace("|", "\\|")
      .replace(";", "\\;")
      .replace("\n", "\\n")

  private fun unescapeValue(s: String): String {
    val out = StringBuilder(s.length)
    var i = 0
    while (i < s.length) {
      val ch = s[i]
      if (ch == '\\' && i + 1 < s.length) {
        when (s[i + 1]) {
          'n' -> out.append('\n')
          '\\' -> out.append('\\')
          '|' -> out.append('|')
          ';' -> out.append(';')
          else -> out.append(s[i + 1])
        }
        i += 2
      } else {
        out.append(ch)
        i += 1
      }
    }
    return out.toString()
  }

  private fun splitUnescaped(input: String, delimiter: Char): List<String> {
    val parts = mutableListOf<String>()
    val cur = StringBuilder()
    var escaped = false
    for (ch in input) {
      if (escaped) {
        cur.append('\\').append(ch)
        escaped = false
      } else if (ch == '\\') {
        escaped = true
      } else if (ch == delimiter) {
        parts += cur.toString()
        cur.clear()
      } else {
        cur.append(ch)
      }
    }
    if (escaped) cur.append('\\')
    parts += cur.toString()
    return parts
  }
}
