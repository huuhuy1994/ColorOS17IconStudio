package com.example.coloros17icon.core.apply

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.view.View
import android.widget.RemoteViews
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apps.UniversalIconNormalizer
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.storage.IconStudioPrefs

/**
 * Zero-Badge 1x1 Liquid Glass App Widget:
 * - Zero Android shortcut corner badge
 * - Auto-updates on Day/Night switch, preset change, Power Saver Acrylic fallback,
 *   Live Calendar/Clock ticks, and unread Glass Notification Dot changes!
 */
class GlassIconWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateSingleWidget(context, appWidgetManager, id)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = IconStudioPrefs(context)
        for (id in appWidgetIds) {
            prefs.removeWidgetBinding(id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action
        if (act == ACTION_REFRESH_WIDGETS || act == Intent.ACTION_DATE_CHANGED || act == Intent.ACTION_TIME_TICK) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GlassIconWidgetProvider::class.java))
            onUpdate(context, mgr, ids)
        }
    }

    companion object {
        const val ACTION_REFRESH_WIDGETS = "com.example.coloros17icon.ACTION_REFRESH_WIDGETS"

        fun requestRefreshAll(context: Context) {
            val intent = Intent(context, GlassIconWidgetProvider::class.java).apply {
                action = ACTION_REFRESH_WIDGETS
            }
            context.sendBroadcast(intent)
        }

        fun updateSingleWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = IconStudioPrefs(context)
            val pkg = prefs.getWidgetPackage(widgetId) ?: return
            val customLabel = prefs.getWidgetLabel(widgetId)

            val views = RemoteViews(context.packageName, R.layout.widget_glass_icon)
            val drawable = InstalledAppsRepository.loadAppDrawable(context, pkg)

            if (drawable != null) {
                val lower = pkg.lowercase()
                val ov = prefs.getPerAppOverride(pkg)
                val hasNotif = prefs.widgetNotificationDots && GlassNotificationListener.hasUnreadNotification(pkg)
                val cfg = prefs.buildRenderConfig(
                    override = ov,
                    forWidgetDayNight = prefs.autoDayNightSync,
                    showNotificationDot = hasNotif
                )

                val bmp = when {
                    lower.contains("calendar") -> LiquidIconRenderer.renderDynamicCalendarIcon(cfg, 256)
                    lower.contains("deskclock") || lower.contains("alarmclock") || lower.endsWith(".clock") ->
                        LiquidIconRenderer.renderDynamicClockIcon(cfg, 256)
                    else -> {
                        val ai = try { context.packageManager.getApplicationInfo(pkg, 0) } catch (_: Throwable) { null }
                        val cat = ai?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
                        val isGame = cat == ApplicationInfo.CATEGORY_GAME
                        val norm = UniversalIconNormalizer.extractAndNormalize(drawable, isGame)
                        LiquidIconRenderer.renderIcon(norm, cfg, 256, cat)
                    }
                }
                views.setImageViewBitmap(R.id.widget_icon_image, bmp)
            }

            if (customLabel.isNotBlank()) {
                views.setViewVisibility(R.id.widget_icon_label, View.VISIBLE)
                views.setTextViewText(R.id.widget_icon_label, customLabel)
            } else {
                views.setViewVisibility(R.id.widget_icon_label, View.GONE)
            }

            val launchIntent = Intent(context, LaunchTrampolineActivity::class.java).apply {
                putExtra(LaunchTrampolineActivity.EXTRA_TARGET_PACKAGE, pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val pi = PendingIntent.getActivity(
                context,
                widgetId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_icon_root, pi)
            manager.updateAppWidget(widgetId, views)
        }
    }
}
