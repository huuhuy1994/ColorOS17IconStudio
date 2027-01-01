package com.example.coloros17icon.core.apps

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.coloros17icon.R
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.ui.MainActivity
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Phát hiện ứng dụng mới cài. Android 8+ không còn gửi PACKAGE_ADDED cho receiver khai báo trong manifest,
 * nên receiver này được đăng ký lúc chạy, kèm một lượt quét định kỳ khi ứng dụng đã bị đóng.
 */
class NewAppInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        AppIconPipeline.clear()
        if (action != Intent.ACTION_PACKAGE_ADDED || intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) return
        val app = context.applicationContext
        val pending = goAsync()
        NewAppWatcher.io.execute { try { NewAppWatcher.scan(app) } finally { pending.finish() } }
    }
}

class NewAppScanJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        NewAppWatcher.io.execute {
            NewAppWatcher.scan(applicationContext)
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}

object NewAppWatcher {
    private const val CHANNEL = "coloros17_new_app_sync"
    private const val JOB_ID = 1701
    internal val io = Executors.newSingleThreadExecutor()

    fun canNotify(context: Context): Boolean = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun schedule(context: Context, enabled: Boolean) {
        val js = context.getSystemService(JobScheduler::class.java) ?: return
        if (!enabled) { js.cancel(JOB_ID); return }
        if (js.getPendingJob(JOB_ID) != null) return
        js.schedule(JobInfo.Builder(JOB_ID, ComponentName(context, NewAppScanJob::class.java))
            .setPeriodic(TimeUnit.HOURS.toMillis(2)).setPersisted(true).build())
    }

    /** So danh sách hiện tại với lần quét trước; lần đầu chỉ ghi nhận, không báo. */
    @Synchronized
    fun scan(context: Context) {
        val prefs = IconStudioPrefs(context)
        val now = InstalledAppsRepository.launchablePackages(context)
        if (now.isEmpty()) return
        val known = prefs.knownPackages
        prefs.knownPackages = now
        if (known == null || !prefs.autoDetectNewApps || !canNotify(context)) return
        (now - known - context.packageName - PACK_PACKAGE).take(3).forEach { notify(context, it) }
    }

    const val PACK_PACKAGE = "com.example.coloros17icon.pack"

    private fun notify(context: Context, pkg: String) {
        val app = InstalledAppsRepository.resolve(context, pkg) ?: return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_new_app), NotificationManager.IMPORTANCE_DEFAULT))
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_PACKAGE, pkg)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(context, pkg.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val prefs = IconStudioPrefs(context)
        val icon = runCatching { AppIconPipeline.render(context, app, prefs, 192) }.getOrNull()
        nm.notify(pkg.hashCode(), NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_glass)
            .setLargeIcon(icon)
            .setContentTitle("${app.label} vừa được cài")
            .setContentText("Chạm để tạo icon kính ColorOS 17 cho ứng dụng này.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build())
    }
}
