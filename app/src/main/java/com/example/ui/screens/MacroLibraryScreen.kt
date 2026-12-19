package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.ImportExport
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ToggleOff
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ExecutionLog
import com.example.domain.model.ExecutionStatus
import com.example.domain.model.Macro
import com.example.domain.model.MacroCategory
import com.example.engine.RunningMacroBanner
import com.example.ui.components.ExpressiveBlockPill
import com.example.ui.components.MacroSplitRunButton
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.components.PhysicsSwitch
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.LocalPulseColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MacroStatusTab(val label: String, val testTag: String) {
  FAVORITES("Favorites", "macro_tab_favorites"),
  RUNNING("Running", "macro_tab_running"),
  DISABLED("Disabled", "macro_tab_disabled"),
  ENABLED("Enabled", "macro_tab_enabled"),
  ERRORS("Errors", "macro_tab_errors"),
  ALL("All", "macro_tab_all"),
}

private enum class MacroSortOrder(val label: String) {
  RECENT("Recently Updated"),
  NAME("Name (A–Z)"),
  MOST_RUN("Most Run"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MacroLibraryScreen(
  macros: List<Macro>,
  macroLastLogs: Map<Long, ExecutionLog>,
  runningMacro: RunningMacroBanner?,
  onToggleMacro: (Macro, Boolean) -> Unit,
  onToggleFavorite: (Macro) -> Unit,
  onRunMacro: (Macro) -> Unit,
  onEditMacro: (Long) -> Unit,
  onCreateMacro: () -> Unit,
  onDuplicateMacro: (Macro) -> Unit,
  onDeleteMacro: (Long) -> Unit,
  onSetAllMacrosEnabled: (Boolean) -> Unit,
  onOpenImportExport: () -> Unit,
  onOpenScriptsStudio: () -> Unit,
  onEditSteps: (Macro) -> Unit = {},
  onRepeatRun: (Macro) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var isSearchVisible by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedTab by rememberSaveable { mutableStateOf(MacroStatusTab.ALL) }
  var selectedCategory by rememberSaveable { mutableStateOf(MacroCategory.ALL) }
  var sortOrder by rememberSaveable { mutableStateOf(MacroSortOrder.RECENT) }
  var showFilterMenu by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }

  val hasActiveFilter =
    selectedCategory != MacroCategory.ALL ||
      sortOrder != MacroSortOrder.RECENT ||
      searchQuery.isNotBlank() ||
      selectedTab != MacroStatusTab.ALL

  val statusCounts =
    remember(macros, macroLastLogs, runningMacro) {
      mapOf(
        MacroStatusTab.FAVORITES to macros.count { it.isFavorite },
        MacroStatusTab.RUNNING to macros.count { runningMacro?.macroId == it.id },
        MacroStatusTab.DISABLED to macros.count { !it.isEnabled },
        MacroStatusTab.ENABLED to macros.count { it.isEnabled },
        MacroStatusTab.ERRORS to
          macros.count { macro ->
            val st = macroLastLogs[macro.id]?.status
            st == ExecutionStatus.FAILED || st == ExecutionStatus.PARTIAL
          },
        MacroStatusTab.ALL to macros.size,
      )
    }

  val filteredMacros =
    remember(macros, macroLastLogs, runningMacro, selectedTab, selectedCategory, searchQuery, sortOrder) {
      val base =
        macros.filter { macro ->
          val matchesTab =
            when (selectedTab) {
              MacroStatusTab.FAVORITES -> macro.isFavorite
              MacroStatusTab.RUNNING -> runningMacro?.macroId == macro.id
              MacroStatusTab.DISABLED -> !macro.isEnabled
              MacroStatusTab.ENABLED -> macro.isEnabled
              MacroStatusTab.ERRORS -> {
                val st = macroLastLogs[macro.id]?.status
                st == ExecutionStatus.FAILED || st == ExecutionStatus.PARTIAL
              }
              MacroStatusTab.ALL -> true
            }
          val matchesCategory =
            selectedCategory == MacroCategory.ALL || macro.category == selectedCategory
          val q = searchQuery.trim()
          val matchesSearch =
            q.isBlank() ||
              macro.name.contains(q, ignoreCase = true) ||
              macro.description.contains(q, ignoreCase = true) ||
              macro.triggers.any { it.label.contains(q, ignoreCase = true) } ||
              macro.actions.any { it.label.contains(q, ignoreCase = true) }
          matchesTab && matchesCategory && matchesSearch
        }

      when (sortOrder) {
        MacroSortOrder.RECENT -> base.sortedByDescending { it.updatedAt }
        MacroSortOrder.NAME -> base.sortedBy { it.name.lowercase(Locale.getDefault()) }
        MacroSortOrder.MOST_RUN -> base.sortedByDescending { it.runCount }
      }
    }

  val chipListState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = "Macros",
        scrollBehavior = scrollBehavior,
        actions = {
          IconButton(
            onClick = {
              haptics.click()
              if (isSearchVisible) {
                searchQuery = ""
              }
              isSearchVisible = !isSearchVisible
            },
            modifier = Modifier.testTag("macros_search_button"),
          ) {
            Icon(
              imageVector = if (isSearchVisible) Icons.Filled.Close else Icons.Filled.Search,
              contentDescription = if (isSearchVisible) "Close search" else "Search macros",
            )
          }

          Box {
            IconButton(
              onClick = {
                haptics.click()
                showFilterMenu = true
              },
              modifier = Modifier.testTag("macros_filter_button"),
            ) {
              BadgedBox(
                badge = {
                  if (selectedCategory != MacroCategory.ALL || sortOrder != MacroSortOrder.RECENT) {
                    Badge(containerColor = MaterialTheme.colorScheme.primary)
                  }
                }
              ) {
                Icon(
                  imageVector = Icons.Filled.FilterList,
                  contentDescription = "Filter macros",
                )
              }
            }
            DropdownMenu(
              expanded = showFilterMenu,
              onDismissRequest = { showFilterMenu = false },
            ) {
              Text(
                text = "Category",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
              MacroCategory.entries.forEach { category ->
                DropdownMenuItem(
                  text = { Text(category.label) },
                  trailingIcon = {
                    if (selectedCategory == category) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  },
                  onClick = {
                    haptics.tick()
                    selectedCategory = category
                    showFilterMenu = false
                  },
                )
              }
              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
              Text(
                text = "Sort By",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
              MacroSortOrder.entries.forEach { order ->
                DropdownMenuItem(
                  text = { Text(order.label) },
                  trailingIcon = {
                    if (sortOrder == order) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  },
                  onClick = {
                    haptics.tick()
                    sortOrder = order
                    showFilterMenu = false
                  },
                )
              }
            }
          }

          Box {
            IconButton(
              onClick = {
                haptics.click()
                showMoreMenu = true
              },
              modifier = Modifier.testTag("macros_more_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "More macro options",
              )
            }
            DropdownMenu(
              expanded = showMoreMenu,
              onDismissRequest = { showMoreMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text("Enable all macros") },
                leadingIcon = { Icon(Icons.Filled.PowerSettingsNew, contentDescription = null) },
                onClick = {
                  haptics.confirm()
                  showMoreMenu = false
                  onSetAllMacrosEnabled(true)
                },
              )
              DropdownMenuItem(
                text = { Text("Disable all macros") },
                leadingIcon = { Icon(Icons.Filled.ToggleOff, contentDescription = null) },
                onClick = {
                  haptics.click()
                  showMoreMenu = false
                  onSetAllMacrosEnabled(false)
                },
              )
              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
              DropdownMenuItem(
                text = { Text("Import & export") },
                leadingIcon = { Icon(Icons.Filled.ImportExport, contentDescription = null) },
                onClick = {
                  haptics.click()
                  showMoreMenu = false
                  onOpenImportExport()
                },
              )
              DropdownMenuItem(
                text = { Text("PulseScript Studio") },
                leadingIcon = { Icon(Icons.Filled.Code, contentDescription = null) },
                onClick = {
                  haptics.click()
                  showMoreMenu = false
                  onOpenScriptsStudio()
                },
              )
              if (hasActiveFilter) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                DropdownMenuItem(
                  text = { Text("Clear all filters") },
                  leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                  onClick = {
                    haptics.click()
                    showMoreMenu = false
                    searchQuery = ""
                    isSearchVisible = false
                    selectedCategory = MacroCategory.ALL
                    sortOrder = MacroSortOrder.RECENT
                    selectedTab = MacroStatusTab.ALL
                  },
                )
              }
            }
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          haptics.confirm()
          onCreateMacro()
        },
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.testTag("macro_library_fab"),
      ) {
        Icon(Icons.Filled.Add, contentDescription = "Create Macro")
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
    ) {
      AnimatedVisibility(
        visible = isSearchVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search macros, triggers, or actions") },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(onClick = { searchQuery = "" }) {
                Icon(Icons.Filled.Close, contentDescription = "Clear search")
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 8.dp)
              .testTag("macros_search_input"),
        )
      }

      // Sliding status strip: Favorites, Running, Disabled, Enabled, Errors, All
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          LazyRow(
            state = chipListState,
            modifier = Modifier.fillMaxWidth().testTag("macros_sliding_filters"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(items = MacroStatusTab.entries, key = { it.name }) { tab ->
              val isSelected = selectedTab == tab
              val count = statusCounts[tab] ?: 0
              FilterChip(
                selected = isSelected,
                onClick = {
                  haptics.tick()
                  selectedTab = tab
                },
                label = {
                  Text(
                    text = if (count > 0) "${tab.label} ($count)" else tab.label,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                  )
                },
                shape = RoundedCornerShape(999.dp),
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
          HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
          )
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        if (runningMacro != null) {
          item(key = "running_macro_banner") {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.secondaryContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                ContainedLoadingIndicator(modifier = Modifier.size(38.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "Running: ${runningMacro.macroName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  Text(
                    text =
                      "Step ${runningMacro.currentStep}/${runningMacro.totalSteps} • ${runningMacro.stepLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }

        if (filteredMacros.isEmpty()) {
          item(key = "macros_empty_state") {
            MacroEmptyStateCard(
              hasAnyMacros = macros.isNotEmpty(),
              selectedTab = selectedTab,
              selectedCategory = selectedCategory,
              searchQuery = searchQuery,
              onCreateMacro = onCreateMacro,
              onResetFilters = {
                searchQuery = ""
                isSearchVisible = false
                selectedCategory = MacroCategory.ALL
                selectedTab = MacroStatusTab.ALL
              },
            )
          }
        } else {
          items(items = filteredMacros, key = { it.id }) { macro ->
            val lastLog = macroLastLogs[macro.id]
            MacroLibraryCard(
              macro = macro,
              lastLog = lastLog,
              isRunning = runningMacro?.macroId == macro.id,
              onToggle = { enabled -> onToggleMacro(macro, enabled) },
              onToggleFavorite = { onToggleFavorite(macro) },
              onRunNow = { onRunMacro(macro) },
              onEdit = { onEditMacro(macro.id) },
              onDuplicate = { onDuplicateMacro(macro) },
              onDelete = { onDeleteMacro(macro.id) },
              onEditSteps = { onEditSteps(macro) },
              onRepeatRun = { onRepeatRun(macro) },
              modifier =
                Modifier.animateItem(
                  placementSpec =
                    spring(
                      dampingRatio = Spring.DampingRatioMediumBouncy,
                      stiffness = Spring.StiffnessMediumLow,
                    )
                ),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MacroEmptyStateCard(
  hasAnyMacros: Boolean,
  selectedTab: MacroStatusTab,
  selectedCategory: MacroCategory,
  searchQuery: String,
  onCreateMacro: () -> Unit,
  onResetFilters: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val title =
    when {
      !hasAnyMacros -> "No macros yet"
      searchQuery.isNotBlank() -> "No matching macros"
      else -> "No ${selectedTab.label.lowercase(Locale.getDefault())} macros"
    }
  val body =
    when {
      !hasAnyMacros ->
        "Tap the + button below to create your first macro with triggers, constraints, and actions."
      searchQuery.isNotBlank() ->
        "No macros matched \"$searchQuery\". Try another keyword or clear your filters."
      selectedCategory != MacroCategory.ALL ->
        "Nothing matched ${selectedTab.label} in ${selectedCategory.label}. Switch filters to view all macros."
      else ->
        "No macros currently match the ${selectedTab.label} filter."
    }

  Surface(
    modifier = Modifier.fillMaxWidth().padding(top = 12.dp).testTag("macros_empty_state"),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    tonalElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier.size(64.dp)
            .background(
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
              shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            when {
              !hasAnyMacros -> Icons.Filled.Bolt
              selectedTab == MacroStatusTab.FAVORITES -> Icons.Filled.Star
              selectedTab == MacroStatusTab.ERRORS -> Icons.Filled.ErrorOutline
              else -> Icons.Filled.FilterList
            },
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(30.dp),
        )
      }

      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
      )
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )

      if (!hasAnyMacros) {
        Button(
          onClick = {
            haptics.confirm()
            onCreateMacro()
          },
          modifier = Modifier.testTag("empty_create_macro_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Create Macro")
        }
      } else {
        OutlinedButton(
          onClick = {
            haptics.click()
            onResetFilters()
          },
          modifier = Modifier.testTag("empty_reset_filters_button"),
        ) {
          Text("Show All Macros")
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MacroLibraryCard(
  macro: Macro,
  lastLog: ExecutionLog?,
  isRunning: Boolean,
  onToggle: (Boolean) -> Unit,
  onToggleFavorite: () -> Unit,
  onRunNow: () -> Unit,
  onEdit: () -> Unit,
  onDuplicate: () -> Unit,
  onDelete: () -> Unit,
  onEditSteps: () -> Unit = {},
  onRepeatRun: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val pulseColors = LocalPulseColors.current
  val haptics = LocalHapticEngine.current
  var expanded by rememberSaveable(macro.id) { mutableStateOf(false) }
  val hasError =
    lastLog?.status == ExecutionStatus.FAILED || lastLog?.status == ExecutionStatus.PARTIAL

  PhysicsPressableCard(
    onClick = { expanded = !expanded },
    modifier = modifier.testTag("macro_library_card_${macro.id}"),
    containerColor =
      if (macro.isEnabled) MaterialTheme.colorScheme.surfaceContainer
      else MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f),
    contentPadding = PaddingValues(18.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
          ) {
            Text(
              text = macro.category.label.uppercase(Locale.getDefault()),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
          if (hasError) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = MaterialTheme.colorScheme.errorContainer,
            ) {
              Text(
                text = if (lastLog?.status == ExecutionStatus.FAILED) "ERROR" else "PARTIAL",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          if (macro.runCount > 0) {
            Text(
              text = "${macro.runCount} runs",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Text(
          text = macro.name,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = macro.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = if (expanded) 4 else 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = {
          haptics.tick()
          onToggleFavorite()
        },
        modifier = Modifier.testTag("macro_fav_button_${macro.id}"),
      ) {
        Icon(
          imageVector = if (macro.isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
          contentDescription =
            if (macro.isFavorite) "Remove from favorites" else "Add to favorites",
          tint =
            if (macro.isFavorite) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      PhysicsSwitch(
        checked = macro.isEnabled,
        onCheckedChange = onToggle,
        modifier = Modifier.testTag("macro_lib_switch_${macro.id}"),
      )
    }

    Spacer(Modifier.height(12.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      macro.triggers.firstOrNull()?.let { trigger ->
        ExpressiveBlockPill(
          icon = Icons.Filled.Bolt,
          label = trigger.label,
          accentColor = pulseColors.triggerAccent,
          containerColor = pulseColors.triggerContainer,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      if (macro.triggers.isNotEmpty() && macro.actions.isNotEmpty()) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
      macro.actions.firstOrNull()?.let { action ->
        ExpressiveBlockPill(
          icon = Icons.Filled.PlayArrow,
          label = action.label,
          accentColor = pulseColors.actionAccent,
          containerColor = pulseColors.actionContainer,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      val extraSteps = (macro.actions.size - 1).coerceAtLeast(0) + macro.constraints.size
      if (extraSteps > 0 && !expanded) {
        Surface(
          shape = RoundedCornerShape(15.dp),
          color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
          Text(
            text = "+$extraSteps",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
          )
        }
      }
    }

    AnimatedVisibility(
      visible = expanded,
      enter = expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        macro.lastRunAt?.let { ts ->
          val formatted =
            remember(ts) { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(ts)) }
          Text(
            text = "Last executed: $formatted",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        macro.triggers.forEach { trigger ->
          Text(
            text = "Trigger: ${trigger.label} (${trigger.summary})",
            style = MaterialTheme.typography.bodySmall,
            color = pulseColors.triggerAccent,
          )
        }
        macro.actions.forEachIndexed { idx, action ->
          Text(
            text = "${idx + 1}. ${action.label} (${action.summary})",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        macro.constraints.forEach { constraint ->
          ExpressiveBlockPill(
            icon = Icons.Filled.Shield,
            label = "Constraint: ${constraint.label}",
            accentColor = pulseColors.constraintAccent,
            containerColor = pulseColors.constraintContainer,
          )
        }
        if (macro.localVariables.isNotEmpty()) {
          Text(
            text = "Local variables: ${macro.localVariables.joinToString { it.name }}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    Spacer(Modifier.height(14.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      MacroSplitRunButton(
        isRunning = isRunning,
        onRunNow = onRunNow,
        onEdit = onEdit,
        onDuplicate = onDuplicate,
        onDelete = onDelete,
        onEditSteps = onEditSteps,
        onRepeatRun = onRepeatRun,
        modifier = Modifier.testTag("macro_lib_split_run_${macro.id}"),
      )
      IconButton(
        onClick = {
          haptics.tick()
          expanded = !expanded
        }
      ) {
        AnimatedContent(targetState = expanded, label = "macro_lib_expand_chevron") { isExp ->
          Icon(
            imageVector = if (isExp) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = if (isExp) "Collapse details" else "Expand details",
          )
        }
      }
    }
  }
}
