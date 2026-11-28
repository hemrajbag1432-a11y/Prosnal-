package com.example.ui.screens

import android.Manifest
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AssistantCorePhase
import com.example.domain.model.AssistantCoreState
import com.example.domain.model.AssistantSettings
import com.example.domain.model.ChatMessage
import com.example.domain.model.DeviceAction
import com.example.domain.model.MessageSender
import com.example.domain.model.PermissionStatus
import com.example.ui.components.ArcReactorCore
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.theme.AlertCrimson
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
fun HudVoiceScreen(
    coreState: AssistantCoreState,
    settings: AssistantSettings,
    permissionStatus: PermissionStatus,
    latestAssistantMessage: ChatMessage?,
    isOnline: Boolean,
    isLiveFirebaseConnected: Boolean,
    onToggleListening: () -> Unit,
    onStopListening: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onQuickPrompt: (String) -> Unit,
    onConfirmAction: (String, DeviceAction) -> Unit,
    onOpenChat: () -> Unit,
    onPermissionUpdated: () -> Unit,
    modifier: Modifier = Modifier
) {
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPermissionUpdated()
        if (granted) {
            onToggleListening()
        }
    }

    val handleMicAction = {
        if (coreState.phase == AssistantCorePhase.LISTENING) {
            onStopListening()
        } else if (permissionStatus.recordAudioGranted) {
            onToggleListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 600.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Telemetry Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "BABY AI // HUD",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonCyan
                    )
                    Text(
                        text = "LANG: ${settings.language.nativeLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSteelText
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = CardHudSurface,
                        border = BorderStroke(
                            1.dp,
                            if (isOnline) NeonEmerald.copy(alpha = 0.6f) else WarningAmber.copy(alpha = 0.7f)
                        )
                    ) {
                        Text(
                            text = if (isOnline) "ONLINE" else "OFFLINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnline) NeonEmerald else WarningAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenChat,
                        border = BorderStroke(1.dp, HudBorder),
                        modifier = Modifier.testTag("hud_open_chat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = IceCyan
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Chat", color = IceCyan)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            FirebaseNoticeBanner(isLiveFirebaseConnected = isLiveFirebaseConnected)
            Spacer(modifier = Modifier.height(14.dp))

            // Animated Iron Man Arc Reactor AI Circle
            ArcReactorCore(
                coreState = coreState,
                onTapCore = handleMicAction,
                modifier = Modifier
                    .size(230.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = coreState.statusDetail,
                style = MaterialTheme.typography.bodyMedium,
                color = IceCyan
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Latest Assistant Response Card
            if (latestAssistantMessage != null && latestAssistantMessage.sender == MessageSender.ASSISTANT) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    color = CardHudSurface,
                    border = BorderStroke(1.dp, HudBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LATEST RESPONSE",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                            if (coreState.phase == AssistantCorePhase.SPEAKING) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.GraphicEq,
                                        contentDescription = null,
                                        tint = NeonEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "SPEAKING",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NeonEmerald
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = latestAssistantMessage.text.ifBlank { "Thinking..." },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )

                        val pending = latestAssistantMessage.pendingAction
                        if (pending != null && !latestAssistantMessage.actionExecuted) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = { onConfirmAction(latestAssistantMessage.id, pending) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonCyan,
                                    contentColor = ObsidianVoid
                                ),
                                modifier = Modifier.testTag("hud_confirm_action_button")
                            ) {
                                Text(pending.confirmationTitle)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Multilingual & Smart Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickPrompts = listOf(
                    "Daily update",
                    "Weather",
                    "25 * 48 + 12",
                    "नमस्ते, आप कैसे हैं?",
                    "ଜୁହାର, କେନ୍ତା ଅଛ?",
                    "Read notifications"
                )
                quickPrompts.forEach { prompt ->
                    AssistChip(
                        onClick = { onQuickPrompt(prompt) },
                        label = { Text(prompt, color = IceCyan) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = ElevatedHudSurface
                        ),
                        border = BorderStroke(1.dp, HudBorder)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Primary Microphone / Stop Button + Audio Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onToggleMute,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (settings.isMuted) AlertCrimson.copy(alpha = 0.25f) else ElevatedHudSurface,
                        contentColor = if (settings.isMuted) AlertCrimson else IceCyan
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("hud_mute_button")
                ) {
                    Icon(
                        imageVector = if (settings.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = stringResource(R.string.mute_toggle_desc)
                    )
                }

                val isListening = coreState.phase == AssistantCorePhase.LISTENING
                Surface(
                    shape = CircleShape,
                    color = if (isListening) AlertCrimson else NeonCyan,
                    shadowElevation = 10.dp,
                    border = BorderStroke(2.dp, IceCyan.copy(alpha = 0.7f)),
                    modifier = Modifier.size(80.dp)
                ) {
                    FilledIconButton(
                        onClick = handleMicAction,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = if (isListening) AlertCrimson else NeonCyan,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("hud_mic_button")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = stringResource(
                                if (isListening) R.string.mic_stop_desc else R.string.mic_start_desc
                            ),
                            modifier = Modifier.size(36.dp)
                        )
                    }
                }

                FilledIconButton(
                    onClick = onStopSpeaking,
                    enabled = coreState.phase == AssistantCorePhase.SPEAKING,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ElevatedHudSurface,
                        contentColor = NeonEmerald,
                        disabledContainerColor = CardHudSurface,
                        disabledContentColor = SoftSteelText.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("hud_stop_speaking_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Stop AI voice response"
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Volume Slider
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = CardHudSurface,
                border = BorderStroke(1.dp, HudBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (settings.isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "VOL",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoftSteelText
                    )
                    Slider(
                        value = if (settings.isMuted) 0f else settings.voiceVolume,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = NeonCyan,
                            activeTrackColor = ArcReactorBlue,
                            inactiveTrackColor = ElevatedHudSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hud_volume_slider")
                    )
                    Text(
                        text = "${((if (settings.isMuted) 0f else settings.voiceVolume) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = IceCyan
                    )
                }
            }
        }
    }
}
