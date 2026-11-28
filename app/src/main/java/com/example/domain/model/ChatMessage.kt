package com.example.domain.model

import java.util.UUID

enum class MessageSender {
    USER,
    ASSISTANT,
    SYSTEM
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val language: AssistantLanguage = AssistantLanguage.ENGLISH,
    val isStreaming: Boolean = false,
    val isSamplePreview: Boolean = false,
    val pendingAction: DeviceAction? = null,
    val actionExecuted: Boolean = false,
    val errorMessage: String? = null,
    val canRetry: Boolean = false
)
