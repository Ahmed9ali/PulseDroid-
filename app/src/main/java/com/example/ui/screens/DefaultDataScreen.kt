package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.DefaultDataField
import com.example.data.preferences.DefaultDataProfile
import com.example.engine.FieldTypeMapper
import com.example.engine.SecretVault
import com.example.ui.components.PulseDialog
import com.example.ui.components.PulseTopAppBar
import com.example.ui.haptics.LocalHapticEngine

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefaultDataScreen(
  profile: DefaultDataProfile?,
  onGenerateAll: () -> Unit,
  onUpsertField: (fieldId: String?, label: String, value: String, isSecret: Boolean?) -> Unit,
  onDeleteField: (fieldId: String) -> Unit,
  onCopiedField: (String) -> Unit,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val haptics = LocalHapticEngine.current
  @Suppress("DEPRECATION") val clipboard = LocalClipboardManager.current
  val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

  var editingField by remember { mutableStateOf<DefaultDataField?>(null) }
  var showFieldDialog by remember { mutableStateOf(false) }
  var fieldLabelDraft by remember { mutableStateOf("") }
  var fieldValueDraft by remember { mutableStateOf("") }
  var fieldIsSecretDraft by remember { mutableStateOf(false) }
  var fieldSecretTouched by remember { mutableStateOf(false) }
  val revealedFieldIds = remember { mutableStateMapOf<String, Boolean>() }

  Scaffold(
    modifier = modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      PulseTopAppBar(
        title = profile?.name ?: "Generate Data",
        scrollBehavior = scrollBehavior,
        navigationIcon = {
          IconButton(
            onClick = {
              haptics.click()
              onBack()
            },
            modifier = Modifier.testTag("default_data_back_button"),
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
    floatingActionButton = {
      if (profile != null) {
        FloatingActionButton(
          onClick = {
            haptics.click()
            editingField = null
            fieldLabelDraft = ""
            fieldValueDraft = ""
            fieldIsSecretDraft = false
            fieldSecretTouched = false
            showFieldDialog = true
          },
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.testTag("default_data_add_field_fab"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = "Add Field")
        }
      }
    },
  ) { innerPadding ->
    val fields = profile?.fields.orEmpty()
    if (fields.isEmpty()) {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .padding(innerPadding)
            .padding(horizontal = 24.dp)
            .testTag("default_data_empty_state"),
        contentAlignment = Alignment.Center,
      ) {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.primaryContainer,
              modifier = Modifier.size(54.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(13.dp),
              )
            }
            Text(
              text = "No profile data generated yet",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              textAlign = TextAlign.Center,
            )
            Text(
              text =
                "Tap Generate All Data below to auto-fill name, date of birth, email, password, address, phone number, country code, OTP, and more in 1 click.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Button(
              onClick = {
                haptics.confirm()
                onGenerateAll()
              },
              modifier = Modifier.fillMaxWidth().testTag("default_data_empty_generate_button"),
            ) {
              Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Generate All Data")
            }
            OutlinedButton(
              onClick = {
                haptics.click()
                editingField = null
                fieldLabelDraft = ""
                fieldValueDraft = ""
                fieldIsSecretDraft = false
                fieldSecretTouched = false
                showFieldDialog = true
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(8.dp))
              Text("Add Custom Field")
            }
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(items = fields, key = { it.id }) { field ->
          val isSecret = SecretVault.isSecretField(field)
          val isRevealed = revealedFieldIds[field.id] == true
          val displayValue =
            when {
              field.value.isBlank() -> ""
              isSecret && !isRevealed -> FieldTypeMapper.maskValue(field.value, isSecret = true)
              isSecret -> SecretVault.decryptIfEncrypted(field.value)
              else -> field.value
            }
          Surface(
            modifier = Modifier.fillMaxWidth().testTag("default_field_card_${field.id}"),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Column(
              modifier =
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 14.dp),
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                if (isSecret) {
                  Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Encrypted secret field",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                  )
                }
                Text(
                  text = field.label,
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f),
                )
                if (isSecret) {
                  IconButton(
                    onClick = {
                      haptics.click()
                      revealedFieldIds[field.id] = !isRevealed
                    },
                    modifier = Modifier.testTag("default_field_reveal_${field.id}"),
                  ) {
                    Icon(
                      imageVector =
                        if (isRevealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                      contentDescription = if (isRevealed) "Hide ${field.label}" else "Reveal ${field.label}",
                    )
                  }
                }
                IconButton(
                  onClick = {
                    haptics.click()
                    editingField = field
                    fieldLabelDraft = field.label
                    fieldValueDraft =
                      if (isSecret) SecretVault.decryptIfEncrypted(field.value) else field.value
                    fieldIsSecretDraft = isSecret
                    fieldSecretTouched = true
                    showFieldDialog = true
                  },
                  modifier = Modifier.testTag("default_field_edit_${field.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = "Edit ${field.label}",
                  )
                }
                IconButton(
                  onClick = {
                    haptics.confirm()
                    val copyValue =
                      if (isSecret) SecretVault.decryptIfEncrypted(field.value) else field.value
                    clipboard.setText(AnnotatedString(copyValue))
                    onCopiedField("Copied ${field.label}")
                  },
                  modifier = Modifier.testTag("default_field_copy_${field.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy ${field.label}",
                  )
                }
                IconButton(
                  onClick = {
                    haptics.reject()
                    onDeleteField(field.id)
                  },
                  modifier = Modifier.testTag("default_field_delete_${field.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = "Delete ${field.label}",
                    tint = MaterialTheme.colorScheme.error,
                  )
                }
              }
              Text(
                text = displayValue,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
              )
            }
          }
        }
      }
    }
  }

  if (showFieldDialog) {
    PulseDialog(
      onDismissRequest = { showFieldDialog = false },
      icon = if (editingField == null) Icons.Filled.Add else Icons.Filled.Edit,
      overline = "Default Data",
      subtitle = "Used when filling matching fields",
      title = { Text(if (editingField == null) "Add Field" else "Edit Field") },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          OutlinedTextField(
            value = fieldLabelDraft,
            onValueChange = {
              fieldLabelDraft = it
              if (!fieldSecretTouched) {
                fieldIsSecretDraft = SecretVault.isSecretLabel(it)
              }
            },
            label = { Text("Field Label") },
            placeholder = { Text("e.g., Email, OTP, Password") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedTextField(
            value = fieldValueDraft,
            onValueChange = { fieldValueDraft = it },
            label = { Text("Value") },
            placeholder = { Text("Enter value") },
            singleLine = fieldIsSecretDraft,
            maxLines = if (fieldIsSecretDraft) 1 else 3,
            visualTransformation =
              if (fieldIsSecretDraft) PasswordVisualTransformation() else VisualTransformation.None,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Checkbox(
              checked = fieldIsSecretDraft,
              onCheckedChange = {
                fieldSecretTouched = true
                fieldIsSecretDraft = it
              },
            )
            Text(
              text = "Mark as secret (encrypted at rest)",
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
      },
      confirmButton = {
        Button(
          enabled = fieldLabelDraft.isNotBlank() && fieldValueDraft.isNotBlank(),
          onClick = {
            haptics.confirm()
            onUpsertField(editingField?.id, fieldLabelDraft, fieldValueDraft, fieldIsSecretDraft)
            showFieldDialog = false
          },
        ) {
          Text("Save")
        }
      },
      dismissButton = {
        TextButton(onClick = { showFieldDialog = false }) { Text("Cancel") }
      },
    )
  }
}
