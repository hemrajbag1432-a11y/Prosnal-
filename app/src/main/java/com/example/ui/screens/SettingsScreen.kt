package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AndroidSettingType
import com.example.domain.model.AssistantLanguage
import com.example.domain.model.AssistantSettings
import com.example.domain.model.PermissionStatus
import com.example.ui.theme.ArcReactorBlue
import com.example.ui.theme.CardHudSurface
import com.example.ui.theme.ElevatedHudSurface
import com.example.ui.theme.HudBorder
import com.example.ui.theme.IceCyan
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonEmerald
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SoftSteelText
import com.example.ui.theme.WarningAmber

@Composable
fun SettingsScreen(
    settings: AssistantSettings,
    permissionStatus: PermissionStatus,
    isLiveFirebaseConnected: Boolean,
    onSelectLanguage: (AssistantLanguage) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onToggleBackgroundStandby: (Boolean) -> Unit,
    onOpenSetting: (AndroidSettingType) -> Unit,
    onPermissionUpdated: () -> Unit,
    modifier: Modifier = Modifier
) {
    val permissionLauncher = rememberLauncherForActivityResult(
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "SETTINGS & ACCESS",
                style = MaterialTheme.typography.titleLarge,
                color = NeonCyan
            )

            // 1. Language Selection
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = CardHudSurface,
                border = BorderStroke(1.dp, HudBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("ASSISTANT LANGUAGE", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Understands English, Hindi (हिन्दी), and Sambalpuri (ସମ୍ବଲପୁରୀ). Note: Android SpeechRecognizer uses or-IN / hi-IN fallback for Sambalpuri voice input.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSteelText
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AssistantLanguage.entries.forEach { lang ->
                            val selected = settings.language == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.nativeLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = NeonCyan,
                                    selectedLabelColor = ObsidianVoid,
                                    containerColor = ElevatedHudSurface,
                                    labelColor = IceCyan
                                ),
                                modifier = Modifier.testTag("lang_chip_${lang.code}")
                            )
                        }
                    }
                }
            }

            // 2. Voice & Audio Controls
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = CardHudSurface,
                border = BorderStroke(1.dp, HudBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("VOICE & AUDIO", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    Spacer(modifier = Modifier.height(8.dp))

                    SettingToggleRow(
                        title = "Auto-Speak AI Replies",
                        subtitle = "Speak assistant responses aloud automatically",
                        checked = settings.autoSpeakReplies,
                        onCheckedChange = onToggleAutoSpeak
                    )
                    SettingToggleRow(
                        title = "Mute Voice Output",
                        subtitle = "Silence Text-to-Speech responses",
                        checked = settings.isMuted,
                        onCheckedChange = { onToggleMute() }
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Voice Volume: ${(settings.voiceVolume * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceCyan
                    )
                    Slider(
                        value = settings.voiceVolume,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = ArcReactorBlue
                        )
                    )

                    Text(
                        text = "Speech Speed: ${"%.1f".format(settings.speechRate)}x",
                        style = MaterialTheme.typography.bodyMedium,
                        color = IceCyan
                    )
                    Slider(
                        value = settings.speechRate,
                        valueRange = 0.6f..1.8f,
                        onValueChange = onSpeechRateChange,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = ArcReactorBlue
                        )
                    )
                }
            }

            // 3. Background Standby & Android 14 / Realme Support
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = CardHudSurface,
                border = BorderStroke(1.dp, HudBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("STANDBY SERVICE (ANDROID 14+)", style = MaterialTheme.typography.labelLarge, color = NeonCyan)
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingToggleRow(
                        title = "User-Controlled Standby Notification",
                        subtitle = "Keeps a quick-launch notification active while honoring Android 14 foreground service rules.",
                        checked = settings.backgroundStandbyEnabled,
                        onCheckedChange = onToggleBackgroundStandby
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "On Realme UI / ColorOS & Android 14, always-on background hotword listening is restricted for third-party apps. Use Standby Notification + Battery Optimization settings for instant access.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSteelText
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onOpenSetting(AndroidSettingType.BATTERY) },
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Text("Battery Settings", color = IceCyan)
                        }
                        OutlinedButton(
                            onClick = { onOpenSetting(AndroidSettingType.APP_INFO) },
                            border = BorderStroke(1.dp, HudBorder)
                        ) {
                            Text("App Info", color = IceCyan)
                        }
                    }
                }
            }

            // 4. Permissions Hub
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = CardHudSurface,
                border = BorderStroke(1.dp, HudBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("ANDROID PERMISSIONS", style = MaterialTheme.typography.labelLarge, color = NeonCyan)

                    PermissionRow(
                        label = "Microphone (Voice Input)",
                        granted = permissionStatus.recordAudioGranted,
                        onGrant = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        PermissionRow(
                            label = "Notifications (Reminders & Standby)",
                            granted = permissionStatus.postNotificationsGranted,
                            onGrant = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                        )
                    }
                    PermissionRow(
                        label = "Direct Phone Calls (Optional; Dialer fallback works)",
                        granted = permissionStatus.callPhoneGranted,
                        onGrant = { permissionLauncher.launch(Manifest.permission.CALL_PHONE) }
                    )
                    PermissionRow(
                        label = "Approximate Location (Local Weather)",
                        granted = permissionStatus.coarseLocationGranted,
                        onGrant = { permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                    )
                    PermissionRow(
                        label = "Notification Reader & Reply Access",
                        granted = permissionStatus.notificationListenerEnabled,
                        onGrant = { onOpenSetting(AndroidSettingType.NOTIFICATION_ACCESS) }
                    )
                }
            }

            // 5. AI Backend Status
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = CardHudSurface,
                border = BorderStroke(1.dp, if (isLiveFirebaseConnected) NeonEmerald else WarningAmber.copy(alpha = 0.6f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (isLiveFirebaseConnected) "GEMINI AI: CONNECTED (FIREBASE AI LOGIC)" else "GEMINI AI: PREVIEW MODE",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isLiveFirebaseConnected) NeonEmerald else WarningAmber
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (isLiveFirebaseConnected) {
                            "Securely attested via Firebase App Check with zero API keys embedded in the APK."
                        } else {
                            "Firebase setup was declined, so AI replies currently return clearly labeled sample preview responses. All local math, Open-Meteo weather, reminders, notifications, voice I/O, and Android controls are live. Enable Firebase AI Logic to connect Gemini without exposing any API keys in the APK."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SoftSteelText
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = SoftSteelText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianVoid,
                checkedTrackColor = NeonCyan,
                uncheckedThumbColor = IceCyan,
                uncheckedTrackColor = ElevatedHudSurface
            )
        )
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    onGrant: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = if (granted) "Granted" else "Not granted",
                style = MaterialTheme.typography.labelSmall,
                color = if (granted) NeonEmerald else WarningAmber
            )
        }
        if (!granted) {
            OutlinedButton(
                onClick = onGrant,
                border = BorderStroke(1.dp, NeonCyan)
            ) {
                Text("Enable", color = NeonCyan)
            }
        }
    }
}
