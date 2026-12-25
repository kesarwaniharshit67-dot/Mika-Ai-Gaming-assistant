package com.mika.ai.feature.overlay

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.mika.ai.os.MikaEventBus
import com.mika.ai.os.MikaUniverseEvent

/**
 * Authorized NotificationListenerService for Danmaku / Bullet-Screen gaming notifications.
 * Only active when explicitly enabled by the user in Android Notification Access settings.
 */
class BulletNotificationService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val extras = sbn?.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence("android.text")?.toString()?.trim().orEmpty()
        if (title.isNotBlank() && text.isNotBlank()) {
            MikaEventBus.emit(MikaUniverseEvent.BulletAlert(title.take(28), text.take(80)))
        }
    }
}
