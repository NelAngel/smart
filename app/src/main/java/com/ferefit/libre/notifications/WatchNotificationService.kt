package com.ferefit.libre.notifications

import android.app.Notification
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Recibe las notificaciones del teléfono y las reenvía al reloj con el mismo
 * esquema de bloques observado en la app original (`MSG_PUSH` 0x73).
 */
class WatchNotificationService : NotificationListenerService() {
    private var lastSignature: String? = null
    private var lastPostedAt: Long = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val packageName = sbn.packageName ?: return
        if (packageName == this.packageName) return
        if (packageName == "android" || packageName == "com.android.systemui") return
        val notification = sbn.notification ?: return
        // No reenviar el resumen de grupo: el aviso útil es el de la conversación.
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        if (!WatchLink.isReady()) return

        val extras = notification.extras ?: return
        val title = firstText(
            extras.getCharSequence(Notification.EXTRA_TITLE),
            extras.getCharSequence(Notification.EXTRA_TITLE_BIG),
            extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE),
        )
        val text = firstText(
            extras.getCharSequence(Notification.EXTRA_TEXT),
            extras.getCharSequence(Notification.EXTRA_BIG_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUMMARY_TEXT),
            extras.getCharSequence(Notification.EXTRA_SUB_TEXT),
        )
        if (title.isBlank() && text.isBlank()) return
        val effectiveTitle = title.ifBlank {
            packageName.substringAfterLast('.').replaceFirstChar { it.uppercase() }
        }

        val now = SystemClock.elapsedRealtime()
        val signature = "${sbn.key}|$effectiveTitle|$text"
        if (signature == lastSignature && now - lastPostedAt < 1500L) return
        lastSignature = signature
        lastPostedAt = now

        WatchLink.forward(packageName, effectiveTitle, text)
    }

    private fun firstText(vararg values: CharSequence?): String =
        values.firstOrNull { !it.isNullOrBlank() }?.toString()?.trim().orEmpty()
}
