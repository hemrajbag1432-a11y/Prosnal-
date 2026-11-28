package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.domain.model.ChatMessage
import com.example.domain.model.DeviceAction
import com.example.domain.model.MessageSender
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
fun MessageBubble(
    message: ChatMessage,
    onSpeak: (ChatMessage) -> Unit,
    onRetry: () -> Unit,
    onConfirmAction: (String, DeviceAction) -> Unit,
    onDismissAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isUser = message.sender == MessageSender.USER
    val clipboard = LocalClipboardManager.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 330.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = when {
                isUser -> ArcReactorBlue.copy(alpha = 0.24f)
                message.errorMessage != null -> AlertCrimson.copy(alpha = 0.14f)
                else -> CardHudSurface
            },
            border = BorderStroke(
                1.dp,
                when {
                    isUser -> NeonCyan.copy(alpha = 0.55f)
                    message.errorMessage != null -> AlertCrimson.copy(alpha = 0.6f)
                    else -> HudBorder
                }
            )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BABY AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                            Text(
                                text = "• ${message.language.nativeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoftSteelText
                            )
                            if (message.isSamplePreview) {
                                Text(
                                    text = "• PREVIEW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarningAmber
                                )
                            }
                        }
                        if (message.text.isNotBlank() && !message.isStreaming) {
                            Row {
                                IconButton(
                                    onClick = { onSpeak(message) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.VolumeUp,
                                        contentDescription = "Read response aloud",
                                        tint = IceCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { clipboard.setText(AnnotatedString(message.text)) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy response",
                                        tint = SoftSteelText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Text(
                    text = if (message.isStreaming && message.text.isBlank()) "Thinking..." else message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (message.canRetry) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onRetry,
                        border = BorderStroke(1.dp, NeonCyan),
                        modifier = Modifier.testTag("retry_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = NeonCyan
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Retry", color = NeonCyan)
                    }
                }

                val action = message.pendingAction
                if (action != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = ElevatedHudSurface,
                        border = BorderStroke(1.dp, NeonCyan.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = action.confirmationTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = IceCyan
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = action.confirmationSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = SoftSteelText
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (message.actionExecuted) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = NeonEmerald,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Action executed",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonEmerald
                                    )
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { onConfirmAction(message.id, action) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = NeonCyan,
                                            contentColor = ObsidianVoid
                                        ),
                                        modifier = Modifier.testTag("confirm_action_button")
                                    ) {
                                        Text(if (action.requiresConfirmation) "Confirm" else "Run")
                                    }
                                    OutlinedButton(
                                        onClick = { onDismissAction(message.id) },
                                        border = BorderStroke(1.dp, HudBorder)
                                    ) {
                                        Text("Cancel", color = SoftSteelText)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
