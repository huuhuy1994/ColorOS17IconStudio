package com.example.coloros17icon.core.apply

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Chỉ đọc tên gói có thông báo để bật chấm trên widget. Không đọc nội dung, không gửi đi đâu. */
class GlassNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() = sync()
    override fun onNotificationPosted(sbn: StatusBarNotification?) = sync()
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = sync()

    override fun onListenerDisconnected() {
        if (unread.isEmpty()) return
        unread = emptySet()
        WidgetUpdates.refreshAll(applicationContext)
    }

    private fun sync() {
        val now = runCatching {
            activeNotifications.orEmpty().filter { it.isClearable && !it.isOngoing }.map { it.packageName }.toSet()
        }.getOrNull() ?: return
        // Chỉ vẽ lại widget khi danh sách ứng dụng có thông báo thật sự đổi.
        if (now == unread) return
        unread = now
        WidgetUpdates.refreshAll(applicationContext)
    }

    companion object {
        @Volatile private var unread: Set<String> = emptySet()

        fun hasUnreadNotification(packageName: String): Boolean = packageName in unread

        fun isEnabled(context: Context): Boolean {
            val me = ComponentName(context, GlassNotificationListener::class.java)
            return Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
                .split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        fun openSettings(context: Context): Boolean = runCatching {
            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.isSuccess
    }
}
