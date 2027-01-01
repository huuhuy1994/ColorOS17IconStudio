package com.example.coloros17icon.core.apps

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import com.example.coloros17icon.core.pack.IconCatalog
import com.example.coloros17icon.core.render.GlassPreset
import com.example.coloros17icon.core.render.IconArt
import com.example.coloros17icon.core.render.IconTone
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.render.RenderConfig
import com.example.coloros17icon.core.storage.IconSource
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.core.storage.PerAppOverride

/** Một lối đi duy nhất từ ứng dụng đến icon: lưới, Studio, widget, xuất ảnh và gói icon đều dùng chung. */
object AppIconPipeline {

    private val arts = object : LruCache<String, IconArt>(24 * 1024) {
        override fun sizeOf(key: String, value: IconArt): Int =
            (((value.glyph?.byteCount ?: 0) + (value.artwork?.byteCount ?: 0)) / 1024).coerceAtLeast(1)
    }

    fun clear() = arts.evictAll()

    /** Icon vẽ sẵn sẽ dùng cho ứng dụng này, hoặc null nếu dùng logo thật. */
    fun catalogEntry(context: Context, app: InstalledAppItem, prefs: IconStudioPrefs, ov: PerAppOverride?): IconCatalog.Entry? =
        IconCatalog.get(context).choose(app.packageName, app.activityName, ov, prefs.realLogosForBrands)

    /** Nguồn hình đang dùng; đúng cả khi logo thật không đọc được và đã lùi về icon vẽ sẵn. */
    fun sourceLabel(context: Context, app: InstalledAppItem, prefs: IconStudioPrefs, ov: PerAppOverride?): String =
        if (catalogEntry(context, app, prefs, ov) != null) DRAWN else arts.get("dev|${app.key}")?.sourceLabel ?: "Logo thật"

    fun loadArt(context: Context, app: InstalledAppItem, prefs: IconStudioPrefs, ov: PerAppOverride?): IconArt? {
        if (ov?.hasCustomImage == true) {
            val file = prefs.customImageFile(app.key)
            val key = "img|${app.key}|${file.lastModified()}"
            arts.get(key)?.let { return it }
            prefs.loadCustomImage(app.key)?.let { bmp -> return UniversalIconNormalizer.fromCustomImage(bmp).also { arts.put(key, it) } }
        }
        val entry = catalogEntry(context, app, prefs, ov)
        val key = if (entry != null) "cat|${entry.key}" else "dev|${app.key}"
        arts.get(key)?.let { return it }
        val art = if (entry != null) IconCatalog.art(context, entry) else realLogo(context, app)
        return art?.also { arts.put(key, it) }
    }

    /**
     * Logo thật trên máy. Ứng dụng không có logo riêng, logo trống hoặc không đọc được thì lùi về icon vẽ sẵn,
     * không có icon vẽ sẵn mới dùng hình mặc định của Android.
     */
    private fun realLogo(context: Context, app: InstalledAppItem): IconArt? {
        val own = runCatching { InstalledAppsRepository.ownDrawable(context, app)?.let { UniversalIconNormalizer.analyze(it, app.isGame) } }.getOrNull()
        if (own != null && !UniversalIconNormalizer.isBlank(own)) return own
        val drawn = IconCatalog.get(context).find(app.packageName, app.activityName)?.let { IconCatalog.art(context, it) }
        return drawn ?: own ?: UniversalIconNormalizer.analyze(context.packageManager.defaultActivityIcon, false)
    }

    fun render(
        context: Context,
        app: InstalledAppItem,
        prefs: IconStudioPrefs,
        size: Int,
        override: PerAppOverride? = prefs.getPerAppOverride(app),
        preset: GlassPreset = prefs.activePreset,
        cfg: RenderConfig = prefs.buildRenderConfig(override, preset, showCloneBadge = app.isCloned),
        clockHands: Boolean = true,
        /** Chỉ widget mới đặt true: ngày trên icon Lịch được cập nhật mỗi nửa đêm. */
        live: Boolean = false
    ): Bitmap? {
        val plain = override == null || (!override.hasCustomImage && override.catalogKey == null &&
            override.customTextOrEmoji.isBlank() && override.source == IconSource.AUTO)
        if ((plain && app.isCalendarApp) || override?.catalogKey == "google_calendar") {
            return if (live) LiquidIconRenderer.renderCalendar(cfg, size) else LiquidIconRenderer.renderCalendarDay(cfg, size, 0)
        }
        if (plain && app.isClockApp) return LiquidIconRenderer.renderClock(cfg, size, withHands = clockHands)
        val art = loadArt(context, app, prefs, override)
            ?: if (!cfg.customTextOrEmoji.isNullOrBlank()) blank else return null
        return LiquidIconRenderer.render(art, cfg, size)
    }

    fun isLiveClock(app: InstalledAppItem, ov: PerAppOverride?): Boolean =
        app.isClockApp && (ov == null || (!ov.hasCustomImage && ov.catalogKey == null && ov.customTextOrEmoji.isBlank() && ov.source == IconSource.AUTO))

    private const val DRAWN = "Icon vẽ sẵn"

    private val blank = IconArt(null, false, null, 0xFF7DA7FF.toInt(), 0xFF3B5BF0.toInt(), IconTone.COLOR, false, false, "Chữ / emoji")

}
