package com.example.coloros17icon.ui.page

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.widget.addTextChangedListener
import com.example.coloros17icon.R
import com.example.coloros17icon.core.apply.IconExportManager
import com.example.coloros17icon.core.apply.ShortcutPinManager
import com.example.coloros17icon.core.apps.AppIconPipeline
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.pack.AppFilterXmlBuilder
import com.example.coloros17icon.core.render.GlobalCategoryPalette
import com.example.coloros17icon.core.render.GlyphStyle
import com.example.coloros17icon.core.render.IconRenderStrategy
import com.example.coloros17icon.core.render.IconShapeMode
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.storage.IconSource
import com.example.coloros17icon.core.storage.PerAppOverride
import com.example.coloros17icon.databinding.PageStudioBinding
import com.example.coloros17icon.ui.AppsStore
import com.example.coloros17icon.ui.MainActivity
import com.example.coloros17icon.ui.Sheets
import com.example.coloros17icon.ui.preview.IconPreviewCanvasView
import com.example.coloros17icon.ui.widget.Chips
import com.example.coloros17icon.ui.widget.LiquidEnv
import com.example.coloros17icon.ui.widget.liquidSegment
import com.example.coloros17icon.ui.widget.Squish
import com.google.android.material.slider.Slider
import java.util.concurrent.atomic.AtomicInteger

/** Studio: chỉnh kiểu kính chung cho mọi icon và tùy chỉnh riêng cho ứng dụng đang xem. */
class StudioPage(private val host: MainActivity, parent: ViewGroup) : Page {

    private val b = PageStudioBinding.inflate(LayoutInflater.from(host), parent, false)
    override val root: View get() = b.root
    private val prefs = host.prefs
    private var app: InstalledAppItem? = null
    private var binding = false
    private val ticket = AtomicInteger()
    private val presetIcons = LinkedHashMap<String, Pair<View, ImageView>>()

    private val glyphs = Chips<GlyphStyle>(b.glyphs) { prefs.glyphStyle = it; styleChanged() }
    private val shapes = Chips<IconShapeMode>(b.shapes) { prefs.shapeMode = it; styleChanged() }
    private val accents = Chips<String>(b.accents) { hex ->
        prefs.useCustomAccent = hex.isNotEmpty()
        if (hex.isNotEmpty()) prefs.customAccentHex = hex
        styleChanged()
    }
    private val sources = Chips<IconSource>(b.sources) { s -> editApp { it.copy(source = s, catalogKey = null, hasCustomImage = false, customTextOrEmoji = "") } }
    private val strategies = Chips<Int>(b.strategies) { i ->
        editApp { it.copy(forceStrategy = when (i) { 1 -> IconRenderStrategy.FULL_BLEED_GLASS; 2 -> IconRenderStrategy.FLOATING_GLYPH; else -> null }) }
    }

    private class Knob(val slider: Slider, val value: TextView, val get: () -> Int, val set: (Int) -> Unit, val text: (Int) -> String)
    private val knobs = listOf(
        Knob(b.sbScale, b.sbScaleValue, { prefs.glyphScalePct }, { prefs.glyphScalePct = it }) { "$it%" },
        Knob(b.sbOpacity, b.sbOpacityValue, { prefs.panelOpacityPct }, { prefs.panelOpacityPct = it }) { "$it%" },
        Knob(b.sbGlow, b.sbGlowValue, { prefs.borderGlowPct }, { prefs.borderGlowPct = it }) { "$it%" },
        Knob(b.sbShadow, b.sbShadowValue, { prefs.shadowDepthPct }, { prefs.shadowDepthPct = it }) { "$it%" },
        Knob(b.sbCorner, b.sbCornerValue, { prefs.cornerDp }, { prefs.cornerDp = it }) { "$it" },
        Knob(b.sbAngle, b.sbAngleValue, { prefs.lightAngleDeg / 5 * 5 }, { prefs.lightAngleDeg = it }) { "$it°" },
        Knob(b.sbBlur, b.sbBlurValue, { prefs.glassBlurRadius }, { prefs.glassBlurRadius = it }) { "$it" },
        Knob(b.sbPrism, b.sbPrismValue, { prefs.prismaticStrengthPct }, { prefs.prismaticStrengthPct = it }) { "$it%" }
    )

    private val sections get() = listOf(b.secStyle, b.secTune, b.secApp, b.secSave)

    /** Mỗi lần chỉ hiện một nhóm chỉnh, để hình xem trước luôn nằm trong tầm mắt. */
    private fun showSection(i: Int) {
        sections.forEachIndexed { k, v -> v.visibility = if (k == i) View.VISIBLE else View.GONE }
        b.scroll.scrollTo(0, 0)
        if (!LiquidEnv.still(host)) sections[i].apply { alpha = 0f; translationY = 14f * resources.displayMetrics.density; animate().alpha(1f).translationY(0f).setDuration(220L).start() }
    }

    init {
        b.preview.layoutParams = b.preview.layoutParams.apply { height = ((host.resources.configuration.screenHeightDp * 0.27f).coerceIn(160f, 260f) * host.resources.displayMetrics.density).toInt() }
        b.seg.addView(liquidSegment(host, listOf("Kiểu", "Tinh chỉnh", "Từng app", "Lưu"), 0, host.dockStyle(), 48f, 14f) { showSection(it) })
        listOf(b.btnCompare, b.btnBackdrop).forEach { it.setColorFilter(host.getColor(R.color.text_primary)) }
        buildPresets()
        glyphs.setup(GlyphStyle.entries, prefs.glyphStyle) { it.label }
        shapes.setup(IconShapeMode.entries, prefs.shapeMode) { it.label }
        accents.setup(listOf("") + GlobalCategoryPalette.unifiedAccentSwatches.map { it.startHex }, null) { hex ->
            GlobalCategoryPalette.unifiedAccentSwatches.firstOrNull { it.startHex == hex }?.name ?: "Theo ứng dụng"
        }
        sources.setup(IconSource.entries, IconSource.AUTO) { it.label }
        strategies.setup(listOf(0, 1, 2), 0) { listOf("Tự động", "Tràn khung", "Tách nét")[it] }

        knobs.forEach { k ->
            k.slider.addOnChangeListener { _, v, fromUser ->
                k.value.text = k.text(v.toInt())
                if (fromUser) { k.set(v.toInt()); renderPreview() }
            }
            k.slider.addOnSliderTouchListener(object : Slider.OnSliderTouchListener {
                override fun onStartTrackingTouch(slider: Slider) = Unit
                override fun onStopTrackingTouch(slider: Slider) = host.onStyleChanged()
            })
        }
        b.tileReset.summary = "Đưa mọi thanh về kiểu đang chọn"
        b.tileReset.onTap { prefs.applyPreset(prefs.activePreset); prefs.lightAngleDeg = 90; styleChanged() }

        b.btnCompare.setOnClickListener {
            b.preview.mode = if (b.preview.mode == IconPreviewCanvasView.Mode.COMPARE) IconPreviewCanvasView.Mode.SINGLE else IconPreviewCanvasView.Mode.COMPARE
            b.btnCompare.contentDescription = if (b.preview.mode == IconPreviewCanvasView.Mode.COMPARE) "Xem một icon" else "So sánh màn hình chính"
            b.btnCompare.isSelected = b.preview.mode == IconPreviewCanvasView.Mode.COMPARE
            renderPreview()
        }
        b.btnBackdrop.setOnClickListener {
            val all = IconPreviewCanvasView.Backdrop.entries
            b.preview.backdrop = all[(b.preview.backdrop.ordinal + 1) % all.size]
        }
        b.tileApp.onTap { Sheets.pickApps(host, "Chọn ứng dụng để chỉnh", prefs, 1) { show(it.first()) } }
        b.etText.addTextChangedListener { t -> if (!binding) editApp(quiet = true) { it.copy(customTextOrEmoji = t?.toString().orEmpty().trim()) } }
        b.etLabel.addTextChangedListener { t ->
            if (!binding) editApp(quiet = true) { ov -> ov.copy(customLabel = t?.toString().orEmpty().trim().takeIf { it != app?.label }.orEmpty()) }
        }
        b.btnImage.setOnClickListener { if (app != null) host.pickImage() }
        b.tileClear.onTap {
            val a = app ?: return@onTap
            if (prefs.getPerAppOverride(a) == null) { host.toast("${a.label} đang dùng kiểu chung"); return@onTap }
            prefs.removePerAppOverride(a)
            show(a)
            host.onStyleChanged()
            host.toast("${a.label} dùng lại kiểu chung")
        }
        b.tileSave.summary = "Ảnh PNG nền trong, ${prefs.exportResolutionPx} điểm ảnh"
        b.tileSave.onTap { save() }
        b.tilePin.summary = "Đặt icon này ra màn hình chính"
        b.tilePin.onTap { pin() }
        b.tileClean.summary = "Icon sạch, không có dấu lối tắt"
        b.tileClean.onTap { app?.let(host::pinIconWidget) }
        b.tileBefore.summary = "Xem cạnh icon gốc"
        b.tileBefore.onTap { Sheets.compare(host) }
        listOf(b.btnCompare, b.btnBackdrop, b.btnImage).forEach { Squish.attach(it, 0.97f) }
        syncControls()
    }

    private fun buildPresets() {
        val d = host.resources.displayMetrics.density
        PresetCatalog.presets.forEachIndexed { i, p ->
            val icon = ImageView(host).apply {
                layoutParams = LinearLayout.LayoutParams((82 * d).toInt(), (78 * d).toInt())
                setBackgroundResource(R.drawable.bg_wall)
                setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt())
            }
            val cell = LinearLayout(host).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setBackgroundResource(R.drawable.bg_preset)
                layoutParams = LinearLayout.LayoutParams((100 * d).toInt(), (124 * d).toInt()).apply { if (i > 0) marginStart = (10 * d).toInt() }
                contentDescription = p.name
                isClickable = true
                isFocusable = true
                addView(icon)
                addView(TextView(host, null, 0, R.style.Text_Note).apply {
                    text = p.shortName
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setPadding(0, (4 * d).toInt(), 0, 0)
                    setTextColor(context.getColor(R.color.text_primary))
                })
                setOnClickListener { prefs.applyPreset(p); styleChanged() }
            }
            Squish.attach(cell, 0.95f)
            presetIcons[p.id] = cell to icon
            b.presets.addView(cell)
        }
    }

    private fun styleChanged() {
        syncControls()
        host.onStyleChanged()
    }

    /** Đưa mọi điều khiển về đúng giá trị đang lưu. */
    private fun syncControls() {
        binding = true
        knobs.forEach { k ->
            val v = k.get().toFloat().coerceIn(k.slider.valueFrom, k.slider.valueTo)
            k.slider.value = v
            k.value.text = k.text(v.toInt())
        }
        val preset = prefs.activePreset
        presetIcons.forEach { (id, v) -> v.first.isSelected = id == preset.id }
        b.presetNote.text = preset.description
        glyphs.select(prefs.glyphStyle)
        shapes.select(prefs.shapeMode)
        accents.select(if (prefs.useCustomAccent) prefs.customAccentHex else "")
        val a = app
        val ov = a?.let { prefs.getPerAppOverride(it) }
        b.tileApp.summary = if (a == null) "Chạm để chọn" else "${a.label}, chạm để đổi"
        sources.select(if (ov?.catalogKey != null || ov?.hasCustomImage == true) null else ov?.source ?: IconSource.AUTO)
        strategies.select(when (ov?.forceStrategy) { IconRenderStrategy.FULL_BLEED_GLASS -> 1; IconRenderStrategy.FLOATING_GLYPH -> 2; null -> 0 })
        val text = ov?.customTextOrEmoji.orEmpty()
        if (b.etText.text.toString().trim() != text) b.etText.setText(text)
        val label = ov?.customLabel?.ifBlank { null } ?: a?.label.orEmpty()
        if (b.etLabel.text.toString().trim() != label) b.etLabel.setText(label)
        b.tileGlyph.summary = prefs.glyphStyle.label
        b.tileShape.summary = prefs.shapeMode.label
        b.tileAccent.summary = if (prefs.useCustomAccent) GlobalCategoryPalette.unifiedAccentSwatches.firstOrNull { it.startHex == prefs.customAccentHex }?.name ?: prefs.customAccentHex else "Theo ứng dụng"
        b.tileSource.summary = when { ov?.hasCustomImage == true -> "Ảnh của bạn"; ov?.catalogKey != null -> "Icon vẽ sẵn đã gán"; else -> (ov?.source ?: IconSource.AUTO).label }
        b.tileFit.summary = when (ov?.forceStrategy) { IconRenderStrategy.FULL_BLEED_GLASS -> "Tràn khung"; IconRenderStrategy.FLOATING_GLYPH -> "Tách nét"; null -> "Tự động" }
        b.tileText.summary = text.ifEmpty { "Chưa dùng" }
        b.tileLabel.summary = label
        b.tileClear.summary = if (ov != null) "Dùng lại kiểu chung cho riêng ứng dụng này" else "Đang dùng kiểu chung"
        binding = false
    }

    fun show(item: InstalledAppItem) {
        app = item
        syncControls()
        renderPreview()
        renderPresetIcons()
    }

    private fun editApp(quiet: Boolean = false, change: (PerAppOverride) -> PerAppOverride) {
        val a = app ?: return
        val old = prefs.getPerAppOverride(a) ?: PerAppOverride(a.key)
        prefs.savePerAppOverride(change(old).copy(key = a.key))
        if (!quiet) syncControls()
        host.onStyleChanged()
    }

    fun useImage(uri: Uri) {
        val a = app ?: return
        host.io {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            host.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1400) sample *= 2
            host.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
                ?.also { prefs.saveCustomImage(a.key, it) }
        }.then { bmp ->
            if (bmp == null) host.toast("Không đọc được ảnh này")
            else editApp { it.copy(hasCustomImage = true, catalogKey = null, customTextOrEmoji = "") }
        }
    }

    private fun renderPreview() {
        val a = app ?: return
        if (b.preview.mode == IconPreviewCanvasView.Mode.COMPARE) host.homeTiles(withOriginals = true) { b.preview.setTiles(it) }
        val mine = ticket.incrementAndGet()
        host.preview {
            // Kéo thanh trượt tạo rất nhiều yêu cầu: chỉ dựng yêu cầu mới nhất.
            if (mine != ticket.get()) null else AppIconPipeline.render(host, a, prefs, 512)
        }.then { bmp ->
            if (bmp != null && mine == ticket.get()) b.preview.setSingle(bmp, prefs.getPerAppOverride(a)?.customLabel?.ifBlank { null } ?: a.label, caption(a))
        }
    }

    private fun caption(a: InstalledAppItem): String {
        val ov = prefs.getPerAppOverride(a)
        val from = when {
            ov?.customTextOrEmoji?.isNotBlank() == true -> "Chữ / emoji"
            ov?.hasCustomImage == true -> "Ảnh của bạn"
            a.isCalendarApp && ov?.source ?: IconSource.AUTO == IconSource.AUTO && ov?.catalogKey == null -> "Widget tự đổi ngày"
            AppIconPipeline.isLiveClock(a, ov) -> "Widget có kim chạy"
            else -> AppIconPipeline.sourceLabel(host, a, prefs, ov)
        }
        return "${prefs.activePreset.shortName} · $from"
    }

    private fun renderPresetIcons() {
        val a = app ?: return
        PresetCatalog.presets.forEach { p ->
            host.preview { AppIconPipeline.render(host, a, prefs, 216, preset = p) }.then { bmp -> presetIcons[p.id]?.second?.setImageBitmap(bmp) }
        }
    }

    private fun save() {
        val a = app ?: return
        host.withStorage {
            host.io { AppIconPipeline.render(host, a, prefs, prefs.exportResolutionPx)?.let { IconExportManager.savePng(host, it, AppFilterXmlBuilder.NameAllocator().allocate(a.label, a.packageName)) } }
                .then { uri -> host.toast(if (uri != null) "Đã lưu vào Pictures/${IconExportManager.FOLDER}" else "Không lưu được ảnh") }
        }
    }

    private fun pin() {
        val a = app ?: return
        host.io<Bitmap?> { AppIconPipeline.render(host, a, prefs, 288) }.then { bmp ->
            val label = prefs.getPerAppOverride(a)?.customLabel.orEmpty()
            if (bmp == null || !ShortcutPinManager.pin(host, a, label, bmp)) host.toast("Launcher này không cho ghim lối tắt")
        }
    }

    override fun refresh() {
        if (app == null) AppsStore.apps.let { list -> (list.firstOrNull { it.packageName == "com.android.settings" } ?: list.firstOrNull())?.let { show(it) } }
        else { syncControls(); renderPreview(); renderPresetIcons() }
    }

    override fun onAppsChanged() { if (app != null && AppsStore.apps.none { it.key == app?.key }) app = null }
    override fun onStyleChanged() { renderPreview(); renderPresetIcons() }
    override fun scrollToTop() = b.scroll.smoothScrollTo(0, 0)
    override fun setInsets(top: Int, bottom: Int) {
        b.root.setPadding(0, top, 0, 0)
        b.scroll.setPadding(0, 0, 0, bottom)
    }
    val currentKey: String? get() = app?.key
}
