package com.example.domain.model

import android.app.PendingIntent
import android.app.RemoteInput

data class InstalledAppInfo(
    val appLabel: String,
    val packageName: String
)

data class CapturedNotification(
    val key: String,
    val packageName: String,
    val appName: String,
    val senderTitle: String,
    val contentText: String,
    val timestampMillis: Long,
    val replyPendingIntent: PendingIntent? = null,
    val remoteInputs: List<RemoteInput> = emptyList()
) {
    val canReply: Boolean
        get() = replyPendingIntent != null && remoteInputs.isNotEmpty()
}

data class WeatherInfo(
    val cityName: String,
    val regionLabel: String,
    val temperatureCelsius: Double,
    val apparentTempCelsius: Double,
    val windSpeedKmh: Double,
    val humidityPercent: Int,
    val conditionLabel: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

data class ReminderItem(
    val id: Long = 0L,
    val title: String,
    val triggerAtMillis: Long,
    val isCompleted: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class AssistantSettings(
    val language: AssistantLanguage = AssistantLanguage.AUTO,
    val autoSpeakReplies: Boolean = true,
    val isMuted: Boolean = false,
    val voiceVolume: Float = 0.85f,
    val speechRate: Float = 1.0f,
    val defaultWeatherCity: String = "Sambalpur",
    val backgroundStandbyEnabled: Boolean = false
)

data class PermissionStatus(
    val recordAudioGranted: Boolean = false,
    val postNotificationsGranted: Boolean = false,
    val callPhoneGranted: Boolean = false,
    val coarseLocationGranted: Boolean = false,
    val notificationListenerEnabled: Boolean = false,
    val speechRecognitionAvailable: Boolean = true
)
