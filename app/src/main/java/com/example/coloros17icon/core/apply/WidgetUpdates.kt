package com.example.coloros17icon.core.apply

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.HandlerThread
import com.example.coloros17icon.core.apps.NewAppWatcher
import java.util.Calendar

/** Nền chung của ba widget: dựng icon ngoài luồng chính, gộp các yêu cầu làm mới dồn dập. */
abstract class GlassWidgetProvider : AppWidgetProvider() {

    protected abstract fun draw(context: Context, manager: AppWidgetManager, widgetId: Int)

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        if (appWidgetIds.isEmpty()) return
        val app = context.applicationContext
        val pending: BroadcastReceiver.PendingResult? = goAsync()
        WidgetUpdates.worker.post {
            try {
                appWidgetIds.forEach { id -> runCatching { draw(app, appWidgetManager, id) } }
                WidgetUpdates.scheduleMidnight(app)
                NewAppWatcher.scan(app)
            } finally {
                pending?.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            GlassIconWidgetProvider.ACTION_REFRESH_WIDGETS, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> {
                val mgr = AppWidgetManager.getInstance(context)
                onUpdate(context, mgr, mgr.getAppWidgetIds(ComponentName(context, javaClass)))
            }
            else -> super.onReceive(context, intent)
        }
    }
}

object WidgetUpdates {
    val worker: Handler by lazy { Handler(HandlerThread("glass-widgets").apply { start() }.looper) }

    private val providers = listOf(GlassIconWidgetProvider::class.java, GlassFolderWidgetProvider::class.java, GlassSlateWidgetProvider::class.java)

    private fun refreshIntent(context: Context, cls: Class<*>) = Intent(context, cls).setAction(GlassIconWidgetProvider.ACTION_REFRESH_WIDGETS)

    private fun hasWidgets(context: Context, cls: Class<*>) =
        AppWidgetManager.getInstance(context)?.getAppWidgetIds(ComponentName(context, cls))?.isNotEmpty() == true

    /** Gộp nhiều yêu cầu trong 350 ms thành một lần vẽ. */
    fun refreshAll(context: Context) {
        val app = context.applicationContext
        worker.removeCallbacksAndMessages(TOKEN)
        worker.postAtTime({
            providers.filter { hasWidgets(app, it) }.forEach { app.sendBroadcast(refreshIntent(app, it)) }
        }, TOKEN, android.os.SystemClock.uptimeMillis() + 350)
    }

    /** Icon Lịch phải đổi ngày đúng nửa đêm: hệ thống không gửi TIME_TICK hay DATE_CHANGED cho receiver trong manifest. */
    fun scheduleMidnight(context: Context) {
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 4)
        }
        for (cls in listOf(GlassIconWidgetProvider::class.java, GlassFolderWidgetProvider::class.java)) {
            if (!hasWidgets(context, cls)) continue
            val pi = PendingIntent.getBroadcast(context, 17, refreshIntent(context, cls), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            context.getSystemService(AlarmManager::class.java)?.setAndAllowWhileIdle(AlarmManager.RTC, next.timeInMillis, pi)
        }
    }

    private val TOKEN = Any()
}
