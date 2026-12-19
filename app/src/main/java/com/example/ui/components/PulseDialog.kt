package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Compact, expressive Material 3 dialog used across PulseDroid.
 *
 * Compared to default M3 [androidx.compose.material3.AlertDialog]:
 * - Tighter spacing and smaller title typography so forms feel crisp instead of oversized.
 * - Height-capped to a fraction of the available viewport so headers and action buttons stay pinned.
 * - Adaptive max width for phones, foldables, and tablets with full keyboard (`imePadding`) support.
 */
@Composable
fun PulseDialog(
  onDismissRequest: () -> Unit,
  title: @Composable () -> Unit,
  confirmButton: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  dismissButton: (@Composable () -> Unit)? = null,
  overline: String? = null,
  subtitle: String? = null,
  icon: ImageVector? = null,
  iconTint: Color = MaterialTheme.colorScheme.primary,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
  maxWidthFraction: Float = 0.92f,
  maxHeightFraction: Float = 0.80f,
  text: @Composable (() -> Unit)? = null,
) {
  Dialog(
    onDismissRequest = onDismissRequest,
    properties =
      DialogProperties(
        usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false,
      ),
  ) {
    BoxWithConstraints(
      modifier =
        Modifier.fillMaxWidth()
          .systemBarsPadding()
          .imePadding()
          .padding(horizontal = 16.dp, vertical = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      val maxDialogHeight = (maxHeight * maxHeightFraction).coerceAtLeast(220.dp)
      Surface(
        modifier =
          modifier
            .fillMaxWidth(maxWidthFraction.coerceIn(0.7f, 1f))
            .widthIn(max = 440.dp)
            .heightIn(max = maxDialogHeight),
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          // Compact header
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            if (icon != null) {
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint = iconTint,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
              if (!overline.isNullOrBlank()) {
                Text(
                  text = overline.uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                ProvideTextStyle(
                  MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                ) {
                  title()
                }
              }
              if (!subtitle.isNullOrBlank()) {
                Text(
                  text = subtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }

          if (text != null) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
            )
            Box(
              modifier =
                Modifier.fillMaxWidth()
                  .weight(1f, fill = false)
                  .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
              CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant
              ) {
                ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                  text()
                }
              }
            }
          }

          HorizontalDivider(
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
          )
          // Pinned compact footer
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (dismissButton != null) {
              dismissButton()
            }
            confirmButton()
          }
        }
      }
    }
  }
}

/**
 * Convenience overload with an explicit [ColumnScope] content area.
 */
@Composable
fun PulseDialogSection(
  verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(8.dp),
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = verticalArrangement,
    content = content,
  )
}
