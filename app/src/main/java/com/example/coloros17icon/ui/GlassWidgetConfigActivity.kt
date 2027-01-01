package com.example.coloros17icon.ui

import com.example.coloros17icon.ui.widget.AuroraDrawable
import com.example.coloros17icon.ui.widget.GridGlass
import com.example.coloros17icon.ui.widget.LiquidScene
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.GridLayoutManager
import com.example.coloros17icon.core.apply.GlassIconWidgetProvider
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apply.WidgetUpdates
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.databinding.ActivityWidgetConfigBinding
import com.example.coloros17icon.ui.adapter.AppGridAdapter
import com.example.coloros17icon.ui.adapter.GridItem

/** Chọn ứng dụng khi đặt widget 1×1 lên màn hình chính. */
class GlassWidgetConfigActivity : AppCompatActivity() {

    private lateinit var b: ActivityWidgetConfigBinding
    private lateinit var prefs: IconStudioPrefs
    private lateinit var adapter: AppGridAdapter
    private var apps: List<InstalledAppItem> = emptyList()
    private val onApps: (List<InstalledAppItem>) -> Unit = { apps = it; filter() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        prefs = IconStudioPrefs(this)
        b = ActivityWidgetConfigBinding.inflate(layoutInflater)
        setContentView(b.root)
        LiquidScene.attach(b.root, AuroraDrawable.scene(this))
        padForBars(b.root)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        adapter = AppGridAdapter(null, onClick = { item -> apps.firstOrNull { it.key == item.key }?.let { choose(id, it) } })
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }

        b.title.text = "Widget cho ứng dụng nào?"
        b.showLabel.isChecked = prefs.getWidgetLabel(id).isNotBlank()
        b.list.layoutManager = GridLayoutManager(this, 4)
        b.list.adapter = adapter
        b.list.addItemDecoration(GridGlass(4, 0))
        b.search.addTextChangedListener { filter() }
        AppsStore.observe(onApps)
        AppsStore.refresh(this)
    }

    private fun filter() {
        val q = InstalledAppsRepository.fold(b.search.text?.toString().orEmpty().trim())
        adapter.submit(apps.filter { InstalledAppsRepository.matchesQuery(it, q) }
            .map { a -> GridItem(a.key, a.label) { AppIconPipeline.render(this, a, prefs, 192, preset = prefs.widgetPreset) } })
    }

    private fun choose(id: Int, app: InstalledAppItem) {
        val label = if (b.showLabel.isChecked) prefs.getPerAppOverride(app)?.customLabel?.ifBlank { null } ?: app.label else ""
        prefs.setWidgetApp(id, app.key, label)
        val context = applicationContext
        WidgetUpdates.worker.post {
            GlassIconWidgetProvider.update(context, AppWidgetManager.getInstance(context), id)
            WidgetUpdates.scheduleMidnight(context)
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }

    override fun onDestroy() {
        AppsStore.remove(onApps)
        adapter.release()
        super.onDestroy()
    }
}
