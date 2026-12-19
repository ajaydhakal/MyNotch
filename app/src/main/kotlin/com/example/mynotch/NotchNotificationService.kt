package com.example.mynotch

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotchNotificationService : NotificationListenerService() {

    companion object {
        @Volatile
        private var instance: NotchNotificationService? = null

        fun getActiveMediaController(): MediaController? {
            val svc = instance ?: return null
            return try {
                val manager = svc.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val component = ComponentName(svc, NotchNotificationService::class.java)
                manager.getActiveSessions(component).firstOrNull()
            } catch (_: Exception) {
                null
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        instance = null
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.isOngoing || sbn.packageName == packageName) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()
        val preview = when {
            !title.isNullOrBlank() && !text.isNullOrBlank() -> "$title: $text"
            !title.isNullOrBlank() -> title
            !text.isNullOrBlank() -> text
            else -> ""
        }

        NotchOverlayService.onNotificationAdded(sbn.packageName, preview)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        sbn ?: return
        if (sbn.packageName == packageName) return

        val active = activeNotifications
            ?.filter { !it.isOngoing && it.packageName != packageName }
            ?: emptyList()

        if (active.isEmpty()) {
            NotchOverlayService.clearNotification()
        } else {
            NotchOverlayService.onNotificationAdded(active.first().packageName, "")
        }
    }
}
