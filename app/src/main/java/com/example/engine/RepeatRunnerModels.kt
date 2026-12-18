package com.example.engine

import com.example.data.preferences.DataTableItem

enum class StepOnFail(val label: String) {
  STOP("Stop"),
  SKIP("Skip"),
  RETRY("Retry"),
  JUMP("Jump");

  companion object {
    fun fromName(name: String?): StepOnFail =
      entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: STOP
  }
}

enum class RepeatRunMode(val label: String) {
  ONCE_PROFILE("Once (Profile)"),
  TABLE_ROWS("For Each Table Row"),
  GENERATED_COUNT("N Generated Runs"),
  UNTIL_TEXT("Until Text Appears"),
}

enum class RepeatFailPolicy(val label: String) {
  SKIP("Skip Row"),
  RETRY("Retry Row"),
  STOP("Stop Run"),
}

data class RepeatRunConfig(
  val mode: RepeatRunMode = RepeatRunMode.ONCE_PROFILE,
  val profileId: String? = null,
  val tableId: String? = null,
  val startRow: Int = 1,
  val endRow: Int = Int.MAX_VALUE,
  val generatedCount: Int = 3,
  val maxUntilIterations: Int = 10,
  val untilText: String = "",
  val failPolicy: RepeatFailPolicy = RepeatFailPolicy.SKIP,
  val retryCount: Int = 2,
  val specificRowIndices: List<Int>? = null,
  val clearAppDataBeforeRow: Boolean = false,
  val clearAppDataPackage: String = "",
)

data class RowValidationIssue(
  val rowIndex: Int, // 0-based
  val rowId: String,
  val rowLabel: String,
  val missingColumns: List<String>,
)

data class RowRunResult(
  val rowIndex: Int, // 0-based, or iteration index for generated/until modes
  val rowLabel: String,
  val succeeded: Boolean,
  val failedStepNumber: Int? = null, // 1-based step number
  val reason: String = "",
)

object RepeatRunnerValidator {

  /**
   * Resolves the 0-based table row indices selected by [config].
   */
  fun selectedRowIndices(table: DataTableItem, config: RepeatRunConfig): List<Int> {
    if (table.rows.isEmpty()) return emptyList()
    val explicit = config.specificRowIndices
    if (explicit != null) {
      return explicit.filter { it in table.rows.indices }.distinct().sorted()
    }
    val startIdx = (config.startRow - 1).coerceIn(0, table.rows.lastIndex)
    val endIdx = (config.endRow - 1).coerceIn(startIdx, table.rows.lastIndex)
    return (startIdx..endIdx).toList()
  }

  /**
   * Returns a human-readable list of required field labels / columns used by enabled INPUT_TEXT steps
   * that do not already carry a fixedValue.
   */
  fun requiredInputSteps(steps: List<RecordedStep>): List<RecordedStep> =
    steps.filter { step ->
      step.enabled &&
        step.kind == RecordedStepKind.INPUT_TEXT &&
        step.fixedValue.isBlank() &&
        (step.columnMapping.isNotBlank() ||
          step.customFieldName.isNotBlank() ||
          step.resolvedFieldType != FieldType.UNKNOWN)
    }

  /**
   * Validates that every selected row in [table] has a non-blank value for every required
   * enabled INPUT_TEXT step in [steps].
   */
  fun validateTableRows(
    steps: List<RecordedStep>,
    table: DataTableItem,
    rowIndices: List<Int>,
  ): List<RowValidationIssue> {
    val reqSteps = requiredInputSteps(steps)
    if (reqSteps.isEmpty() || rowIndices.isEmpty()) return emptyList()

    val issues = mutableListOf<RowValidationIssue>()
    for (idx in rowIndices) {
      val row = table.rows.getOrNull(idx) ?: continue
      val missing = mutableListOf<String>()
      for (step in reqSteps) {
        val matchedCol = FieldTypeMapper.findMatchingColumn(step, table.columns)
        if (matchedCol == null) {
          val expectedLabel =
            step.columnMapping.ifBlank {
              step.customFieldName.ifBlank { step.resolvedFieldType.label }
            }
          val msg = "$expectedLabel (unmapped column)"
          if (msg !in missing) missing += msg
        } else {
          val cell = row.cells[matchedCol]?.trim().orEmpty()
          if (cell.isBlank() && matchedCol !in missing) {
            missing += matchedCol
          }
        }
      }
      if (missing.isNotEmpty()) {
        issues +=
          RowValidationIssue(
            rowIndex = idx,
            rowId = row.id,
            rowLabel = "Row ${idx + 1}",
            missingColumns = missing,
          )
      }
    }
    return issues
  }
}
