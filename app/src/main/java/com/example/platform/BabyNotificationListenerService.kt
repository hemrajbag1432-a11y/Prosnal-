package com.example.platform

import android.app.Notification
import android.app.RemoteInput
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.domain.model.CapturedNotification

class BabyNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        runCatching {
            val active = activeNotifications?.mapNotNull { mapToCaptured(it) } ?: emptyList()
            NotificationRepository.replaceAll(active)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        if (sbn == null) return
        val captured = mapToCaptured(sbn) ?: return
        NotificationRepository.upsertNotification(captured)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        if (sbn != null) {
            NotificationRepository.removeByKey(sbn.key)
        }
    }

    private fun mapToCaptured(sbn: StatusBarNotification): CapturedNotification? {
        if (sbn.packageName == packageName) return null
        val notification = sbn.notification ?: return null
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return null

        val extras = notification.extras
        val title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras?.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras?.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return null

        val appLabel = runCatching {
            val appInfo = packageManager.getApplicationInfo(sbn.packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrDefault(sbn.packageName)

        var replyPendingIntent: android.app.PendingIntent? = null
        var replyInputs: List<RemoteInput> = emptyList()
        notification.actions?.forEach { action ->
            val inputs = action.remoteInputs
            if (inputs != null && inputs.isNotEmpty() && action.actionIntent != null && replyPendingIntent == null) {
                replyPendingIntent = action.actionIntent
                replyInputs = inputs.toList()
            }
        }

        return CapturedNotification(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appLabel,
            senderTitle = title.ifEmpty { appLabel },
            contentText = text.ifEmpty { "New notification" },
            timestampMillis = sbn.postTime,
            replyPendingIntent = replyPendingIntent,
            remoteInputs = replyInputs
        )
    }
}
