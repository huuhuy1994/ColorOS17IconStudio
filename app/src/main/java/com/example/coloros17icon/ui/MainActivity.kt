package com.example.coloros17icon.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.coloros17icon.IconStudioApp
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apply.GlassIconWidgetProvider
import com.example.coloros17icon.core.apply.IconExportManager
import com.example.coloros17icon.core.apply.WidgetUpdates
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apps.NewAppWatcher
import com.example.coloros17icon.core.apps.UniversalIconNormalizer
import com.example.coloros17icon.core.pack.PersonalPackBuilder
import com.example.coloros17icon.core.pack.PackInstallReceiver
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.core.storage.ThemeBridgeBackupManager
import com.example.coloros17icon.core.update.InAppUpdateManager
import com.example.coloros17icon.databinding.ActivityMainBinding
import com.example.coloros17icon.ui.page.AppsPage
import com.example.coloros17icon.ui.page.MorePage
import com.example.coloros17icon.ui.page.PackPage
import com.example.coloros17icon.ui.page.Page
import com.example.coloros17icon.ui.page.StudioPage
import com.example.coloros17icon.ui.preview.IconPreviewCanvasView
import com.example.coloros17icon.ui.widget.LiquidDockView
import com.example.coloros17icon.core.update.AutoUpdate
import com.example.coloros17icon.ui.widget.LiquidStyle
import com.example.coloros17icon.ui.widget.Squish
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    lateinit var prefs: IconStudioPrefs
        private set
    private lateinit var b: ActivityMainBinding
    private lateinit var pack: PackPage
    private lateinit var appsPage: AppsPage
    private lateinit var studio: StudioPage
    private lateinit var more: MorePage
    private val pages: List<Page> by lazy { listOf(pack, appsPage, studio, more) }
    private var tab = 0
    private var keyboard = false
    private var pendingOpen: String? = null
    private var zipTargets: List<InstalledAppItem> = emptyList()
    private var afterStorage: (() -> Unit)? = null
    private var afterNotif: ((Boolean) -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val previewer = Executors.newSingleThreadExecutor()

    // ------------------------------------------------------------------ việc chạy nền

    class Work<T>(private val pool: ExecutorService, private val main: Handler, private val alive: () -> Boolean, private val block: () -> T?) {
        /** Chạy và trả kết quả về luồng chính nếu màn hình còn mở; lỗi được coi như không có kết quả. */
        fun then(done: (T?) -> Unit) {
            if (pool.isShutdown) return
            pool.execute {
                val r = runCatching(block).getOrNull()
                main.post { if (alive()) done(r) }
            }
        }
    }

    fun <T> io(block: () -> T?): Work<T> = Work(worker, main, { !isDestroyed }, block)
    fun <T> preview(block: () -> T?): Work<T> = Work(previewer, main, { !isDestroyed }, block)
    fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    // ------------------------------------------------------------------ hộp thoại hệ thống

    private val imagePicker = registerForActivityResult(ActivityResultContracts.GetContent()) { it?.let(studio::useImage) }
    private val zipCreator = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { it?.let(::writeZip) }
    private val backupCreator = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(::writeBackup) }
    private val backupPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(::readBackup) }
    private val apkPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) InAppUpdateManager.installLocalApkUri(this, uri) { more.status(it) }
    }
    private val storagePermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) afterStorage?.invoke() else toast("Cần quyền bộ nhớ để lưu ảnh")
        afterStorage = null
    }
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> afterNotif?.invoke(ok); afterNotif = null }

    fun pickImage() = imagePicker.launch("image/*")
    fun pickApk() = apkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
    fun backup() = backupCreator.launch("icon-studio-sao-luu.json")
    fun restore() = backupPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))

    fun askNotifications(done: (Boolean) -> Unit) {
        if (Build.VERSION.SDK_INT < 33) { done(true); return }
        afterNotif = done
        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** Android 8 và 9 phải xin quyền ghi trước khi lưu ảnh; bản mới hơn không cần. */
    fun withStorage(action: () -> Unit) {
        val ok = Build.VERSION.SDK_INT >= 29 ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        if (ok) { action(); return }
        afterStorage = action
        storagePermission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
    }

    // ------------------------------------------------------------------ vòng đời

    private val onApps: (List<InstalledAppItem>) -> Unit = {
        pages.forEach { p -> p.onAppsChanged() }
        pendingOpen?.let { want ->
            it.firstOrNull { a -> a.packageName == want || a.key == want }?.let { a -> pendingOpen = null; openInStudio(a) }
        }
        pages[tab].refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        prefs = IconStudioPrefs(this)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.root.postDelayed({ askAutoUpdate() }, 1600L)
        pack = PackPage(this, b.content)
        appsPage = AppsPage(this, b.content)
        studio = StudioPage(this, b.content)
        more = MorePage(this, b.content)
        pages.forEach { b.content.addView(it.root) }

        setupDock()
        Squish.attach(b.dockApply, 0.9f)
        b.dockApply.setOnClickListener { Sheets.apply(this) }
        setupBatchBar()
        setupInsets()

        pendingOpen = savedInstanceState?.getString(STATE_APP) ?: intent?.getStringExtra(EXTRA_OPEN_PACKAGE)
        openTab(savedInstanceState?.getInt(STATE_TAB) ?: intent?.getIntExtra(EXTRA_OPEN_TAB, 0) ?: 0)
        if (savedInstanceState != null && tab != 2) pendingOpen = null

        onBackPressedDispatcher.addCallback(this) {
            when {
                pages[tab].onBack() -> Unit
                tab != 0 -> openTab(0)
                else -> { isEnabled = false; onBackPressedDispatcher.onBackPressed(); isEnabled = true }
            }
        }
        PackInstallReceiver.listener = { status, message -> main.post { onPackInstalled(status, message) } }
        AppsStore.observe(onApps)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra(EXTRA_OPEN_TAB)) openTab(intent.getIntExtra(EXTRA_OPEN_TAB, 0))
        intent.getStringExtra(EXTRA_OPEN_PACKAGE)?.let { pkg ->
            pendingOpen = pkg
            AppsStore.apps.firstOrNull { it.packageName == pkg }?.let { pendingOpen = null; openInStudio(it) }
        }
    }

    override fun onStart() {
        super.onStart()
        AppsStore.refresh(this)
        io { NewAppWatcher.scan(applicationContext) }.then { }
    }

    /** Màu của dock, dùng chung cho các thanh chọn nằm trong trang. */
    fun dockStyle(): LiquidStyle = LiquidStyle.of(
        resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK == android.content.res.Configuration.UI_MODE_NIGHT_YES,
        getColor(R.color.accent), getColor(R.color.text_primary), getColor(R.color.accent_top))

    private fun askAutoUpdate() {
        if (isFinishing || isDestroyed || !AutoUpdate.shouldAsk(this)) return
        AutoUpdate.markAsked(this)
        com.google.android.material.dialog.MaterialAlertDialogBuilder(this).setTitle("Để Icon Studio tự lên bản mới")
            .setMessage("Bật “Cho phép cài ứng dụng từ nguồn này” một lần. Từ đó ứng dụng tự tải và tự cài khi bạn không dùng, gói icon và cấu hình giữ nguyên.")
            .setPositiveButton("Mở cài đặt") { _, _ -> AutoUpdate.openPermission(this) }.setNegativeButton("Để sau", null).show()
    }

    override fun onResume() {
        super.onResume()
        // Vừa quay lại từ trang cấp quyền hoặc màn cài đặt gói.
        pages[tab].refresh()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_TAB, tab)
        outState.putString(STATE_APP, studio.currentKey)
    }

    override fun onDestroy() {
        AppsStore.remove(onApps)
        PackInstallReceiver.listener = null
        pages.forEach { it.release() }
        worker.shutdown()
        previewer.shutdownNow()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ điều hướng

    private fun setupInsets() {
        val d = resources.displayMetrics.density
        val clearance = resources.getDimensionPixelSize(R.dimen.dock_clearance)
        ViewCompat.setOnApplyWindowInsetsListener(b.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            val ime = insets.isVisible(WindowInsetsCompat.Type.ime())
            b.scaffold.topInset = bars.top
            pages.forEach { it.setInsets(bars.top, bars.bottom + clearance) }
            b.floating.setPadding(b.floating.paddingLeft, 0, b.floating.paddingRight, bars.bottom + (12 * d).toInt())
            b.floating.visibility = if (ime) View.GONE else View.VISIBLE
            if (keyboard && !ime) pages[tab].onKeyboardHidden()
            keyboard = ime
            insets
        }
    }

    private fun setupDock() {
        fun color(id: Int) = ContextCompat.getColor(this, id)
        val dark = resources.getBoolean(R.bool.dark)
        b.dock.setStyle(dockStyle())
        b.dock.source = b.scaffold
        b.dock.setTabs(listOf(
            R.drawable.ic_nav_pack to "Bộ icon", R.drawable.ic_nav_apps to "Ứng dụng",
            R.drawable.ic_nav_studio to "Studio", R.drawable.ic_nav_more to "Tiện ích"
        ).map { (icon, label) -> LiquidDockView.Tab(label, ContextCompat.getDrawable(this, icon)) }, tab)
        b.dock.onSelect = ::openTab
        b.dock.onReselect = { pages[it].scrollToTop() }
    }

    private fun openTab(index: Int) {
        val target = index.coerceIn(0, 3)
        if (tab == 1 && target != 1) appsPage.clearSelection()
        // Android 8 tự chuyển tiêu điểm sang ô nhập đầu tiên của trang mới và cuộn tới đó: giữ tiêu điểm ở khung ngoài.
        currentFocus?.let { f ->
            b.content.requestFocus()
            WindowCompat.getInsetsController(window, f).hide(WindowInsetsCompat.Type.ime())
        }
        tab = target
        pages.forEachIndexed { i, p -> p.root.visibility = if (i == target) View.VISIBLE else View.GONE }
        b.dock.select(target)
        pages[target].refresh()
        b.scaffold.invalidate()
    }

    fun openInStudio(app: InstalledAppItem) {
        studio.show(app)
        openTab(2)
        studio.scrollToTop()
    }

    fun cycleTheme() {
        prefs.appUiThemeMode = (prefs.appUiThemeMode + 1) % 3
        toast(when (prefs.appUiThemeMode) { 1 -> "Giao diện sáng"; 2 -> "Giao diện tối"; else -> "Theo hệ thống" })
        pack.showThemeIcon()
        IconStudioApp.applyNightMode(prefs.appUiThemeMode)
    }

    /** Gọi sau mọi thay đổi ảnh hưởng tới hình icon. */
    fun onStyleChanged() {
        appsPage.onStyleChanged()
        pages[tab].let { if (it !== appsPage) it.onStyleChanged() }
        WidgetUpdates.refreshAll(this)
    }

    /** 12 ứng dụng quen thuộc nhất của máy cho khung xem trước màn hình chính. */
    fun homeTiles(withOriginals: Boolean, done: (List<IconPreviewCanvasView.Tile>) -> Unit) {
        val apps = AppsStore.apps
        if (apps.isEmpty()) return
        preview {
            val rank = InstalledAppsRepository.byFavorite(apps)
            // Bốn ứng dụng đầu nằm ở thanh dưới.
            val picked = rank.take(12)
            (picked.drop(4) + picked.take(4)).mapNotNull { app ->
                val glass = AppIconPipeline.render(this, app, prefs, 192) ?: return@mapNotNull null
                val original = if (withOriginals) InstalledAppsRepository.loadDrawable(this, app)?.let { UniversalIconNormalizer.draw(it, 160) } else null
                IconPreviewCanvasView.Tile(app.label, original, glass)
            }
        }.then { if (it != null) done(it) }
    }

    // ------------------------------------------------------------------ chọn nhiều

    private fun setupBatchBar() {
        b.batchClose.setOnClickListener { appsPage.clearSelection() }
        b.batchAll.setOnClickListener { appsPage.selectAll() }
        b.batchGallery.setOnClickListener {
            val targets = appsPage.selectedApps
            withStorage {
                progress("Đang lưu ${targets.size} icon…")
                io { IconExportManager.saveAll(applicationContext, targets, prefs) { _, _ -> } }.then { n ->
                    appsPage.clearSelection()
                    toast("Đã lưu ${n ?: 0} icon vào Pictures/${IconExportManager.FOLDER}")
                }
            }
        }
        b.batchZip.setOnClickListener { exportZip(appsPage.selectedApps) }
        b.batchFolder.setOnClickListener {
            val picked = appsPage.selectedApps.take(4)
            prefs.folderApps = picked.map { it.key }
            WidgetUpdates.refreshAll(this)
            appsPage.clearSelection()
            toast("Đã đặt ${picked.size} ứng dụng vào thư mục kính")
            openTab(3)
        }
        listOf(b.batchGallery, b.batchZip, b.batchFolder).forEach { Squish.attach(it) }
    }

    fun showBatchBar(count: Int) {
        val show = count > 0
        b.batchCount.text = "Đã chọn $count"
        if (show != (b.batchBar.visibility == View.VISIBLE)) {
            b.batchBar.visibility = if (show) View.VISIBLE else View.GONE
            b.scaffold.invalidate()
        }
    }

    private fun progress(text: String) { b.batchCount.text = text }

    // ------------------------------------------------------------------ xuất, sao lưu, widget

    fun exportZip(apps: List<InstalledAppItem>) {
        if (apps.isEmpty()) return
        zipTargets = apps
        zipCreator.launch("ColorOS17-icon.zip")
    }

    private fun writeZip(uri: Uri) {
        val targets = zipTargets.ifEmpty { AppsStore.apps }
        toast("Đang đóng gói ${targets.size} icon, chờ một chút")
        io { IconExportManager.exportZip(applicationContext, uri, targets, prefs) { _, _ -> } }.then { n ->
            appsPage.clearSelection()
            toast(if (n != null) "Đã xuất $n icon vào file ZIP" else "Không ghi được file ZIP")
        }
    }

    private fun writeBackup(uri: Uri) {
        val json = ThemeBridgeBackupManager.exportStudioJson(prefs)
        io { contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) }; true }.then { ok -> toast(if (ok == true) "Đã sao lưu cấu hình" else "Không ghi được file") }
    }

    private fun readBackup(uri: Uri) {
        io { contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }.let(ThemeBridgeBackupManager::parseAnyThemeJson) }.then { state ->
            if (state == null) { toast("File này không phải bản sao lưu của Icon Studio hay ColorOS17 Keyboard"); return@then }
            ThemeBridgeBackupManager.applyImportedState(prefs, state)
            AppIconPipeline.clear()
            WidgetUpdates.refreshAll(this)
            toast(if (state.sourceType == ThemeBridgeBackupManager.SourceType.COLOROS17_KEYBOARD) "Đã lấy tông kính từ ColorOS17 Keyboard" else "Đã khôi phục cấu hình")
            // Đổi sáng/tối thì hệ thống tự dựng lại màn hình; nếu không đổi thì dựng lại để nạp mọi giá trị mới.
            val night = resources.configuration.uiMode
            IconStudioApp.applyNightMode(prefs.appUiThemeMode)
            main.post { if (!isDestroyed && !isFinishing && resources.configuration.uiMode == night) recreate() }
        }
    }

    fun pinIconWidget(app: InstalledAppItem) {
        if (!GlassIconWidgetProvider.pin(this, app)) toast("Nhấn giữ màn hình chính, chọn Widget rồi tìm “Icon Studio”")
    }

    fun pinWidget(provider: Class<*>) {
        val mgr = AppWidgetManager.getInstance(this)
        val ok = mgr.isRequestPinAppWidgetSupported && runCatching { mgr.requestPinAppWidget(ComponentName(this, provider), null, null) }.getOrDefault(false)
        if (!ok) toast("Nhấn giữ màn hình chính, chọn Widget rồi tìm “Icon Studio”")
    }

    // ------------------------------------------------------------------ gói icon cá nhân

    fun buildPersonalPack() {
        val apps = AppsStore.apps
        if (apps.isEmpty()) { toast("Đang đọc danh sách ứng dụng, thử lại sau giây lát"); return }
        if (!InAppUpdateManager.canRequestPackageInstalls(this)) {
            MaterialAlertDialogBuilder(this).setTitle("Cho phép cài gói icon")
                .setMessage("Gói icon là một APK nhỏ tạo ngay trên máy. Bật quyền cài ứng dụng cho Icon Studio rồi quay lại bấm nút này lần nữa.")
                .setPositiveButton("Mở cài đặt") { _, _ -> InAppUpdateManager.openInstallPermissionSettings(this) }
                .setNegativeButton("Để sau", null).show()
            return
        }
        pack.showProgress(0, apps.size, "Đang dựng icon…")
        worker.execute {
            val result = runCatching {
                PersonalPackBuilder.build(applicationContext, apps, prefs) { i, n ->
                    main.post { if (!isDestroyed) pack.showProgress(i, n, "Đang dựng icon $i trên $n") }
                }
            }
            main.post {
                if (isDestroyed) return@post
                result.onSuccess { r ->
                    pack.showProgress(1, 1, "Đã dựng ${r.iconCount} icon. Xác nhận cài đặt trên màn hình.")
                    if (!PersonalPackBuilder.signatureMatches(this)) askRemoveOldPack()
                    else runCatching { PersonalPackBuilder.install(this, r.apk) }.onFailure { onPackInstalled(PackageInstaller.STATUS_FAILURE, it.message.orEmpty()) }
                }.onFailure {
                    android.util.Log.e("IconStudio", "Không tạo được gói cá nhân", it)
                    onPackInstalled(PackageInstaller.STATUS_FAILURE, it.message.orEmpty())
                }
            }
        }
    }

    private fun askRemoveOldPack() {
        pack.showProgress(0, 0, null)
        MaterialAlertDialogBuilder(this).setTitle("Gỡ gói icon cũ")
            .setMessage("Gói đang cài được tạo từ lần cài Icon Studio trước nên không cập nhật đè được. Gỡ gói cũ rồi tạo lại.")
            .setPositiveButton("Gỡ gói cũ") { _, _ ->
                startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${PersonalPackBuilder.PACKAGE}")))
            }.setNegativeButton("Hủy", null).show()
    }

    private fun onPackInstalled(status: Int, message: String) {
        pack.showProgress(0, 0, null)
        pack.refresh()
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> Sheets.apply(this)
            PackageInstaller.STATUS_FAILURE_ABORTED -> toast("Chưa cài gói icon")
            else -> MaterialAlertDialogBuilder(this).setTitle("Không cài được gói icon")
                .setMessage(message.ifBlank { "Máy từ chối cài đặt. Thử lại hoặc gỡ gói cũ trước." })
                .setPositiveButton("Đóng", null).show()
        }
    }

    companion object {
        const val EXTRA_OPEN_PACKAGE = "extra_open_package"
        const val EXTRA_OPEN_TAB = "extra_open_tab"
        private const val STATE_TAB = "tab"
        private const val STATE_APP = "app"
    }
}
