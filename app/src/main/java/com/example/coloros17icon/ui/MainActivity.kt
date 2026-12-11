package com.example.coloros17icon.ui

import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apply.GlassFolderWidgetProvider
import com.example.coloros17icon.core.apply.GlassIconWidgetProvider
import com.example.coloros17icon.core.apply.GlassSlateWidgetProvider
import com.example.coloros17icon.core.apply.GlassNotificationListener
import com.example.coloros17icon.core.apply.IconExportManager
import com.example.coloros17icon.core.apply.ShortcutPinManager
import com.example.coloros17icon.core.apps.AppFilterGroup
import com.example.coloros17icon.core.apps.IconRenderStrategy
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apps.NormalizedIconResult
import com.example.coloros17icon.core.apps.UniversalIconNormalizer
import com.example.coloros17icon.core.render.GlassMath
import com.example.coloros17icon.core.render.GlobalCategoryPalette
import com.example.coloros17icon.core.render.GlyphStyle
import com.example.coloros17icon.core.render.IconShapeMode
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.render.WallpaperColorExtractor
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.core.storage.PerAppOverride
import com.example.coloros17icon.core.storage.ThemeBridgeBackupManager
import com.example.coloros17icon.core.update.InAppUpdateManager
import com.example.coloros17icon.ui.adapter.AppGridAdapter
import com.example.coloros17icon.ui.preview.IconPreviewCanvasView
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: IconStudioPrefs
    private lateinit var appAdapter: AppGridAdapter
    private lateinit var previewCanvas: IconPreviewCanvasView

    private val bgExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var allApps: List<InstalledAppItem> = emptyList()
    private var selectedApp: InstalledAppItem? = null
    private var currentNormalized: NormalizedIconResult? = null
    private var currentRenderedBitmap: Bitmap? = null
    private var customImportedGlyphBitmap: Bitmap? = null
    private var activeFilter: AppFilterGroup = AppFilterGroup.ALL
    private var activeTabIndex: Int = 0
    private var pendingZipApps: List<InstalledAppItem> = emptyList()

    // Cached chip views (created once, updated in-place to avoid view-tree churn)
    private val filterChipViews = ArrayList<TextView>()
    private val presetChipViews = ArrayList<TextView>()
    private val shapeChipViews = ArrayList<TextView>()
    private val glyphChipViews = ArrayList<TextView>()
    private val accentChipViews = ArrayList<TextView>()

    // SAF Activity Result Launchers
    private val pickCustomGlyphLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) loadCustomGlyphFromUri(uri)
    }

    private val exportZipLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) runExportIconPackZip(uri)
    }

    private val exportJsonLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) exportJsonToUri(uri)
    }

    private val importJsonLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importJsonFromUri(uri)
    }

    private val installLocalApkLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            InAppUpdateManager.installLocalApkUri(this, uri) { err ->
                Toast.makeText(this, err, Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = IconStudioPrefs(this)
        previewCanvas = findViewById(R.id.studio_preview_canvas)

        setupEdgeToEdgeInsets()
        setupBottomNavigation()
        setupTab1Apps()
        setupTab2Studio()
        setupTab3ProfilesAndFolder()
        setupTab4SyncAndUpdater()

        applyStudioTheme()
        switchTab(0)
        loadInstalledAppsAsync()

        val act = intent?.action
        if (act == "org.adw.launcher.icons.ACTION_PICK_ICON" || act == "com.novalauncher.ACTION_PICK_ICON") {
            Toast.makeText(this, "Chạm vào biểu tượng bất kỳ để chọn cho ColorOS Launcher", Toast.LENGTH_LONG).show()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshSyncStatusBadges()
    }

    private fun setupEdgeToEdgeInsets() {
        val root = findViewById<LinearLayout>(R.id.main_root)
        val topBar = findViewById<LinearLayout>(R.id.top_header_bar)
        val dockWrap = findViewById<LinearLayout>(R.id.bottom_dock_wrapper)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val d = resources.displayMetrics.density
            topBar.setPadding((16 * d).toInt(), sys.top + (10 * d).toInt(), (16 * d).toInt(), (10 * d).toInt())
            dockWrap.setPadding((14 * d).toInt(), (6 * d).toInt(), (14 * d).toInt(), sys.bottom + (10 * d).toInt())
            insets
        }
    }

    private fun setupBottomNavigation() {
        findViewById<TextView>(R.id.tab_btn_apps).setOnClickListener { switchTab(0) }
        findViewById<TextView>(R.id.tab_btn_studio).setOnClickListener { switchTab(1) }
        findViewById<TextView>(R.id.tab_btn_profiles).setOnClickListener { switchTab(2) }
        findViewById<TextView>(R.id.tab_btn_sync).setOnClickListener { switchTab(3) }

        findViewById<TextView>(R.id.btn_header_theme_toggle).setOnClickListener {
            prefs.appUiThemeMode = (prefs.appUiThemeMode + 1) % 3
            applyStudioTheme()
            val modeLabel = when (prefs.appUiThemeMode) {
                1 -> "Giao diện Sáng"
                2 -> "Giao diện Tối"
                else -> "Tự động theo hệ thống"
            }
            Toast.makeText(this, modeLabel, Toast.LENGTH_SHORT).show()
        }
    }

    private fun switchTab(index: Int) {
        activeTabIndex = index
        findViewById<View>(R.id.page_apps).visibility = if (index == 0) View.VISIBLE else View.GONE
        findViewById<View>(R.id.page_studio).visibility = if (index == 1) View.VISIBLE else View.GONE
        findViewById<View>(R.id.page_profiles).visibility = if (index == 2) View.VISIBLE else View.GONE
        findViewById<View>(R.id.page_sync).visibility = if (index == 3) View.VISIBLE else View.GONE

        if (index == 1) {
            renderActiveStudioPreview()
        } else if (index == 2) {
            refreshProfilesList()
            refreshFolderPreview()
        } else if (index == 3) {
            refreshSyncStatusBadges()
        }
        updateDockTabStyles()
    }

    // =====================================================================
    // TAB 1: GLOBAL APPS LIST + BATCH RE-SKIN SYNC
    // =====================================================================
    private fun setupTab1Apps() {
        appAdapter = AppGridAdapter(
            context = this,
            prefs = prefs,
            onAppClick = { app ->
                openAppInStudio(app)
            },
            onSelectionChanged = { selected ->
                val batchBar = findViewById<LinearLayout>(R.id.batch_action_bar)
                batchBar.visibility = if (selected.isNotEmpty()) View.VISIBLE else View.GONE
                findViewById<TextView>(R.id.tv_batch_count).text = "Đã chọn ${selected.size} app"
            }
        )

        val rv = findViewById<RecyclerView>(R.id.rv_apps_grid)
        rv.layoutManager = GridLayoutManager(this, 4)
        rv.adapter = appAdapter

        findViewById<EditText>(R.id.et_search_apps).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                applyAppsFilter()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Filter Chips (created once)
        val filterRow = findViewById<LinearLayout>(R.id.app_filter_row)
        filterRow.removeAllViews()
        filterChipViews.clear()
        val d = resources.displayMetrics.density
        AppFilterGroup.entries.forEach { group ->
            val chip = TextView(this).apply {
                text = group.label
                textSize = 12f
                setPadding((12 * d).toInt(), (7 * d).toInt(), (12 * d).toInt(), (7 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    activeFilter = group
                    applyAppsFilter()
                    refreshChipHighlights()
                }
            }
            filterChipViews.add(chip)
            filterRow.addView(chip)
        }

        findViewById<Button>(R.id.btn_batch_select_toggle).setOnClickListener {
            if (appAdapter.isMultiSelectActive()) {
                appAdapter.clearSelection()
            } else {
                appAdapter.selectAllVisible()
            }
        }

        findViewById<Button>(R.id.btn_batch_export_gallery).setOnClickListener {
            val targets = resolveSelectedOrAllApps()
            batchExportToGallery(targets)
        }

        findViewById<Button>(R.id.btn_batch_export_zip).setOnClickListener {
            pendingZipApps = resolveSelectedOrAllApps()
            val presetSlug = prefs.activePresetId
            exportZipLauncher.launch("ColorOS17_IconPack_$presetSlug.zip")
        }

        findViewById<Button>(R.id.btn_batch_make_folder).setOnClickListener {
            val pkgs = appAdapter.getSelectedPackages().take(4)
            if (pkgs.isEmpty()) {
                Toast.makeText(this, "Chọn tối đa 4 ứng dụng để tạo Thư mục Kính", Toast.LENGTH_SHORT).show()
            } else {
                prefs.saveFolderPackages(pkgs)
                GlassFolderWidgetProvider.requestRefreshAll(this)
        GlassSlateWidgetProvider.requestRefreshAll(this)
                appAdapter.clearSelection()
                switchTab(2)
                Toast.makeText(this, "Đã gán ${pkgs.size} app vào Thư mục Kính 2×2!", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btn_batch_clear).setOnClickListener {
            appAdapter.clearSelection()
        }
    }

    private fun resolveSelectedOrAllApps(): List<InstalledAppItem> {
        val sel = appAdapter.getSelectedPackages()
        return if (sel.isEmpty()) allApps else allApps.filter { sel.contains(it.packageName) }
    }

    private fun loadInstalledAppsAsync() {
        findViewById<TextView>(R.id.tv_apps_subtitle).text = "Đang quét toàn bộ ứng dụng toàn cầu & hệ thống..."
        bgExecutor.execute {
            val loaded = InstalledAppsRepository.loadAllLaunchableApps(this)
            mainHandler.post {
                allApps = loaded
                applyAppsFilter()
                findViewById<TextView>(R.id.tv_apps_subtitle).text =
                    "✦ ${loaded.size} ứng dụng đã sẵn sàng đồng bộ 3 tầng · Chạm mở Studio, giữ để chọn nhiều"

                val openPkg = intent?.getStringExtra(EXTRA_OPEN_PACKAGE)
                val initial = loaded.firstOrNull { it.packageName == openPkg } ?: loaded.firstOrNull()
                if (initial != null) {
                    selectedApp = initial
                    if (!openPkg.isNullOrBlank()) {
                        openAppInStudio(initial)
                    } else {
                        prepareNormalizedForSelectedApp()
                    }
                }
                if (prefs.getFolderPackages().isEmpty() && loaded.size >= 4) {
                    prefs.saveFolderPackages(loaded.take(4).map { it.packageName })
                }
            }
        }
    }

    private fun applyAppsFilter() {
        val q = findViewById<EditText>(R.id.et_search_apps).text?.toString()?.trim()?.lowercase().orEmpty()
        val customized = prefs.getAllPerAppOverrides().keys
        val filtered = allApps.filter { app ->
            InstalledAppsRepository.matchesFilter(app, activeFilter, customized) &&
                (q.isEmpty() || app.label.lowercase().contains(q) || app.packageName.lowercase().contains(q))
        }
        appAdapter.submitList(filtered)
    }

    private fun openAppInStudio(app: InstalledAppItem) {
        val act = intent?.action
        if (act == "org.adw.launcher.icons.ACTION_PICK_ICON" || act == "com.novalauncher.ACTION_PICK_ICON") {
            val dr = InstalledAppsRepository.loadAppDrawable(this, app.packageName)
            if (dr != null) {
                val cfg = prefs.buildRenderConfig(prefs.getPerAppOverride(app.packageName), showCloneBadge = app.isClonedOrWork)
                val norm = UniversalIconNormalizer.extractAndNormalize(dr, app.isGame)
                val bmp = LiquidIconRenderer.renderIcon(norm, cfg, 192, app.androidCategory)
                val res = Intent().apply {
                    putExtra(Intent.EXTRA_SHORTCUT_ICON, bmp)
                    putExtra("icon", bmp)
                }
                setResult(RESULT_OK, res)
                finish()
                return
            }
        }
        selectedApp = app
        customImportedGlyphBitmap = null
        val ov = prefs.getPerAppOverride(app.packageName)
        findViewById<EditText>(R.id.et_studio_custom_label).setText(ov?.customLabel?.ifBlank { app.label } ?: app.label)
        findViewById<EditText>(R.id.et_studio_emoji_text).setText(ov?.customTextOrEmoji.orEmpty())
        prepareNormalizedForSelectedApp()
        switchTab(1)
    }

    private fun prepareNormalizedForSelectedApp() {
        val app = selectedApp ?: return
        bgExecutor.execute {
            val dr = InstalledAppsRepository.loadAppDrawable(this, app.packageName)
            val norm = dr?.let { UniversalIconNormalizer.extractAndNormalize(it, app.isGame) }
            mainHandler.post {
                currentNormalized = norm
                renderActiveStudioPreview()
            }
        }
    }

    // =====================================================================
    // TAB 2: STUDIO (13 PRESETS, SPLIT HOMESCREEN SANDBOX, OPTICAL SLIDERS)
    // =====================================================================
    private fun setupTab2Studio() {
        // Preview mode & backdrop buttons
        findViewById<Button>(R.id.btn_mode_single).setOnClickListener {
            previewCanvas.previewMode = IconPreviewCanvasView.PreviewMode.SINGLE_MACRO
            refreshStudioModeButtons()
        }
        findViewById<Button>(R.id.btn_mode_homescreen).setOnClickListener {
            previewCanvas.previewMode = IconPreviewCanvasView.PreviewMode.HOMESCREEN_SPLIT
            refreshStudioModeButtons()
            rebuildHomescreenSandbox()
        }
        findViewById<Button>(R.id.btn_cycle_backdrop).setOnClickListener {
            val all = IconPreviewCanvasView.BackdropTheme.entries
            val next = all[(all.indexOf(previewCanvas.backdropTheme) + 1) % all.size]
            previewCanvas.backdropTheme = next
            previewCanvas.wallpaperAccentColor = WallpaperColorExtractor.getWallpaperAccentArgb(this, prefs.customAccentHex)
            findViewById<Button>(R.id.btn_cycle_backdrop).text = "Nền: ${next.label}"
        }

        // 13 Built-in Presets (ColorOS Fresh + Obsidian/Liquid Dark + Prism Liquid Crystal 3D)
        val presetRow = findViewById<LinearLayout>(R.id.studio_preset_row)
        presetRow.removeAllViews()
        presetChipViews.clear()
        val d = resources.displayMetrics.density
        PresetCatalog.presets.forEach { preset ->
            val chip = TextView(this).apply {
                text = if (preset.isPrismCrystal) "✦ ${preset.shortName}" else preset.shortName
                textSize = 12f
                setPadding((13 * d).toInt(), (8 * d).toInt(), (13 * d).toInt(), (8 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = (7 * d).toInt() }
                setOnClickListener {
                    prefs.applyPreset(preset)
                    syncStudioSlidersFromPrefs()
                    renderActiveStudioPreview()
                    appAdapter.invalidateRenderedIcons()
                    refreshAllWidgets()
                    refreshChipHighlights()
                    Toast.makeText(this@MainActivity, "${preset.name}: ${preset.description}", Toast.LENGTH_SHORT).show()
                }
            }
            presetChipViews.add(chip)
            presetRow.addView(chip)
        }

        // Shape Mode Chips
        val shapeRow = findViewById<LinearLayout>(R.id.studio_shape_row)
        shapeRow.removeAllViews()
        shapeChipViews.clear()
        IconShapeMode.entries.forEach { mode ->
            val chip = TextView(this).apply {
                text = mode.label
                textSize = 11.5f
                setPadding((11 * d).toInt(), (7 * d).toInt(), (11 * d).toInt(), (7 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    prefs.shapeMode = mode
                    renderActiveStudioPreview()
                    refreshChipHighlights()
                }
            }
            shapeChipViews.add(chip)
            shapeRow.addView(chip)
        }

        // Glyph Style Chips
        val glyphRow = findViewById<LinearLayout>(R.id.studio_glyph_row)
        glyphRow.removeAllViews()
        glyphChipViews.clear()
        GlyphStyle.entries.forEach { style ->
            val chip = TextView(this).apply {
                text = style.label
                textSize = 11.5f
                setPadding((11 * d).toInt(), (7 * d).toInt(), (11 * d).toInt(), (7 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    prefs.glyphStyle = style
                    renderActiveStudioPreview()
                    refreshChipHighlights()
                }
            }
            glyphChipViews.add(chip)
            glyphRow.addView(chip)
        }

        // Unified Accent Swatches (matching ColorOS 17 Keyboard)
        val accentRow = findViewById<LinearLayout>(R.id.studio_accent_row)
        accentRow.removeAllViews()
        accentChipViews.clear()
        GlobalCategoryPalette.unifiedAccentSwatches.forEach { swatch ->
            val chip = TextView(this).apply {
                text = swatch.name
                textSize = 11.5f
                setPadding((11 * d).toInt(), (7 * d).toInt(), (11 * d).toInt(), (7 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = (6 * d).toInt() }
                setOnClickListener {
                    prefs.customAccentHex = swatch.startHex
                    prefs.useCustomAccent = true
                    renderActiveStudioPreview()
                    refreshChipHighlights()
                }
            }
            accentChipViews.add(chip)
            accentRow.addView(chip)
        }

        // Optical Sliders
        bindSeekBar(R.id.sb_opacity, R.id.tv_opacity_val, 10, 95, { prefs.panelOpacityPct }) {
            prefs.panelOpacityPct = it; "Độ mờ kính: $it%"
        }
        bindSeekBar(R.id.sb_blur, R.id.tv_blur_val, 0, 80, { prefs.glassBlurRadius }) {
            prefs.glassBlurRadius = it; "Độ nhòe / Acrylic: $it"
        }
        bindSeekBar(R.id.sb_border_glow, R.id.tv_border_glow_val, 0, 100, { prefs.borderGlowPct }) {
            prefs.borderGlowPct = it; "Viền phản quang: $it%"
        }
        bindSeekBar(R.id.sb_prism, R.id.tv_prism_val, 0, 100, { prefs.prismaticStrengthPct }) {
            prefs.prismaticStrengthPct = it; "Tán sắc lăng kính 3D (Prism): $it%"
        }
        bindSeekBar(R.id.sb_glyph_scale, R.id.tv_glyph_scale_val, 45, 96, { prefs.glyphScalePct }) {
            prefs.glyphScalePct = it; "Tỷ lệ biểu tượng lõi: $it%"
        }
        bindSeekBar(R.id.sb_light_angle, R.id.tv_light_angle_val, 0, 360, { prefs.lightAngleDeg }) {
            prefs.lightAngleDeg = it; "Góc chiếu sáng: ${it}°"
        }
        bindSeekBar(R.id.sb_shadow_depth, R.id.tv_shadow_depth_val, 0, 100, { prefs.shadowDepthPct }) {
            prefs.shadowDepthPct = it; "Độ sâu bóng / Khúc xạ: $it%"
        }

        syncStudioSlidersFromPrefs()

        // Custom Glyph PNG / Text / Per-App Override Controls
        findViewById<Button>(R.id.btn_pick_custom_png).setOnClickListener {
            pickCustomGlyphLauncher.launch(arrayOf("image/*"))
        }
        findViewById<Button>(R.id.btn_apply_emoji_text).setOnClickListener {
            renderActiveStudioPreview()
        }
        findViewById<Button>(R.id.btn_save_per_app_override).setOnClickListener {
            val app = selectedApp ?: return@setOnClickListener
            val ov = PerAppOverride(
                packageName = app.packageName,
                scalePct = prefs.glyphScalePct,
                forceStrategy = null,
                glyphStyle = prefs.glyphStyle,
                customLabel = findViewById<EditText>(R.id.et_studio_custom_label).text.toString().trim(),
                customTextOrEmoji = findViewById<EditText>(R.id.et_studio_emoji_text).text.toString().trim()
            )
            prefs.savePerAppOverride(ov)
            appAdapter.invalidateRenderedIcons()
            refreshAllWidgets()
            Toast.makeText(this, "Đã lưu tinh chỉnh riêng cho ${app.label}!", Toast.LENGTH_SHORT).show()
        }

        // Primary Apply Actions
        findViewById<Button>(R.id.btn_action_save_gallery).setOnClickListener {
            val bmp = currentRenderedBitmap ?: return@setOnClickListener
            val app = selectedApp
            val name = app?.label ?: "ColorOS17Icon"
            val uri = IconExportManager.savePngToGallery(this, bmp, name)
            if (uri != null) {
                Toast.makeText(this, "Đã lưu vào Pictures/ColorOS17Icons/ (dùng trực tiếp trên ColorOS Launcher)", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "Không thể lưu ảnh vào Thư viện.", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.btn_action_pin_shortcut).setOnClickListener {
            val bmp = currentRenderedBitmap ?: return@setOnClickListener
            val app = selectedApp ?: return@setOnClickListener
            val customLabel = findViewById<EditText>(R.id.et_studio_custom_label).text.toString().trim()
            val ok = ShortcutPinManager.pinAppShortcut(this, app.packageName, customLabel, bmp)
            Toast.makeText(
                this,
                if (ok) "Đã gửi yêu cầu ghim shortcut ${app.label} ra màn hình chính!" else "Launcher hiện tại không hỗ trợ ghim shortcut tự động.",
                Toast.LENGTH_SHORT
            ).show()
        }

        findViewById<Button>(R.id.btn_action_pin_widget).setOnClickListener {
            val mgr = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, GlassIconWidgetProvider::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(provider, null, null)
                Toast.makeText(this, "Chọn ứng dụng khi Widget 1×1 (Không tem) hiện lên!", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Nhấn giữ màn hình chính → Widget → chọn 'ColorOS 17 · Icon Kính 1×1'", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun bindSeekBar(
        sbId: Int,
        labelId: Int,
        minVal: Int,
        maxVal: Int,
        getter: () -> Int,
        onValue: (Int) -> String
    ) {
        val sb = findViewById<SeekBar>(sbId)
        val tv = findViewById<TextView>(labelId)
        sb.max = maxVal - minVal
        val initial = getter().coerceIn(minVal, maxVal)
        sb.progress = initial - minVal
        tv.text = onValue(initial)

        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val actual = (minVal + progress).coerceIn(minVal, maxVal)
                tv.text = onValue(actual)
                if (fromUser) {
                    renderActiveStudioPreview()
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                appAdapter.invalidateRenderedIcons()
                refreshAllWidgets()
            }
        })
    }

    private fun syncStudioSlidersFromPrefs() {
        findViewById<SeekBar>(R.id.sb_opacity).progress = (prefs.panelOpacityPct - 10).coerceAtLeast(0)
        findViewById<TextView>(R.id.tv_opacity_val).text = "Độ mờ kính: ${prefs.panelOpacityPct}%"
        findViewById<SeekBar>(R.id.sb_blur).progress = prefs.glassBlurRadius
        findViewById<TextView>(R.id.tv_blur_val).text = "Độ nhòe / Acrylic: ${prefs.glassBlurRadius}"
        findViewById<SeekBar>(R.id.sb_border_glow).progress = prefs.borderGlowPct
        findViewById<TextView>(R.id.tv_border_glow_val).text = "Viền phản quang: ${prefs.borderGlowPct}%"
        findViewById<SeekBar>(R.id.sb_prism).progress = prefs.prismaticStrengthPct
        findViewById<TextView>(R.id.tv_prism_val).text = "Tán sắc lăng kính 3D (Prism): ${prefs.prismaticStrengthPct}%"
        findViewById<SeekBar>(R.id.sb_glyph_scale).progress = (prefs.glyphScalePct - 45).coerceAtLeast(0)
        findViewById<TextView>(R.id.tv_glyph_scale_val).text = "Tỷ lệ biểu tượng lõi: ${prefs.glyphScalePct}%"
        findViewById<SeekBar>(R.id.sb_light_angle).progress = prefs.lightAngleDeg
        findViewById<TextView>(R.id.tv_light_angle_val).text = "Góc chiếu sáng: ${prefs.lightAngleDeg}°"
        findViewById<SeekBar>(R.id.sb_shadow_depth).progress = prefs.shadowDepthPct
        findViewById<TextView>(R.id.tv_shadow_depth_val).text = "Độ sâu bóng / Khúc xạ: ${prefs.shadowDepthPct}%"
    }

    private fun renderActiveStudioPreview() {
        val app = selectedApp
        val emojiText = findViewById<EditText>(R.id.et_studio_emoji_text).text?.toString()?.trim().orEmpty()
        val cfg = prefs.buildRenderConfig(
            showCloneBadge = app?.isClonedOrWork == true
        ).copy(
            customTextOrEmoji = emojiText.takeIf { it.isNotBlank() }
        )

        val size = prefs.exportResolutionPx
        val norm = customImportedGlyphBitmap?.let { UniversalIconNormalizer.normalizeCustomBitmap(it) } ?: currentNormalized

        val rendered = when {
            emojiText.isNotBlank() -> {
                val dummy = norm ?: NormalizedIconResult(
                    Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888),
                    IconRenderStrategy.FLOATING_GLYPH,
                    Color.parseColor("#2F80ED"),
                    false,
                    "Chữ / Emoji tùy biến"
                )
                LiquidIconRenderer.renderIcon(dummy, cfg, size, app?.androidCategory ?: -1)
            }
            app?.isCalendarApp == true -> LiquidIconRenderer.renderDynamicCalendarIcon(cfg, size)
            app?.isClockApp == true -> LiquidIconRenderer.renderDynamicClockIcon(cfg, size)
            norm != null -> LiquidIconRenderer.renderIcon(norm, cfg, size, app?.androidCategory ?: -1)
            else -> LiquidIconRenderer.renderDynamicCalendarIcon(cfg, size)
        }

        currentRenderedBitmap = rendered
        val tierInfo = when {
            emojiText.isNotBlank() -> "Logo chữ / Emoji"
            app?.isCalendarApp == true -> "Icon Động · Lịch thực tế"
            app?.isClockApp == true -> "Icon Động · Đồng hồ thực"
            else -> norm?.sourceTierLabel ?: "ColorOS 17 Liquid Glass"
        }
        val presetName = PresetCatalog.findById(prefs.activePresetId).shortName
        previewCanvas.setSinglePreview(rendered, app?.label ?: "Xem trước Studio", "$presetName · $tierInfo")

        if (previewCanvas.previewMode == IconPreviewCanvasView.PreviewMode.HOMESCREEN_SPLIT) {
            rebuildHomescreenSandbox()
        }
    }

    private fun rebuildHomescreenSandbox() {
        val sampleApps = allApps.take(8)
        if (sampleApps.isEmpty()) return
        val cfg = prefs.buildRenderConfig()
        bgExecutor.execute {
            val tiles = sampleApps.mapNotNull { app ->
                val dr = InstalledAppsRepository.loadAppDrawable(this, app.packageName) ?: return@mapNotNull null
                val orig = UniversalIconNormalizer.drawableToBitmap(dr, 128)
                val glass = when {
                    app.isCalendarApp -> LiquidIconRenderer.renderDynamicCalendarIcon(cfg, 160)
                    app.isClockApp -> LiquidIconRenderer.renderDynamicClockIcon(cfg, 160)
                    else -> {
                        val norm = UniversalIconNormalizer.extractAndNormalize(dr, app.isGame)
                        LiquidIconRenderer.renderIcon(norm, cfg, 160, app.androidCategory)
                    }
                }
                IconPreviewCanvasView.SandboxTile(app.label, orig, glass)
            }
            mainHandler.post {
                previewCanvas.setSandboxTiles(tiles)
            }
        }
    }

    private fun loadCustomGlyphFromUri(uri: Uri) {
        bgExecutor.execute {
            try {
                val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                if (bmp != null) {
                    mainHandler.post {
                        customImportedGlyphBitmap = bmp
                        renderActiveStudioPreview()
                        Toast.makeText(this, "Đã nạp ảnh PNG làm biểu tượng lõi!", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (_: Throwable) {
                mainHandler.post { Toast.makeText(this, "Không đọc được file ảnh đã chọn.", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    // =====================================================================
    // TAB 3: THEME PROFILES + 2x2 GLASS FOLDER MAKER + KEYBOARD JSON BRIDGE
    // =====================================================================
    private fun setupTab3ProfilesAndFolder() {
        findViewById<Button>(R.id.btn_save_new_profile).setOnClickListener {
            val input = EditText(this).apply { hint = "Tên hồ sơ (vd: Pha lê Đêm)" }
            AlertDialog.Builder(this)
                .setTitle("Lưu Hồ sơ Giao diện mới")
                .setView(input)
                .setPositiveButton("Lưu") { _, _ ->
                    val name = input.text.toString().trim().ifEmpty { "Hồ sơ kính mới" }
                    prefs.saveCurrentAsProfile(name)
                    refreshProfilesList()
                    Toast.makeText(this, "Đã lưu hồ sơ '$name'", Toast.LENGTH_SHORT).show()
                }
                .setNegativeButton("Hủy", null)
                .show()
        }

        findViewById<Button>(R.id.btn_export_folder_png).setOnClickListener {
            renderGlassFolderBitmap { bmp ->
                val uri = IconExportManager.savePngToGallery(this, bmp, "GlassFolder_2x2")
                Toast.makeText(
                    this,
                    if (uri != null) "Đã lưu Icon Thư mục Kính vào Pictures/ColorOS17Icons/" else "Lỗi lưu thư mục.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        findViewById<Button>(R.id.btn_pin_folder_widget).setOnClickListener {
            val mgr = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, GlassFolderWidgetProvider::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(this, "Thêm Widget 'ColorOS 17 · Thư mục Kính 2×2' từ màn hình chính.", Toast.LENGTH_LONG).show()
            }
        }

        findViewById<Button>(R.id.btn_pick_slate_widget_app).setOnClickListener {
            if (allApps.isEmpty()) return@setOnClickListener
            val labels = allApps.map { it.label }.toTypedArray()
            AlertDialog.Builder(this)
                .setTitle("Chọn ứng dụng cho nút nhanh Slate 2×1")
                .setItems(labels) { _, which ->
                    val chosen = allApps[which]
                    prefs.slateWidgetPackage = chosen.packageName
                    prefs.slateWidgetLabel = chosen.label
                    GlassSlateWidgetProvider.requestRefreshAll(this)
                    Toast.makeText(this, "Đã gán '${chosen.label}' cho Thanh Kính Slate 2×1!", Toast.LENGTH_SHORT).show()
                }
                .show()
        }

        findViewById<Button>(R.id.btn_pin_slate_widget_2x1).setOnClickListener {
            val mgr = AppWidgetManager.getInstance(this)
            val provider = ComponentName(this, GlassSlateWidgetProvider::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mgr.isRequestPinAppWidgetSupported) {
                mgr.requestPinAppWidget(provider, null, null)
            } else {
                Toast.makeText(this, "Nhấn giữ màn hình chính → Widget → chọn 'ColorOS 17 · Thanh Kính Slate 2×1'", Toast.LENGTH_LONG).show()
            }
        }

        findViewById<Button>(R.id.btn_import_keyboard_json).setOnClickListener {
            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
        findViewById<Button>(R.id.btn_export_studio_json).setOnClickListener {
            exportJsonLauncher.launch("coloros17_icon_studio_backup.json")
        }
        findViewById<Button>(R.id.btn_import_studio_json).setOnClickListener {
            importJsonLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
        }
    }

    private fun refreshProfilesList() {
        val container = findViewById<LinearLayout>(R.id.profiles_list_container)
        container.removeAllViews()
        val dark = prefs.isUiDarkEffective()
        val d = resources.displayMetrics.density
        val primaryText = if (dark) Color.parseColor("#F1F6FF") else Color.parseColor("#142136")
        val secondaryText = if (dark) Color.parseColor("#9CB0D1") else Color.parseColor("#4F627D")

        prefs.getProfiles().forEach { prof ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding((12 * d).toInt(), (10 * d).toInt(), (12 * d).toInt(), (10 * d).toInt())
                setBackgroundResource(if (dark) R.drawable.glass_pill_dark else R.drawable.glass_pill_light)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * d).toInt() }
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val tvName = TextView(this).apply {
                text = prof.name
                textSize = 14f
                setTextColor(primaryText)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            val presetLabel = PresetCatalog.findById(prof.presetId).name
            val tvDesc = TextView(this).apply {
                text = "$presetLabel · Mờ ${prof.panelOpacityPct}% · Viền ${prof.borderGlowPct}% · Prism ${prof.prismaticStrengthPct}%"
                textSize = 11.5f
                setTextColor(secondaryText)
            }
            infoCol.addView(tvName)
            infoCol.addView(tvDesc)

            val btnApply = Button(this).apply {
                text = "Áp dụng"
                textSize = 12f
                isAllCaps = false
                setTextColor(Color.WHITE)
                setBackgroundResource(R.drawable.glass_accent_btn)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    (36 * d).toInt()
                )
                setOnClickListener {
                    prefs.applyProfile(prof)
                    syncStudioSlidersFromPrefs()
                    renderActiveStudioPreview()
                    appAdapter.invalidateRenderedIcons()
                    refreshAllWidgets()
                    refreshChipHighlights()
                    Toast.makeText(this@MainActivity, "Đã chuyển sang hồ sơ '${prof.name}' & đồng bộ toàn bộ Widget!", Toast.LENGTH_SHORT).show()
                }
            }
            row.addView(infoCol)
            row.addView(btnApply)
            container.addView(row)
        }
    }

    private fun refreshFolderPreview() {
        renderGlassFolderBitmap { bmp ->
            findViewById<ImageView>(R.id.iv_folder_preview).setImageBitmap(bmp)
        }
    }

    private fun renderGlassFolderBitmap(onReady: (Bitmap) -> Unit) {
        val pkgs = prefs.getFolderPackages().ifEmpty { allApps.take(4).map { it.packageName } }
        val cfg = prefs.buildRenderConfig()
        bgExecutor.execute {
            val minis = pkgs.mapNotNull { pkg ->
                val dr = InstalledAppsRepository.loadAppDrawable(this, pkg) ?: return@mapNotNull null
                val norm = UniversalIconNormalizer.extractAndNormalize(dr, false)
                LiquidIconRenderer.renderIcon(norm, cfg, 160, -1)
            }
            val folderBmp = LiquidIconRenderer.renderGlassFolder(minis, cfg, prefs.exportResolutionPx)
            mainHandler.post { onReady(folderBmp) }
        }
    }

    // =====================================================================
    // TAB 4: SMART SYNC, ICON PACK EXPORT & NO-UNINSTALL AUTO-UPDATER
    // =====================================================================
    private fun setupTab4SyncAndUpdater() {
        val swDayNight = findViewById<Switch>(R.id.sw_auto_day_night).apply {
            isChecked = prefs.autoDayNightSync
            setOnCheckedChangeListener { _, checked ->
                prefs.autoDayNightSync = checked
                refreshAllWidgets()
            }
        }
        findViewById<Switch>(R.id.sw_wallpaper_caustics).apply {
            isChecked = prefs.wallpaperCausticsEnabled
            setOnCheckedChangeListener { _, checked ->
                prefs.wallpaperCausticsEnabled = checked
                renderActiveStudioPreview()
                refreshAllWidgets()
            }
        }
        findViewById<Switch>(R.id.sw_power_saver_acrylic).apply {
            isChecked = prefs.powerSaverAcrylicEnabled
            setOnCheckedChangeListener { _, checked ->
                prefs.powerSaverAcrylicEnabled = checked
                renderActiveStudioPreview()
                refreshAllWidgets()
            }
        }
        findViewById<Switch>(R.id.sw_auto_detect_new_apps).apply {
            isChecked = prefs.autoDetectNewApps
            setOnCheckedChangeListener { _, checked -> prefs.autoDetectNewApps = checked }
        }
        findViewById<Switch>(R.id.sw_widget_notif_dots).apply {
            isChecked = prefs.widgetNotificationDots
            setOnCheckedChangeListener { _, checked ->
                prefs.widgetNotificationDots = checked
                refreshAllWidgets()
            }
        }
        swDayNight.jumpDrawablesToCurrentState()

        findViewById<Button>(R.id.btn_open_notif_listener).setOnClickListener {
            GlassNotificationListener.openSettings(this)
        }

        findViewById<Button>(R.id.btn_res_512).setOnClickListener {
            prefs.exportResolutionPx = 512
            refreshResolutionButtons()
        }
        findViewById<Button>(R.id.btn_res_1024).setOnClickListener {
            prefs.exportResolutionPx = 1024
            refreshResolutionButtons()
        }
        refreshResolutionButtons()

        findViewById<Button>(R.id.btn_sync_export_all_zip).setOnClickListener {
            pendingZipApps = allApps
            exportZipLauncher.launch("ColorOS17_FullIconPack_${prefs.activePresetId}.zip")
        }

        findViewById<Button>(R.id.btn_refresh_all_widgets).setOnClickListener {
            refreshAllWidgets()
            Toast.makeText(this, "Đã đồng bộ lại toàn bộ Widget Kính 1×1 & Thư mục 2×2!", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btn_copy_component_info).setOnClickListener {
            val report = allApps.joinToString("\n") { "${it.label} -> ${it.componentKey}" }
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("ColorOS17 ComponentInfo", report))
            Toast.makeText(this, "Đã copy mã ComponentInfo của ${allApps.size} ứng dụng vào Clipboard!", Toast.LENGTH_LONG).show()
        }

        // Seamless No-Uninstall Auto-Updater
        val etRepo = findViewById<EditText>(R.id.et_github_repo).apply {
            setText(prefs.githubUpdateRepo)
        }
        val pbUpdate = findViewById<ProgressBar>(R.id.pb_update_download)
        val tvUpdateStatus = findViewById<TextView>(R.id.tv_update_status)

        findViewById<Button>(R.id.btn_check_github_update).setOnClickListener {
            val repo = etRepo.text.toString().trim()
            prefs.githubUpdateRepo = repo
            tvUpdateStatus.text = "Đang kiểm tra bản phát hành mới nhất trên GitHub..."
            InAppUpdateManager.checkLatestRelease(this, repo) { info, err ->
                if (err != null) {
                    tvUpdateStatus.text = err
                    return@checkLatestRelease
                }
                if (info == null) return@checkLatestRelease
                if (info.isNewer) {
                    tvUpdateStatus.text = "Có bản mới ${info.tagName} (${info.apkName})! Đang tải cài đè..."
                    pbUpdate.visibility = View.VISIBLE
                    pbUpdate.progress = 0
                    InAppUpdateManager.downloadAndInstallInPlace(
                        context = this,
                        downloadUrl = info.apkDownloadUrl,
                        onProgress = { pct ->
                            pbUpdate.progress = pct
                            tvUpdateStatus.text = "Đang tải ${info.tagName}: $pct%"
                        },
                        onError = { dlErr ->
                            pbUpdate.visibility = View.GONE
                            tvUpdateStatus.text = dlErr
                        }
                    )
                } else {
                    tvUpdateStatus.text = "Bạn đang dùng bản mới nhất (${info.tagName})."
                }
            }
        }

        findViewById<Button>(R.id.btn_install_local_apk).setOnClickListener {
            installLocalApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
        }
    }

    private fun refreshSyncStatusBadges() {
        val (verName, verCode) = InAppUpdateManager.getCurrentVersionInfo(this)
        findViewById<TextView>(R.id.tv_header_version).text = "v$verName"
        findViewById<TextView>(R.id.tv_updater_version_info).text =
            "Phiên bản hiện tại: v$verName (build $verCode) · Khóa ký cố định — cài đè giữ nguyên preset & widget"

        val notifOn = GlassNotificationListener.isEnabled(this)
        val powerSave = prefs.isPowerSaveModeActive()
        findViewById<TextView>(R.id.tv_sync_live_status).text = buildString {
            append(if (notifOn) "✦ Chấm thông báo Kính: Đang bật" else "○ Chấm thông báo Kính: Chưa cấp quyền")
            append(" · ")
            append(if (powerSave) "Tiết kiệm pin (Acrylic Fallback đang bảo vệ độ nét)" else "Đồ họa Kính đầy đủ")
        }
    }

    // =====================================================================
    // BATCH GALLERY EXPORT, ICON PACK ZIP & JSON THEME BRIDGE
    // =====================================================================
    private fun batchExportToGallery(targets: List<InstalledAppItem>) {
        if (targets.isEmpty()) return
        Toast.makeText(this, "Đang xuất ${targets.size} icon kính vào Thư viện...", Toast.LENGTH_SHORT).show()
        bgExecutor.execute {
            var okCount = 0
            val size = prefs.exportResolutionPx
            for (app in targets) {
                val dr = InstalledAppsRepository.loadAppDrawable(this, app.packageName) ?: continue
                val ov = prefs.getPerAppOverride(app.packageName)
                val cfg = prefs.buildRenderConfig(ov, showCloneBadge = app.isClonedOrWork)
                val bmp = when {
                    app.isCalendarApp -> LiquidIconRenderer.renderDynamicCalendarIcon(cfg, size)
                    app.isClockApp -> LiquidIconRenderer.renderDynamicClockIcon(cfg, size)
                    else -> {
                        val norm = UniversalIconNormalizer.extractAndNormalize(dr, app.isGame)
                        LiquidIconRenderer.renderIcon(norm, cfg, size, app.androidCategory)
                    }
                }
                if (IconExportManager.savePngToGallery(this, bmp, app.label) != null) okCount++
            }
            mainHandler.post {
                appAdapter.clearSelection()
                Toast.makeText(this, "Đã xuất xong $okCount icon vào Pictures/ColorOS17Icons/!", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun runExportIconPackZip(targetUri: Uri) {
        val targets = pendingZipApps.ifEmpty { allApps }
        Toast.makeText(this, "Đang đóng gói ${targets.size} icon + appfilter.xml...", Toast.LENGTH_SHORT).show()
        bgExecutor.execute {
            val count = try {
                IconExportManager.exportIconPackZip(this, targetUri, targets, prefs) { _, _ -> }
            } catch (_: Throwable) {
                0
            }
            mainHandler.post {
                appAdapter.clearSelection()
                Toast.makeText(this, "Đã xuất gói Icon Pack .ZIP gồm $count ứng dụng!", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun exportJsonToUri(uri: Uri) {
        try {
            val json = ThemeBridgeBackupManager.exportStudioJson(prefs)
            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray(Charsets.UTF_8)) }
            Toast.makeText(this, "Đã sao lưu cấu hình Icon Studio thành công!", Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) {
            Toast.makeText(this, "Lỗi xuất file JSON.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun importJsonFromUri(uri: Uri) {
        try {
            val raw = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            val parsed = ThemeBridgeBackupManager.parseAnyThemeJson(raw)
            if (parsed != null) {
                ThemeBridgeBackupManager.applyImportedState(prefs, parsed)
                syncStudioSlidersFromPrefs()
                applyStudioTheme()
                renderActiveStudioPreview()
                appAdapter.invalidateRenderedIcons()
                refreshAllWidgets()
                val msg = if (parsed.sourceType == "COLOROS17_KEYBOARD") {
                    "Đã đồng bộ tông kính & màu nhấn từ Bàn phím ColorOS 17!"
                } else {
                    "Đã khôi phục cấu hình ColorOS 17 Icon Studio!"
                }
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "File JSON không đúng định dạng ColorOS 17.", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Throwable) {
            Toast.makeText(this, "Không đọc được file JSON.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refreshAllWidgets() {
        GlassIconWidgetProvider.requestRefreshAll(this)
        GlassFolderWidgetProvider.requestRefreshAll(this)
    }

    // =====================================================================
    // MODERN LIQUID GLASS APP THEMING (AUTO LIGHT / DARK)
    // =====================================================================
    private fun applyStudioTheme() {
        val dark = prefs.isUiDarkEffective()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }

        findViewById<LinearLayout>(R.id.main_root).setBackgroundColor(
            if (dark) Color.parseColor("#0B101C") else Color.parseColor("#E6EEF9")
        )
        findViewById<LinearLayout>(R.id.top_header_bar).setBackgroundColor(
            if (dark) Color.parseColor("#101726") else Color.parseColor("#EEF4FC")
        )
        findViewById<LinearLayout>(R.id.bottom_dock_bar).setBackgroundResource(
            if (dark) R.drawable.glass_dock_dark else R.drawable.glass_dock_light
        )

        val cardBg = if (dark) R.drawable.glass_card_dark else R.drawable.glass_card_light
        listOf(
            R.id.card_apps_search, R.id.batch_action_bar,
            R.id.card_studio_presets, R.id.card_studio_sliders, R.id.card_studio_custom_glyph,
            R.id.card_profiles, R.id.card_folder_maker, R.id.card_slate_widget_2x1, R.id.card_keyboard_bridge,
            R.id.card_smart_sync, R.id.card_export_pack, R.id.card_updater, R.id.card_coloros_guide
        ).forEach { findViewById<View>(it).setBackgroundResource(cardBg) }

        val primaryText = if (dark) Color.parseColor("#F3F7FF") else Color.parseColor("#132033")
        val secondaryText = if (dark) Color.parseColor("#9CB0D2") else Color.parseColor("#4F627D")
        val pillBg = if (dark) R.drawable.glass_pill_dark else R.drawable.glass_pill_light

        listOf(
            R.id.tv_header_title, R.id.tv_studio_preset_title, R.id.tv_studio_sliders_title,
            R.id.tv_studio_custom_title, R.id.tv_opacity_val, R.id.tv_blur_val, R.id.tv_border_glow_val,
            R.id.tv_prism_val, R.id.tv_glyph_scale_val, R.id.tv_light_angle_val, R.id.tv_shadow_depth_val,
            R.id.tv_profiles_title, R.id.tv_folder_title, R.id.tv_slate_widget_title, R.id.tv_bridge_title,
            R.id.tv_sync_title, R.id.tv_export_title, R.id.tv_updater_title, R.id.tv_guide_title,
            R.id.tv_batch_count
        ).forEach { findViewById<TextView>(it).setTextColor(primaryText) }

        listOf(
            R.id.tv_header_version, R.id.tv_apps_subtitle, R.id.tv_folder_desc, R.id.tv_slate_widget_desc, R.id.tv_bridge_desc,
            R.id.tv_sync_live_status, R.id.tv_updater_version_info, R.id.tv_update_status, R.id.tv_guide_body
        ).forEach { findViewById<TextView>(it).setTextColor(secondaryText) }

        listOf(
            R.id.sw_auto_day_night, R.id.sw_wallpaper_caustics, R.id.sw_power_saver_acrylic,
            R.id.sw_auto_detect_new_apps, R.id.sw_widget_notif_dots
        ).forEach { findViewById<Switch>(it).setTextColor(primaryText) }

        listOf(
            R.id.et_search_apps, R.id.et_studio_custom_label, R.id.et_studio_emoji_text, R.id.et_github_repo
        ).forEach { etId ->
            findViewById<EditText>(etId).apply {
                setBackgroundResource(pillBg)
                setTextColor(primaryText)
                setHintTextColor(secondaryText)
            }
        }

        listOf(
            R.id.btn_batch_select_toggle, R.id.btn_batch_export_zip, R.id.btn_batch_make_folder,
            R.id.btn_batch_clear, R.id.btn_cycle_backdrop, R.id.btn_pick_custom_png,
            R.id.btn_apply_emoji_text, R.id.btn_save_per_app_override,
            R.id.btn_action_pin_shortcut, R.id.btn_action_pin_widget,
            R.id.btn_export_folder_png, R.id.btn_pin_folder_widget, R.id.btn_pick_slate_widget_app,
            R.id.btn_export_studio_json, R.id.btn_import_studio_json,
            R.id.btn_open_notif_listener, R.id.btn_refresh_all_widgets, R.id.btn_copy_component_info, R.id.btn_install_local_apk
        ).forEach { btnId ->
            findViewById<Button>(btnId).apply {
                setBackgroundResource(pillBg)
                setTextColor(primaryText)
            }
        }

        findViewById<TextView>(R.id.btn_header_theme_toggle).apply {
            setBackgroundResource(pillBg)
            setTextColor(primaryText)
            text = when (prefs.appUiThemeMode) {
                1 -> "☀ Sáng"
                2 -> "☾ Tối"
                else -> "◐ Tự động"
            }
        }

        appAdapter.setUiDark(dark)
        refreshStudioModeButtons()
        refreshResolutionButtons()
        refreshChipHighlights()
        updateDockTabStyles()
    }

    private fun refreshStudioModeButtons() {
        val dark = prefs.isUiDarkEffective()
        val primaryText = if (dark) Color.parseColor("#F3F7FF") else Color.parseColor("#132033")
        val pillBg = if (dark) R.drawable.glass_pill_dark else R.drawable.glass_pill_light
        val isSingle = previewCanvas.previewMode == IconPreviewCanvasView.PreviewMode.SINGLE_MACRO

        findViewById<Button>(R.id.btn_mode_single).apply {
            setBackgroundResource(if (isSingle) R.drawable.glass_accent_btn else pillBg)
            setTextColor(if (isSingle) Color.WHITE else primaryText)
        }
        findViewById<Button>(R.id.btn_mode_homescreen).apply {
            setBackgroundResource(if (!isSingle) R.drawable.glass_accent_btn else pillBg)
            setTextColor(if (!isSingle) Color.WHITE else primaryText)
        }
    }

    private fun refreshResolutionButtons() {
        val dark = prefs.isUiDarkEffective()
        val primaryText = if (dark) Color.parseColor("#F3F7FF") else Color.parseColor("#132033")
        val pillBg = if (dark) R.drawable.glass_pill_dark else R.drawable.glass_pill_light
        val is1024 = prefs.exportResolutionPx >= 1024

        findViewById<Button>(R.id.btn_res_512).apply {
            setBackgroundResource(if (!is1024) R.drawable.glass_accent_btn else pillBg)
            setTextColor(if (!is1024) Color.WHITE else primaryText)
        }
        findViewById<Button>(R.id.btn_res_1024).apply {
            setBackgroundResource(if (is1024) R.drawable.glass_accent_btn else pillBg)
            setTextColor(if (is1024) Color.WHITE else primaryText)
        }
    }

    private fun refreshChipHighlights() {
        val dark = prefs.isUiDarkEffective()
        val pillBg = if (dark) R.drawable.glass_pill_dark else R.drawable.glass_pill_light
        val primaryText = if (dark) Color.parseColor("#F3F7FF") else Color.parseColor("#132033")
        val d = resources.displayMetrics.density

        AppFilterGroup.entries.forEachIndexed { idx, group ->
            val chip = filterChipViews.getOrNull(idx) ?: return@forEachIndexed
            val active = group == activeFilter
            chip.setBackgroundResource(if (active) R.drawable.glass_accent_btn else pillBg)
            chip.setTextColor(if (active) Color.WHITE else primaryText)
        }

        PresetCatalog.presets.forEachIndexed { idx, preset ->
            val chip = presetChipViews.getOrNull(idx) ?: return@forEachIndexed
            val active = preset.id == prefs.activePresetId
            chip.setBackgroundResource(if (active) R.drawable.glass_accent_btn else pillBg)
            chip.setTextColor(if (active) Color.WHITE else primaryText)
        }

        IconShapeMode.entries.forEachIndexed { idx, mode ->
            val chip = shapeChipViews.getOrNull(idx) ?: return@forEachIndexed
            val active = mode == prefs.shapeMode
            chip.setBackgroundResource(if (active) R.drawable.glass_accent_btn else pillBg)
            chip.setTextColor(if (active) Color.WHITE else primaryText)
        }

        GlyphStyle.entries.forEachIndexed { idx, style ->
            val chip = glyphChipViews.getOrNull(idx) ?: return@forEachIndexed
            val active = style == prefs.glyphStyle
            chip.setBackgroundResource(if (active) R.drawable.glass_accent_btn else pillBg)
            chip.setTextColor(if (active) Color.WHITE else primaryText)
        }

        GlobalCategoryPalette.unifiedAccentSwatches.forEachIndexed { idx, swatch ->
            val chip = accentChipViews.getOrNull(idx) ?: return@forEachIndexed
            val selected = prefs.useCustomAccent && prefs.customAccentHex.equals(swatch.startHex, ignoreCase = true)
            val c1 = GlassMath.parseHexColorOrNull(swatch.startHex) ?: Color.parseColor("#2F80ED")
            val c2 = GlassMath.parseHexColorOrNull(swatch.endHex) ?: Color.parseColor("#1D5FC4")
            chip.text = if (selected) "✓ ${swatch.name}" else swatch.name
            chip.setTextColor(if (GlassMath.isLightColor(c1)) Color.parseColor("#111928") else Color.WHITE)
            chip.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(c1, c2)).apply {
                cornerRadius = 14f * d
                val sw = if (selected) (2.2f * d).toInt().coerceAtLeast(2) else (1f * d).toInt().coerceAtLeast(1)
                setStroke(sw, if (selected) Color.WHITE else Color.argb(110, 255, 255, 255))
            }
        }
    }

    private fun updateDockTabStyles() {
        val dark = prefs.isUiDarkEffective()
        val inactiveText = if (dark) Color.parseColor("#A4B6D6") else Color.parseColor("#4D607D")
        val ids = listOf(R.id.tab_btn_apps, R.id.tab_btn_studio, R.id.tab_btn_profiles, R.id.tab_btn_sync)
        ids.forEachIndexed { idx, id ->
            val tv = findViewById<TextView>(id)
            val active = idx == activeTabIndex
            tv.setBackgroundResource(if (active) R.drawable.glass_accent_btn else android.R.color.transparent)
            tv.setTextColor(if (active) Color.WHITE else inactiveText)
        }
    }

    companion object {
        const val EXTRA_OPEN_PACKAGE = "extra_open_package"
    }
}
