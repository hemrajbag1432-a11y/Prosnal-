package com.example.platform

import android.Manifest
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import com.example.domain.model.AndroidSettingType
import com.example.domain.model.CapturedNotification
import com.example.domain.model.InstalledAppInfo
import com.example.domain.model.PermissionStatus

class DeviceActionExecutor(private val context: Context) {

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun getPermissionStatus(): PermissionStatus {
        val recordAudio = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        val postNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val callPhone = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val coarseLocation = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        return PermissionStatus(
            recordAudioGranted = recordAudio,
            postNotificationsGranted = postNotifications,
            callPhoneGranted = callPhone,
            coarseLocationGranted = coarseLocation,
            notificationListenerEnabled = isNotificationListenerEnabled(),
            speechRecognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    }

    fun isNotificationListenerEnabled(): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expected = ComponentName(context, BabyNotificationListenerService::class.java).flattenToString()
        return enabledListeners.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun getLaunchableApps(): List<InstalledAppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, 0)
        }

        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(context.packageManager)?.toString()?.trim()
                if (label.isNullOrEmpty()) return@mapNotNull null
                InstalledAppInfo(appLabel = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.appLabel.lowercase() }
    }

    fun launchApp(packageName: String): Result<String> = runCatching {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: error("App cannot be launched on this device.")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        "Opened application."
    }

    fun placeConfirmedCall(phoneNumber: String): Result<String> = runCatching {
        val clean = phoneNumber.trim()
        val hasDirectCallPermission = ContextCompat.checkSelfPermission(
            context, Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = if (clean.isNotEmpty() && hasDirectCallPermission) {
            Intent(Intent.ACTION_CALL, Uri.parse("tel:${Uri.encode(clean)}"))
        } else {
            val uri = if (clean.isNotEmpty()) Uri.parse("tel:${Uri.encode(clean)}") else Uri.parse("tel:")
            Intent(Intent.ACTION_DIAL, uri)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        if (clean.isNotEmpty() && hasDirectCallPermission) "Placing call to $clean." else "Opened phone dialer."
    }

    fun prepareSms(phoneNumber: String, messageBody: String): Result<String> = runCatching {
        val target = if (phoneNumber.isNotBlank()) "smsto:${Uri.encode(phoneNumber)}" else "smsto:"
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(target)).apply {
            putExtra("sms_body", messageBody)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        "Opened messaging app with SMS draft."
    }

    fun sendNotificationReply(
        notification: CapturedNotification,
        replyText: String
    ): Result<String> = runCatching {
        val pendingIntent = notification.replyPendingIntent
            ?: error("This notification does not expose a direct reply action.")
        val remoteInput = notification.remoteInputs.firstOrNull()
            ?: error("Reply input field unavailable.")
        val fillInIntent = Intent()
        val results = Bundle().apply {
            putCharSequence(remoteInput.resultKey, replyText)
        }
        RemoteInput.addResultsToIntent(arrayOf(remoteInput), fillInIntent, results)
        pendingIntent.send(context, 0, fillInIntent)
        "Sent reply to ${notification.senderTitle} via ${notification.appName}."
    }

    fun openSystemSetting(settingType: AndroidSettingType): Result<String> = runCatching {
        val intent = when (settingType) {
            AndroidSettingType.WIFI -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
            }
            AndroidSettingType.BLUETOOTH -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            AndroidSettingType.DISPLAY -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
            AndroidSettingType.SOUND -> Intent(Settings.ACTION_SOUND_SETTINGS)
            AndroidSettingType.BATTERY -> Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            AndroidSettingType.NOTIFICATION_ACCESS -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            AndroidSettingType.APP_INFO -> Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
            }
            AndroidSettingType.SYSTEM_SETTINGS -> Intent(Settings.ACTION_SETTINGS)
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        "Opened ${settingType.label}."
    }

    fun setFlashlight(enable: Boolean): Result<String> = runCatching {
        val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: error("Camera service unavailable.")
        val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
            val chars = cameraManager.getCameraCharacteristics(id)
            chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: error("No hardware flashlight found on this device.")
        cameraManager.setTorchMode(cameraId, enable)
        if (enable) "Flashlight turned on." else "Flashlight turned off."
    }

    fun openWebSearch(query: String): Result<String> = runCatching {
        val encoded = Uri.encode(query)
        val browserIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.google.com/search?q=$encoded")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(browserIntent)
        "Opened web search for \"$query\"."
    }
}
