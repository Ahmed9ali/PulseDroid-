package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.preferences.AccountPlanStatus
import com.example.data.preferences.AccountProfile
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
        else MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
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
                  else -> Icons.Filled.AutoAwesome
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
                isPremium -> "PulseDroid Pro"
                isExpired -> "Free Trial Ended"
                else -> "PulseDroid Pro"
              },
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              when {
                isPremium -> account.premiumPackageLabel ?: "All Pro features unlocked"
                isExpired -> "Upgrade to keep automations running"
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
          Text(text = if (isExpired) "Upgrade" else "Go Pro")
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

private data class ProBenefit(
  val icon: ImageVector,
  val title: String,
  val subtitle: String,
)

private val PulseProBenefits =
  listOf(
    ProBenefit(
      icon = Icons.Filled.Bolt,
      title = "Unlimited Macros & Triggers",
      subtitle = "Timers, app launches, notifications & battery rules",
    ),
    ProBenefit(
      icon = Icons.Filled.TouchApp,
      title = "Screen Recorder & Gestures",
      subtitle = "Capture and replay taps, swipes & multi-step flows",
    ),
    ProBenefit(
      icon = Icons.Filled.Code,
      title = "PulseScript & Smart OCR",
      subtitle = "Custom scripts, screen text matching & OTP reading",
    ),
    ProBenefit(
      icon = Icons.Filled.CloudDone,
      title = "Full Backups & Future Updates",
      subtitle = "JSON export/import and all upcoming Pro tools",
    ),
  )

@Composable
fun AccountAndPremiumSheet(
  account: AccountProfile,
  nowMs: Long,
  onPurchasePremium: (PremiumPackage) -> Unit,
  onDismiss: () -> Unit,
) {
  val haptics = LocalHapticEngine.current
  var selectedPackage by remember { mutableStateOf(PremiumPackage.LIFETIME) }
  val status = account.status(nowMs)
  val isPremium = status == AccountPlanStatus.PREMIUM
  val isExpired = status == AccountPlanStatus.TRIAL_EXPIRED

  val primary = MaterialTheme.colorScheme.primary
  val tertiary = MaterialTheme.colorScheme.tertiary
  val background = MaterialTheme.colorScheme.background

  Dialog(
    onDismissRequest = onDismiss,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    Box(
      modifier =
        Modifier.fillMaxSize()
          .background(background)
          .testTag("pro_subscription_screen"),
    ) {
      // Atmospheric top glow + subtle pulse rings echoing the PulseDroid brand
      Canvas(modifier = Modifier.fillMaxWidth().height(340.dp)) {
        val center = Offset(size.width * 0.5f, size.height * 0.36f)
        drawRect(
          brush =
            Brush.verticalGradient(
              colors =
                listOf(
                  primary.copy(alpha = 0.22f),
                  tertiary.copy(alpha = 0.08f),
                  Color.Transparent,
                ),
            ),
        )
        drawCircle(
          brush =
            Brush.radialGradient(
              colors = listOf(primary.copy(alpha = 0.24f), Color.Transparent),
              center = center,
              radius = size.minDimension * 0.72f,
            ),
          radius = size.minDimension * 0.72f,
          center = center,
        )
        listOf(0.32f, 0.52f, 0.74f).forEachIndexed { idx, factor ->
          drawCircle(
            color = primary.copy(alpha = 0.14f - idx * 0.035f),
            radius = size.minDimension * factor,
            center = center,
            style = Stroke(width = 1.2.dp.toPx()),
          )
        }
      }

      Column(modifier = Modifier.fillMaxSize()) {
        // Minimal top chrome
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .statusBarsPadding()
              .padding(start = 20.dp, end = 8.dp, top = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.25f)),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = primary,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text = "PRO",
                style =
                  MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                  ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }

          IconButton(
            onClick = {
              haptics.click()
              onDismiss()
            },
            modifier = Modifier.testTag("pro_close_button"),
          ) {
            Box(
              modifier =
                Modifier.size(34.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close PulseDroid Pro",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }

        // Scrollable main content
        Column(
          modifier =
            Modifier.weight(1f)
              .fillMaxWidth()
              .widthIn(max = 560.dp)
              .align(Alignment.CenterHorizontally)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 20.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Spacer(Modifier.height(6.dp))

          // Hero Emblem
          Box(
            modifier = Modifier.size(84.dp),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier.size(84.dp)
                  .clip(RoundedCornerShape(28.dp))
                  .background(primary.copy(alpha = 0.14f)),
            )
            Box(
              modifier =
                Modifier.size(64.dp)
                  .clip(RoundedCornerShape(22.dp))
                  .background(
                    Brush.linearGradient(
                      colors = listOf(primary, tertiary),
                    ),
                  ),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector =
                  if (isPremium) Icons.Filled.Verified else Icons.Filled.WorkspacePremium,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(34.dp),
              )
            }
          }

          Spacer(Modifier.height(14.dp))

          Text(
            text =
              when {
                isPremium -> "PulseDroid Pro Active"
                isExpired -> "Your Free Trial Ended"
                else -> "PulseDroid Pro"
              },
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
          )

          Spacer(Modifier.height(6.dp))

          Text(
            text =
              when {
                isPremium -> "All Pro automation tools are unlocked and ready."
                isExpired -> "Upgrade now to keep your automations running smoothly."
                else -> "Full automation power with zero limits."
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )

          Spacer(Modifier.height(12.dp))

          // Inline compact status pill (only status context, zero bulky card)
          when (status) {
            AccountPlanStatus.FREE_TRIAL -> {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.Schedule,
                      contentDescription = null,
                      tint = primary,
                      modifier = Modifier.size(14.dp),
                    )
                    Text(
                      text = account.formattedTrialCountdown(nowMs),
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                  }
                }
                LinearProgressIndicator(
                  progress = { account.trialProgressFraction(nowMs) },
                  modifier =
                    Modifier.width(168.dp).height(4.dp).clip(RoundedCornerShape(4.dp)),
                  color = primary,
                  trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )
              }
            }
            AccountPlanStatus.TRIAL_EXPIRED -> {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = "Trial expired • Upgrade required",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                  )
                }
              }
            }
            AccountPlanStatus.PREMIUM -> {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(15.dp),
                  )
                  Text(
                    text = account.premiumPackageLabel ?: "Lifetime Pro",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(22.dp))

          // Included Features card
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
              PulseProBenefits.forEachIndexed { index, benefit ->
                ProBenefitRow(benefit = benefit)
                if (index < PulseProBenefits.lastIndex) {
                  HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    thickness = 0.8.dp,
                  )
                }
              }
            }
          }

          if (!isPremium) {
            Spacer(Modifier.height(22.dp))

            Text(
              text = "Choose your plan",
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.fillMaxWidth().padding(start = 4.dp),
            )

            Spacer(Modifier.height(14.dp))

            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              PremiumPackage.entries.forEach { pkg ->
                ProPlanCard(
                  pkg = pkg,
                  selected = selectedPackage == pkg,
                  onSelect = {
                    haptics.tick()
                    selectedPackage = pkg
                  },
                )
              }
            }
          }

          Spacer(Modifier.height(24.dp))
        }

        // Pinned Bottom Action Dock
        Surface(
          modifier = Modifier.fillMaxWidth(),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          tonalElevation = 4.dp,
        ) {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            HorizontalDivider(
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
              thickness = 0.8.dp,
            )
            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .widthIn(max = 560.dp)
                  .padding(horizontal = 20.dp, vertical = 12.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (!isPremium) {
                Button(
                  onClick = {
                    haptics.confirm()
                    onPurchasePremium(selectedPackage)
                  },
                  shape = CircleShape,
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(54.dp)
                      .testTag("purchase_premium_button"),
                  colors =
                    ButtonDefaults.buttonColors(
                      containerColor = primary,
                      contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                  Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                  )
                  Spacer(Modifier.width(8.dp))
                  val ctaText =
                    if (selectedPackage == PremiumPackage.LIFETIME) {
                      "Unlock Lifetime • ${selectedPackage.price}"
                    } else {
                      "Continue • ${selectedPackage.price}${selectedPackage.billingCycle}"
                    }
                  Text(
                    text = ctaText,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                Text(
                  text =
                    if (selectedPackage == PremiumPackage.LIFETIME) {
                      "One-time unlock • Saved locally on this device"
                    } else {
                      "Flexible monthly plan • Saved locally on this device"
                    },
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              } else {
                Button(
                  onClick = {
                    haptics.click()
                    onDismiss()
                  },
                  shape = CircleShape,
                  modifier = Modifier.fillMaxWidth().height(52.dp).testTag("pro_done_button"),
                ) {
                  Text(
                    text = "Done",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ProBenefitRow(benefit: ProBenefit) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      modifier = Modifier.size(38.dp),
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = benefit.icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(19.dp),
        )
      }
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = benefit.title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = benefit.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Icon(
      imageVector = Icons.Filled.CheckCircle,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.primary,
      modifier = Modifier.size(18.dp),
    )
  }
}

@Composable
private fun ProPlanCard(
  pkg: PremiumPackage,
  selected: Boolean,
  onSelect: () -> Unit,
) {
  val borderColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      animationSpec = spring(),
      label = "planBorderColor",
    )
  val borderWidth by
    animateDpAsState(
      targetValue = if (selected) 2.dp else 1.dp,
      animationSpec = spring(),
      label = "planBorderWidth",
    )
  val containerColor by
    animateColorAsState(
      targetValue =
        if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainer,
      animationSpec = spring(),
      label = "planContainerColor",
    )

  Box(modifier = Modifier.fillMaxWidth()) {
    Surface(
      onClick = onSelect,
      modifier = Modifier.fillMaxWidth().testTag("plan_card_${pkg.name}"),
      shape = RoundedCornerShape(20.dp),
      color = containerColor,
      border = BorderStroke(borderWidth, borderColor),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (selected) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = "${pkg.title} selected",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
          )
        } else {
          Box(
            modifier =
              Modifier.size(22.dp)
                .border(
                  width = 1.8.dp,
                  color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                  shape = CircleShape,
                ),
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = pkg.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = pkg.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Column(horizontalAlignment = Alignment.End) {
          Text(
            text = pkg.price,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color =
              if (selected) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = pkg.billingCycle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    if (pkg.badge != null) {
      Surface(
        modifier =
          Modifier.align(Alignment.TopEnd)
            .offset(x = (-16).dp, y = (-10).dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 2.dp,
      ) {
        Text(
          text = pkg.badge,
          style =
            MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.6.sp,
            ),
          color = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
      }
    }
  }
}
