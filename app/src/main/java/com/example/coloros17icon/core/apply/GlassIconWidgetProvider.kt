package com.example.coloros17icon.core.apply

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.ui.GlassWidgetConfigActivity

/** Widget 1×1 không tem: Lịch đổi ngày, Đồng hồ có kim chạy thật, chấm thông báo kính. */
class GlassIconWidgetProvider : GlassWidgetProvider() {

    override fun draw(context: Context, manager: AppWidgetManager, widgetId: Int) = update(context, manager, widgetId)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = IconStudioPrefs(context)
        appWidgetIds.forEach { prefs.removeWidgetBinding(it) }
    }

    companion object {
        const val ACTION_REFRESH_WIDGETS = "com.example.coloros17icon.ACTION_REFRESH_WIDGETS"

        fun update(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = IconStudioPrefs(context)
            val views = RemoteViews(context.packageName, R.layout.widget_glass_icon)
            val app = prefs.getWidgetApp(widgetId)?.let { InstalledAppsRepository.resolve(context, it) }
            if (app == null) {
                // Chưa chọn ứng dụng, hoặc ứng dụng đã bị gỡ: chạm để chọn lại.
                views.setImageViewResource(R.id.widget_icon_image, R.drawable.ic_widget_missing)
                views.setViewVisibility(R.id.widget_icon_clock, View.GONE)
                views.setOnClickPendingIntent(R.id.widget_icon_root, PendingIntent.getActivity(context, widgetId,
                    Intent(context, GlassWidgetConfigActivity::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                manager.updateAppWidget(widgetId, views)
                return
            }
            val clock = AppIconPipeline.isLiveClock(app, prefs.getPerAppOverride(app))
            renderWidgetIcon(context, prefs, app, 288, clockHands = !clock)?.let { views.setImageViewBitmap(R.id.widget_icon_image, it) }
            views.setViewVisibility(R.id.widget_icon_clock, if (clock) View.VISIBLE else View.GONE)
            val label = prefs.getWidgetLabel(widgetId)
            views.setViewVisibility(R.id.widget_icon_label, if (label.isBlank()) View.GONE else View.VISIBLE)
            views.setTextViewText(R.id.widget_icon_label, label)
            views.setContentDescription(R.id.widget_icon_image, app.label)
            views.setOnClickPendingIntent(R.id.widget_icon_root, launchIntent(context, widgetId, app))
            manager.updateAppWidget(widgetId, views)
        }

        /**
         * Ghim widget từ trong ứng dụng. Launcher không mở màn cấu hình khi ghim kiểu này,
         * nên ứng dụng cần mở được gửi kèm và gắn vào widget khi launcher báo đã đặt xong.
         */
        fun pin(context: Context, app: InstalledAppItem): Boolean {
            val mgr = AppWidgetManager.getInstance(context)
            if (!mgr.isRequestPinAppWidgetSupported) return false
            val placed = PendingIntent.getBroadcast(context, app.key.hashCode(),
                Intent(context, WidgetPlacedReceiver::class.java).putExtra(WidgetPlacedReceiver.EXTRA_APP, app.key),
                PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            return runCatching { mgr.requestPinAppWidget(ComponentName(context, GlassIconWidgetProvider::class.java), null, placed) }.getOrDefault(false)
        }

        fun renderWidgetIcon(context: Context, prefs: IconStudioPrefs, app: InstalledAppItem, size: Int, clockHands: Boolean = true) =
            prefs.getPerAppOverride(app).let { ov ->
                val dot = prefs.widgetNotificationDots && GlassNotificationListener.hasUnreadNotification(app.packageName)
                AppIconPipeline.render(context, app, prefs, size, ov, prefs.widgetPreset,
                    prefs.buildRenderConfig(ov, prefs.widgetPreset, showCloneBadge = app.isCloned, showNotificationDot = dot), clockHands, live = true)
            }

        fun launchIntent(context: Context, requestCode: Int, app: InstalledAppItem): PendingIntent = PendingIntent.getActivity(
            context, requestCode, LaunchTrampolineActivity.intent(context, app),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}

/** Launcher gọi lại sau khi đặt widget ghim từ trong ứng dụng. */
class WidgetPlacedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val key = intent.getStringExtra(EXTRA_APP) ?: return
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        IconStudioPrefs(context).setWidgetApp(id, key, "")
        val app = context.applicationContext
        val pending = goAsync()
        WidgetUpdates.worker.post {
            try {
                GlassIconWidgetProvider.update(app, AppWidgetManager.getInstance(app), id)
                WidgetUpdates.scheduleMidnight(app)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val EXTRA_APP = "app_key"
    }
}
