package com.example.coloros17icon.ui.page

import android.content.ClipData
import android.content.ClipboardManager
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apply.GlassFolderWidgetProvider
import com.example.coloros17icon.core.apply.GlassIconWidgetProvider
import com.example.coloros17icon.core.apply.GlassNotificationListener
import com.example.coloros17icon.core.apply.GlassSlateWidgetProvider
import com.example.coloros17icon.core.apply.WidgetUpdates
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.apps.NewAppWatcher
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.update.InAppUpdateManager
import com.example.coloros17icon.databinding.PageMoreBinding
import com.example.coloros17icon.ui.AppsStore
import com.example.coloros17icon.ui.MainActivity
import com.example.coloros17icon.ui.Sheets
import com.example.coloros17icon.ui.widget.Chips
import com.example.coloros17icon.ui.widget.Squish
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch

/** Widget, cách dựng icon, hồ sơ, xuất/sao lưu và cập nhật. */
class MorePage(private val host: MainActivity, parent: ViewGroup) : Page {

    private val b = PageMoreBinding.inflate(LayoutInflater.from(host), parent, false)
    override val root: View get() = b.root
    private val prefs = host.prefs

    init {
        // Widget
        b.btnFolderPick.setOnClickListener {
            Sheets.pickApps(host, "Thư mục kính", prefs, 4, prefs.folderApps) { picked ->
                prefs.folderApps = picked.map { it.key }
                WidgetUpdates.refreshAll(host)
                drawFolder()
            }
        }
        b.btnFolderWidget.setOnClickListener { host.pinWidget(GlassFolderWidgetProvider::class.java) }
        b.btnIconWidget.setOnClickListener { host.pinWidget(GlassIconWidgetProvider::class.java) }
        b.btnBarWidget.setOnClickListener { host.pinWidget(GlassSlateWidgetProvider::class.java) }
        b.btnBarApp.setOnClickListener {
            Sheets.pickApps(host, "Nút nhanh trên thanh 2×1", prefs, 1) { picked ->
                prefs.slateWidgetPackage = picked.first().key
                prefs.slateWidgetLabel = picked.first().label
                WidgetUpdates.refreshAll(host)
                sync()
            }
        }
        toggle(b.swDayNight, prefs.autoDayNightSync) { prefs.autoDayNightSync = it; WidgetUpdates.refreshAll(host); sync() }
        b.btnDayPreset.setOnClickListener { pickPreset("Kiểu ban ngày", prefs.lightSyncPresetId) { prefs.lightSyncPresetId = it } }
        b.btnNightPreset.setOnClickListener { pickPreset("Kiểu ban đêm", prefs.darkSyncPresetId) { prefs.darkSyncPresetId = it } }
        toggle(b.swDots, prefs.widgetNotificationDots) { prefs.widgetNotificationDots = it; WidgetUpdates.refreshAll(host); sync() }
        b.btnNotifAccess.setOnClickListener { if (!GlassNotificationListener.openSettings(host)) host.toast("Máy không mở được trang cấp quyền này") }

        // Cách dựng
        toggle(b.swRealLogos, prefs.realLogosForBrands) { prefs.realLogosForBrands = it; host.onStyleChanged() }
        toggle(b.swWallpaper, prefs.wallpaperCausticsEnabled) { prefs.wallpaperCausticsEnabled = it; host.onStyleChanged() }
        toggle(b.swPower, prefs.powerSaverAcrylicEnabled) { prefs.powerSaverAcrylicEnabled = it; host.onStyleChanged() }
        toggle(b.swNewApps, prefs.autoDetectNewApps && NewAppWatcher.canNotify(host)) { on ->
            prefs.autoDetectNewApps = on
            NewAppWatcher.schedule(host, on)
            if (on && !NewAppWatcher.canNotify(host)) host.askNotifications { granted -> b.swNewApps.isChecked = granted }
        }

        // Hồ sơ
        b.btnSaveProfile.setOnClickListener { askProfileName() }

        // Xuất và sao lưu
        val sizes = LinearLayout(host)
        (b.res512.parent as LinearLayout).apply { removeAllViews(); addView(sizes) }
        Chips<Int>(sizes) { prefs.exportResolutionPx = it }.setup(listOf(512, 1024), prefs.exportResolutionPx) { "$it px" }
        b.btnZip.setOnClickListener { host.exportZip(AppsStore.apps) }
        b.btnComponents.setOnClickListener {
            val text = AppsStore.apps.joinToString("\n") { "${it.label} -> ${it.componentInfo}" }
            host.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ComponentInfo", text))
            host.toast("Đã chép mã của ${AppsStore.apps.size} ứng dụng")
        }
        b.btnBackup.setOnClickListener { host.backup() }
        b.btnRestore.setOnClickListener { host.restore() }

        // Cập nhật
        val (name, code) = InAppUpdateManager.getCurrentVersionInfo(host)
        b.version.text = "Đang dùng bản $name (build $code). Cài đè giữ nguyên cấu hình và widget."
        b.etRepo.setText(prefs.githubUpdateRepo)
        b.btnUpdate.setOnClickListener { checkUpdate() }
        b.btnLocalApk.setOnClickListener { host.pickApk() }

        listOf(b.btnFolderPick, b.btnFolderWidget, b.btnIconWidget, b.btnBarWidget, b.btnBarApp, b.btnDayPreset, b.btnNightPreset, b.btnNotifAccess,
            b.btnZip, b.btnComponents, b.btnBackup, b.btnRestore, b.btnUpdate, b.btnLocalApk).forEach { Squish.attach(it, 0.97f) }
        sync()
    }

    private fun toggle(sw: MaterialSwitch, on: Boolean, change: (Boolean) -> Unit) {
        sw.isChecked = on
        sw.setOnCheckedChangeListener { _, v -> change(v) }
    }

    private fun sync() {
        b.dayNightRow.visibility = if (prefs.autoDayNightSync) View.VISIBLE else View.GONE
        b.btnDayPreset.text = "Sáng: ${PresetCatalog.findById(prefs.lightSyncPresetId).shortName}"
        b.btnNightPreset.text = "Tối: ${PresetCatalog.findById(prefs.darkSyncPresetId).shortName}"
        b.btnNotifAccess.visibility = if (prefs.widgetNotificationDots && !GlassNotificationListener.isEnabled(host)) View.VISIBLE else View.GONE
        val key = prefs.slateWidgetPackage
        b.btnBarApp.text = if (key.isBlank()) "Nút nhanh trên thanh 2×1" else "Nút nhanh 2×1: ${prefs.slateWidgetLabel}"
    }

    private fun pickPreset(title: String, current: String, set: (String) -> Unit) {
        val list = PresetCatalog.presets
        MaterialAlertDialogBuilder(host).setTitle(title)
            .setSingleChoiceItems(list.map { it.name }.toTypedArray(), list.indexOfFirst { it.id == current }) { d, i ->
                set(list[i].id)
                d.dismiss()
                sync()
                WidgetUpdates.refreshAll(host)
            }.setNegativeButton("Đóng", null).show()
    }

    private fun askProfileName() {
        val d = host.resources.displayMetrics.density
        val input = EditText(host, null, 0, R.style.Field).apply { hint = "Tên hồ sơ"; setSingleLine() }
        val box = FrameLayout(host).apply {
            setPadding((22 * d).toInt(), (8 * d).toInt(), (22 * d).toInt(), 0)
            addView(input, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (50 * d).toInt()))
        }
        MaterialAlertDialogBuilder(host).setTitle("Lưu kiểu hiện tại").setView(box)
            .setPositiveButton("Lưu") { _, _ -> prefs.saveCurrentAsProfile(input.text.toString()); drawProfiles() }
            .setNegativeButton("Hủy", null).show()
    }

    private fun drawProfiles() {
        val list = prefs.getCustomProfiles()
        b.profilesEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        b.profiles.removeAllViews()
        val d = host.resources.displayMetrics.density
        list.forEach { p ->
            val row = LinearLayout(host).apply { gravity = android.view.Gravity.CENTER_VERTICAL; minimumHeight = (52 * d).toInt() }
            row.addView(TextView(host, null, 0, R.style.Text_Body).apply {
                text = "${p.name}\n${PresetCatalog.findById(p.presetId).shortName}"
                setOnClickListener { prefs.applyProfile(p); host.onStyleChanged(); host.toast("Đang dùng hồ sơ ${p.name}") }
                setPadding(0, (8 * d).toInt(), 0, (8 * d).toInt())
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(ImageView(host).apply {
                setImageResource(R.drawable.ic_trash)
                contentDescription = "Xóa hồ sơ ${p.name}"
                scaleType = ImageView.ScaleType.CENTER
                setOnClickListener {
                    MaterialAlertDialogBuilder(host).setTitle("Xóa hồ sơ ${p.name}?")
                        .setPositiveButton("Xóa") { _, _ -> prefs.deleteProfile(p.id); drawProfiles() }.setNegativeButton("Hủy", null).show()
                }
            }, LinearLayout.LayoutParams((48 * d).toInt(), (48 * d).toInt()))
            b.profiles.addView(row)
        }
    }

    private fun drawFolder() {
        val keys = prefs.folderApps.ifEmpty { AppsStore.apps.take(4).map { it.key } }
        host.preview {
            val minis = keys.mapNotNull { InstalledAppsRepository.resolve(host, it) }.mapNotNull { AppIconPipeline.render(host, it, prefs, 160) }
            LiquidIconRenderer.renderFolder(minis, prefs.buildRenderConfig(), 384)
        }.then { b.folderPreview.setImageBitmap(it) }
    }

    private fun checkUpdate() {
        val repo = b.etRepo.text.toString().trim()
        prefs.githubUpdateRepo = repo
        status("Đang kiểm tra…")
        InAppUpdateManager.checkLatestRelease(host, repo) { info, err ->
            when {
                err != null -> status(err)
                info == null -> status("Không đọc được thông tin bản mới.")
                !info.isNewer -> status("Bạn đang dùng bản mới nhất.")
                else -> MaterialAlertDialogBuilder(host).setTitle("Có bản ${info.tagName}")
                    .setMessage(info.notes.ifBlank { "Tải và cài đè lên bản hiện tại?" })
                    .setPositiveButton("Tải và cài") { _, _ -> download(info) }
                    .setNegativeButton("Để sau") { _, _ -> status("Có bản ${info.tagName}, chưa cài.") }
                    .setOnCancelListener { status("Có bản ${info.tagName}, chưa cài.") }.show()
            }
        }
    }

    private fun download(info: InAppUpdateManager.ReleaseInfo) {
        b.updateProgress.visibility = View.VISIBLE
        b.updateProgress.max = 100
        InAppUpdateManager.downloadAndInstallInPlace(host, info.apkDownloadUrl,
            onProgress = { pct ->
                b.updateProgress.setProgressCompat(pct, true)
                status(if (pct < 100) "Đang tải $pct%" else "Đã tải xong, xác nhận cài đặt trên màn hình.")
                if (pct >= 100) b.updateProgress.visibility = View.GONE
            },
            onError = { b.updateProgress.visibility = View.GONE; status(it) })
    }

    fun status(text: String) {
        b.updateStatus.visibility = View.VISIBLE
        b.updateStatus.text = text
    }

    override fun refresh() { sync(); drawProfiles(); drawFolder() }
    override fun onStyleChanged() { drawFolder(); sync() }
    override fun scrollToTop() = b.root.smoothScrollTo(0, 0)
    override fun setInsets(top: Int, bottom: Int) = b.root.setPadding(0, top, 0, bottom)
}
