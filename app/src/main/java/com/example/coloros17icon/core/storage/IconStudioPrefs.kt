package com.example.coloros17icon.core.storage

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.PowerManager
import com.example.coloros17icon.BuildConfig
import com.example.coloros17icon.core.apps.IconRenderStrategy
import com.example.coloros17icon.core.render.GlassMath
import com.example.coloros17icon.core.render.GlassPreset
import com.example.coloros17icon.core.render.GlyphStyle
import com.example.coloros17icon.core.render.IconShapeMode
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.render.RenderConfig
import com.example.coloros17icon.core.render.WallpaperColorExtractor
import org.json.JSONArray
import org.json.JSONObject

data class PerAppOverride(
    val packageName: String,
    val scalePct: Int = 64,
    val forceStrategy: IconRenderStrategy? = null,
    val glyphStyle: GlyphStyle? = null,
    val customLabel: String = "",
    val customTextOrEmoji: String = ""
)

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

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var activePresetId: String
        get() = prefs.getString("active_preset_id", BuildConfig.DEFAULT_PRESET_ID) ?: BuildConfig.DEFAULT_PRESET_ID
        set(v) = prefs.edit().putString("active_preset_id", v).apply()

    var lightSyncPresetId: String
        get() = prefs.getString("light_sync_preset_id", "full_bleed_gloss") ?: "full_bleed_gloss"
        set(v) = prefs.edit().putString("light_sync_preset_id", v).apply()

    var darkSyncPresetId: String
        get() = prefs.getString("dark_sync_preset_id", "slate_glass_kb") ?: "slate_glass_kb"
        set(v) = prefs.edit().putString("dark_sync_preset_id", v).apply()

    var appUiThemeMode: Int // 0 = Auto, 1 = Light, 2 = Dark
        get() = prefs.getInt("app_ui_theme_mode", 0).coerceIn(0, 2)
        set(v) = prefs.edit().putInt("app_ui_theme_mode", v.coerceIn(0, 2)).apply()

    var panelOpacityPct: Int
        get() = prefs.getInt("panel_opacity_pct", 62).coerceIn(10, 95)
        set(v) = prefs.edit().putInt("panel_opacity_pct", v.coerceIn(10, 95)).apply()

    var glassBlurRadius: Int
        get() = prefs.getInt("glass_blur_radius", 38).coerceIn(0, 80)
        set(v) = prefs.edit().putInt("glass_blur_radius", v.coerceIn(0, 80)).apply()

    var borderGlowPct: Int
        get() = prefs.getInt("border_glow_pct", 72).coerceIn(0, 100)
        set(v) = prefs.edit().putInt("border_glow_pct", v.coerceIn(0, 100)).apply()

    var cornerDp: Int
        get() = prefs.getInt("corner_dp", 14).coerceIn(6, 18)
        set(v) = prefs.edit().putInt("corner_dp", v.coerceIn(6, 18)).apply()

    var glyphScalePct: Int
        get() = prefs.getInt("glyph_scale_pct", 64).coerceIn(45, 96)
        set(v) = prefs.edit().putInt("glyph_scale_pct", v.coerceIn(45, 96)).apply()

    var lightAngleDeg: Int
        get() = prefs.getInt("light_angle_deg", 90).coerceIn(0, 360)
        set(v) = prefs.edit().putInt("light_angle_deg", v.coerceIn(0, 360)).apply()

    var shadowDepthPct: Int
        get() = prefs.getInt("shadow_depth_pct", 55).coerceIn(0, 100)
        set(v) = prefs.edit().putInt("shadow_depth_pct", v.coerceIn(0, 100)).apply()

    var prismaticStrengthPct: Int
        get() = prefs.getInt("prismatic_strength_pct", 0).coerceIn(0, 100)
        set(v) = prefs.edit().putInt("prismatic_strength_pct", v.coerceIn(0, 100)).apply()

    var shapeMode: IconShapeMode
        get() = IconShapeMode.entries.firstOrNull { it.name == prefs.getString("shape_mode", IconShapeMode.SQUIRCLE.name) }
            ?: IconShapeMode.SQUIRCLE
        set(v) = prefs.edit().putString("shape_mode", v.name).apply()

    var glyphStyle: GlyphStyle
        get() = GlyphStyle.entries.firstOrNull { it.name == prefs.getString("glyph_style", GlyphStyle.MUTED_BRAND.name) }
            ?: GlyphStyle.MUTED_BRAND
        set(v) = prefs.edit().putString("glyph_style", v.name).apply()

    var customAccentHex: String
        get() = prefs.getString("custom_accent_hex", "#2F80ED") ?: "#2F80ED"
        set(v) = prefs.edit().putString("custom_accent_hex", v.trim()).apply()

    var useCustomAccent: Boolean
        get() = prefs.getBoolean("use_custom_accent", false)
        set(v) = prefs.edit().putBoolean("use_custom_accent", v).apply()

    var autoDayNightSync: Boolean
        get() = prefs.getBoolean("auto_day_night_sync", true)
        set(v) = prefs.edit().putBoolean("auto_day_night_sync", v).apply()

    var wallpaperCausticsEnabled: Boolean
        get() = prefs.getBoolean("wallpaper_caustics_enabled", true)
        set(v) = prefs.edit().putBoolean("wallpaper_caustics_enabled", v).apply()

    var powerSaverAcrylicEnabled: Boolean
        get() = prefs.getBoolean("power_saver_acrylic_enabled", true)
        set(v) = prefs.edit().putBoolean("power_saver_acrylic_enabled", v).apply()

    var autoDetectNewApps: Boolean
        get() = prefs.getBoolean("auto_detect_new_apps", true)
        set(v) = prefs.edit().putBoolean("auto_detect_new_apps", v).apply()

    var widgetNotificationDots: Boolean
        get() = prefs.getBoolean("widget_notification_dots", true)
        set(v) = prefs.edit().putBoolean("widget_notification_dots", v).apply()

    var exportResolutionPx: Int
        get() = prefs.getInt("export_resolution_px", 512).let { if (it >= 1024) 1024 else 512 }
        set(v) = prefs.edit().putInt("export_resolution_px", if (v >= 1024) 1024 else 512).apply()

    var githubUpdateRepo: String
        get() = prefs.getString("github_update_repo", "") ?: ""
        set(v) = prefs.edit().putString("github_update_repo", v.trim()).apply()

    fun applyPreset(preset: GlassPreset) {
        prefs.edit()
            .putString("active_preset_id", preset.id)
            .putInt("panel_opacity_pct", preset.panelOpacity)
            .putInt("glass_blur_radius", preset.blurRadius)
            .putInt("border_glow_pct", preset.borderGlowPct)
            .putInt("corner_dp", preset.cornerDp)
            .putInt("shadow_depth_pct", preset.shadowDepthPct)
            .putInt("prismatic_strength_pct", preset.prismaticStrengthPct)
            .putString("shape_mode", preset.shapeMode.name)
            .putString("glyph_style", preset.glyphStyle.name)
            .apply()
    }

    fun isSystemDarkMode(): Boolean {
        val mask = appContext.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return mask == Configuration.UI_MODE_NIGHT_YES
    }

    fun isUiDarkEffective(): Boolean = when (appUiThemeMode) {
        1 -> false
        2 -> true
        else -> isSystemDarkMode()
    }

    fun isPowerSaveModeActive(): Boolean {
        return try {
            val pm = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.isPowerSaveMode == true
        } catch (_: Throwable) {
            false
        }
    }

    fun resolveEffectivePreset(forWidgetDayNight: Boolean = false): GlassPreset {
        if (forWidgetDayNight && autoDayNightSync) {
            val targetId = if (isSystemDarkMode()) darkSyncPresetId else lightSyncPresetId
            return PresetCatalog.findById(targetId)
        }
        return PresetCatalog.findById(activePresetId)
    }

    fun buildRenderConfig(
        override: PerAppOverride? = null,
        forWidgetDayNight: Boolean = false,
        showCloneBadge: Boolean = false,
        showNotificationDot: Boolean = false
    ): RenderConfig {
        val preset = resolveEffectivePreset(forWidgetDayNight)
        val wpTint = if (wallpaperCausticsEnabled || preset.useDynamicWallpaper) {
            WallpaperColorExtractor.getWallpaperAccentArgb(appContext, customAccentHex)
        } else null
        val customAccent = if (useCustomAccent) GlassMath.parseHexColorOrNull(customAccentHex) else null
        val useAcrylicFallback = powerSaverAcrylicEnabled && isPowerSaveModeActive()

        return RenderConfig(
            preset = preset,
            panelOpacityPct = if (forWidgetDayNight) preset.panelOpacity else panelOpacityPct,
            blurRadius = if (forWidgetDayNight) preset.blurRadius else glassBlurRadius,
            borderGlowPct = if (forWidgetDayNight) preset.borderGlowPct else borderGlowPct,
            cornerDp = cornerDp,
            shapeMode = shapeMode,
            glyphStyle = override?.glyphStyle ?: glyphStyle,
            glyphScalePct = override?.scalePct ?: glyphScalePct,
            lightAngleDeg = lightAngleDeg,
            shadowDepthPct = shadowDepthPct,
            prismaticStrengthPct = if (forWidgetDayNight) preset.prismaticStrengthPct else prismaticStrengthPct,
            wallpaperTintArgb = wpTint,
            customAccentArgb = customAccent,
            powerSaverAcrylicFallback = useAcrylicFallback,
            showCloneBadge = showCloneBadge,
            showNotificationDot = showNotificationDot,
            customTextOrEmoji = override?.customTextOrEmoji?.takeIf { it.isNotBlank() },
            forceStrategy = override?.forceStrategy
        )
    }

    // --- Per-App Overrides ---
    fun getAllPerAppOverrides(): Map<String, PerAppOverride> {
        val raw = prefs.getString("per_app_overrides_json", "").orEmpty()
        if (raw.isBlank()) return emptyMap()
        val map = LinkedHashMap<String, PerAppOverride>()
        try {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            while (keys.hasNext()) {
                val pkg = keys.next()
                val item = obj.optJSONObject(pkg) ?: continue
                val stratName = item.optString("strategy", "")
                val glyphName = item.optString("glyph", "")
                map[pkg] = PerAppOverride(
                    packageName = pkg,
                    scalePct = item.optInt("scale", 64).coerceIn(45, 96),
                    forceStrategy = IconRenderStrategy.entries.firstOrNull { it.name == stratName },
                    glyphStyle = GlyphStyle.entries.firstOrNull { it.name == glyphName },
                    customLabel = item.optString("label", ""),
                    customTextOrEmoji = item.optString("emoji", "")
                )
            }
        } catch (_: Throwable) {
        }
        return map
    }

    fun getPerAppOverride(packageName: String): PerAppOverride? = getAllPerAppOverrides()[packageName]

    fun savePerAppOverride(override: PerAppOverride) {
        val current = getAllPerAppOverrides().toMutableMap()
        current[override.packageName] = override
        saveAllPerAppOverrides(current)
    }

    fun removePerAppOverride(packageName: String) {
        val current = getAllPerAppOverrides().toMutableMap()
        current.remove(packageName)
        saveAllPerAppOverrides(current)
    }

    fun saveAllPerAppOverrides(map: Map<String, PerAppOverride>) {
        val root = JSONObject()
        map.forEach { (pkg, ov) ->
            val o = JSONObject()
            o.put("scale", ov.scalePct)
            if (ov.forceStrategy != null) o.put("strategy", ov.forceStrategy.name)
            if (ov.glyphStyle != null) o.put("glyph", ov.glyphStyle.name)
            o.put("label", ov.customLabel)
            o.put("emoji", ov.customTextOrEmoji)
            root.put(pkg, o)
        }
        prefs.edit().putString("per_app_overrides_json", root.toString()).apply()
    }

    // --- Saved Theme Profiles ---
    fun getProfiles(): List<ThemeProfile> {
        val builtIn = listOf(
            ThemeProfile("prof_slate_kb", "1. Slate Glass · Khớp Bàn Phím", "slate_glass_kb", 84, 42, 82, 14, 64, 90, 70, 0, IconShapeMode.SQUIRCLE.name, GlyphStyle.MUTED_BRAND.name),
            ThemeProfile("prof_slate_mono", "2. Slate Glass · Trắng Tinh", "slate_glass_mono", 84, 42, 84, 14, 64, 90, 66, 0, IconShapeMode.SQUIRCLE.name, GlyphStyle.WHITE_3D.name),
            ThemeProfile("prof_fullbleed", "3. Full-Bleed Gloss · Nguyên Bản", "full_bleed_gloss", 95, 12, 88, 14, 68, 90, 58, 0, IconShapeMode.SQUIRCLE.name, GlyphStyle.ORIGINAL_BRAND.name)
        )
        val raw = prefs.getString("custom_profiles_json", "").orEmpty()
        if (raw.isBlank()) return builtIn
        val custom = ArrayList<ThemeProfile>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                custom.add(
                    ThemeProfile(
                        id = o.optString("id", "custom_$i"),
                        name = o.optString("name", "Hồ sơ ${i + 1}"),
                        presetId = o.optString("presetId", "coloros_fresh"),
                        panelOpacityPct = o.optInt("opacity", 62),
                        blurRadius = o.optInt("blur", 38),
                        borderGlowPct = o.optInt("glow", 72),
                        cornerDp = o.optInt("corner", 14),
                        glyphScalePct = o.optInt("scale", 64),
                        lightAngleDeg = o.optInt("angle", 135),
                        shadowDepthPct = o.optInt("shadow", 55),
                        prismaticStrengthPct = o.optInt("prism", 0),
                        shapeModeName = o.optString("shape", IconShapeMode.SQUIRCLE.name),
                        glyphStyleName = o.optString("glyph", GlyphStyle.ORIGINAL_BRAND.name)
                    )
                )
            }
        } catch (_: Throwable) {
        }
        return builtIn + custom
    }

    fun saveCurrentAsProfile(name: String) {
        val raw = prefs.getString("custom_profiles_json", "").orEmpty()
        val arr = try { if (raw.isBlank()) JSONArray() else JSONArray(raw) } catch (_: Throwable) { JSONArray() }
        val o = JSONObject().apply {
            put("id", "custom_${System.currentTimeMillis()}")
            put("name", name.trim().ifEmpty { "Hồ sơ kính mới" })
            put("presetId", activePresetId)
            put("opacity", panelOpacityPct)
            put("blur", glassBlurRadius)
            put("glow", borderGlowPct)
            put("corner", cornerDp)
            put("scale", glyphScalePct)
            put("angle", lightAngleDeg)
            put("shadow", shadowDepthPct)
            put("prism", prismaticStrengthPct)
            put("shape", shapeMode.name)
            put("glyph", glyphStyle.name)
        }
        arr.put(o)
        prefs.edit().putString("custom_profiles_json", arr.toString()).apply()
    }

    fun applyProfile(profile: ThemeProfile) {
        prefs.edit()
            .putString("active_preset_id", profile.presetId)
            .putInt("panel_opacity_pct", profile.panelOpacityPct)
            .putInt("glass_blur_radius", profile.blurRadius)
            .putInt("border_glow_pct", profile.borderGlowPct)
            .putInt("corner_dp", profile.cornerDp)
            .putInt("glyph_scale_pct", profile.glyphScalePct)
            .putInt("light_angle_deg", profile.lightAngleDeg)
            .putInt("shadow_depth_pct", profile.shadowDepthPct)
            .putInt("prismatic_strength_pct", profile.prismaticStrengthPct)
            .putString("shape_mode", profile.shapeModeName)
            .putString("glyph_style", profile.glyphStyleName)
            .apply()
    }

    // --- Widget Bindings ---
    fun setWidgetPackage(widgetId: Int, packageName: String, customLabel: String = "") {
        prefs.edit()
            .putString("widget_pkg_$widgetId", packageName)
            .putString("widget_lbl_$widgetId", customLabel)
            .apply()
    }

    fun getWidgetPackage(widgetId: Int): String? = prefs.getString("widget_pkg_$widgetId", null)
    fun getWidgetLabel(widgetId: Int): String = prefs.getString("widget_lbl_$widgetId", "") ?: ""

    fun removeWidgetBinding(widgetId: Int) {
        prefs.edit().remove("widget_pkg_$widgetId").remove("widget_lbl_$widgetId").apply()
    }

    fun saveFolderPackages(packages: List<String>) {
        prefs.edit().putString("glass_folder_packages", packages.take(4).joinToString(",")).apply()
    }

    fun getFolderPackages(): List<String> {
        val raw = prefs.getString("glass_folder_packages", "").orEmpty()
        return raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(4)
    }

    var slateWidgetPackage: String
        get() = prefs.getString("slate_widget_pkg", "") ?: ""
        set(v) = prefs.edit().putString("slate_widget_pkg", v.trim()).apply()

    var slateWidgetLabel: String
        get() = prefs.getString("slate_widget_label", "") ?: ""
        set(v) = prefs.edit().putString("slate_widget_label", v.trim()).apply()

    companion object {
        const val PREFS_NAME = "coloros17_icon_prefs_stable"
    }
}
