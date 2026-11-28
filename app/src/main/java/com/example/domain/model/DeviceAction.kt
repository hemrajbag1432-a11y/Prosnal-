package com.example.domain.model

enum class AndroidSettingType(val label: String) {
    WIFI("Wi-Fi & Internet"),
    BLUETOOTH("Bluetooth"),
    DISPLAY("Display & Brightness"),
    SOUND("Sound & Vibration"),
    BATTERY("Battery & Power"),
    NOTIFICATION_ACCESS("Notification Access"),
    APP_INFO("Baby AI App Info"),
    SYSTEM_SETTINGS("Device Settings")
}

sealed interface DeviceAction {
    val confirmationTitle: String
    val confirmationSummary: String
    val requiresConfirmation: Boolean

    data class OpenApp(
        val packageName: String,
        val appLabel: String
    ) : DeviceAction {
        override val confirmationTitle = "Open $appLabel?"
        override val confirmationSummary = "Launch installed application ($packageName)."
        override val requiresConfirmation = true
    }

    data class MakeCall(
        val phoneNumber: String,
        val displayName: String? = null
    ) : DeviceAction {
        override val confirmationTitle = "Call ${displayName ?: phoneNumber}?"
        override val confirmationSummary = "Number: $phoneNumber. Confirm before placing the call."
        override val requiresConfirmation = true
    }

    data class PrepareSms(
        val phoneNumber: String,
        val messageBody: String
    ) : DeviceAction {
        override val confirmationTitle = "Prepare SMS?"
        override val confirmationSummary = "To: ${phoneNumber.ifBlank { "(Select contact in SMS app)" }}\nMessage: \"$messageBody\""
        override val requiresConfirmation = true
    }

    data class ReplyNotification(
        val notificationKey: String,
        val sender: String,
        val appName: String,
        val replyText: String
    ) : DeviceAction {
        override val confirmationTitle = "Send Reply via $appName?"
        override val confirmationSummary = "To $sender: \"$replyText\""
        override val requiresConfirmation = true
    }

    data object ReadNotifications : DeviceAction {
        override val confirmationTitle = "Read Notifications"
        override val confirmationSummary = "View recent notifications captured with your explicit permission."
        override val requiresConfirmation = false
    }

    data class OpenSettings(
        val settingType: AndroidSettingType
    ) : DeviceAction {
        override val confirmationTitle = "Open ${settingType.label}"
        override val confirmationSummary = "Open Android ${settingType.label} screen."
        override val requiresConfirmation = false
    }

    data class ToggleFlashlight(
        val enable: Boolean
    ) : DeviceAction {
        override val confirmationTitle = if (enable) "Turn On Flashlight" else "Turn Off Flashlight"
        override val confirmationSummary = "Control device camera torch."
        override val requiresConfirmation = false
    }

    data class WebSearch(
        val query: String
    ) : DeviceAction {
        override val confirmationTitle = "Search Web"
        override val confirmationSummary = "Search the internet for \"$query\"."
        override val requiresConfirmation = true
    }

    data class CreateReminder(
        val title: String,
        val triggerAtMillis: Long,
        val formattedTime: String
    ) : DeviceAction {
        override val confirmationTitle = "Save Reminder"
        override val confirmationSummary = "\"$title\" at $formattedTime"
        override val requiresConfirmation = false
    }

    data class FetchWeather(
        val city: String
    ) : DeviceAction {
        override val confirmationTitle = "Check Weather"
        override val confirmationSummary = "Fetch current weather for $city."
        override val requiresConfirmation = false
    }
}
