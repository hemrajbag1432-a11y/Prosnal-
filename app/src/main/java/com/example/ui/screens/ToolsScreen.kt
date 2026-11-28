package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AndroidSettingType
import com.example.domain.model.CapturedNotification
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.PermissionStatus
import com.example.domain.model.ReminderItem
import com.example.ui.WeatherUiState
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.CardHudSurface
import com.example.ui.theme.ElevatedHudSurface
import com.example.ui.theme.HudBorder
import com.example.ui.theme.IceCyan
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SoftSteelText
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ToolsScreen(
    weatherState: WeatherUiState,
    defaultCity: String,
    reminders: List<ReminderItem>,
    notifications: List<CapturedNotification>,
    installedApps: List<InstalledAppInfo>,
    permissionStatus: PermissionStatus,
    flashlightOn: Boolean,
    onRefreshWeatherCity: (String) -> Unit,
    onRefreshWeatherLocation: () -> Unit,
    onAddReminder: (String, Long) -> Unit,
    onToggleReminder: (ReminderItem) -> Unit,
    onDeleteReminder: (ReminderItem) -> Unit,
    onSendReply: (CapturedNotification, String) -> Unit,
    onToggleFlashlight: () -> Unit,
    onOpenSetting: (AndroidSettingType) -> Unit,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onPermissionUpdated: () -> Unit,
    modifier: Modifier = Modifier
) {
    var cityInput by rememberSaveable(defaultCity) { mutableStateOf(defaultCity) }
    var reminderTitle by rememberSaveable { mutableStateOf("") }
    var reminderDelayMinutes by rememberSaveable { mutableLongStateOf(15L) }
    var appFilter by rememberSaveable { mutableStateOf("") }

    var replyDialogTarget by remember { mutableStateOf<CapturedNotification?>(null) }
    var replyDraft by remember { mutableStateOf("") }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPermissionUpdated()
        if (granted) onRefreshWeatherLocation()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onPermissionUpdated()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "SYSTEMS & SMART TOOLS",
                style = MaterialTheme.typography.titleLarge,
                color = NeonCyan
            )

            // 1. Live Weather Card
            HudSectionCard(title = "WEATHER TELEMETRY", icon = Icons.Outlined.WbSunny) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = cityInput,
                        onValueChange = { cityInput = it },
                        label = { Text("City", color = SoftSteelText) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NeonCyan,
                            unfocusedBorderColor = HudBorder,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weather_city_input")
                    )
                    IconButton(
                        onClick = { onRefreshWeatherCity(cityInput) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh city weather",
                            tint = NeonCyan
                        )
                    }
                    IconButton(
                        onClick = {
                            if (permissionStatus.coarseLocationGranted) {
                                onRefreshWeatherLocation()
                            } else {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MyLocation,
                            contentDescription = "Use approximate location for weather",
                            tint = IceCyan
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                when (weatherState) {
                    WeatherUiState.Idle -> Text("Enter a city to check live Open-Meteo weather.", color = SoftSteelText)
                    WeatherUiState.Loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = NeonCyan, strokeWidth = 2.dp)
                        Text("Fetching weather data...", color = IceCyan)
                    }
                    is WeatherUiState.Error -> Text(
                        text = weatherState.message,
                        color = WarningAmber,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    is WeatherUiState.Success -> {
                        val w = weatherState.weather
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${w.cityName} (${w.regionLabel})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = IceCyan
                                )
                                Text(
                                    text = "${w.conditionLabel} • Humidity ${w.humidityPercent}% • Wind ${w.windSpeedKmh} km/h",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SoftSteelText
                                )
                            }
                            Text(
                                text = "${w.temperatureCelsius.toInt()}°C",
                                style = MaterialTheme.typography.displaySmall,
                                color = NeonCyan
                            )
                        }
                    }
                }
            }

            // 2. Reminders Card
            HudSectionCard(title = "REMINDERS & ALERTS", icon = Icons.Default.AddAlarm) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissionStatus.postNotificationsGranted) {
                    OutlinedButton(
                        onClick = { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        border = BorderStroke(1.dp, WarningAmber)
                    ) {
                        Text("Allow Notification Alerts for Reminders", color = WarningAmber)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }

                OutlinedTextField(
                    value = reminderTitle,
                    onValueChange = { reminderTitle = it },
                    label = { Text("Reminder title", color = SoftSteelText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = HudBorder,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reminder_title_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5L to "5m", 15L to "15m", 60L to "1h").forEach { (mins, label) ->
                            AssistChip(
                                onClick = { reminderDelayMinutes = mins },
                                label = {
                                    Text(
                                        label,
                                        color = if (reminderDelayMinutes == mins) ObsidianVoid else IceCyan
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = if (reminderDelayMinutes == mins) NeonCyan else ElevatedHudSurface
                                )
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (reminderTitle.isNotBlank()) {
                                val trigger = System.currentTimeMillis() + reminderDelayMinutes * 60_000L
                                onAddReminder(reminderTitle, trigger)
                                reminderTitle = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier.testTag("add_reminder_button")
                    ) {
                        Text("Schedule")
                    }
                }

                if (reminders.isEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No active reminders yet.", style = MaterialTheme.typography.bodyMedium, color = SoftSteelText)
                } else {
                    Spacer(modifier = Modifier.height(10.dp))
                    reminders.forEach { item ->
                        val timeText = SimpleDateFormat("MMM d, hh:mm a", Locale.getDefault())
                            .format(Date(item.triggerAtMillis))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { onToggleReminder(item) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (item.isCompleted) Icons.Default.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = "Toggle reminder completed",
                                    tint = if (item.isCompleted) NeonEmerald else NeonCyan
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = if (item.isCompleted) SoftSteelText else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = timeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SoftSteelText
                                )
                            }
                            IconButton(
                                onClick = { onDeleteReminder(item) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete reminder",
                                    tint = AlertCrimson
                                )
                            }
                        }
                    }
                }
            }

            // 3. Notifications & Quick Reply Card
            HudSectionCard(title = "NOTIFICATIONS & REPLY", icon = Icons.Default.NotificationsActive) {
                if (!permissionStatus.notificationListenerEnabled) {
                    Text(
                        text = "Notification access is currently off. Baby AI only reads notifications when you explicitly grant Notification Access in Android Settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSteelText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onOpenSetting(AndroidSettingType.NOTIFICATION_ACCESS) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonCyan,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier.testTag("enable_notification_access_button")
                    ) {
                        Text("Grant Notification Access")
                    }
                } else if (notifications.isEmpty()) {
                    Text(
                        text = "Notification Access is enabled. New incoming notifications will appear here for reading and confirmed replies.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceCyan
                    )
                } else {
                    notifications.take(5).forEach { notif ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            shape = MaterialTheme.shapes.small,
                            color = ElevatedHudSurface,
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${notif.appName} • ${notif.senderTitle}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonCyan
                                    )
                                    Text(
                                        text = notif.contentText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (notif.canReply) {
                                    OutlinedButton(
                                        onClick = {
                                            replyDraft = ""
                                            replyDialogTarget = notif
                                        },
                                        border = BorderStroke(1.dp, NeonCyan)
                                    ) {
                                        Text("Reply", color = NeonCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Quick Hardware & System Controls
            HudSectionCard(title = "DEVICE QUICK CONTROLS", icon = Icons.Default.Wifi) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onToggleFlashlight,
                        border = BorderStroke(1.dp, if (flashlightOn) NeonEmerald else HudBorder),
                        modifier = Modifier.testTag("flashlight_toggle_button")
                    ) {
                        Icon(
                            imageVector = if (flashlightOn) Icons.Default.FlashlightOn else Icons.Default.FlashlightOff,
                            contentDescription = null,
                            tint = if (flashlightOn) NeonEmerald else IceCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text(if (flashlightOn) "Torch On" else "Torch Off", color = IceCyan)
                    }
                    OutlinedButton(
                        onClick = { onOpenSetting(AndroidSettingType.WIFI) },
                        border = BorderStroke(1.dp, HudBorder)
                    ) {
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = IceCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Wi-Fi", color = IceCyan)
                    }
                    OutlinedButton(
                        onClick = { onOpenSetting(AndroidSettingType.BLUETOOTH) },
                        border = BorderStroke(1.dp, HudBorder)
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, tint = IceCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Bluetooth", color = IceCyan)
                    }
                    OutlinedButton(
                        onClick = { onOpenSetting(AndroidSettingType.BATTERY) },
                        border = BorderStroke(1.dp, HudBorder)
                    ) {
                        Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = IceCyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Battery", color = IceCyan)
                    }
                }
            }

            // 5. Installed Apps Launcher
            HudSectionCard(title = "INSTALLED APPLICATIONS (${installedApps.size})", icon = Icons.Outlined.Apps) {
                OutlinedTextField(
                    value = appFilter,
                    onValueChange = { appFilter = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SoftSteelText) },
                    placeholder = { Text("Filter installed apps...", color = SoftSteelText) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = HudBorder,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                val filteredApps = remember(installedApps, appFilter) {
                    if (appFilter.isBlank()) installedApps.take(12)
                    else installedApps.filter { it.appLabel.contains(appFilter, ignoreCase = true) }.take(12)
                }
                if (filteredApps.isEmpty()) {
                    Text("No matching launchable apps found.", color = SoftSteelText)
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        filteredApps.forEach { app ->
                            AssistChip(
                                onClick = { onLaunchApp(app) },
                                label = { Text(app.appLabel, color = IceCyan) },
                                colors = AssistChipDefaults.assistChipColors(containerColor = ElevatedHudSurface),
                                border = BorderStroke(1.dp, HudBorder)
                            )
                        }
                    }
                }
            }
        }
    }

    val activeTarget = replyDialogTarget
    if (activeTarget != null) {
        AlertDialog(
            onDismissRequest = { replyDialogTarget = null },
            containerColor = CardHudSurface,
            title = { Text("Confirm Reply to ${activeTarget.senderTitle}", color = NeonCyan) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "App: ${activeTarget.appName}\nMessage: ${activeTarget.contentText}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSteelText
                    )
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { replyDraft = it },
                        label = { Text("Your reply", color = SoftSteelText) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSendReply(activeTarget, replyDraft)
                        replyDialogTarget = null
                    },
                    enabled = replyDraft.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = ObsidianVoid)
                ) {
                    Text("Send Reply")
                }
            },
            dismissButton = {
                TextButton(onClick = { replyDialogTarget = null }) {
                    Text("Cancel", color = SoftSteelText)
                }
            }
        )
    }
}

@Composable
private fun HudSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = CardHudSurface,
        border = BorderStroke(1.dp, HudBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                Text(text = title, style = MaterialTheme.typography.labelLarge, color = NeonCyan)
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}
