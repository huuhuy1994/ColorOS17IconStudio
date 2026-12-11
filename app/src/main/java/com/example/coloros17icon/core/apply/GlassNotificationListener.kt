package com.example.coloros17icon.core.apply

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.Collections

/**
 * 100% offline NotificationListenerService that mirrors unread notification dot states
 * onto Zero-Badge 1x1 ColorOS 17 Glass Widgets.
 */
class GlassNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        syncActivePackages()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        sbn?.packageName?.let { pkg ->
            if (!sbn.isOngoing) {
                activeNotifPackages.add(pkg)
                GlassIconWidgetProvider.requestRefreshAll(applicationContext)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        syncActivePackages()
    }

    private fun syncActivePackages() {
        try {
            val current = activeNotifications
                ?.filter { !it.isOngoing }
                ?.map { it.packageName }
                ?.toSet()
                ?: emptySet()
            activeNotifPackages.clear()
            activeNotifPackages.addAll(current)
            GlassIconWidgetProvider.requestRefreshAll(applicationContext)
        } catch (_: Throwable) {
        }
    }

    companion object {
        private val activeNotifPackages: MutableSet<String> = Collections.synchronizedSet(HashSet())

        fun hasUnreadNotification(packageName: String): Boolean = activeNotifPackages.contains(packageName)

        fun isEnabled(context: Context): Boolean {
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
            val cn = ComponentName(context, GlassNotificationListener::class.java).flattenToString()
            return flat.contains(cn) || flat.contains(context.packageName)
        }

        fun openSettings(context: Context) {
            try {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            } catch (_: Throwable) {
            }
        }
    }
}
