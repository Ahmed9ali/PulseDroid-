package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.MacroTemplateItem
import com.example.domain.model.Macro
import com.example.domain.model.MacroCategory
import com.example.ui.components.ExpressiveBlockPill
import com.example.ui.components.PhysicsPressableCard
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.LocalPulseColors
import java.util.Locale

private enum class TemplateFeedTab(val label: String, val testTag: String) {
  TOP_NEW("Top New", "template_tab_top_new"),
  TOP_RATED("Top Rated", "template_tab_top_rated"),
  LATEST("Latest", "template_tab_latest"),
  TOP_USER("Top User", "template_tab_top_user"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(
  templates: List<MacroTemplateItem>,
  userMacros: List<Macro>,
  accountDisplayName: String,
  onUseTemplate: (MacroTemplateItem) -> Unit,
  onCustomizeTemplate: (MacroTemplateItem) -> Unit,
  onRateTemplate: (String, Int) -> Unit,
  onUploadTemplate: (Macro, String, String, MacroCategory, String) -> Unit,
  onRefreshTemplates: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var selectedTab by rememberSaveable { mutableStateOf(TemplateFeedTab.TOP_NEW) }
  var selectedCategory by rememberSaveable { mutableStateOf(MacroCategory.ALL) }
  var onlyMyUploads by rememberSaveable { mutableStateOf(false) }
  var compactMode by rememberSaveable { mutableStateOf(false) }
  var isSearchVisible by rememberSaveable { mutableStateOf(false) }
  var searchQuery by rememberSaveable { mutableStateOf("") }

  var showListDropdown by remember { mutableStateOf(false) }
  var showMoreMenu by remember { mutableStateOf(false) }
  var showUploadSheet by rememberSaveable { mutableStateOf(false) }

  val hasActiveFilter =
    selectedCategory != MacroCategory.ALL || onlyMyUploads || searchQuery.isNotBlank()

  val visibleTemplates =
    remember(templates, selectedTab, selectedCategory, onlyMyUploads, searchQuery) {
      val filtered =
        templates.filter { tpl ->
          val matchesCategory =
            selectedCategory == MacroCategory.ALL || tpl.category == selectedCategory
          val matchesMine = !onlyMyUploads || tpl.isUserUploaded
          val q = searchQuery.trim()
          val matchesSearch =
            q.isBlank() ||
              tpl.title.contains(q, ignoreCase = true) ||
              tpl.description.contains(q, ignoreCase = true) ||
              tpl.author.contains(q, ignoreCase = true) ||
              tpl.triggers.any { it.label.contains(q, ignoreCase = true) } ||
              tpl.actions.any { it.label.contains(q, ignoreCase = true) }
          matchesCategory && matchesMine && matchesSearch
        }

      when (selectedTab) {
        TemplateFeedTab.TOP_NEW ->
          filtered.sortedByDescending { tpl ->
            (tpl.createdAtMs / 3_600_000L) + (tpl.downloads / 150L) + (tpl.rating * 20f).toLong()
          }
        TemplateFeedTab.TOP_RATED ->
          filtered.sortedWith(
            compareByDescending<MacroTemplateItem> { it.rating }.thenByDescending { it.ratingCount }
          )
        TemplateFeedTab.LATEST -> filtered.sortedByDescending { it.createdAtMs }
        TemplateFeedTab.TOP_USER ->
          filtered.sortedWith(
            compareByDescending<MacroTemplateItem> { it.authorScore }
              .thenByDescending { it.downloads }
          )
      }
    }

  val tabRowState = rememberLazyListState()

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
          title = {
            Text(
              text = "Templates",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            )
          },
          scrollBehavior = scrollBehavior,
          colors =
            TopAppBarDefaults.topAppBarColors(
              containerColor = MaterialTheme.colorScheme.surfaceContainer,
              scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
              titleContentColor = MaterialTheme.colorScheme.onSurface,
              actionIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
          actions = {
            Box {
              Surface(
                onClick = {
                  haptics.click()
                  showListDropdown = true
                },
                shape = CircleShape,
                color = Color.Transparent,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("templates_list_dropdown"),
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  BadgedBox(
                    badge = {
                      if (selectedCategory != MacroCategory.ALL || onlyMyUploads) {
                        Badge(containerColor = MaterialTheme.colorScheme.primary)
                      }
                    }
                  ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(
                        imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                        contentDescription = "Template list filter",
                        modifier = Modifier.size(22.dp),
                      )
                      Icon(
                        imageVector = Icons.Filled.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }

              DropdownMenu(
                expanded = showListDropdown,
                onDismissRequest = { showListDropdown = false },
              ) {
                Text(
                  text = "Template List",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                DropdownMenuItem(
                  text = { Text("All Categories") },
                  trailingIcon = {
                    if (selectedCategory == MacroCategory.ALL && !onlyMyUploads) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  },
                  onClick = {
                    haptics.tick()
                    selectedCategory = MacroCategory.ALL
                    onlyMyUploads = false
                    showListDropdown = false
                  },
                )
                DropdownMenuItem(
                  text = { Text("Uploaded by Me") },
                  trailingIcon = {
                    if (onlyMyUploads) {
                      Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                      )
                    }
                  },
                  onClick = {
                    haptics.tick()
                    onlyMyUploads = !onlyMyUploads
                    showListDropdown = false
                  },
                )
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                MacroCategory.entries
                  .filter { it != MacroCategory.ALL }
                  .forEach { category ->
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
                        showListDropdown = false
                      },
                    )
                  }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                DropdownMenuItem(
                  text = { Text(if (compactMode) "Detailed Cards View" else "Compact List View") },
                  leadingIcon = {
                    Icon(Icons.Filled.ViewAgenda, contentDescription = null)
                  },
                  onClick = {
                    haptics.tick()
                    compactMode = !compactMode
                    showListDropdown = false
                  },
                )
              }
            }

            IconButton(
              onClick = {
                haptics.click()
                if (isSearchVisible) {
                  searchQuery = ""
                }
                isSearchVisible = !isSearchVisible
              },
              modifier = Modifier.testTag("templates_search_button"),
            ) {
              Icon(
                imageVector = if (isSearchVisible) Icons.Filled.Close else Icons.Filled.Search,
                contentDescription = if (isSearchVisible) "Close search" else "Search templates",
              )
            }

            IconButton(
              onClick = {
                haptics.click()
                showUploadSheet = true
              },
              modifier = Modifier.testTag("templates_upload_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.CloudUpload,
                contentDescription = "Upload macro",
              )
            }

            Box {
              IconButton(
                onClick = {
                  haptics.click()
                  showMoreMenu = true
                },
                modifier = Modifier.testTag("templates_more_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.MoreVert,
                  contentDescription = "More template options",
                )
              }
              DropdownMenu(
                expanded = showMoreMenu,
                onDismissRequest = { showMoreMenu = false },
              ) {
                DropdownMenuItem(
                  text = { Text("Upload Macro") },
                  leadingIcon = { Icon(Icons.Filled.CloudUpload, contentDescription = null) },
                  onClick = {
                    haptics.click()
                    showMoreMenu = false
                    showUploadSheet = true
                  },
                )
                DropdownMenuItem(
                  text = { Text(if (compactMode) "Switch to Card View" else "Switch to Compact List") },
                  leadingIcon = { Icon(Icons.Filled.ViewAgenda, contentDescription = null) },
                  onClick = {
                    haptics.tick()
                    showMoreMenu = false
                    compactMode = !compactMode
                  },
                )
                DropdownMenuItem(
                  text = { Text("Refresh Templates") },
                  leadingIcon = { Icon(Icons.Filled.Refresh, contentDescription = null) },
                  onClick = {
                    haptics.click()
                    showMoreMenu = false
                    onRefreshTemplates()
                  },
                )
                if (hasActiveFilter) {
                  HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                  DropdownMenuItem(
                    text = { Text("Clear Filters") },
                    leadingIcon = { Icon(Icons.Filled.Close, contentDescription = null) },
                    onClick = {
                      haptics.click()
                      showMoreMenu = false
                      selectedCategory = MacroCategory.ALL
                      onlyMyUploads = false
                      searchQuery = ""
                      isSearchVisible = false
                    },
                  )
                }
              }
            }
          },
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
      }
    },
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      AnimatedVisibility(
        visible = isSearchVisible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search templates, creators, triggers, or actions") },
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
              .testTag("templates_search_input"),
        )
      }

      // Sliding feed strip: Top New, Top Rated, Latest, Top User
      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column {
          LazyRow(
            state = tabRowState,
            modifier = Modifier.fillMaxWidth().testTag("templates_sliding_tabs"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(items = TemplateFeedTab.entries, key = { it.name }) { tab ->
              val isSelected = selectedTab == tab
              FilterChip(
                selected = isSelected,
                onClick = {
                  haptics.tick()
                  selectedTab = tab
                },
                label = {
                  Text(
                    text = tab.label,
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
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (selectedTab == TemplateFeedTab.TOP_USER && visibleTemplates.isNotEmpty()) {
          item(key = "top_user_banner") {
            val topCreator = visibleTemplates.first()
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Person,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "Top Creator Spotlight: ${topCreator.author}",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = "${topCreator.authorScore} creator points • Sorted by community impact",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }

        if (visibleTemplates.isEmpty()) {
          item(key = "templates_empty_state") {
            Surface(
              shape = MaterialTheme.shapes.extraLarge,
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().testTag("templates_empty_state"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.FormatListBulleted,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(36.dp),
                )
                Text(
                  text = "No matching templates",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  textAlign = TextAlign.Center,
                )
                Text(
                  text = "Adjust your list filter or search query, or upload one of your macros.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
                if (hasActiveFilter) {
                  OutlinedButton(
                    onClick = {
                      haptics.click()
                      selectedCategory = MacroCategory.ALL
                      onlyMyUploads = false
                      searchQuery = ""
                    }
                  ) {
                    Text("Clear filters")
                  }
                }
              }
            }
          }
        } else {
          items(items = visibleTemplates, key = { it.id }) { template ->
            TemplateCard(
              template = template,
              compactMode = compactMode,
              onUseTemplate = { onUseTemplate(template) },
              onCustomizeTemplate = { onCustomizeTemplate(template) },
              onRate = { stars -> onRateTemplate(template.id, stars) },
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

  if (showUploadSheet) {
    UploadMacroTemplateSheet(
      macros = userMacros,
      defaultAuthor = accountDisplayName,
      onUpload = { macro, title, description, category, author ->
        onUploadTemplate(macro, title, description, category, author)
        selectedTab = TemplateFeedTab.LATEST
        showUploadSheet = false
      },
      onDismiss = { showUploadSheet = false },
    )
  }
}

@Composable
private fun TemplateCard(
  template: MacroTemplateItem,
  compactMode: Boolean,
  onUseTemplate: () -> Unit,
  onCustomizeTemplate: () -> Unit,
  onRate: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val pulseColors = LocalPulseColors.current
  var expanded by rememberSaveable(template.id) { mutableStateOf(false) }

  PhysicsPressableCard(
    onClick = { expanded = !expanded },
    modifier = modifier.testTag("template_card_${template.id}"),
    contentPadding = PaddingValues(if (compactMode) 14.dp else 18.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.weight(1f),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(15.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        ) {
          Text(
            text = template.category.label.uppercase(Locale.getDefault()),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        if (template.isUsed) {
          Surface(
            shape = RoundedCornerShape(15.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
          ) {
            Text(
              text = "ADDED",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSecondaryContainer,
              maxLines = 1,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Star,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = String.format(Locale.US, "%.1f", template.rating),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "(${template.ratingCount})",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Spacer(Modifier.height(8.dp))

    Text(
      text = template.title,
      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onSurface,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    Spacer(Modifier.height(2.dp))

    Text(
      text = "${template.author} • ${template.authorBadge} • ${template.downloads} uses",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )

    if (!compactMode || expanded) {
      Spacer(Modifier.height(6.dp))
      Text(
        text = template.description,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = if (expanded) 5 else 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      template.triggers.firstOrNull()?.let { trigger ->
        ExpressiveBlockPill(
          icon = Icons.Filled.Bolt,
          label = trigger.label,
          accentColor = pulseColors.triggerAccent,
          containerColor = pulseColors.triggerContainer,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      if (template.triggers.isNotEmpty() && template.actions.isNotEmpty()) {
        Icon(
          imageVector = Icons.AutoMirrored.Filled.ArrowForward,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(16.dp),
        )
      }
      template.actions.firstOrNull()?.let { action ->
        ExpressiveBlockPill(
          icon = Icons.Filled.PlayArrow,
          label = action.label,
          accentColor = pulseColors.actionAccent,
          containerColor = pulseColors.actionContainer,
          modifier = Modifier.weight(1f, fill = false),
        )
      }
      val extraSteps = (template.actions.size - 1).coerceAtLeast(0) + template.constraints.size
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
      Column(
        modifier = Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        template.triggers.forEach { trigger ->
          ExpressiveBlockPill(
            icon = Icons.Filled.Bolt,
            label = "Trigger: ${trigger.label} (${trigger.summary})",
            accentColor = pulseColors.triggerAccent,
            containerColor = pulseColors.triggerContainer,
          )
        }
        template.constraints.forEach { constraint ->
          ExpressiveBlockPill(
            icon = Icons.Filled.Shield,
            label = "Constraint: ${constraint.label}",
            accentColor = pulseColors.constraintAccent,
            containerColor = pulseColors.constraintContainer,
          )
        }
        template.actions.forEach { action ->
          ExpressiveBlockPill(
            icon = Icons.Filled.PlayArrow,
            label = "Action: ${action.label} (${action.summary})",
            accentColor = pulseColors.actionAccent,
            containerColor = pulseColors.actionContainer,
          )
        }

        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Text(
            text = "Rate template:",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            (1..5).forEach { stars ->
              val filled = stars <= template.userRated
              IconButton(
                onClick = {
                  haptics.tick()
                  onRate(stars)
                },
                modifier = Modifier.minimumInteractiveComponentSize(),
              ) {
                Icon(
                  imageVector = if (filled) Icons.Filled.Star else Icons.Outlined.StarBorder,
                  contentDescription = "Rate $stars stars",
                  tint =
                    if (filled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
          }
        }
      }
    }

    Spacer(Modifier.height(12.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      OutlinedButton(
        onClick = {
          haptics.click()
          onCustomizeTemplate()
        },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = Modifier.weight(1f).testTag("customize_template_${template.id}"),
      ) {
        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Customize", maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Button(
        onClick = {
          haptics.confirm()
          onUseTemplate()
        },
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
        modifier = Modifier.weight(1f).testTag("use_template_${template.id}"),
      ) {
        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text(
          text = if (template.isUsed) "Use Again" else "Use Template",
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      IconButton(
        onClick = {
          haptics.tick()
          expanded = !expanded
        }
      ) {
        Icon(
          imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
          contentDescription = if (expanded) "Collapse details" else "Expand details",
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UploadMacroTemplateSheet(
  macros: List<Macro>,
  defaultAuthor: String,
  onUpload: (Macro, String, String, MacroCategory, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var selectedMacro by remember(macros) { mutableStateOf(macros.firstOrNull()) }
  var titleInput by remember(selectedMacro) {
    mutableStateOf(selectedMacro?.name ?: "")
  }
  var descriptionInput by remember(selectedMacro) {
    mutableStateOf(selectedMacro?.description ?: "")
  }
  var selectedCategory by remember(selectedMacro) {
    mutableStateOf(
      selectedMacro?.category?.takeIf { it != MacroCategory.ALL } ?: MacroCategory.SYSTEM
    )
  }
  var authorInput by remember(defaultAuthor) {
    mutableStateOf(
      defaultAuthor.trim().takeIf { it.isNotBlank() }?.let {
        "@" + it.lowercase(Locale.getDefault()).replace(" ", "_")
      } ?: "@you"
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .imePadding()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Upload Macro",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          )
          Text(
            text = "Share one of your macros as a reusable community template",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close Upload Sheet")
        }
      }

      if (macros.isEmpty()) {
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "No saved macros yet",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Text(
              text = "Create or install a macro first, then upload it here so others can use it.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      } else {
        Text(
          text = "Select Macro to Upload",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(items = macros, key = { it.id }) { macro ->
            val isSelected = selectedMacro?.id == macro.id
            FilterChip(
              selected = isSelected,
              onClick = {
                haptics.tick()
                selectedMacro = macro
              },
              label = { Text(macro.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              shape = RoundedCornerShape(999.dp),
            )
          }
        }

        OutlinedTextField(
          value = titleInput,
          onValueChange = { titleInput = it },
          label = { Text("Template Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = descriptionInput,
          onValueChange = { descriptionInput = it },
          label = { Text("Description") },
          minLines = 2,
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = authorInput,
          onValueChange = { authorInput = it },
          label = { Text("Creator Handle") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        Text(
          text = "Category",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.primary,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(items = MacroCategory.entries.filter { it != MacroCategory.ALL }) { cat ->
            FilterChip(
              selected = selectedCategory == cat,
              onClick = {
                haptics.tick()
                selectedCategory = cat
              },
              label = { Text(cat.label) },
              shape = RoundedCornerShape(999.dp),
            )
          }
        }

        Button(
          onClick = {
            selectedMacro?.let { macro ->
              haptics.confirm()
              onUpload(macro, titleInput, descriptionInput, selectedCategory, authorInput)
            }
          },
          enabled = selectedMacro != null,
          modifier = Modifier.fillMaxWidth().testTag("confirm_upload_template_button"),
        ) {
          Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Upload Macro to Templates")
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}
