package com.example.coloros17icon.ui.page

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.GridLayoutManager
import com.example.coloros17icon.R
import com.example.coloros17icon.ui.widget.GridGlass
import com.example.coloros17icon.core.apply.IconExportManager
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.pack.IconCatalog
import com.example.coloros17icon.core.pack.PersonalPackBuilder
import com.example.coloros17icon.core.storage.IconSource
import com.example.coloros17icon.core.storage.PerAppOverride
import com.example.coloros17icon.databinding.HeaderPackBinding
import com.example.coloros17icon.databinding.PageListBinding
import com.example.coloros17icon.ui.AppsStore
import com.example.coloros17icon.ui.MainActivity
import com.example.coloros17icon.ui.Sheets
import com.example.coloros17icon.ui.adapter.AppGridAdapter
import com.example.coloros17icon.ui.adapter.GridItem
import com.example.coloros17icon.ui.preview.IconPreviewCanvasView
import com.example.coloros17icon.ui.widget.Chips
import com.example.coloros17icon.ui.widget.Squish

/** Trang đầu: xem trước màn hình chính, tạo gói cho cả máy, duyệt icon vẽ sẵn. */
class PackPage(private val host: MainActivity, parent: ViewGroup) : Page {

    private val list = PageListBinding.inflate(LayoutInflater.from(host), parent, false).root
    private val head = HeaderPackBinding.inflate(LayoutInflater.from(host), parent, false)
    private val catalog = IconCatalog.get(host)
    private var category: String? = null
    private var onDevice: Set<String> = emptySet()
    private val adapter = AppGridAdapter(head.root, onClick = { open(it.key) })
    override val root: View get() = list

    init {
        list.layoutManager = GridLayoutManager(host, 4).apply {
            spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
                override fun getSpanSize(position: Int) = adapter.spanOf(position, 4)
            }
        }
        list.adapter = adapter
        list.addItemDecoration(GridGlass(4, 1))
        head.hero.mode = IconPreviewCanvasView.Mode.HOME
        head.search.addTextChangedListener { filter() }
        head.search.setOnFocusChangeListener { _, focused -> if (focused) showOverview(false) else if (head.search.text.isEmpty()) showOverview(true) }
        Chips<String?>(head.chips) { category = it; filter() }.setup(listOf(null, ON_DEVICE) + catalog.categories, null) { it ?: "Tất cả" }
        Squish.attach(head.btnPersonal, 0.97f)
        head.btnPersonal.setOnClickListener { host.buildPersonalPack() }
        head.themeToggle.setOnClickListener { host.cycleTheme() }
        showThemeIcon()
        filter()
    }

    fun showThemeIcon() = head.themeToggle.setImageResource(
        when (host.prefs.appUiThemeMode) { 1 -> R.drawable.ic_sun; 2 -> R.drawable.ic_moon; else -> R.drawable.ic_theme_auto })

    /** Đang tìm thì phần xem trước nhường chỗ: ô tìm lên đầu trang, kết quả nằm ngay dưới và không bị bàn phím che. */
    private fun showOverview(show: Boolean) {
        head.overview.visibility = if (show) View.VISIBLE else View.GONE
        if (!show) list.scrollToPosition(0)
    }

    private fun filter() {
        val q = InstalledAppsRepository.fold(head.search.text?.toString().orEmpty().trim())
        adapter.submit(catalog.entries
            .filter { (category == null || it.category == category || (category == ON_DEVICE && it.key in onDevice)) && (q.isEmpty() || q in InstalledAppsRepository.fold(it.label) || q in it.key || it.packages.any { p -> q in p }) }
            .map { e -> GridItem(e.key, e.label) { IconCatalog.bitmap(host, e.drawableName) } })
    }

    override fun onAppsChanged() {
        val apps = AppsStore.apps.filterNot { it.isCloned }
        if (apps.isEmpty()) return
        val found = apps.mapNotNull { catalog.find(it.packageName, it.activityName)?.key }
        val covered = found.size
        onDevice = found.toSet()
        if (category == ON_DEVICE) filter()
        head.coverage.text = "${catalog.entries.size} icon vẽ sẵn, khớp $covered trên ${apps.size} ứng dụng của máy"
        refresh()
    }

    override fun refresh() {
        head.btnPersonal.text = if (PersonalPackBuilder.isInstalled(host)) "Cập nhật gói icon của máy" else "Tạo gói icon cho cả máy"
        host.homeTiles(withOriginals = false) { head.hero.setTiles(it) }
    }

    fun showProgress(done: Int, total: Int, text: String?) {
        val busy = text != null
        head.personalProgress.visibility = if (busy) View.VISIBLE else View.GONE
        head.btnPersonal.isEnabled = !busy
        head.btnPersonal.alpha = if (busy) 0.6f else 1f
        if (busy) {
            head.personalProgress.max = total.coerceAtLeast(1)
            head.personalProgress.setProgressCompat(done, true)
        }
        head.personalNote.text = text ?: "Mọi ứng dụng đang cài đều có icon kính. Ứng dụng tải về dùng logo thật trên máy bạn, ứng dụng hệ thống dùng icon vẽ sẵn."
    }

    private fun open(key: String) {
        val e = catalog.byKey[key] ?: return
        val bmp = IconCatalog.bitmap(host, e.drawableName)
        val onDevice = AppsStore.apps.firstOrNull { catalog.find(it.packageName, it.activityName)?.key == key }
        Sheets.icon(host, bmp, e.label,
            if (onDevice != null) "Đang khớp với ${onDevice.label} trên máy" else e.category,
            "Gán cho một ứng dụng", {
                Sheets.pickApps(host, "Dùng icon “${e.label}” cho", host.prefs, 1) { picked ->
                    val app = picked.first()
                    val old = host.prefs.getPerAppOverride(app) ?: PerAppOverride(app.key)
                    host.prefs.savePerAppOverride(old.copy(key = app.key, catalogKey = e.key, source = IconSource.AUTO, hasCustomImage = false, customTextOrEmoji = ""))
                    host.onStyleChanged()
                    host.toast("Đã gán icon ${e.label} cho ${app.label}")
                }
            },
            "Lưu ảnh vào Thư viện", {
                if (bmp != null) host.withStorage { host.io { IconExportManager.savePng(host, bmp, e.key) }.then { uri -> host.toast(if (uri != null) "Đã lưu vào Pictures/${IconExportManager.FOLDER}" else "Không lưu được ảnh") } }
            })
    }

    override fun onStyleChanged() = refresh()

    override fun onKeyboardHidden() {
        if (head.search.text.isEmpty()) head.search.clearFocus()
    }

    override fun onBack(): Boolean {
        if (head.overview.visibility == View.VISIBLE) return false
        head.search.text.clear()
        head.search.clearFocus()
        showOverview(true)
        return true
    }

    override fun scrollToTop() = list.smoothScrollToPosition(0)
    override fun setInsets(top: Int, bottom: Int) = list.setPadding(list.paddingLeft, top, list.paddingRight, bottom)
    override fun release() = adapter.release()

    private companion object { const val ON_DEVICE = "Trên máy bạn" }
}
