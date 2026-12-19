package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DataTableItem
import com.example.data.preferences.DefaultDataProfile
import com.example.engine.RecordedStep
import com.example.engine.RepeatFailPolicy
import com.example.engine.RepeatRunConfig
import com.example.engine.RepeatRunMode
import com.example.engine.RepeatRunnerValidator
import com.example.engine.RowRunResult
import com.example.engine.RowValidationIssue

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepeatRunnerDialog(
  steps: List<RecordedStep>,
  profiles: List<DefaultDataProfile>,
  tables: List<DataTableItem>,
  initialProfileId: String?,
  initialTableId: String?,
  lastResults: List<RowRunResult>,
  lastConfig: RepeatRunConfig?,
  onStartRun: (RepeatRunConfig) -> Unit,
  onRerunFailed: () -> Unit,
  onFixTableRow: (tableId: String) -> Unit,
  onDismiss: () -> Unit,
) {
  var mode by remember { mutableStateOf(lastConfig?.mode ?: RepeatRunMode.ONCE_PROFILE) }
  var selectedProfileId by remember {
    mutableStateOf(initialProfileId ?: profiles.firstOrNull()?.id)
  }
  var selectedTableId by remember {
    mutableStateOf(initialTableId ?: tables.firstOrNull()?.id)
  }
  var useAllRows by remember { mutableStateOf(true) }
  var startRowText by remember { mutableStateOf("1") }
  var endRowText by remember { mutableStateOf("10") }
  var generatedCountText by remember { mutableStateOf((lastConfig?.generatedCount ?: 3).toString()) }
  var untilText by remember { mutableStateOf(lastConfig?.untilText.orEmpty()) }
  var maxUntilText by remember { mutableStateOf((lastConfig?.maxUntilIterations ?: 10).toString()) }
  var failPolicy by remember { mutableStateOf(lastConfig?.failPolicy ?: RepeatFailPolicy.SKIP) }
  var retryCountText by remember { mutableStateOf((lastConfig?.retryCount ?: 2).toString()) }
  var clearBeforeRow by remember { mutableStateOf(lastConfig?.clearAppDataBeforeRow ?: false) }
  var clearPkgText by remember {
    mutableStateOf(
      lastConfig?.clearAppDataPackage?.ifBlank {
        steps.firstOrNull { it.packageName.isNotBlank() }?.packageName.orEmpty()
      } ?: steps.firstOrNull { it.packageName.isNotBlank() }?.packageName.orEmpty()
    )
  }

  var showProfileMenu by remember { mutableStateOf(false) }
  var showTableMenu by remember { mutableStateOf(false) }

  var pendingConfig by remember { mutableStateOf<RepeatRunConfig?>(null) }
  var validationIssues by remember { mutableStateOf<List<RowValidationIssue>>(emptyList()) }

  val activeProfile = profiles.firstOrNull { it.id == selectedProfileId } ?: profiles.firstOrNull()
  val activeTable = tables.firstOrNull { it.id == selectedTableId } ?: tables.firstOrNull()
  val failedResults = lastResults.filter { !it.succeeded }

  if (pendingConfig != null && validationIssues.isNotEmpty() && activeTable != null) {
    PulseDialog(
      onDismissRequest = {
        pendingConfig = null
        validationIssues = emptyList()
      },
      overline = "Validation",
      icon = Icons.Filled.WarningAmber,
      iconTint = MaterialTheme.colorScheme.error,
      title = { Text("Missing Values in ${validationIssues.size} Row(s)") },
      text = {
        Column(
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "These rows are missing values required by your script steps:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          validationIssues.forEach { issue ->
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(10.dp)) {
                Text(
                  text = issue.rowLabel,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                  text = "Missing: ${issue.missingColumns.joinToString(", ")}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }
          OutlinedButton(
            onClick = {
              val tid = activeTable.id
              pendingConfig = null
              validationIssues = emptyList()
              onDismiss()
              onFixTableRow(tid)
            },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
          ) {
            Text("Open Table to Fix Rows")
          }
        }
      },
      confirmButton = {
        val cfg = pendingConfig!!
        val allSelected = RepeatRunnerValidator.selectedRowIndices(activeTable, cfg)
        val badSet = validationIssues.map { it.rowIndex }.toSet()
        val validIndices = allSelected.filterNot { it in badSet }
        Button(
          enabled = validIndices.isNotEmpty(),
          onClick = {
            onStartRun(cfg.copy(specificRowIndices = validIndices))
            pendingConfig = null
            validationIssues = emptyList()
            onDismiss()
          },
          modifier = Modifier.testTag("skip_missing_rows_button"),
        ) {
          Text("Skip Missing (${validIndices.size})")
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            pendingConfig = null
            validationIssues = emptyList()
          }
        ) {
          Text("Cancel")
        }
      },
    )
    return
  }

  PulseDialog(
    onDismissRequest = onDismiss,
    icon = Icons.Filled.PlayArrow,
    subtitle = "Run repeatedly with profile, table rows, or until text appears.",
    title = { Text("Repeat Runner") },
    maxHeightFraction = 0.85f,
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = "Run Mode",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          RepeatRunMode.entries.forEach { m ->
            FilterChip(
              selected = mode == m,
              onClick = { mode = m },
              label = { Text(m.label, style = MaterialTheme.typography.labelSmall) },
            )
          }
        }

        when (mode) {
          RepeatRunMode.ONCE_PROFILE -> {
            Box(modifier = Modifier.fillMaxWidth()) {
              Surface(
                onClick = { if (profiles.isNotEmpty()) showProfileMenu = true },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text(
                    "Profile",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    activeProfile?.name ?: "No profile available",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              DropdownMenu(
                expanded = showProfileMenu,
                onDismissRequest = { showProfileMenu = false },
              ) {
                profiles.forEach { p ->
                  DropdownMenuItem(
                    text = { Text("${p.name} (${p.fields.size} fields)") },
                    onClick = {
                      selectedProfileId = p.id
                      showProfileMenu = false
                    },
                  )
                }
              }
            }
          }

          RepeatRunMode.TABLE_ROWS -> {
            Box(modifier = Modifier.fillMaxWidth()) {
              Surface(
                onClick = { if (tables.isNotEmpty()) showTableMenu = true },
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("runner_table_picker"),
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text(
                    "Data Table",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    activeTable?.let { "${it.name} (${it.rows.size} rows)" }
                      ?: "No tables yet — create one in My Data",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
              DropdownMenu(
                expanded = showTableMenu,
                onDismissRequest = { showTableMenu = false },
              ) {
                tables.forEach { t ->
                  DropdownMenuItem(
                    text = { Text("${t.name} (${t.rows.size} rows)") },
                    onClick = {
                      selectedTableId = t.id
                      showTableMenu = false
                    },
                  )
                }
              }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = useAllRows,
                onClick = { useAllRows = true },
                label = { Text("All Rows") },
              )
              FilterChip(
                selected = !useAllRows,
                onClick = { useAllRows = false },
                label = { Text("Row Range") },
              )
            }
            if (!useAllRows) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                  value = startRowText,
                  onValueChange = { startRowText = it.filter(Char::isDigit) },
                  label = { Text("From Row") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                  value = endRowText,
                  onValueChange = { endRowText = it.filter(Char::isDigit) },
                  label = { Text("To Row") },
                  singleLine = true,
                  modifier = Modifier.weight(1f),
                )
              }
            }
          }

          RepeatRunMode.GENERATED_COUNT -> {
            OutlinedTextField(
              value = generatedCountText,
              onValueChange = { generatedCountText = it.filter(Char::isDigit) },
              label = { Text("Number of Runs (1–200)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Text(
              text = "Each run generates a fresh profile using My Data generator fields.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          RepeatRunMode.UNTIL_TEXT -> {
            OutlinedTextField(
              value = untilText,
              onValueChange = { untilText = it },
              label = { Text("Stop When Text Appears") },
              placeholder = { Text("e.g., Welcome, Success, Limit reached") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
              value = maxUntilText,
              onValueChange = { maxUntilText = it.filter(Char::isDigit) },
              label = { Text("Max Iterations Safety Cap") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }

        if (mode != RepeatRunMode.ONCE_PROFILE) {
          HorizontalDivider()
          Text(
            text = "On Row Failure",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          )
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RepeatFailPolicy.entries.forEach { fp ->
              FilterChip(
                selected = failPolicy == fp,
                onClick = { failPolicy = fp },
                label = { Text(fp.label, style = MaterialTheme.typography.labelSmall) },
              )
            }
          }
          if (failPolicy == RepeatFailPolicy.RETRY) {
            OutlinedTextField(
              value = retryCountText,
              onValueChange = { retryCountText = it.filter(Char::isDigit) },
              label = { Text("Retry Count (1–5)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          if (mode == RepeatRunMode.TABLE_ROWS || mode == RepeatRunMode.GENERATED_COUNT) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Clear app data, then relaunch",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                )
                Text(
                  text = "Runs before each row (Shizuku or Accessibility)",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = clearBeforeRow,
                onCheckedChange = { clearBeforeRow = it },
                modifier = Modifier.testTag("repeat_clear_data_switch"),
              )
            }
            if (clearBeforeRow) {
              OutlinedTextField(
                value = clearPkgText,
                onValueChange = { clearPkgText = it },
                label = { Text("Package Name to Clear & Relaunch") },
                placeholder = { Text("com.example.app") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("repeat_clear_data_package_input"),
              )
            }
          }
        }

        if (lastResults.isNotEmpty()) {
          HorizontalDivider()
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Last Run (${lastResults.count { it.succeeded }}/${lastResults.size} passed)",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            )
            if (failedResults.isNotEmpty() && lastConfig?.mode == RepeatRunMode.TABLE_ROWS) {
              FilledTonalButton(
                onClick = {
                  onRerunFailed()
                  onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp).testTag("rerun_failed_rows_button"),
              ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Re-run Failed (${failedResults.size})")
              }
            }
          }
          lastResults.take(10).forEach { r ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = if (r.succeeded) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = if (r.succeeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text =
                  if (r.succeeded) "${r.rowLabel}: Success"
                  else "${r.rowLabel}: Failed step ${r.failedStepNumber ?: "?"} (${r.reason})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled =
          steps.isNotEmpty() &&
            (mode != RepeatRunMode.TABLE_ROWS || activeTable?.rows?.isNotEmpty() == true) &&
            (mode != RepeatRunMode.UNTIL_TEXT || untilText.isNotBlank()),
        onClick = {
          val cfg =
            RepeatRunConfig(
              mode = mode,
              profileId = activeProfile?.id,
              tableId = activeTable?.id,
              startRow = if (useAllRows) 1 else (startRowText.toIntOrNull() ?: 1).coerceAtLeast(1),
              endRow =
                if (useAllRows) Int.MAX_VALUE
                else (endRowText.toIntOrNull() ?: Int.MAX_VALUE).coerceAtLeast(1),
              generatedCount = (generatedCountText.toIntOrNull() ?: 3).coerceIn(1, 200),
              maxUntilIterations = (maxUntilText.toIntOrNull() ?: 10).coerceIn(1, 100),
              untilText = untilText.trim(),
              failPolicy = failPolicy,
              retryCount = (retryCountText.toIntOrNull() ?: 2).coerceIn(1, 5),
              clearAppDataBeforeRow = clearBeforeRow,
              clearAppDataPackage = clearPkgText.trim(),
            )
          if (mode == RepeatRunMode.TABLE_ROWS && activeTable != null) {
            val indices = RepeatRunnerValidator.selectedRowIndices(activeTable, cfg)
            val issues = RepeatRunnerValidator.validateTableRows(steps, activeTable, indices)
            if (issues.isNotEmpty()) {
              pendingConfig = cfg
              validationIssues = issues
              return@Button
            }
          }
          onStartRun(cfg)
          onDismiss()
        },
        modifier = Modifier.testTag("start_repeat_run_button"),
      ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Start Run")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
  )
}
