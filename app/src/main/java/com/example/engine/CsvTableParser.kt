package com.example.engine

import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DataTableRow

/**
 * RFC-4180-aware CSV and tab-separated (TSV) parser/serializer for My Data tables.
 * Handles quoted values, escaped double-quotes (""), CRLF/LF line endings, and pasted text.
 */
object CsvTableParser {

  /**
   * Parses raw CSV or TSV text into a list of string rows.
   * Auto-detects tab delimiter when tabs appear in the first non-blank line without quoted commas.
   */
  fun parseRecords(rawText: String, delimiterOverride: Char? = null): List<List<String>> {
    val cleaned = rawText.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r', '\n')
    val firstLine = cleaned.lineSequence().firstOrNull { it.isNotBlank() } ?: return emptyList()
    val delimiter =
      delimiterOverride
        ?: when {
          firstLine.contains('\t') -> '\t'
          firstLine.count { it == ';' } > firstLine.count { it == ',' } -> ';'
          else -> ','
        }

    val records = mutableListOf<List<String>>()
    val currentRow = mutableListOf<String>()
    val currentField = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < cleaned.length) {
      val ch = cleaned[i]
      if (inQuotes) {
        if (ch == '"') {
          if (i + 1 < cleaned.length && cleaned[i + 1] == '"') {
            currentField.append('"')
            i++
          } else {
            inQuotes = false
          }
        } else {
          currentField.append(ch)
        }
      } else {
        when (ch) {
          '"' -> inQuotes = true
          delimiter -> {
            currentRow += currentField.toString().trim()
            currentField.setLength(0)
          }
          '\n' -> {
            currentRow += currentField.toString().trim()
            currentField.setLength(0)
            if (currentRow.any { it.isNotBlank() }) {
              records += currentRow.toList()
            }
            currentRow.clear()
          }
          else -> currentField.append(ch)
        }
      }
      i++
    }
    if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
      currentRow += currentField.toString().trim()
      if (currentRow.any { it.isNotBlank() }) {
        records += currentRow.toList()
      }
    }
    return records
  }

  /**
   * Builds a [DataTableItem] from pasted or imported CSV/TSV text.
   * When [hasHeader] is true, the first non-empty record becomes column names (deduplicated).
   */
  fun parseToTable(
    name: String,
    rawText: String,
    hasHeader: Boolean = true,
  ): DataTableItem? {
    val records = parseRecords(rawText)
    if (records.isEmpty()) return null

    val maxCols = records.maxOf { it.size }.coerceAtLeast(1)
    val rawHeaders =
      if (hasHeader) {
        (0 until maxCols).map { idx ->
          records.first().getOrNull(idx)?.trim().orEmpty().ifBlank { "col_${idx + 1}" }
        }
      } else {
        (0 until maxCols).map { idx -> "col_${idx + 1}" }
      }
    val columns = deduplicateColumnNames(rawHeaders)
    val dataRecords = if (hasHeader) records.drop(1) else records
    val rows =
      dataRecords.map { record ->
        val cells = buildMap {
          columns.forEachIndexed { idx, colName ->
            put(colName, record.getOrNull(idx)?.trim().orEmpty())
          }
        }
        DataTableRow(cells = cells)
      }
    return DataTableItem(
      name = name.trim().ifBlank { "Imported Table" },
      columns = columns,
      rows = rows,
    )
  }

  /**
   * Parses raw CSV/TSV rows aligned to an existing table's [columns].
   * If the first row looks like matching column headers, it is skipped automatically.
   */
  fun parseRowsForExistingTable(
    rawText: String,
    columns: List<String>,
  ): List<DataTableRow> {
    if (columns.isEmpty()) return emptyList()
    val records = parseRecords(rawText)
    if (records.isEmpty()) return emptyList()

    val first = records.first()
    val normalizedCols = columns.map { it.trim().lowercase() }
    val firstMatchesHeader =
      first.size >= 1 &&
        first.all { cell -> normalizedCols.contains(cell.trim().lowercase()) } &&
        first.any { it.isNotBlank() }

    val dataRecords = if (firstMatchesHeader && records.size > 1) records.drop(1) else records
    val headerMap =
      if (firstMatchesHeader) {
        first.mapIndexedNotNull { idx, h ->
          val matchedCol = columns.firstOrNull { it.equals(h.trim(), ignoreCase = true) }
          if (matchedCol != null) idx to matchedCol else null
        }.toMap()
      } else {
        null
      }

    return dataRecords.map { record ->
      val cells = buildMap {
        columns.forEach { put(it, "") }
        if (headerMap != null) {
          headerMap.forEach { (idx, colName) ->
            put(colName, record.getOrNull(idx)?.trim().orEmpty())
          }
        } else {
          columns.forEachIndexed { idx, colName ->
            put(colName, record.getOrNull(idx)?.trim().orEmpty())
          }
        }
      }
      DataTableRow(cells = cells)
    }
  }

  fun tableToCsv(table: DataTableItem): String {
    if (table.columns.isEmpty()) return ""
    val sb = StringBuilder()
    sb.append(table.columns.joinToString(",") { escapeCsvCell(it) })
    for (row in table.rows) {
      sb.append('\n')
      sb.append(
        table.columns.joinToString(",") { col ->
          val raw = row.cells[col].orEmpty()
          val exported =
            if (
              raw.isNotBlank() &&
                (SecretVault.isSecretColumn(table, col) || SecretVault.isEncrypted(raw))
            ) {
              SecretVault.EXPORT_PLACEHOLDER
            } else {
              raw
            }
          escapeCsvCell(exported)
        }
      )
    }
    return sb.toString()
  }

  fun looksLikeMultiColumnCsv(rawText: String): Boolean {
    val records = parseRecords(rawText)
    if (records.size < 2) return false
    val firstCols = records.first().size
    if (firstCols < 2) return false
    return records.drop(1).any { it.size >= 2 }
  }

  private fun deduplicateColumnNames(names: List<String>): List<String> {
    val seen = mutableMapOf<String, Int>()
    return names.map { raw ->
      val base = raw.trim().ifBlank { "column" }
      val key = base.lowercase()
      val count = seen.getOrDefault(key, 0)
      seen[key] = count + 1
      if (count == 0) base else "${base}_${count + 1}"
    }
  }

  private fun escapeCsvCell(value: String): String {
    return if (value.contains(',') || value.contains('"') || value.contains('\n')) {
      "\"${value.replace("\"", "\"\"")}\""
    } else {
      value
    }
  }
}
