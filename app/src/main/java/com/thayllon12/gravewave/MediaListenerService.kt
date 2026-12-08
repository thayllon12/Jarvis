package com.thayllon12.gravewave

import android.content.ComponentName
import android.content.Intent
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class MediaListenerService : NotificationListenerService() {
    private var manager: MediaSessionManager? = null
    private val listener = MediaSessionManager.OnActiveSessionsChangedListener { announce() }

    override fun onListenerConnected() {
        super.onListenerConnected()
        manager = getSystemService(MediaSessionManager::class.java)
        try {
            manager?.addOnActiveSessionsChangedListener(listener, ComponentName(this, MediaListenerService::class.java))
        } catch (_: Exception) {}
        announce()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) { announce() }
    override fun onNotificationRemoved(sbn: StatusBarNotification?) { announce() }

    private fun announce() {
        sendBroadcast(Intent(ACTION_MEDIA_CHANGED).setPackage(packageName))
    }

    override fun onDestroy() {
        try { manager?.removeOnActiveSessionsChangedListener(listener) } catch (_: Exception) {}
        manager = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_MEDIA_CHANGED = "com.thayllon12.gravewave.MEDIA_CHANGED"
    }
}
