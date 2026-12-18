package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.CustomScript
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalPulseColors
import com.example.ui.viewmodel.ScriptConsoleState

private val SCRIPT_SNIPPETS =
  listOf(
    "tap(540, 1180)" to "tap(540, 1180)",
    "swipe(540,1500,540,600,300)" to "swipe(540, 1500, 540, 600, 300)",
    "setBrightness(60)" to "setBrightness(60)",
    "setDnd(true)" to "setDnd(true)",
    "vibrate(80)" to "vibrate(80)",
    "repeat(3) { ... }" to "repeat(3) {\n    wait(300)\n    log(\"Pass \" + index)\n}",
    "if (battery() < 25)" to
      "if (battery() < 25) {\n    setBrightness(20)\n    notify(\"Low Power\", \"Dimmed screen\")\n}",
  )

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScriptsScreen(
  scripts: List<CustomScript>,
  consoleState: ScriptConsoleState,
  onRunScript: (CustomScript) -> Unit,
  onSaveScript: (CustomScript) -> Unit,
  onDeleteScript: (Long) -> Unit,
  onBack: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val pulseColors = LocalPulseColors.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var editingScript by remember { mutableStateOf<CustomScript?>(null) }
  BackHandler(enabled = editingScript != null) { editingScript = null }
  BackHandler(enabled = editingScript == null && onBack != null) { onBack?.invoke() }

  var draftName by remember(editingScript?.id) { mutableStateOf(editingScript?.name ?: "") }
  var draftDesc by remember(editingScript?.id) { mutableStateOf(editingScript?.description ?: "") }
  var draftCode by remember(editingScript?.id) {
    mutableStateOf(
      editingScript?.code
        ?: "// PulseScript Studio\nlet pct = battery()\nlog(\"Battery at \" + pct + \"%\")\nvibrate(60)\nnotify(\"PulseScript\", \"Completed cleanly!\")"
    )
  }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "My Scripts",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          if (onBack != null) {
            IconButton(
              onClick = {
                haptics.click()
                onBack()
              },
              modifier = Modifier.testTag("scripts_back_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
          }
        },
      )
    },
    floatingActionButton = {
      if (editingScript == null) {
        FloatingActionButton(
          onClick = {
            haptics.confirm()
            editingScript =
              CustomScript(
                id = 0L,
                name = "New Automation Script",
                description = "Custom variables, system settings, and UI gestures",
                code =
                  "// PulseScript\nlet level = battery()\nlog(\"Battery: \" + level + \"%\")\nvibrate(60)",
              )
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("new_script_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Create Script")
        }
      }
    },
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 96.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      if (editingScript == null && consoleState.result != null) {
        item(key = "quick_console_output") {
          val res = consoleState.result
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border =
              BorderStroke(
                1.dp,
                if (res.success) pulseColors.constraintAccent.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
              ),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  Icons.Filled.Terminal,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                  tint =
                    if (res.success) pulseColors.constraintAccent
                    else MaterialTheme.colorScheme.error,
                )
                Text(
                  text =
                    if (res.success) "Last Console Output (${res.durationMs}ms)"
                    else "Script Error (Line ${res.errorLine})",
                  style = MaterialTheme.typography.labelMedium,
                )
              }
              Text(
                text = res.logs.joinToString("\n").ifBlank { res.errorMessage ?: "No console output." },
                style = CodeTextStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
      if (editingScript != null) {
        item(key = "script_editor_card") {
          Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, pulseColors.scriptAccent.copy(alpha = 0.5f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Icon(
                    Icons.Filled.Code,
                    contentDescription = null,
                    tint = pulseColors.scriptAccent,
                  )
                  Text(
                    text = "Script Workbench",
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                FilledTonalButton(
                  onClick = {
                    haptics.click()
                    editingScript = null
                  }
                ) {
                  Text("Close")
                }
              }

              OutlinedTextField(
                value = draftName,
                onValueChange = { draftName = it },
                label = { Text("Script Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("script_name_input"),
              )
              OutlinedTextField(
                value = draftDesc,
                onValueChange = { draftDesc = it },
                label = { Text("Description") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )

              Text(
                text = "Tap to insert PulseScript command:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                SCRIPT_SNIPPETS.forEach { (label, snippet) ->
                  SuggestionChip(
                    onClick = {
                      haptics.tick()
                      draftCode =
                        if (draftCode.endsWith("\n") || draftCode.isBlank()) draftCode + snippet
                        else "$draftCode\n$snippet"
                    },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                  )
                }
              }

              OutlinedTextField(
                value = draftCode,
                onValueChange = { draftCode = it },
                label = { Text("PulseScript Code") },
                textStyle = CodeTextStyle,
                minLines = 8,
                maxLines = 16,
                modifier = Modifier.fillMaxWidth().testTag("script_code_input"),
                shape = RoundedCornerShape(16.dp),
              )

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = {
                    haptics.confirm()
                    val current =
                      (editingScript ?: CustomScript(name = draftName, description = draftDesc, code = draftCode))
                        .copy(
                          name = draftName.ifBlank { "Untitled Script" },
                          description = draftDesc.ifBlank { "Custom PulseScript" },
                          code = draftCode,
                        )
                    onRunScript(current)
                  },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                  modifier = Modifier.weight(1f).testTag("run_script_button"),
                ) {
                  if (consoleState.isRunning) {
                    ContainedLoadingIndicator(modifier = Modifier.size(20.dp))
                  } else {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                  }
                  Spacer(Modifier.width(6.dp))
                  Text(
                    if (consoleState.isRunning) "Executing..." else "Run Now",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                FilledTonalButton(
                  onClick = {
                    haptics.confirm()
                    val saved =
                      (editingScript ?: CustomScript(name = draftName, description = draftDesc, code = draftCode))
                        .copy(
                          name = draftName.ifBlank { "Untitled Script" },
                          description = draftDesc.ifBlank { "Custom PulseScript" },
                          code = draftCode,
                        )
                    onSaveScript(saved)
                    editingScript = null
                  },
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                  modifier = Modifier.weight(1f).testTag("save_script_button"),
                ) {
                  Icon(Icons.Filled.Save, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text("Save", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
              }

              AnimatedVisibility(
                visible = consoleState.result != null,
                enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
              ) {
                consoleState.result?.let { res ->
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border =
                      BorderStroke(
                        1.dp,
                        if (res.success) pulseColors.constraintAccent.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.6f),
                      ),
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                      ) {
                        Icon(
                          Icons.Filled.Terminal,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                          tint =
                            if (res.success) pulseColors.constraintAccent
                            else MaterialTheme.colorScheme.error,
                        )
                        Text(
                          text =
                            if (res.success) "Console Output (${res.durationMs}ms)"
                            else "Syntax / Runtime Error (Line ${res.errorLine})",
                          style = MaterialTheme.typography.labelMedium,
                        )
                      }
                      Text(
                        text = res.logs.joinToString("\n").ifBlank { "No console output." },
                        style = CodeTextStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      items(items = scripts, key = { it.id }) { script ->
        PhysicsPressableCard(
          onClick = { editingScript = script },
          modifier = Modifier.testTag("script_card_${script.id}"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                script.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                script.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                "${script.lastStatus} • ${script.runCount} runs",
                style = MaterialTheme.typography.labelSmall,
                color = pulseColors.scriptAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Row {
              IconButton(
                onClick = {
                  haptics.confirm()
                  onRunScript(script)
                },
                modifier = Modifier.testTag("quick_run_script_${script.id}"),
              ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "Run script")
              }
              IconButton(
                onClick = {
                  haptics.reject()
                  onDeleteScript(script.id)
                }
              ) {
                Icon(
                  Icons.Filled.DeleteOutline,
                  contentDescription = "Delete script",
                  tint = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
          Spacer(Modifier.height(8.dp))
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
          ) {
            Text(
              text = script.code.lines().take(4).joinToString("\n"),
              style = CodeTextStyle,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.fillMaxWidth().padding(10.dp),
              maxLines = 4,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}
