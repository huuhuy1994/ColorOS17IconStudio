package com.example.coloros17icon.ui

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apply.GlassIconWidgetProvider
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.ui.adapter.AppGridAdapter
import java.util.concurrent.Executors

/**
 * Configuration screen shown when the user places a Zero-Badge 1x1 Glass Icon Widget
 * onto their home screen.
 */
class GlassWidgetConfigActivity : AppCompatActivity() {

    private var widgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var prefs: IconStudioPrefs
    private lateinit var adapter: AppGridAdapter
    private var allApps: List<InstalledAppItem> = emptyList()
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        setContentView(R.layout.activity_widget_config)

        widgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        prefs = IconStudioPrefs(this)
        val dark = prefs.isUiDarkEffective()
        val root = findViewById<LinearLayout>(R.id.widget_config_root)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(v.paddingLeft, sys.top + 12, v.paddingRight, sys.bottom + 12)
            insets
        }

        root.setBackgroundColor(if (dark) Color.parseColor("#0B101D") else Color.parseColor("#E6EEF9"))
        val primaryText = if (dark) Color.parseColor("#F3F7FF") else Color.parseColor("#132033")
        findViewById<TextView>(R.id.tv_wc_title).setTextColor(primaryText)
        val swShowLabel = findViewById<Switch>(R.id.sw_wc_show_label).apply { setTextColor(primaryText) }
        val etSearch = findViewById<EditText>(R.id.et_wc_search).apply {
            setBackgroundResource(if (dark) R.drawable.glass_pill_dark else R.drawable.glass_pill_light)
            setTextColor(primaryText)
            setHintTextColor(if (dark) Color.parseColor("#93A6C8") else Color.parseColor("#546885"))
        }

        adapter = AppGridAdapter(
            context = this,
            prefs = prefs,
            onAppClick = { app ->
                val label = if (swShowLabel.isChecked) app.label else ""
                prefs.setWidgetPackage(widgetId, app.packageName, label)
                GlassIconWidgetProvider.updateSingleWidget(this, AppWidgetManager.getInstance(this), widgetId)
                val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                setResult(RESULT_OK, resultValue)
                finish()
            },
            onSelectionChanged = {}
        ).apply { setUiDark(dark) }

        val rv = findViewById<RecyclerView>(R.id.rv_wc_apps)
        rv.layoutManager = GridLayoutManager(this, 4)
        rv.adapter = adapter

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                adapter.submitList(
                    if (q.isEmpty()) allApps else allApps.filter {
                        it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
                    }
                )
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        executor.execute {
            val loaded = InstalledAppsRepository.loadAllLaunchableApps(this)
            mainHandler.post {
                allApps = loaded
                adapter.submitList(loaded)
            }
        }
    }
}
