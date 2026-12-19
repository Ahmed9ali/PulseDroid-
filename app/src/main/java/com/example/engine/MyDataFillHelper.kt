package com.example.engine

import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow
import com.example.data.preferences.DefaultDataProfile
import com.example.data.preferences.WorkspaceToolsState
import kotlin.random.Random

data class MyDataFieldPair(
  val label: String,
  val rawValue: String,
  val isSecret: Boolean,
)

data class MyDataResolvedEntry(
  val sourceName: String,
  val fieldLabel: String,
  val rawValue: String,
  val isSecret: Boolean,
  val rowNumberOneBased: Int? = null,
)

/**
 * Resolves rows, columns, and profile fields from My Data and matches them against
 * editable input field placeholders/hints on screen.
 */
object MyDataFillHelper {

  /** Selects a table row according to [rowMode]: `FIRST`, `LAST`, `INDEX`, `RANDOM`, or `NEXT_ROW`. */
  fun resolveRow(
    table: DataTableItem,
    rowMode: String,
    rowIndexOneBased: Int = 1,
    random: Random = Random.Default,
    cursorOneBased: Int = 1,
  ): Pair<DataTableRow, Int>? {
    if (table.rows.isEmpty()) return null
    val idx =
      when (rowMode.uppercase()) {
        "LAST" -> table.rows.lastIndex
        "INDEX" -> (rowIndexOneBased - 1).coerceIn(0, table.rows.lastIndex)
        "NEXT_ROW" -> (cursorOneBased - 1).coerceIn(0, table.rows.lastIndex)
        "RANDOM" -> random.nextInt(table.rows.size)
        else -> 0
      }
    return table.rows[idx] to (idx + 1)
  }

  /** Computes the next 1-based row cursor after consuming [currentRowOneBased], wrapping to 1. */
  fun nextCursorAfter(table: DataTableItem, currentRowOneBased: Int): Int {
    if (table.rows.isEmpty()) return 1
    return if (currentRowOneBased >= table.rows.size) 1 else currentRowOneBased + 1
  }

  private fun normalize(text: String): String =
    text.trim().lowercase().replace('_', ' ').replace('-', ' ').replace(Regex("\\s+"), " ")

  private fun findBestColumnName(columns: List<String>, requested: String): String? {
    val clean = requested.trim()
    if (clean.isEmpty() || columns.isEmpty()) return null
    columns.firstOrNull { it.equals(clean, ignoreCase = true) }?.let { return it }
    val normReq = normalize(clean)
    columns.firstOrNull { normalize(it) == normReq }?.let { return it }
    columns.firstOrNull {
      val nc = normalize(it)
      nc.contains(normReq) || normReq.contains(nc)
    }?.let { return it }
    val reqType = FieldTypeMapper.classifyColumnName(clean)
    if (reqType != FieldType.UNKNOWN && reqType != FieldType.CUSTOM) {
      columns.firstOrNull { FieldTypeMapper.classifyColumnName(it) == reqType }?.let { return it }
    }
    return null
  }

  private fun findBestProfileField(
    profile: DefaultDataProfile,
    requested: String,
  ): com.example.data.preferences.DefaultDataField? {
    val clean = requested.trim()
    if (clean.isEmpty() || profile.fields.isEmpty()) return null
    profile.fields.firstOrNull { it.label.equals(clean, ignoreCase = true) }?.let { return it }
    val normReq = normalize(clean)
    profile.fields.firstOrNull { normalize(it.label) == normReq }?.let { return it }
    profile.fields.firstOrNull {
      val nl = normalize(it.label)
      nl.contains(normReq) || normReq.contains(nl)
    }?.let { return it }
    val reqType = FieldTypeMapper.classifyColumnName(clean)
    if (reqType != FieldType.UNKNOWN && reqType != FieldType.CUSTOM) {
      profile.fields.firstOrNull { FieldTypeMapper.classifyColumnName(it.label) == reqType }?.let {
        return it
      }
    }
    return null
  }

  /** Resolves a single field/column value from a My Data table or profile. */
  fun resolveSingleEntry(
    toolsState: WorkspaceToolsState?,
    sourceType: String,
    sourceId: String,
    fieldName: String,
    rowMode: String = "FIRST",
    rowIndexOneBased: Int = 1,
    random: Random = Random.Default,
    cursorOneBased: Int = 1,
  ): MyDataResolvedEntry? {
    if (toolsState == null) return null
    return when (sourceType.uppercase()) {
      "PROFILE" -> {
        val profile =
          toolsState.defaultDataProfiles.firstOrNull { it.id == sourceId }
            ?: toolsState.defaultDataProfiles.firstOrNull { it.name.equals(sourceId, ignoreCase = true) }
            ?: return null
        val field = findBestProfileField(profile, fieldName) ?: return null
        val secret =
          SecretVault.isSecretField(field) ||
            SecretVault.isEncrypted(field.value) ||
            SecretVault.isSecretLabel(field.label)
        MyDataResolvedEntry(
          sourceName = profile.name,
          fieldLabel = field.label,
          rawValue = field.value,
          isSecret = secret,
        )
      }
      else -> {
        val table =
          toolsState.dataTables.firstOrNull { it.id == sourceId }
            ?: toolsState.dataTables.firstOrNull { it.name.equals(sourceId, ignoreCase = true) }
            ?: return null
        val effectiveCursor = toolsState.tableRowCursors[table.id] ?: cursorOneBased
        val (row, rowNumber) = resolveRow(table, rowMode, rowIndexOneBased, random, effectiveCursor) ?: return null
        val col = findBestColumnName(table.columns, fieldName)
          ?: findBestColumnName(row.cells.keys.toList(), fieldName)
          ?: return null
        val rawVal = row.cells[col].orEmpty()
        val secret =
          SecretVault.isSecretColumn(table, col) ||
            SecretVault.isEncrypted(rawVal) ||
            SecretVault.isSecretLabel(col)
        MyDataResolvedEntry(
          sourceName = table.name,
          fieldLabel = col,
          rawValue = rawVal,
          isSecret = secret,
          rowNumberOneBased = rowNumber,
        )
      }
    }
  }

  /** Builds all non-empty field pairs from the selected My Data table row or profile for auto-fill. */
  fun buildFillMap(
    toolsState: WorkspaceToolsState?,
    sourceType: String,
    sourceId: String,
    rowMode: String = "FIRST",
    rowIndexOneBased: Int = 1,
    random: Random = Random.Default,
    cursorOneBased: Int = 1,
  ): Triple<String, Int?, List<MyDataFieldPair>>? {
    if (toolsState == null) return null
    return when (sourceType.uppercase()) {
      "PROFILE" -> {
        val profile =
          toolsState.defaultDataProfiles.firstOrNull { it.id == sourceId }
            ?: toolsState.defaultDataProfiles.firstOrNull { it.name.equals(sourceId, ignoreCase = true) }
            ?: return null
        val pairs =
          profile.fields.mapNotNull { field ->
            if (field.value.isBlank()) return@mapNotNull null
            val secret =
              SecretVault.isSecretField(field) ||
                SecretVault.isEncrypted(field.value) ||
                SecretVault.isSecretLabel(field.label)
            MyDataFieldPair(field.label, field.value, secret)
          }
        Triple(profile.name, null, pairs)
      }
      else -> {
        val table =
          toolsState.dataTables.firstOrNull { it.id == sourceId }
            ?: toolsState.dataTables.firstOrNull { it.name.equals(sourceId, ignoreCase = true) }
            ?: return null
        val effectiveCursor = toolsState.tableRowCursors[table.id] ?: cursorOneBased
        val (row, rowNumber) = resolveRow(table, rowMode, rowIndexOneBased, random, effectiveCursor) ?: return null
        val orderedCols = (table.columns + row.cells.keys).distinct()
        val pairs =
          orderedCols.mapNotNull { col ->
            val raw = row.cells[col].orEmpty()
            if (raw.isBlank()) return@mapNotNull null
            val secret =
              SecretVault.isSecretColumn(table, col) ||
                SecretVault.isEncrypted(raw) ||
                SecretVault.isSecretLabel(col)
            MyDataFieldPair(col, raw, secret)
          }
        Triple(table.name, rowNumber, pairs)
      }
    }
  }

  /**
   * Matches an editable input's placeholder/hint/contentDescription/viewId against [fields].
   * Priority: exact label match -> normalized contains -> [FieldTypeMapper] semantic type match.
   */
  fun matchFieldForPlaceholder(
    placeholderCandidates: List<String>,
    fields: List<MyDataFieldPair>,
    viewId: String = "",
    isPasswordNode: Boolean = false,
  ): MyDataFieldPair? {
    val cleaned = placeholderCandidates.map { it.trim() }.filter { it.isNotEmpty() }
    if (fields.isEmpty() || (cleaned.isEmpty() && viewId.isBlank() && !isPasswordNode)) return null

    val normCandidates = cleaned.map(::normalize)
    // 1. Exact label match
    for (nc in normCandidates) {
      fields.firstOrNull { normalize(it.label) == nc }?.let { return it }
    }
    // 2. Normalized contains match (e.g. "Enter your email address" matches "Email")
    for (nc in normCandidates) {
      fields
        .sortedByDescending { it.label.length }
        .firstOrNull { pair ->
          val nl = normalize(pair.label)
          nl.length >= 2 && (nc.contains(nl) || nl.contains(nc))
        }
        ?.let { return it }
    }
    // 3. Semantic classification fallback via FieldTypeMapper
    val classified =
      FieldTypeMapper.classify(
        hint = cleaned.firstOrNull().orEmpty(),
        contentDescription = cleaned.getOrNull(1).orEmpty(),
        viewId = viewId,
        isPasswordNode = isPasswordNode,
      )
    if (classified != FieldType.UNKNOWN && classified != FieldType.CUSTOM) {
      fields.firstOrNull { FieldTypeMapper.classifyColumnName(it.label) == classified }?.let {
        return it
      }
      // Special fallback: confirm_password can match password if no dedicated column exists
      if (classified == FieldType.CONFIRM_PASSWORD) {
        fields.firstOrNull { FieldTypeMapper.classifyColumnName(it.label) == FieldType.PASSWORD }?.let {
          return it
        }
      }
    }
    return null
  }
}
