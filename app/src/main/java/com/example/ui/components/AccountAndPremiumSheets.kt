package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AccountPlanStatus
import com.example.data.preferences.AccountProfile
import com.example.data.preferences.AccountRoleType
import com.example.data.preferences.PremiumPackage
import com.example.ui.haptics.LocalHapticEngine

@Composable
fun AccountStatusCard(
  account: AccountProfile,
  nowMs: Long,
  onOpenAccountSheet: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticEngine.current
  val status = account.status(nowMs)
  val isExpired = status == AccountPlanStatus.TRIAL_EXPIRED
  val isPremium = status == AccountPlanStatus.PREMIUM

  Surface(
    onClick = {
      haptics.click()
      onOpenAccountSheet()
    },
    modifier = modifier.fillMaxWidth().testTag("account_summary_card"),
    shape = MaterialTheme.shapes.extraLarge,
    color = MaterialTheme.colorScheme.surfaceContainer,
    tonalElevation = 2.dp,
    border =
      BorderStroke(
        1.dp,
        if (isExpired) MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
        else MaterialTheme.colorScheme.outlineVariant,
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          modifier = Modifier.size(40.dp),
          shape = CircleShape,
          color =
            if (isExpired) MaterialTheme.colorScheme.errorContainer
            else MaterialTheme.colorScheme.primaryContainer,
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector =
                when {
                  isPremium -> Icons.Filled.WorkspacePremium
                  isExpired -> Icons.Filled.Lock
                  !account.hasAccount -> Icons.Filled.PersonAdd
                  else -> Icons.Filled.AccountCircle
                },
              contentDescription = status.badgeText,
              tint =
                if (isExpired) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
          Text(
            text =
              when {
                isPremium -> "${account.fullName} • Pro"
                isExpired ->
                  if (account.hasAccount) "${account.fullName} • Trial Ended"
                  else "2-Day Free Trial Ended"
                account.hasAccount -> "${account.fullName} • Free Trial"
                else -> "2-Day Free Trial • Go Pro"
              },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              when {
                isPremium -> "${account.roleType.label} • ${account.formattedTrialCountdown(nowMs)}"
                isExpired -> "Purchase Pro to keep automations running"
                else -> account.formattedTrialCountdown(nowMs)
              },
            style = MaterialTheme.typography.bodySmall,
            color =
              if (isExpired) MaterialTheme.colorScheme.error
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Button(
          onClick = {
            haptics.click()
            onOpenAccountSheet()
          },
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
          colors =
            if (isExpired)
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              )
            else ButtonDefaults.buttonColors(),
          modifier = Modifier.testTag("account_card_action_btn"),
        ) {
          Text(
            text =
              when {
                isExpired -> "Upgrade"
                !account.hasAccount -> "Go Pro"
                else -> "Upgrade"
              }
          )
        }
      }

      if (!isPremium) {
        LinearProgressIndicator(
          progress = { account.trialProgressFraction(nowMs) },
          modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
          color =
            if (isExpired) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AccountAndPremiumSheet(
  account: AccountProfile,
  nowMs: Long,
  onCreateOrUpdateAccount: (fullName: String, email: String, roleType: AccountRoleType) -> Unit,
  onPurchasePremium: (PremiumPackage) -> Unit,
  onSimulateTrialExpired: () -> Unit,
  onResetTrial: () -> Unit,
  onSignOut: () -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var nameInput by remember(account.fullName, account.hasAccount) {
    mutableStateOf(if (account.hasAccount) account.fullName else "")
  }
  var emailInput by remember(account.email) { mutableStateOf(account.email) }
  var roleType by remember(account.roleType) { mutableStateOf(account.roleType) }
  var selectedPackage by remember { mutableStateOf(PremiumPackage.LIFETIME) }

  val status = account.status(nowMs)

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
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Header row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Manage Account",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Create account, 2-day free trial & premium plan",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Filled.Close, contentDescription = "Close Account Sheet")
        }
      }

      // Card 1: Current Plan & 2-Day Free Trial Status Card
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector =
                when (status) {
                  AccountPlanStatus.PREMIUM -> Icons.Filled.Verified
                  AccountPlanStatus.TRIAL_EXPIRED -> Icons.Filled.Lock
                  AccountPlanStatus.FREE_TRIAL -> Icons.Filled.Schedule
                },
              contentDescription = null,
              tint =
                if (status == AccountPlanStatus.TRIAL_EXPIRED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(status.badgeText, style = MaterialTheme.typography.titleMedium)
              Text(
                text = account.formattedTrialCountdown(nowMs),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (status != AccountPlanStatus.PREMIUM) {
            LinearProgressIndicator(
              progress = { account.trialProgressFraction(nowMs) },
              modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
              color =
                if (status == AccountPlanStatus.TRIAL_EXPIRED) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.primary,
              trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            )
          }
        }
      }

      // Card 2: Account Creation / Profile Card
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = if (account.hasAccount) "Account Details" else "Create Account",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            label = { Text("Full Name") },
            placeholder = { Text("e.g. Alex Morgan") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("account_name_input"),
          )
          OutlinedTextField(
            value = emailInput,
            onValueChange = { emailInput = it },
            label = { Text("Account Email") },
            placeholder = { Text("you@example.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("account_email_input"),
          )
          Text(
            text = "Account Type",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          ExpressiveConnectedFilterGroup(
            items = AccountRoleType.entries,
            selectedItem = roleType,
            labelProvider = { it.label },
            onSelect = { roleType = it },
          )
          Text(
            text = roleType.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FilledTonalButton(
            onClick = {
              haptics.confirm()
              onCreateOrUpdateAccount(nameInput, emailInput, roleType)
            },
            modifier = Modifier.fillMaxWidth().testTag("save_account_button"),
          ) {
            Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text =
                if (account.hasAccount) "Save Account Profile"
                else "Create Account & Start 2-Day Free Trial",
              textAlign = TextAlign.Center,
            )
          }
        }
      }

      // Card 3: Premium Purchase Card
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              Icons.Filled.WorkspacePremium,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = if (account.isPremium) "PulseMacro Premium Active" else "Upgrade to Premium",
              style = MaterialTheme.typography.titleMedium,
            )
          }

          if (!account.isPremium) {
            PremiumPackage.entries.forEach { pkg ->
              val isSelected = selectedPackage == pkg
              Surface(
                onClick = {
                  haptics.tick()
                  selectedPackage = pkg
                },
                shape = RoundedCornerShape(18.dp),
                color =
                  if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                  else MaterialTheme.colorScheme.surfaceContainerLow,
                border =
                  BorderStroke(
                    if (isSelected) 2.dp else 1.dp,
                    if (isSelected) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                  ),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint =
                      if (isSelected) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(pkg.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                      pkg.description,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    pkg.price,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }

            Button(
              onClick = {
                haptics.confirm()
                onPurchasePremium(selectedPackage)
              },
              modifier = Modifier.fillMaxWidth().testTag("purchase_premium_button"),
            ) {
              Icon(
                Icons.Filled.WorkspacePremium,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = "Purchase ${selectedPackage.title} (${selectedPackage.price})",
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }

            Text(
              text = "Note: Trial & Premium state are saved locally on this device.",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            Text(
              text = "Active plan: ${account.premiumPackageLabel ?: "PulseMacro Pro"}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Card 4: Trial Preview & Account Controls Card
      Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text("Trial & Account Controls", style = MaterialTheme.typography.titleSmall)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                haptics.click()
                onSimulateTrialExpired()
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f).testTag("simulate_expiry_button"),
            ) {
              Text("Test Trial Expiry", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
              onClick = {
                haptics.confirm()
                onResetTrial()
              },
              contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Text("Reset 2-Day Free", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
          if (account.hasAccount) {
            TextButton(
              onClick = {
                haptics.reject()
                onSignOut()
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Sign Out / Switch Account", color = MaterialTheme.colorScheme.error)
            }
          }
        }
      }

      Spacer(Modifier.height(16.dp))
    }
  }
}
