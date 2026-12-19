package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.preferences.PremiumPackage
import com.example.ui.haptics.LocalHapticEngine
import com.example.ui.theme.CodeTextStyle
import com.example.ui.theme.LocalPulseColors
import kotlinx.coroutines.launch

private const val ONBOARDING_PAGE_COUNT = 4
private const val PRO_PAGE_INDEX = 3

@Composable
fun OnboardingScreen(
  onContinueFreeTrial: () -> Unit,
  onPurchasePro: (PremiumPackage) -> Unit,
) {
  val haptics = LocalHapticEngine.current
  val scope = rememberCoroutineScope()
  val pagerState = rememberPagerState(pageCount = { ONBOARDING_PAGE_COUNT })
  var selectedPackage by remember { mutableStateOf(PremiumPackage.LIFETIME) }

  val isProPage = pagerState.currentPage == PRO_PAGE_INDEX
  val primary = MaterialTheme.colorScheme.primary
  val tertiary = MaterialTheme.colorScheme.tertiary

  BackHandler(enabled = pagerState.currentPage > 0) {
    scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .testTag("onboarding_screen"),
  ) {
    // Atmospheric glow + pulse rings matching PulseDroid Pro aesthetic
    Canvas(modifier = Modifier.fillMaxWidth().height(380.dp)) {
      val center = Offset(size.width * 0.5f, size.height * 0.42f)
      drawRect(
        brush =
          Brush.verticalGradient(
            colors =
              listOf(
                primary.copy(alpha = 0.20f),
                tertiary.copy(alpha = 0.08f),
                Color.Transparent,
              ),
          ),
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors = listOf(primary.copy(alpha = 0.20f), Color.Transparent),
            center = center,
            radius = size.minDimension * 0.72f,
          ),
        radius = size.minDimension * 0.72f,
        center = center,
      )
      listOf(0.32f, 0.52f, 0.74f).forEachIndexed { idx, factor ->
        drawCircle(
          color = primary.copy(alpha = 0.13f - idx * 0.032f),
          radius = size.minDimension * factor,
          center = center,
          style = Stroke(width = 1.2.dp.toPx()),
        )
      }
    }

    Column(modifier = Modifier.fillMaxSize()) {
      // Top brand bar + Skip
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
          border = BorderStroke(1.dp, primary.copy(alpha = 0.24f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = if (isProPage) Icons.Filled.AutoAwesome else Icons.Filled.Bolt,
              contentDescription = null,
              tint = primary,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = if (isProPage) "PRO" else "PulseDroid",
              style =
                MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = if (isProPage) 1.4.sp else 0.4.sp,
                ),
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }

        if (!isProPage) {
          TextButton(
            onClick = {
              haptics.click()
              scope.launch { pagerState.animateScrollToPage(PRO_PAGE_INDEX) }
            },
            modifier = Modifier.testTag("onboarding_skip_button"),
          ) {
            Text(
              text = "Skip",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        } else {
          TextButton(
            onClick = {
              haptics.click()
              onContinueFreeTrial()
            },
            modifier = Modifier.testTag("onboarding_not_now_button"),
          ) {
            Text(
              text = "Not now",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      // Main pager content
      HorizontalPager(
        state = pagerState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
      ) { page ->
        when (page) {
          0 -> OnboardingAutomatePage()
          1 -> OnboardingRecorderPage()
          2 -> OnboardingScriptsPage()
          else ->
            OnboardingProSubscriptionPage(
              selectedPackage = selectedPackage,
              onSelectPackage = {
                haptics.tick()
                selectedPackage = it
              },
            )
        }
      }

      // Bottom action dock
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 4.dp,
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().navigationBarsPadding(),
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
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Animated pill page indicator
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              repeat(ONBOARDING_PAGE_COUNT) { idx ->
                val active = pagerState.currentPage == idx
                val dotWidth by
                  animateDpAsState(
                    targetValue = if (active) 24.dp else 7.dp,
                    animationSpec = spring(),
                    label = "indicatorWidth",
                  )
                val dotColor by
                  animateColorAsState(
                    targetValue =
                      if (active) primary
                      else MaterialTheme.colorScheme.outlineVariant,
                    animationSpec = spring(),
                    label = "indicatorColor",
                  )
                Box(
                  modifier =
                    Modifier.height(7.dp)
                      .width(dotWidth)
                      .clip(CircleShape)
                      .background(dotColor),
                )
              }
            }

            if (!isProPage) {
              Button(
                onClick = {
                  haptics.click()
                  scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                shape = CircleShape,
                modifier =
                  Modifier.fillMaxWidth()
                    .height(54.dp)
                    .testTag("onboarding_next_button"),
              ) {
                Text(
                  text = if (pagerState.currentPage == 2) "See Pro Plans" else "Next",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
              }
            } else {
              Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Button(
                  onClick = {
                    haptics.confirm()
                    onPurchasePro(selectedPackage)
                  },
                  shape = CircleShape,
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(54.dp)
                      .testTag("onboarding_subscribe_button"),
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

                TextButton(
                  onClick = {
                    haptics.click()
                    onContinueFreeTrial()
                  },
                  modifier = Modifier.fillMaxWidth().testTag("onboarding_continue_free_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(Modifier.width(6.dp))
                  Text(
                    text = "Start 2-Day Free Trial instead",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }

                Text(
                  text = "Instant unlock • Stored locally on this device",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun OnboardingAutomatePage() {
  val primary = MaterialTheme.colorScheme.primary
  Column(
    modifier =
      Modifier.fillMaxSize()
        .widthIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    // Hero image with layered floating automation badge
    Box(
      modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp),
      contentAlignment = Alignment.Center,
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        tonalElevation = 3.dp,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.22f)),
        modifier = Modifier.fillMaxWidth().height(230.dp),
      ) {
        Box {
          Image(
            painter = painterResource(R.drawable.img_automation_hero),
            contentDescription = "PulseDroid automation overview",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        Color.Transparent,
                        MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                      ),
                  ),
                ),
          )
        }
      }

      Surface(
        modifier = Modifier.align(Alignment.BottomCenter).offset(y = 18.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Bolt,
            contentDescription = null,
            tint = primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Triggers  •  Conditions  •  Actions",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }

    Spacer(Modifier.height(10.dp))

    Text(
      text = "Automate Your Phone",
      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(10.dp))

    Text(
      text =
        "Build powerful routines that run automatically on schedules, battery levels, Wi-Fi, notifications, and app launches.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun OnboardingRecorderPage() {
  val pulseColors = LocalPulseColors.current
  Column(
    modifier =
      Modifier.fillMaxSize()
        .widthIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      tonalElevation = 2.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        FlowStepPreview(
          icon = Icons.Filled.Schedule,
          accent = pulseColors.triggerAccent,
          container = pulseColors.triggerContainer,
          stepLabel = "TRIGGER",
          title = "Launch target app at 9:00 AM",
        )
        FlowStepPreview(
          icon = Icons.Filled.TouchApp,
          accent = pulseColors.actionAccent,
          container = pulseColors.actionContainer,
          stepLabel = "RECORDED",
          title = "Fill email & password from My Data",
        )
        FlowStepPreview(
          icon = Icons.Filled.PlayArrow,
          accent = pulseColors.scriptAccent,
          container = pulseColors.scriptContainer,
          stepLabel = "REPLAY",
          title = "Tap Submit across every table row",
        )
      }
    }

    Spacer(Modifier.height(28.dp))

    Text(
      text = "Record Once, Replay Anytime",
      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(10.dp))

    Text(
      text =
        "Capture taps, swipes, and text entry with the floating HUD, then repeat flows cleanly across your saved data tables.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun FlowStepPreview(
  icon: ImageVector,
  accent: Color,
  container: Color,
  stepLabel: String,
  title: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(18.dp))
        .background(container.copy(alpha = 0.65f))
        .padding(horizontal = 14.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Surface(
      modifier = Modifier.size(38.dp),
      shape = RoundedCornerShape(12.dp),
      color = accent.copy(alpha = 0.16f),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp),
        )
      }
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = stepLabel,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
        color = accent,
      )
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun OnboardingScriptsPage() {
  val pulseColors = LocalPulseColors.current
  Column(
    modifier =
      Modifier.fillMaxSize()
        .widthIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      tonalElevation = 2.dp,
      border = BorderStroke(1.dp, pulseColors.scriptAccent.copy(alpha = 0.35f)),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Code,
            contentDescription = null,
            tint = pulseColors.scriptAccent,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "auto_checkin.pulse",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = pulseColors.scriptAccent,
          )
          Spacer(Modifier.weight(1f))
          Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
        }

        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = "waitText(\"Sign in\", timeout=10s)",
              style = CodeTextStyle,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "fillMyData(\"email\", row=next)",
              style = CodeTextStyle,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = "awaitOtp(\"Verify\") -> tap(\"Done\")",
              style = CodeTextStyle,
              color = pulseColors.actionAccent,
            )
          }
        }
      }
    }

    Spacer(Modifier.height(28.dp))

    Text(
      text = "Scripts, OCR & Local Vault",
      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(10.dp))

    Text(
      text =
        "Write custom PulseScript workflows, detect screen text and OTP codes, and keep your saved data encrypted on your device.",
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

private data class OnboardingBenefit(
  val icon: ImageVector,
  val title: String,
)

private val OnboardingProBenefits =
  listOf(
    OnboardingBenefit(Icons.Filled.Bolt, "Unlimited macros, triggers & schedules"),
    OnboardingBenefit(Icons.Filled.TouchApp, "Screen recorder & smart gesture replay"),
    OnboardingBenefit(Icons.Filled.Code, "PulseScript, OCR & OTP automation"),
    OnboardingBenefit(Icons.Filled.CloudDone, "Full JSON backups & future updates"),
  )

@Composable
private fun OnboardingProSubscriptionPage(
  selectedPackage: PremiumPackage,
  onSelectPackage: (PremiumPackage) -> Unit,
) {
  val primary = MaterialTheme.colorScheme.primary
  val tertiary = MaterialTheme.colorScheme.tertiary

  Column(
    modifier =
      Modifier.fillMaxSize()
        .widthIn(max = 560.dp)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    // Glowing Pro emblem
    Box(
      modifier = Modifier.size(74.dp),
      contentAlignment = Alignment.Center,
    ) {
      Box(
        modifier =
          Modifier.size(74.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(primary.copy(alpha = 0.14f)),
      )
      Box(
        modifier =
          Modifier.size(56.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(primary, tertiary))),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.WorkspacePremium,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onPrimary,
          modifier = Modifier.size(30.dp),
        )
      }
    }

    Spacer(Modifier.height(12.dp))

    Text(
      text = "Unlock PulseDroid Pro",
      style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
      color = MaterialTheme.colorScheme.onBackground,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(4.dp))

    Text(
      text = "Choose a plan now or start your 2-day free trial.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(16.dp))

    // Compact benefits list
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OnboardingProBenefits.forEach { benefit ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = benefit.icon,
              contentDescription = null,
              tint = primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = benefit.title,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = null,
              tint = primary,
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }
    }

    Spacer(Modifier.height(18.dp))

    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      PremiumPackage.entries.forEach { pkg ->
        val selected = selectedPackage == pkg
        val borderColor by
          animateColorAsState(
            targetValue = if (selected) primary else MaterialTheme.colorScheme.outlineVariant,
            animationSpec = spring(),
            label = "onbPlanBorder",
          )
        val borderWidth by
          animateDpAsState(
            targetValue = if (selected) 2.dp else 1.dp,
            animationSpec = spring(),
            label = "onbPlanBorderWidth",
          )
        val containerColor by
          animateColorAsState(
            targetValue =
              if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.surfaceContainer,
            animationSpec = spring(),
            label = "onbPlanBg",
          )

        Box(modifier = Modifier.fillMaxWidth()) {
          Surface(
            onClick = { onSelectPackage(pkg) },
            modifier = Modifier.fillMaxWidth().testTag("onboarding_plan_${pkg.name}"),
            shape = RoundedCornerShape(20.dp),
            color = containerColor,
            border = BorderStroke(borderWidth, borderColor),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              if (selected) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = "${pkg.title} selected",
                  tint = primary,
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

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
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
                  color = if (selected) primary else MaterialTheme.colorScheme.onSurface,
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
              modifier = Modifier.align(Alignment.TopEnd).offset(x = (-16).dp, y = (-10).dp),
              shape = CircleShape,
              color = primary,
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
    }

    Spacer(Modifier.height(12.dp))
  }
}
