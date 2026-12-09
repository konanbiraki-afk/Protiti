package com.example.ui.screens

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import com.example.ui.icons.AppIcons
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.FontSizeScale
import com.example.model.NotificationMode
import com.example.model.UserSettings
import com.example.ui.theme.themePreviews
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  displayName: String,
  email: String?,
  settings: UserSettings,
  onUpdateSettings: ((UserSettings) -> UserSettings) -> Unit,
  onSendTestReminder: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var notificationPermissionDenied by remember { mutableStateOf(false) }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      notificationPermissionDenied = !granted
      if (granted) {
        onUpdateSettings { it.copy(reminderEnabled = true) }
      }
    }

  val hasNotificationPermission =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
      PackageManager.PERMISSION_GRANTED

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Text(
          text = "Settings",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
      }

      // Google Account & Sync Card
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp),
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = displayName.ifBlank { "Google Account" },
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                if (!email.isNullOrBlank()) {
                  Text(
                    text = email,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = AppIcons.CloudDone,
                  contentDescription = "Synced",
                  tint = MaterialTheme.colorScheme.tertiary,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = "Synced",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.tertiary,
                )
              }
            }
            OutlinedButton(
              onClick = onSignOut,
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(AppIcons.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Sign Out")
            }
          }
        }
      }

      // Dark Color Themes (4 palettes)
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = "Dark Color Theme",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              themePreviews.chunked(2).forEach { rowThemes ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  rowThemes.forEach { preview ->
                    val selected = settings.resolvedTheme() == preview.themeId
                    Card(
                      colors = CardDefaults.cardColors(containerColor = preview.surface),
                      border =
                        BorderStroke(
                          width = if (selected) 2.dp else 1.dp,
                          color = if (selected) preview.accent else MaterialTheme.colorScheme.outlineVariant,
                        ),
                      shape = RoundedCornerShape(14.dp),
                      modifier =
                        Modifier
                          .weight(1f)
                          .height(56.dp)
                          .clickable { onUpdateSettings { it.copy(themeId = preview.themeId.id) } }
                          .testTag("theme_option_${preview.themeId.id}"),
                    ) {
                      Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Box(
                          modifier =
                            Modifier
                              .size(20.dp)
                              .clip(CircleShape)
                              .background(preview.accent),
                        )
                        Text(
                          text = preview.themeId.label,
                          style = MaterialTheme.typography.labelLarge,
                          color = MaterialTheme.colorScheme.onSurface,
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

      // Font Size Scale
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Font Size",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FontSizeScale.entries.forEach { scale ->
                FilterChip(
                  selected = settings.resolvedFontScale() == scale,
                  onClick = { onUpdateSettings { it.copy(fontSizeScale = scale.id) } },
                  label = { Text(scale.label) },
                  modifier = Modifier.testTag("font_scale_${scale.id}"),
                )
              }
            }
          }
        }
      }

      // Daily Study Target & Study Preferences
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Daily Study Target",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${settings.dailyTarget} items/day",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
              )
            }
            Slider(
              value = settings.dailyTarget.toFloat().coerceIn(5f, 100f),
              onValueChange = { value ->
                val snapped = (value / 5f).roundToInt() * 5
                onUpdateSettings { it.copy(dailyTarget = snapped.coerceIn(5, 100).toLong()) }
              },
              valueRange = 5f..100f,
              modifier = Modifier.testTag("daily_target_slider"),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Typing input in Reverse Recall",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Type English word before revealing answer",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.preferTypingRecall,
                onCheckedChange = { checked ->
                  onUpdateSettings { it.copy(preferTypingRecall = checked) }
                },
                modifier = Modifier.testTag("typing_recall_switch"),
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Touch haptic feedback",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Subtle vibration on card taps and matches",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.autoPlayHaptics,
                onCheckedChange = { checked ->
                  onUpdateSettings { it.copy(autoPlayHaptics = checked) }
                },
                modifier = Modifier.testTag("haptics_switch"),
              )
            }
          }
        }
      }

      // Reminders & Notifications
      item {
        val timeText =
          String.format(Locale.getDefault(), "%02d:%02d", settings.reminderHour, settings.reminderMinute)

        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Daily Study Reminder",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = "Local Android alarm notification at $timeText",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = settings.reminderEnabled,
                onCheckedChange = { enabled ->
                  if (enabled && !hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  } else {
                    onUpdateSettings { it.copy(reminderEnabled = enabled) }
                  }
                },
                modifier = Modifier.testTag("reminder_enabled_switch"),
              )
            }

            if (notificationPermissionDenied) {
              Text(
                text = "Notification permission was denied. Enable notifications in Android Settings to receive daily reminders.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            }

            OutlinedButton(
              onClick = {
                TimePickerDialog(
                  context,
                  { _, hour, minute ->
                    onUpdateSettings {
                      it.copy(reminderHour = hour.toLong(), reminderMinute = minute.toLong())
                    }
                  },
                  settings.reminderHour.toInt(),
                  settings.reminderMinute.toInt(),
                  true,
                ).show()
              },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reminder_time_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(AppIcons.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Reminder Time: $timeText")
            }

            Text(
              text = "Notification Mode",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              NotificationMode.entries.forEach { mode ->
                FilterChip(
                  selected = settings.resolvedNotificationMode() == mode,
                  onClick = { onUpdateSettings { it.copy(notificationMode = mode.id) } },
                  label = { Text(mode.label) },
                  modifier = Modifier.testTag("notif_mode_${mode.id}"),
                )
              }
            }

            OutlinedButton(
              onClick = {
                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                  onSendTestReminder()
                }
              },
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_reminder_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(AppIcons.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.size(8.dp))
              Text("Send Test Notification")
            }

            Text(
              text = "Note: Android battery optimization (Doze mode) may slightly delay inexact background reminders.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
