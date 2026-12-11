package com.example.coloros17icon.core.apply

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apps.UniversalIconNormalizer
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.ui.MainActivity
import java.util.Calendar

/**
 * 2x1 Smoked Slate Glass Quick Widget matching ColorOS 17 Keyboard (#2C374A -> #1B2433)
 * with Top-Edge Specular highlight:
 * - Left: Live Clock + Vietnamese Date (tap opens Clock / Studio)
 * - Right: Frosted Keycap Pill launching the user's chosen quick app (e.g. Mi Home / Tuya / IR Remote)
 */
class GlassSlateWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (widgetId in appWidgetIds) {
            updateSingle(context, appWidgetManager, widgetId)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val act = intent.action
        if (act == GlassIconWidgetProvider.ACTION_REFRESH_WIDGETS ||
            act == Intent.ACTION_DATE_CHANGED ||
            act == Intent.ACTION_TIME_TICK
        ) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GlassSlateWidgetProvider::class.java))
            onUpdate(context, mgr, ids)
        }
    }

    companion object {
        fun requestRefreshAll(context: Context) {
            val intent = Intent(context, GlassSlateWidgetProvider::class.java).apply {
                action = GlassIconWidgetProvider.ACTION_REFRESH_WIDGETS
            }
            context.sendBroadcast(intent)
        }

        fun formatVietnameseShortDate(cal: Calendar = Calendar.getInstance()): String {
            val wd = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "Th 2"
                Calendar.TUESDAY -> "Th 3"
                Calendar.WEDNESDAY -> "Th 4"
                Calendar.THURSDAY -> "Th 5"
                Calendar.FRIDAY -> "Th 6"
                Calendar.SATURDAY -> "Th 7"
                else -> "CN"
            }
            val day = cal.get(Calendar.DAY_OF_MONTH)
            val month = cal.get(Calendar.MONTH) + 1
            return "$wd, $day/$month"
        }

        private fun updateSingle(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val prefs = IconStudioPrefs(context)
            val views = RemoteViews(context.packageName, R.layout.widget_glass_slate_2x1)
            views.setTextViewText(R.id.widget_slate_date, formatVietnameseShortDate())

            // Left tap -> open Studio (or system clock if available)
            val clockOpenIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val clockPi = PendingIntent.getActivity(
                context,
                widgetId * 100 + 1,
                clockOpenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_slate_clock_area, clockPi)

            // Right quick pill -> launch user's chosen quick app (auto-detect Mi Home / Tuya / IR Remote if unset)
            val targetPkg = prefs.slateWidgetPackage.ifBlank { detectDefaultSmartApp(context) }
            val label = prefs.slateWidgetLabel.ifBlank {
                if (targetPkg.isNotBlank()) {
                    try {
                        val ai = context.packageManager.getApplicationInfo(targetPkg, 0)
                        context.packageManager.getApplicationLabel(ai).toString()
                    } catch (_: Throwable) {
                        "Điều khiển"
                    }
                } else "Icon Studio"
            }
            views.setTextViewText(R.id.widget_slate_quick_label, label)

            if (targetPkg.isNotBlank()) {
                val dr = InstalledAppsRepository.loadAppDrawable(context, targetPkg)
                if (dr != null) {
                    val slatePreset = PresetCatalog.findById("slate_glass_kb")
                    val cfg = prefs.buildRenderConfig().copy(preset = slatePreset)
                    val norm = UniversalIconNormalizer.extractAndNormalize(dr, isGameCategory = false)
                    val bmp = LiquidIconRenderer.renderIcon(norm, cfg, 96, -1)
                    views.setImageViewBitmap(R.id.widget_slate_quick_icon, bmp)
                }
                val launchIntent = Intent(context, LaunchTrampolineActivity::class.java).apply {
                    putExtra(LaunchTrampolineActivity.EXTRA_TARGET_PACKAGE, targetPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val btnPi = PendingIntent.getActivity(
                    context,
                    widgetId * 100 + 2,
                    launchIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                views.setOnClickPendingIntent(R.id.widget_slate_quick_btn, btnPi)
            } else {
                views.setOnClickPendingIntent(R.id.widget_slate_quick_btn, clockPi)
            }

            manager.updateAppWidget(widgetId, views)
        }

        private fun detectDefaultSmartApp(context: Context): String {
            val candidates = listOf(
                "com.xiaomi.smarthome",
                "com.tuya.smart",
                "com.tuya.smartlife",
                "com.oplus.remotecontrol",
                "com.coloros.remotecontrol"
            )
            for (pkg in candidates) {
                if (context.packageManager.getLaunchIntentForPackage(pkg) != null) return pkg
            }
            return ""
        }
    }
}
