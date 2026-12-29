package com.example.coloros17icon.core.apply

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.ui.MainActivity

/** Thư mục kính 2×2: bốn icon, chạm ô nào mở thẳng ứng dụng đó. */
class GlassFolderWidgetProvider : GlassWidgetProvider() {

    override fun draw(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val prefs = IconStudioPrefs(context)
        val slots = intArrayOf(R.id.folder_slot_0, R.id.folder_slot_1, R.id.folder_slot_2, R.id.folder_slot_3)
        val views = RemoteViews(context.packageName, R.layout.widget_glass_folder)
        val keys = InstalledAppsRepository.folderKeys(prefs.folderApps) { InstalledAppsRepository.loadAllLaunchableApps(context) }
        val apps = keys.map { InstalledAppsRepository.resolve(context, it) }
        for (i in slots.indices) {
            val app = apps.getOrNull(i)
            val bmp = app?.let { GlassIconWidgetProvider.renderWidgetIcon(context, prefs, it, 192) }
            if (app == null || bmp == null) {
                views.setViewVisibility(slots[i], View.INVISIBLE)
                continue
            }
            views.setViewVisibility(slots[i], View.VISIBLE)
            views.setImageViewBitmap(slots[i], bmp)
            views.setContentDescription(slots[i], app.label)
            views.setOnClickPendingIntent(slots[i], GlassIconWidgetProvider.launchIntent(context, widgetId * 10 + i, app))
        }
        val open = Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_TAB, 3)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        views.setOnClickPendingIntent(R.id.widget_folder_root,
            PendingIntent.getActivity(context, widgetId * 10 + 9, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        manager.updateAppWidget(widgetId, views)
    }
}
