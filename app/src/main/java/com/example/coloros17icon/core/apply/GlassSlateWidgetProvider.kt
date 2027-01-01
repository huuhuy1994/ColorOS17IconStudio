package com.example.coloros17icon.core.apply

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.view.View
import android.widget.RemoteViews
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.ui.MainActivity

/** Thanh kính 2×1: đồng hồ và ngày tự chạy bên trái, nút mở nhanh một ứng dụng bên phải. */
class GlassSlateWidgetProvider : GlassWidgetProvider() {

    override fun draw(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val prefs = IconStudioPrefs(context)
        val views = RemoteViews(context.packageName, R.layout.widget_glass_slate_2x1)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        val studio = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_TAB, 3)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val alarms = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val clock = if (alarms.resolveActivity(context.packageManager) != null) alarms else studio
        views.setOnClickPendingIntent(R.id.widget_slate_clock_area, PendingIntent.getActivity(context, widgetId * 100 + 1, clock, flags))

        // Ở cỡ 2 ô, nhãn sẽ đẩy mất giờ: chỉ để biểu tượng, kéo rộng ra mới hiện tên.
        val width = manager.getAppWidgetOptions(widgetId).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        views.setViewVisibility(R.id.widget_slate_quick_label, if (width >= 220) View.VISIBLE else View.GONE)

        val key = prefs.slateWidgetPackage.ifBlank { DEFAULTS.firstOrNull { InstalledAppsRepository.launchIntentExists(context, it) }.orEmpty() }
        val app = if (key.isBlank()) null else InstalledAppsRepository.resolve(context, key)
        if (app != null) {
            views.setTextViewText(R.id.widget_slate_quick_label, prefs.slateWidgetLabel.ifBlank { app.label })
            GlassIconWidgetProvider.renderWidgetIcon(context, prefs, app, 128)?.let { views.setImageViewBitmap(R.id.widget_slate_quick_icon, it) }
            views.setOnClickPendingIntent(R.id.widget_slate_quick_btn, GlassIconWidgetProvider.launchIntent(context, widgetId * 100 + 2, app))
        } else {
            views.setTextViewText(R.id.widget_slate_quick_label, context.getString(R.string.widget_pick_app))
            views.setImageViewResource(R.id.widget_slate_quick_icon, R.mipmap.ic_launcher)
            views.setOnClickPendingIntent(R.id.widget_slate_quick_btn, PendingIntent.getActivity(context, widgetId * 100 + 3, studio, flags))
        }
        manager.updateAppWidget(widgetId, views)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, widgetId: Int, options: Bundle) =
        onUpdate(context, manager, intArrayOf(widgetId))

    private companion object {
        val DEFAULTS = listOf("com.xiaomi.smarthome", "com.tuya.smart", "com.tuya.smartlife", "com.oplus.consumerIRApp", "com.coloros.remotecontrol")
    }
}
