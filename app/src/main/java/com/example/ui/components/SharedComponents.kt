package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PhoneProfileEntity
import com.example.data.model.AdStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun statusColors(status: AdStatus): Pair<Color, Color> {
  val scheme = MaterialTheme.colorScheme
  return when (status) {
    AdStatus.LIVE -> scheme.primaryContainer to scheme.onPrimaryContainer
    AdStatus.PARTIAL -> scheme.tertiaryContainer to scheme.onTertiaryContainer
    AdStatus.NOT_FOUND -> scheme.errorContainer to scheme.onErrorContainer
    AdStatus.ERROR -> scheme.errorContainer to scheme.onErrorContainer
    AdStatus.UNCHECKED -> scheme.surfaceVariant to scheme.onSurfaceVariant
  }
}

@Composable
fun AdStatusBadge(
  status: AdStatus,
  modifier: Modifier = Modifier,
) {
  val (bg, fg) = statusColors(status)
  val icon =
    when (status) {
      AdStatus.LIVE -> Icons.Filled.CheckCircle
      AdStatus.PARTIAL -> Icons.Filled.Warning
      AdStatus.NOT_FOUND -> Icons.Filled.Error
      AdStatus.ERROR -> Icons.Filled.Error
      AdStatus.UNCHECKED -> Icons.Filled.HelpOutline
    }

  Surface(
    color = bg,
    contentColor = fg,
    shape = CircleShape,
    modifier = modifier,
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = status.label,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = status.label,
        style = MaterialTheme.typography.labelLarge,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun ActivePhoneStrip(
  activePhone: PhoneProfileEntity?,
  totalPhones: Int,
  onSwitchClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
    modifier =
      modifier
        .fillMaxWidth()
        .testTag("active_phone_strip")
        .clickable(onClick = onSwitchClick),
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
        shape = CircleShape,
        modifier = Modifier.size(34.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.PhoneAndroid,
          contentDescription = "Active phone profile",
          modifier = Modifier.padding(7.dp),
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = activePhone?.label ?: "Loading phone profile...",
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text =
            if (activePhone != null) {
              "${activePhone.osVersion} • ${activePhone.viewportWidth}×${activePhone.viewportHeight} • $totalPhones phones ready"
            } else {
              "Tap to manage phone profiles"
            },
          style = MaterialTheme.typography.labelSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.width(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
          text = "Switch",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Icon(
          imageVector = Icons.Filled.SwapHoriz,
          contentDescription = "Switch active phone",
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun SafetyGuideDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.Security,
        contentDescription = "Safe testing information",
        tint = MaterialTheme.colorScheme.primary,
      )
    },
    title = {
      Text(
        text = stringResource(R.string.safety_banner_title),
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = stringResource(R.string.safety_banner_body),
          style = MaterialTheme.typography.bodyMedium,
        )
        Surface(
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(12.dp),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Info,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text =
                "Tip: Enable Clean Session Mode on your phone profiles to clear cookies & cache before each layout preview.",
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("safety_dialog_ok"),
      ) {
        Text("Got it")
      }
    },
  )
}

fun formatTimestamp(millis: Long?): String {
  if (millis == null || millis <= 0L) return "Never"
  val formatter = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
  return formatter.format(Date(millis))
}
