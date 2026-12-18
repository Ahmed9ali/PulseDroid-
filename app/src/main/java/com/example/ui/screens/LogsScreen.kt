package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import com.example.ui.components.ExpressiveConnectedFilterGroup
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.LocalPulseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String) {
  ALL("All"),
  SUCCESS("Success"),
  WARNING("Partial / Skip"),
  FAILED("Failed"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LogsScreen(
  logs: List<ExecutionLog>,
  onClearLogs: () -> Unit,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val pulseColors = LocalPulseColors.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
  var selectedFilter by remember { mutableStateOf(LogFilter.ALL) }

  val filteredLogs =
    remember(logs, selectedFilter) {
      when (selectedFilter) {
        LogFilter.ALL -> logs
        LogFilter.SUCCESS -> logs.filter { it.status == ExecutionStatus.SUCCESS }
        LogFilter.WARNING ->
          logs.filter {
            it.status == ExecutionStatus.PARTIAL || it.status == ExecutionStatus.SKIPPED_CONSTRAINT
          }
        LogFilter.FAILED -> logs.filter { it.status == ExecutionStatus.FAILED }
      }
    }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "Activity Logs",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          if (onBack != null) {
            IconButton(
              onClick = {
                haptics.click()
                onBack()
              },
              modifier = Modifier.testTag("logs_back_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          }
        },
        actions = {
          if (logs.isNotEmpty()) {
            IconButton(
              onClick = {
                haptics.reject()
                onClearLogs()
              },
              modifier = Modifier.testTag("clear_logs_button"),
            ) {
              Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear Logs")
            }
          }
        },
      )
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item(key = "log_filters") {
        ExpressiveConnectedFilterGroup(
          items = LogFilter.entries,
          selectedItem = selectedFilter,
          labelProvider = { it.label },
          onSelect = { selectedFilter = it },
        )
      }

      if (filteredLogs.isEmpty()) {
        item(key = "empty_logs") {
          Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                "No execution logs yet",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
              )
              Text(
                "Run any macro or PulseScript to inspect trigger timing and action telemetry here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      } else {
        items(items = filteredLogs, key = { it.id }) { log ->
          val (icon, tint) =
            when (log.status) {
              ExecutionStatus.SUCCESS -> Icons.Filled.CheckCircle to pulseColors.constraintAccent
              ExecutionStatus.PARTIAL -> Icons.Filled.WarningAmber to pulseColors.scriptAccent
              ExecutionStatus.SKIPPED_CONSTRAINT -> Icons.Filled.FilterAlt to pulseColors.triggerAccent
              ExecutionStatus.FAILED -> Icons.Filled.ErrorOutline to MaterialTheme.colorScheme.error
            }
          val timestampText =
            remember(log.timestamp) {
              SimpleDateFormat("MMM d • HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))
            }

          Surface(
            modifier =
              Modifier.fillMaxWidth()
                .animateItem(
                  placementSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                ),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, tint.copy(alpha = 0.35f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(icon, contentDescription = log.status.name, tint = tint, modifier = Modifier.size(20.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    log.macroName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    "${log.triggerSummary} • ${log.durationMs}ms",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  timestampText,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(Modifier.height(2.dp))
              Text(
                text = log.details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
