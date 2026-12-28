package com.example.coloros17icon.core.storage

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.PowerManager
import com.example.coloros17icon.core.apps.InstalledAppItem
import com.example.coloros17icon.core.render.GlassMath
import com.example.coloros17icon.core.render.GlassPreset
import com.example.coloros17icon.core.render.GlyphStyle
import com.example.coloros17icon.core.render.IconRenderStrategy
import com.example.coloros17icon.core.render.IconShapeMode
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.render.RenderConfig
import com.example.coloros17icon.core.render.TileStyle
import com.example.coloros17icon.core.render.WallpaperColorExtractor
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

enum class IconSource(val label: String) { AUTO("Tự động"), DEVICE("Logo thật"), PACK("Icon vẽ sẵn") }

data class PerAppOverride(
    /** Khoá ứng dụng dạng gói/Activity; dữ liệu của bản cũ chỉ có tên gói. */
    val key: String,
    val scalePct: Int? = null,
    val forceStrategy: IconRenderStrategy? = null,
    val glyphStyle: GlyphStyle? = null,
    val customLabel: String = "",
    val customTextOrEmoji: String = "",
    val source: IconSource = IconSource.AUTO,
    val catalogKey: String? = null,
    val hasCustomImage: Boolean = false
) {
    val isEmpty: Boolean
        get() = scalePct == null && forceStrategy == null && glyphStyle == null && customLabel.isBlank() &&
            customTextOrEmoji.isBlank() && source == IconSource.AUTO && catalogKey == null && !hasCustomImage

    fun toJson(): JSONObject = JSONObject().apply {
        scalePct?.let { put("scale", it) }
        forceStrategy?.let { put("strategy", it.name) }
        glyphStyle?.let { put("glyph", it.name) }
        if (customLabel.isNotBlank()) put("label", customLabel)
        if (customTextOrEmoji.isNotBlank()) put("emoji", customTextOrEmoji)
        if (source != IconSource.AUTO) put("source", source.name)
        catalogKey?.let { put("catalog", it) }
        if (hasCustomImage) put("image", true)
    }

    companion object {
        fun fromJson(key: String, o: JSONObject) = PerAppOverride(
            key = key,
            scalePct = if (o.has("scale")) o.optInt("scale", 66).coerceIn(45, 96) else null,
            forceStrategy = IconRenderStrategy.entries.firstOrNull { it.name == o.optString("strategy") },
            glyphStyle = GlyphStyle.entries.firstOrNull { it.name == o.optString("glyph") },
            customLabel = o.optString("label"),
            customTextOrEmoji = o.optString("emoji"),
            source = IconSource.entries.firstOrNull { it.name == o.optString("source") } ?: IconSource.AUTO,
            catalogKey = o.optString("catalog").ifBlank { null },
            hasCustomImage = o.optBoolean("image", false)
        )

        fun parseAll(raw: String): Map<String, PerAppOverride> {
            if (raw.isBlank()) return emptyMap()
            val out = LinkedHashMap<String, PerAppOverride>()
            val root = runCatching { JSONObject(raw) }.getOrNull() ?: return emptyMap()
            root.keys().forEach { k -> root.optJSONObject(k)?.let { out[k] = fromJson(k, it) } }
            return out
        }

        fun toJson(map: Map<String, PerAppOverride>): JSONObject =
            JSONObject().apply { map.forEach { (k, v) -> if (!v.isEmpty) put(k, v.toJson()) } }
    }
}

data class ThemeProfile(
    val id: String,
    val name: String,
    val presetId: String,
    val panelOpacityPct: Int,
    val blurRadius: Int,
    val borderGlowPct: Int,
    val cornerDp: Int,
    val glyphScalePct: Int,
    val lightAngleDeg: Int,
    val shadowDepthPct: Int,
    val prismaticStrengthPct: Int,
    val shapeModeName: String,
    val glyphStyleName: String
)

class IconStudioPrefs(context: Context) {

    private val app = context.applicationContext
    private val prefs: SharedPreferences = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        migrate()
    }

    /** Lên bản 4: đổi sang kiểu Fluid Glass nếu người dùng vẫn ở kiểu mặc định cũ; giữ nguyên mọi tùy chỉnh khác. */
    private fun migrate() {
        if (prefs.getInt("schema", 0) >= SCHEMA) return
        val old = prefs.getString("active_preset_id", null)
        val e = prefs.edit().putInt("schema", SCHEMA)
        if (old == null || old == "slate_glass_kb" || !PresetCatalog.exists(old)) {
            putPreset(e, PresetCatalog.findById(PresetCatalog.DEFAULT_ID))
            e.putString("light_sync_preset_id", PresetCatalog.DEFAULT_ID).putString("dark_sync_preset_id", PresetCatalog.DEFAULT_ID)
        }
        e.apply()
    }

    private fun int(key: String, def: Int, range: IntRange) = prefs.getInt(key, def).coerceIn(range)
    private fun putInt(key: String, v: Int, range: IntRange) = prefs.edit().putInt(key, v.coerceIn(range)).apply()
    private fun bool(key: String, def: Boolean) = prefs.getBoolean(key, def)
    private fun putBool(key: String, v: Boolean) = prefs.edit().putBoolean(key, v).apply()
    private fun str(key: String, def: String) = prefs.getString(key, def) ?: def
    private fun putStr(key: String, v: String) = prefs.edit().putString(key, v.trim()).apply()

    var activePresetId: String
        get() = str("active_preset_id", PresetCatalog.DEFAULT_ID)
        set(v) = putStr("active_preset_id", v)
    val activePreset: GlassPreset get() = PresetCatalog.findById(activePresetId)

    var lightSyncPresetId: String
        get() = str("light_sync_preset_id", PresetCatalog.DEFAULT_ID)
        set(v) = putStr("light_sync_preset_id", v)
    var darkSyncPresetId: String
        get() = str("dark_sync_preset_id", PresetCatalog.DEFAULT_ID)
        set(v) = putStr("dark_sync_preset_id", v)

    /** 0 = theo hệ thống, 1 = sáng, 2 = tối */
    var appUiThemeMode: Int
        get() = int("app_ui_theme_mode", 0, 0..2)
        set(v) = putInt("app_ui_theme_mode", v, 0..2)
    var panelOpacityPct: Int
        get() = int("panel_opacity_pct", 100, 10..100)
        set(v) = putInt("panel_opacity_pct", v, 10..100)
    var glassBlurRadius: Int
        get() = int("glass_blur_radius", 20, 0..80)
        set(v) = putInt("glass_blur_radius", v, 0..80)
    var borderGlowPct: Int
        get() = int("border_glow_pct", 90, 0..100)
        set(v) = putInt("border_glow_pct", v, 0..100)
    var cornerDp: Int
        get() = int("corner_dp", 12, 6..18)
        set(v) = putInt("corner_dp", v, 6..18)
    var glyphScalePct: Int
        get() = int("glyph_scale_pct", 66, 45..96)
        set(v) = putInt("glyph_scale_pct", v, 45..96)
    var lightAngleDeg: Int
        get() = int("light_angle_deg", 90, 0..360)
        set(v) = putInt("light_angle_deg", v, 0..360)
    var shadowDepthPct: Int
        get() = int("shadow_depth_pct", 50, 0..100)
        set(v) = putInt("shadow_depth_pct", v, 0..100)
    var prismaticStrengthPct: Int
        get() = int("prismatic_strength_pct", 0, 0..100)
        set(v) = putInt("prismatic_strength_pct", v, 0..100)

    var shapeMode: IconShapeMode
        get() = IconShapeMode.entries.firstOrNull { it.name == str("shape_mode", "") } ?: IconShapeMode.SQUIRCLE
        set(v) = putStr("shape_mode", v.name)
    var glyphStyle: GlyphStyle
        get() = GlyphStyle.entries.firstOrNull { it.name == str("glyph_style", "") } ?: GlyphStyle.ORIGINAL_BRAND
        set(v) = putStr("glyph_style", v.name)

    var customAccentHex: String
        get() = str("custom_accent_hex", "#2F80ED")
        set(v) = putStr("custom_accent_hex", v)
    var useCustomAccent: Boolean
        get() = bool("use_custom_accent", false)
        set(v) = putBool("use_custom_accent", v)
    var autoDayNightSync: Boolean
        get() = bool("auto_day_night_sync", false)
        set(v) = putBool("auto_day_night_sync", v)
    var wallpaperCausticsEnabled: Boolean
        get() = bool("wallpaper_caustics_enabled", true)
        set(v) = putBool("wallpaper_caustics_enabled", v)
    var powerSaverAcrylicEnabled: Boolean
        get() = bool("power_saver_acrylic_enabled", true)
        set(v) = putBool("power_saver_acrylic_enabled", v)
    var autoDetectNewApps: Boolean
        get() = bool("auto_detect_new_apps", true)
        set(v) = putBool("auto_detect_new_apps", v)
    var widgetNotificationDots: Boolean
        get() = bool("widget_notification_dots", true)
        set(v) = putBool("widget_notification_dots", v)
    /** Ứng dụng thương hiệu dùng logo thật lấy từ máy thay cho icon vẽ sẵn. */
    var realLogosForBrands: Boolean
        get() = bool("real_logos_for_brands", true)
        set(v) = putBool("real_logos_for_brands", v)

    var exportResolutionPx: Int
        get() = if (prefs.getInt("export_resolution_px", 512) >= 1024) 1024 else 512
        set(v) = putInt("export_resolution_px", if (v >= 1024) 1024 else 512, 512..1024)
    var githubUpdateRepo: String
        get() = str("github_update_repo", "").ifBlank { DEFAULT_REPO }
        set(v) = putStr("github_update_repo", v)

    var knownPackages: Set<String>?
        get() = prefs.getStringSet("known_packages", null)?.toSet()
        set(v) = prefs.edit().putStringSet("known_packages", v).apply()

    // ------------------------------------------------------------------ kiểu kính

    private fun putPreset(e: SharedPreferences.Editor, p: GlassPreset) {
        e.putString("active_preset_id", p.id)
            .putInt("panel_opacity_pct", p.panelOpacity).putInt("glass_blur_radius", p.blurRadius)
            .putInt("border_glow_pct", p.borderGlowPct).putInt("corner_dp", p.cornerDp)
            .putInt("glyph_scale_pct", p.glyphScalePct).putInt("shadow_depth_pct", p.shadowDepthPct)
            .putInt("prismatic_strength_pct", p.prismaticStrengthPct)
            .putString("shape_mode", p.shapeMode.name).putString("glyph_style", p.glyphStyle.name)
    }

    fun applyPreset(preset: GlassPreset) = prefs.edit().also { putPreset(it, preset) }.apply()

    fun isSystemDarkMode(): Boolean =
        (app.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun isPowerSaveModeActive(): Boolean = app.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true

    /** Kiểu dùng cho widget: theo ngày/đêm nếu bật, ngược lại đúng kiểu đang chọn trong Studio. */
    val widgetPreset: GlassPreset
        get() = if (autoDayNightSync) PresetCatalog.findById(if (isSystemDarkMode()) darkSyncPresetId else lightSyncPresetId) else activePreset

    fun buildRenderConfig(
        override: PerAppOverride? = null,
        preset: GlassPreset = activePreset,
        showCloneBadge: Boolean = false,
        showNotificationDot: Boolean = false
    ): RenderConfig {
        // Thanh chỉnh chỉ áp cho kiểu đang chọn; kiểu khác (xem thử, ngày/đêm) dùng thông số gốc của nó.
        val live = preset.id == activePresetId
        val needsTint = preset.style == TileStyle.MONET || (preset.style == TileStyle.CLEAR && wallpaperCausticsEnabled)
        return RenderConfig(
            preset = preset,
            panelOpacityPct = if (live) panelOpacityPct else preset.panelOpacity,
            blurRadius = if (live) glassBlurRadius else preset.blurRadius,
            borderGlowPct = if (live) borderGlowPct else preset.borderGlowPct,
            cornerDp = if (live) cornerDp else preset.cornerDp,
            shapeMode = if (live) shapeMode else preset.shapeMode,
            glyphStyle = override?.glyphStyle ?: if (live) glyphStyle else preset.glyphStyle,
            glyphScalePct = override?.scalePct ?: if (live) glyphScalePct else preset.glyphScalePct,
            lightAngleDeg = lightAngleDeg,
            shadowDepthPct = if (live) shadowDepthPct else preset.shadowDepthPct,
            prismaticStrengthPct = if (live) prismaticStrengthPct else preset.prismaticStrengthPct,
            wallpaperTintArgb = if (needsTint) WallpaperColorExtractor.getWallpaperAccentArgb(app, customAccentHex) else null,
            customAccentArgb = if (useCustomAccent) GlassMath.parseHexColorOrNull(customAccentHex) else null,
            solidGlassFallback = powerSaverAcrylicEnabled && isPowerSaveModeActive(),
            showCloneBadge = showCloneBadge,
            showNotificationDot = showNotificationDot,
            customTextOrEmoji = override?.customTextOrEmoji?.takeIf { it.isNotBlank() },
            forceStrategy = override?.forceStrategy
        )
    }

    // ------------------------------------------------------------------ tùy chỉnh từng ứng dụng

    fun getAllPerAppOverrides(): Map<String, PerAppOverride> {
        val raw = prefs.getString("per_app_overrides_json", "").orEmpty()
        val c = overrideCache
        if (c != null && c.first == raw) return c.second
        return PerAppOverride.parseAll(raw).also { overrideCache = raw to it }
    }

    fun getPerAppOverride(item: InstalledAppItem): PerAppOverride? =
        getAllPerAppOverrides().let { it[item.key] ?: it[item.packageName] }

    fun savePerAppOverride(ov: PerAppOverride) {
        val map = getAllPerAppOverrides().toMutableMap()
        map.remove(ov.key.substringBefore('/'))
        if (ov.isEmpty) map.remove(ov.key) else map[ov.key] = ov
        saveAllPerAppOverrides(map)
    }

    fun removePerAppOverride(item: InstalledAppItem) {
        val map = getAllPerAppOverrides().toMutableMap()
        map.remove(item.key)
        map.remove(item.packageName)
        customImageFile(item.key).delete()
        saveAllPerAppOverrides(map)
    }

    fun saveAllPerAppOverrides(map: Map<String, PerAppOverride>) =
        prefs.edit().putString("per_app_overrides_json", PerAppOverride.toJson(map).toString()).apply()

    fun customImageFile(key: String): File =
        File(File(app.filesDir, "custom_glyphs").apply { mkdirs() }, key.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".png")

    fun saveCustomImage(key: String, bitmap: Bitmap) {
        customImageFile(key).outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    fun loadCustomImage(key: String): Bitmap? = customImageFile(key).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    // ------------------------------------------------------------------ hồ sơ

    fun getCustomProfiles(): List<ThemeProfile> = parseProfiles(prefs.getString("custom_profiles_json", "").orEmpty())

    fun saveCurrentAsProfile(name: String) = saveProfiles(getCustomProfiles() + ThemeProfile(
        id = "custom_${System.currentTimeMillis()}", name = name.trim().ifEmpty { "Hồ sơ mới" }, presetId = activePresetId,
        panelOpacityPct = panelOpacityPct, blurRadius = glassBlurRadius, borderGlowPct = borderGlowPct, cornerDp = cornerDp,
        glyphScalePct = glyphScalePct, lightAngleDeg = lightAngleDeg, shadowDepthPct = shadowDepthPct,
        prismaticStrengthPct = prismaticStrengthPct, shapeModeName = shapeMode.name, glyphStyleName = glyphStyle.name))

    fun deleteProfile(id: String) = saveProfiles(getCustomProfiles().filterNot { it.id == id })

    fun saveProfiles(list: List<ThemeProfile>) =
        prefs.edit().putString("custom_profiles_json", profilesToJson(list).toString()).apply()

    fun applyProfile(p: ThemeProfile) {
        prefs.edit()
            .putString("active_preset_id", PresetCatalog.findById(p.presetId).id)
            .putInt("panel_opacity_pct", p.panelOpacityPct).putInt("glass_blur_radius", p.blurRadius)
            .putInt("border_glow_pct", p.borderGlowPct).putInt("corner_dp", p.cornerDp)
            .putInt("glyph_scale_pct", p.glyphScalePct).putInt("light_angle_deg", p.lightAngleDeg)
            .putInt("shadow_depth_pct", p.shadowDepthPct).putInt("prismatic_strength_pct", p.prismaticStrengthPct)
            .putString("shape_mode", p.shapeModeName).putString("glyph_style", p.glyphStyleName)
            .apply()
    }

    // ------------------------------------------------------------------ widget

    fun setWidgetApp(widgetId: Int, appKey: String, label: String) =
        prefs.edit().putString("widget_pkg_$widgetId", appKey).putString("widget_lbl_$widgetId", label).apply()

    /** Khoá ứng dụng của widget; widget tạo từ bản cũ chỉ lưu tên gói. */
    fun getWidgetApp(widgetId: Int): String? = prefs.getString("widget_pkg_$widgetId", null)
    fun getWidgetLabel(widgetId: Int): String = str("widget_lbl_$widgetId", "")
    fun removeWidgetBinding(widgetId: Int) = prefs.edit().remove("widget_pkg_$widgetId").remove("widget_lbl_$widgetId").apply()

    var folderApps: List<String>
        get() = str("glass_folder_packages", "").split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(4)
        set(v) = putStr("glass_folder_packages", v.take(4).joinToString(","))

    var slateWidgetPackage: String
        get() = str("slate_widget_pkg", "")
        set(v) = putStr("slate_widget_pkg", v)
    var slateWidgetLabel: String
        get() = str("slate_widget_label", "")
        set(v) = putStr("slate_widget_label", v)

    companion object {
        const val PREFS_NAME = "coloros17_icon_prefs_stable"
        const val DEFAULT_REPO = "huuhuy1994/ColorOS17IconStudio"
        private const val SCHEMA = 4
        @Volatile private var overrideCache: Pair<String, Map<String, PerAppOverride>>? = null

        fun profilesToJson(list: List<ThemeProfile>): JSONArray = JSONArray().apply {
            list.forEach { p ->
                put(JSONObject().put("id", p.id).put("name", p.name).put("presetId", p.presetId).put("opacity", p.panelOpacityPct)
                    .put("blur", p.blurRadius).put("glow", p.borderGlowPct).put("corner", p.cornerDp).put("scale", p.glyphScalePct)
                    .put("angle", p.lightAngleDeg).put("shadow", p.shadowDepthPct).put("prism", p.prismaticStrengthPct)
                    .put("shape", p.shapeModeName).put("glyph", p.glyphStyleName))
            }
        }

        fun parseProfiles(raw: String): List<ThemeProfile> {
            val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
            return (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                ThemeProfile(
                    id = o.optString("id", "custom_$i"), name = o.optString("name", "Hồ sơ ${i + 1}"),
                    presetId = o.optString("presetId", PresetCatalog.DEFAULT_ID),
                    panelOpacityPct = o.optInt("opacity", 100).coerceIn(10, 100), blurRadius = o.optInt("blur", 20).coerceIn(0, 80),
                    borderGlowPct = o.optInt("glow", 90).coerceIn(0, 100), cornerDp = o.optInt("corner", 12).coerceIn(6, 18),
                    glyphScalePct = o.optInt("scale", 66).coerceIn(45, 96), lightAngleDeg = o.optInt("angle", 90).coerceIn(0, 360),
                    shadowDepthPct = o.optInt("shadow", 50).coerceIn(0, 100), prismaticStrengthPct = o.optInt("prism", 0).coerceIn(0, 100),
                    shapeModeName = o.optString("shape", IconShapeMode.SQUIRCLE.name), glyphStyleName = o.optString("glyph", GlyphStyle.ORIGINAL_BRAND.name)
                )
            }
        }
    }
}
