package com.example.coloros17icon.core.apply

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.storage.IconStudioPrefs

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
            val key = prefs.getWidgetApp(widgetId) ?: return
            val views = RemoteViews(context.packageName, R.layout.widget_glass_icon)
            val app = InstalledAppsRepository.resolve(context, key)
            if (app == null) {
                views.setImageViewResource(R.id.widget_icon_image, R.drawable.ic_widget_missing)
                views.setViewVisibility(R.id.widget_icon_clock, View.GONE)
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

        fun renderWidgetIcon(context: Context, prefs: IconStudioPrefs, app: InstalledAppItem, size: Int, clockHands: Boolean = true) =
            prefs.getPerAppOverride(app).let { ov ->
                val dot = prefs.widgetNotificationDots && GlassNotificationListener.hasUnreadNotification(app.packageName)
                AppIconPipeline.render(context, app, prefs, size, ov, prefs.widgetPreset,
                    prefs.buildRenderConfig(ov, prefs.widgetPreset, showCloneBadge = app.isCloned, showNotificationDot = dot), clockHands)
            }

        fun launchIntent(context: Context, requestCode: Int, app: InstalledAppItem): PendingIntent = PendingIntent.getActivity(
            context, requestCode, LaunchTrampolineActivity.intent(context, app),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}
