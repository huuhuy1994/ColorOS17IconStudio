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
 * Interactive 2x2 ColorOS 17 Glass Folder Widget:
 * Displays 4 rendered glass app icons inside a frosted container; tapping any tile launches its app directly!
 */
class GlassFolderWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val prefs = IconStudioPrefs(context)
        val packages = prefs.getFolderPackages()
        val slotIds = intArrayOf(
            R.id.folder_slot_0,
            R.id.folder_slot_1,
            R.id.folder_slot_2,
            R.id.folder_slot_3
        )

        for (widgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_glass_folder)
            val isDark = prefs.resolveEffectivePreset(prefs.autoDayNightSync).isDark
            views.setInt(
                R.id.widget_folder_root,
                "setBackgroundResource",
                if (isDark) R.drawable.glass_card_dark else R.drawable.glass_card_light
            )

            for (i in 0 until 4) {
                val pkg = packages.getOrNull(i)
                if (pkg.isNullOrBlank()) {
                    views.setViewVisibility(slotIds[i], View.INVISIBLE)
                    continue
                }
                val dr = InstalledAppsRepository.loadAppDrawable(context, pkg)
                if (dr != null) {
                    val ov = prefs.getPerAppOverride(pkg)
                    val hasNotif = prefs.widgetNotificationDots && GlassNotificationListener.hasUnreadNotification(pkg)
                    val cfg = prefs.buildRenderConfig(
                        override = ov,
                        forWidgetDayNight = prefs.autoDayNightSync,
                        showNotificationDot = hasNotif
                    )
                    val ai = try { context.packageManager.getApplicationInfo(pkg, 0) } catch (_: Throwable) { null }
                    val cat = ai?.category ?: ApplicationInfo.CATEGORY_UNDEFINED
                    val norm = UniversalIconNormalizer.extractAndNormalize(dr, cat == ApplicationInfo.CATEGORY_GAME)
                    val bmp = LiquidIconRenderer.renderIcon(norm, cfg, 192, cat)
                    views.setViewVisibility(slotIds[i], View.VISIBLE)
                    views.setImageViewBitmap(slotIds[i], bmp)

                    val launchIntent = Intent(context, LaunchTrampolineActivity::class.java).apply {
                        putExtra(LaunchTrampolineActivity.EXTRA_TARGET_PACKAGE, pkg)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val pi = PendingIntent.getActivity(
                        context,
                        widgetId * 10 + i,
                        launchIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    views.setOnClickPendingIntent(slotIds[i], pi)
                }
            }
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == GlassIconWidgetProvider.ACTION_REFRESH_WIDGETS) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, GlassFolderWidgetProvider::class.java))
            onUpdate(context, mgr, ids)
        }
    }

    companion object {
        fun requestRefreshAll(context: Context) {
            val intent = Intent(context, GlassFolderWidgetProvider::class.java).apply {
                action = GlassIconWidgetProvider.ACTION_REFRESH_WIDGETS
            }
            context.sendBroadcast(intent)
        }
    }
}
