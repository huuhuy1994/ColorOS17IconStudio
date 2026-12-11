package com.example.coloros17icon.core.apps

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.coloros17icon.R
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.ui.MainActivity

/**
 * Automatically detects newly installed apps (PACKAGE_ADDED) and offers a 1-tap notification
 * to sync their icon immediately with the user's active ColorOS 17 Liquid Glass preset.
 */
class NewAppInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_PACKAGE_ADDED) return
        if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return

        val prefs = IconStudioPrefs(context)
        if (!prefs.autoDetectNewApps) return

        val pkg = intent.data?.schemeSpecificPart ?: return
        if (pkg == context.packageName) return

        val appLabel = try {
            val ai = context.packageManager.getApplicationInfo(pkg, 0)
            context.packageManager.getApplicationLabel(ai).toString()
        } catch (_: Throwable) {
            pkg
        }

        showSyncNotification(context, pkg, appLabel)
    }

    private fun showSyncNotification(context: Context, packageName: String, appLabel: String) {
        try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channelId = "coloros17_new_app_sync"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val ch = NotificationChannel(
                    channelId,
                    "Đồng bộ ứng dụng mới cài",
                    NotificationManager.IMPORTANCE_DEFAULT
                )
                nm.createNotificationChannel(ch)
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_OPEN_PACKAGE, packageName)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pi = PendingIntent.getActivity(
                context,
                packageName.hashCode(),
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Đồng bộ icon mới: $appLabel")
                .setContentText("Chạm để mở Studio và tạo icon kính ColorOS 17 cho $appLabel ngay.")
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()

            nm.notify(packageName.hashCode(), notif)
        } catch (_: SecurityException) {
        } catch (_: Throwable) {
        }
    }
}
