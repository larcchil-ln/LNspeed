package com.example.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PowerSettingsNew
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.VerticalAlignTop
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.R
import com.example.data.preferences.UserPreferences
import com.example.utils.IndicatorColorOption
import com.example.utils.SpeedUnitPreference
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
  prefs: UserPreferences,
  isBatteryExempt: () -> Boolean,
  onToggleStatusBar: (Boolean) -> Unit,
  onToggleOngoingNotification: (Boolean) -> Unit,
  onToggleFloatingOverlay: (Boolean) -> Unit,
  onSelectUnit: (SpeedUnitPreference) -> Unit,
  onSelectColor: (Int) -> Unit,
  onSelectInterval: (Long) -> Unit,
  onToggleBatterySaver: (Boolean) -> Unit,
  onToggleAutoStart: (Boolean) -> Unit,
  onChangeStatusBarOffset: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var batteryExempt by remember { mutableStateOf(isBatteryExempt()) }
  var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        batteryExempt = isBatteryExempt()
        hasOverlayPermission = Settings.canDrawOverlays(context)
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  fun requestOverlayIfNeeded(enabling: Boolean) {
    if (enabling && !Settings.canDrawOverlays(context)) {
      val intent =
        Intent(
          Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
          Uri.parse("package:${context.packageName}"),
        )
      context.startActivity(intent)
    }
  }

  val accentColor = MaterialTheme.colorScheme.primary

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
      modifier =
        Modifier.widthIn(max = 640.dp)
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = stringResource(R.string.settings_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )

      // Section 1: Indicator
      SettingsSectionHeader(title = stringResource(R.string.settings_section_indicator))
      SettingsGroupCard {
        SettingsSwitchRow(
          icon = Icons.Outlined.VerticalAlignTop,
          title = stringResource(R.string.settings_status_bar),
          subtitle =
            if (!hasOverlayPermission && prefs.statusBarIndicatorEnabled)
              stringResource(R.string.perm_overlay_desc)
            else stringResource(R.string.settings_status_bar_desc),
          checked = prefs.statusBarIndicatorEnabled,
          onCheckedChange = { enabled ->
            onToggleStatusBar(enabled)
            requestOverlayIfNeeded(enabled)
          },
          accentColor = accentColor,
          testTag = "switch_status_bar",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        SettingsSwitchRow(
          icon = Icons.Outlined.Notifications,
          title = stringResource(R.string.settings_ongoing_notif),
          subtitle = stringResource(R.string.settings_ongoing_notif_desc),
          checked = prefs.ongoingNotificationEnabled,
          onCheckedChange = onToggleOngoingNotification,
          accentColor = accentColor,
          testTag = "switch_ongoing_notification",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        SettingsSwitchRow(
          icon = Icons.Outlined.PictureInPictureAlt,
          title = stringResource(R.string.settings_floating_overlay),
          subtitle = stringResource(R.string.settings_floating_overlay_desc),
          checked = prefs.floatingOverlayEnabled,
          onCheckedChange = { enabled ->
            onToggleFloatingOverlay(enabled)
            requestOverlayIfNeeded(enabled)
          },
          accentColor = accentColor,
          testTag = "switch_floating_overlay",
        )
      }

      // Section 2: Display
      SettingsSectionHeader(title = stringResource(R.string.settings_section_display))
      SettingsGroupCard {
        // Speed unit chips
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Speed,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.settings_unit),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                SpeedUnitPreference.AUTO to "Auto",
                SpeedUnitPreference.KB_PER_SEC to "KB/s",
                SpeedUnitPreference.MB_PER_SEC to "MB/s",
              )
              .forEach { (unit, label) ->
                FilterChip(
                  selected = prefs.speedUnit == unit,
                  onClick = { onSelectUnit(unit) },
                  label = { Text(label) },
                  modifier = Modifier.testTag("chip_unit_${unit.name.lowercase()}"),
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
              }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

        // Indicator Color Swatches
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Palette,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.settings_color),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          Spacer(modifier = Modifier.height(12.dp))
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            IndicatorColorOption.entries.forEach { option ->
              val selected = prefs.indicatorColorInt == option.colorInt
              if (option == IndicatorColorOption.SYSTEM_AUTO) {
                FilterChip(
                  selected = selected,
                  onClick = { onSelectColor(option.colorInt) },
                  label = { Text("System Bar") },
                  modifier = Modifier.testTag("color_option_${option.name.lowercase()}"),
                  colors =
                    FilterChipDefaults.filterChipColors(
                      selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                      selectedLabelColor = MaterialTheme.colorScheme.primary,
                    ),
                )
              } else {
                Box(
                  modifier =
                    Modifier.size(36.dp)
                      .clip(CircleShape)
                      .background(Color(option.colorInt))
                      .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color =
                          if (selected) MaterialTheme.colorScheme.onBackground
                          else MaterialTheme.colorScheme.outline,
                        shape = CircleShape,
                      )
                      .clickable { onSelectColor(option.colorInt) }
                      .testTag("color_option_${option.name.lowercase()}"),
                  contentAlignment = Alignment.Center,
                ) {
                  if (selected) {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = option.label,
                      tint =
                        if (option == IndicatorColorOption.DARK_CHARCOAL) Color.White
                        else Color(0xFF0D1012),
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

        // Update Interval Chips
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Timer,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.settings_interval),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          Spacer(modifier = Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1000L to "1s", 2000L to "2s", 3000L to "3s", 5000L to "5s").forEach {
              (ms, label) ->
              FilterChip(
                selected = prefs.updateIntervalMs == ms,
                onClick = { onSelectInterval(ms) },
                label = { Text(label) },
                modifier = Modifier.testTag("chip_interval_$label"),
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.primary,
                  ),
              )
            }
          }
        }

        if (prefs.statusBarIndicatorEnabled) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
          Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = "Status bar position offset",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
              )
              Text(
                text = "${prefs.statusBarOffsetDp} dp",
                style = MaterialTheme.typography.labelLarge,
                color = accentColor,
              )
            }
            Slider(
              value = prefs.statusBarOffsetDp.toFloat(),
              onValueChange = { onChangeStatusBarOffset(it.roundToInt()) },
              valueRange = -24f..48f,
              colors =
                SliderDefaults.colors(
                  thumbColor = accentColor,
                  activeTrackColor = accentColor,
                ),
            )
          }
        }
      }

      // Section 3: Power & Startup
      SettingsSectionHeader(title = stringResource(R.string.settings_section_power))
      SettingsGroupCard {
        SettingsSwitchRow(
          icon = Icons.Outlined.BatterySaver,
          title = stringResource(R.string.settings_battery_saver),
          subtitle = stringResource(R.string.settings_battery_saver_desc),
          checked = prefs.batterySaverEnabled,
          onCheckedChange = onToggleBatterySaver,
          accentColor = accentColor,
          testTag = "switch_battery_saver",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        SettingsSwitchRow(
          icon = Icons.Outlined.PowerSettingsNew,
          title = stringResource(R.string.settings_auto_start),
          subtitle = stringResource(R.string.settings_auto_start_desc),
          checked = prefs.autoStartOnBoot,
          onCheckedChange = onToggleAutoStart,
          accentColor = accentColor,
          testTag = "switch_auto_start",
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clickable {
                try {
                  context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (_: Exception) {
                  context.startActivity(Intent(Settings.ACTION_SETTINGS))
                }
              }
              .padding(16.dp)
              .testTag("row_battery_optimization"),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.BatterySaver,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_battery_opt),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                if (batteryExempt) stringResource(R.string.settings_battery_opt_exempt)
                else stringResource(R.string.settings_battery_opt_restricted),
              style = MaterialTheme.typography.bodyMedium,
              color =
                if (batteryExempt) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Section 4: About
      SettingsSectionHeader(title = stringResource(R.string.settings_section_about))
      SettingsGroupCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(14.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.settings_version),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.APPLICATION_ID}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))
    }
  }
}

@Composable
private fun SettingsSectionHeader(title: String) {
  Text(
    text = title.uppercase(),
    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(horizontal = 4.dp),
  )
}

@Composable
private fun SettingsGroupCard(content: @Composable () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column { content() }
  }
}

@Composable
private fun SettingsSwitchRow(
  icon: ImageVector,
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  accentColor: Color,
  testTag: String,
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clickable { onCheckedChange(!checked) }
        .padding(horizontal = 16.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(modifier = Modifier.width(10.dp))
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
      colors =
        SwitchDefaults.colors(
          checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
          checkedTrackColor = accentColor,
        ),
    )
  }
}
