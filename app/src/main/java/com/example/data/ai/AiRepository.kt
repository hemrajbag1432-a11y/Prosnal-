package com.example.data.ai

import com.example.domain.model.AssistantLanguage
import com.example.domain.model.CapturedNotification
import com.example.domain.model.ChatMessage
import com.example.domain.model.DeviceAction
import com.example.domain.model.InstalledAppInfo
import kotlinx.coroutines.flow.Flow

sealed interface AiStreamEvent {
    data class Token(val accumulatedText: String) : AiStreamEvent
    data class Completed(
        val fullText: String,
        val detectedLanguage: AssistantLanguage,
        val detectedAction: DeviceAction? = null,
        val isSamplePreview: Boolean = true
    ) : AiStreamEvent

    data class Error(
        val friendlyMessage: String,
        val isQuotaOrRateLimit: Boolean = false,
        val isNetworkError: Boolean = false
    ) : AiStreamEvent
}

interface AiRepository {
    val isLiveFirebaseConnected: Boolean

    fun sendMessage(
        userText: String,
        preferredLanguage: AssistantLanguage,
        sessionHistory: List<ChatMessage>,
        notifications: List<CapturedNotification>,
        installedApps: List<InstalledAppInfo>,
        defaultWeatherCity: String,
        isNetworkAvailable: Boolean
    ): Flow<AiStreamEvent>
}
