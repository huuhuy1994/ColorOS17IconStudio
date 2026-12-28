package com.example.coloros17icon.core.storage

import com.example.coloros17icon.core.render.GlobalCategoryPalette
import com.example.coloros17icon.core.render.GlyphStyle
import com.example.coloros17icon.core.render.IconShapeMode
import com.example.coloros17icon.core.render.PresetCatalog
import org.json.JSONArray
import org.json.JSONObject

/**
 * Sao lưu đầy đủ cấu hình Icon Studio, và đọc được file sao lưu của ColorOS17 Keyboard để đồng bộ tông kính.
 */
object ThemeBridgeBackupManager {

    enum class SourceType { ICON_STUDIO, COLOROS17_KEYBOARD }

    data class ImportedThemeState(val sourceType: SourceType, val presetId: String, val values: JSONObject)

    private const val SCHEMA = "coloros17_icon_studio_v2"

    fun exportStudioJson(p: IconStudioPrefs): String = JSONObject()
        .put("schema", SCHEMA)
        .put("active_preset_id", p.activePresetId)
        .put("light_sync_preset_id", p.lightSyncPresetId)
        .put("dark_sync_preset_id", p.darkSyncPresetId)
        .put("app_ui_theme_mode", p.appUiThemeMode)
        .put("panel_opacity_pct", p.panelOpacityPct)
        .put("glass_blur_radius", p.glassBlurRadius)
        .put("border_glow_pct", p.borderGlowPct)
        .put("corner_dp", p.cornerDp)
        .put("glyph_scale_pct", p.glyphScalePct)
        .put("light_angle_deg", p.lightAngleDeg)
        .put("shadow_depth_pct", p.shadowDepthPct)
        .put("prismatic_strength_pct", p.prismaticStrengthPct)
        .put("shape_mode", p.shapeMode.name)
        .put("glyph_style", p.glyphStyle.name)
        .put("custom_accent_hex", p.customAccentHex)
        .put("use_custom_accent", p.useCustomAccent)
        .put("auto_day_night_sync", p.autoDayNightSync)
        .put("wallpaper_caustics_enabled", p.wallpaperCausticsEnabled)
        .put("power_saver_acrylic_enabled", p.powerSaverAcrylicEnabled)
        .put("auto_detect_new_apps", p.autoDetectNewApps)
        .put("widget_notification_dots", p.widgetNotificationDots)
        .put("real_logos_for_brands", p.realLogosForBrands)
        .put("export_resolution_px", p.exportResolutionPx)
        .put("github_update_repo", p.githubUpdateRepo)
        .put("folder_apps", JSONArray(p.folderApps))
        .put("slate_widget_pkg", p.slateWidgetPackage)
        .put("slate_widget_label", p.slateWidgetLabel)
        .put("per_app_overrides", PerAppOverride.toJson(p.getAllPerAppOverrides().mapValues { it.value.copy(hasCustomImage = false) }))
        .put("profiles", IconStudioPrefs.profilesToJson(p.getCustomProfiles()))
        .toString(2)

    fun parseAnyThemeJson(rawJson: String): ImportedThemeState? {
        val o = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        if (o.optString("schema").startsWith("coloros17_icon_studio")) {
            val id = o.optString("active_preset_id")
            return ImportedThemeState(SourceType.ICON_STUDIO, if (PresetCatalog.exists(id)) id else PresetCatalog.DEFAULT_ID, o)
        }
        if (!(o.has("glass_preset") || o.has("key_opacity_pct") || o.has("key_corner_dp"))) return null
        // Bàn phím: 1 sứ băng, 2 xanh băng, 3 slate, 4 tím cực quang; còn lại theo chế độ sáng/tối.
        val preset = when (o.optInt("glass_preset", 0)) {
            1, 2 -> "clear_glass_17"
            3 -> "slate_glass_kb"
            4 -> PresetCatalog.DEFAULT_ID
            else -> if (o.optInt("theme_mode", 0) == 1) "clear_glass_17" else "slate_glass_kb"
        }
        return ImportedThemeState(SourceType.COLOROS17_KEYBOARD, preset, o)
    }

    fun applyImportedState(p: IconStudioPrefs, s: ImportedThemeState) {
        val o = s.values
        p.applyPreset(PresetCatalog.findById(s.presetId))
        if (o.has("border_glow_pct")) p.borderGlowPct = o.optInt("border_glow_pct")
        if (s.sourceType == SourceType.COLOROS17_KEYBOARD) {
            // Độ mờ và độ nhoè của bàn phím tính cho mặt phím lớn, không áp thẳng cho icon. Chỉ lấy góc bo và màu nhấn.
            if (o.has("key_corner_dp")) p.cornerDp = o.optInt("key_corner_dp")
            val hex = o.optString("custom_accent_hex").ifBlank {
                GlobalCategoryPalette.unifiedAccentSwatches.getOrNull(o.optInt("accent_preset_index", -1))?.startHex.orEmpty()
            }
            if (hex.isNotBlank()) p.customAccentHex = hex
            if (o.has("theme_mode")) p.appUiThemeMode = o.optInt("theme_mode")
            return
        }
        fun int(key: String, set: (Int) -> Unit) { if (o.has(key)) set(o.optInt(key)) }
        fun bool(key: String, set: (Boolean) -> Unit) { if (o.has(key)) set(o.optBoolean(key)) }
        fun preset(key: String, set: (String) -> Unit) { o.optString(key).let { if (PresetCatalog.exists(it)) set(it) } }
        preset("light_sync_preset_id") { p.lightSyncPresetId = it }
        preset("dark_sync_preset_id") { p.darkSyncPresetId = it }
        int("app_ui_theme_mode") { p.appUiThemeMode = it }
        int("panel_opacity_pct") { p.panelOpacityPct = it }
        int("glass_blur_radius") { p.glassBlurRadius = it }
        int("corner_dp") { p.cornerDp = it }
        int("glyph_scale_pct") { p.glyphScalePct = it }
        int("light_angle_deg") { p.lightAngleDeg = it }
        int("shadow_depth_pct") { p.shadowDepthPct = it }
        int("prismatic_strength_pct") { p.prismaticStrengthPct = it }
        int("export_resolution_px") { p.exportResolutionPx = it }
        IconShapeMode.entries.firstOrNull { it.name == o.optString("shape_mode") }?.let { p.shapeMode = it }
        GlyphStyle.entries.firstOrNull { it.name == o.optString("glyph_style") }?.let { p.glyphStyle = it }
        o.optString("custom_accent_hex").ifBlank { null }?.let { p.customAccentHex = it }
        bool("use_custom_accent") { p.useCustomAccent = it }
        bool("auto_day_night_sync") { p.autoDayNightSync = it }
        bool("wallpaper_caustics_enabled") { p.wallpaperCausticsEnabled = it }
        bool("power_saver_acrylic_enabled") { p.powerSaverAcrylicEnabled = it }
        bool("auto_detect_new_apps") { p.autoDetectNewApps = it }
        bool("widget_notification_dots") { p.widgetNotificationDots = it }
        bool("real_logos_for_brands") { p.realLogosForBrands = it }
        o.optString("github_update_repo").ifBlank { null }?.let { p.githubUpdateRepo = it }
        o.optJSONArray("folder_apps")?.let { a -> p.folderApps = List(a.length()) { a.optString(it) } }
        if (o.has("slate_widget_pkg")) { p.slateWidgetPackage = o.optString("slate_widget_pkg"); p.slateWidgetLabel = o.optString("slate_widget_label") }
        o.optJSONObject("per_app_overrides")?.let { p.saveAllPerAppOverrides(PerAppOverride.parseAll(it.toString())) }
        o.optJSONArray("profiles")?.let { p.saveProfiles(IconStudioPrefs.parseProfiles(it.toString())) }
    }
}
