package com.example.coloros17icon.core.storage

import com.example.coloros17icon.core.render.GlobalCategoryPalette
import org.json.JSONObject

/**
 * Pure Kotlin JSON serializer/deserializer supporting BOTH:
 * 1) Full ColorOS 17 Icon Studio backup/restore
 * 2) Direct 1-tap JSON Theme Bridge import from ColorOS 17 Liquid Glass Keyboard!
 */
object ThemeBridgeBackupManager {

    data class ImportedThemeState(
        val sourceType: String, // "ICON_STUDIO" or "COLOROS17_KEYBOARD"
        val presetId: String,
        val panelOpacityPct: Int,
        val blurRadius: Int,
        val borderGlowPct: Int,
        val cornerDp: Int,
        val customAccentHex: String,
        val useCustomAccent: Boolean,
        val appUiThemeMode: Int
    )

    fun exportStudioJson(prefs: IconStudioPrefs): String {
        val root = JSONObject()
        root.put("schema", "coloros17_icon_studio_v1")
        root.put("active_preset_id", prefs.activePresetId)
        root.put("light_sync_preset_id", prefs.lightSyncPresetId)
        root.put("dark_sync_preset_id", prefs.darkSyncPresetId)
        root.put("app_ui_theme_mode", prefs.appUiThemeMode)
        root.put("panel_opacity_pct", prefs.panelOpacityPct)
        root.put("glass_blur_radius", prefs.glassBlurRadius)
        root.put("border_glow_pct", prefs.borderGlowPct)
        root.put("corner_dp", prefs.cornerDp)
        root.put("glyph_scale_pct", prefs.glyphScalePct)
        root.put("light_angle_deg", prefs.lightAngleDeg)
        root.put("shadow_depth_pct", prefs.shadowDepthPct)
        root.put("prismatic_strength_pct", prefs.prismaticStrengthPct)
        root.put("shape_mode", prefs.shapeMode.name)
        root.put("glyph_style", prefs.glyphStyle.name)
        root.put("custom_accent_hex", prefs.customAccentHex)
        root.put("use_custom_accent", prefs.useCustomAccent)
        root.put("auto_day_night_sync", prefs.autoDayNightSync)
        root.put("wallpaper_caustics_enabled", prefs.wallpaperCausticsEnabled)
        root.put("power_saver_acrylic_enabled", prefs.powerSaverAcrylicEnabled)
        root.put("export_resolution_px", prefs.exportResolutionPx)
        root.put("github_update_repo", prefs.githubUpdateRepo)
        return root.toString(2)
    }

    /**
     * Parses either an Icon Studio JSON backup OR a ColorOS 17 Liquid Glass Keyboard JSON backup.
     */
    fun parseAnyThemeJson(rawJson: String): ImportedThemeState? {
        return try {
            val obj = JSONObject(rawJson)
            if (obj.optString("schema").startsWith("coloros17_icon_studio")) {
                ImportedThemeState(
                    sourceType = "ICON_STUDIO",
                    presetId = obj.optString("active_preset_id", "liquid_clear_v3"),
                    panelOpacityPct = obj.optInt("panel_opacity_pct", 62).coerceIn(10, 95),
                    blurRadius = obj.optInt("glass_blur_radius", 38).coerceIn(0, 80),
                    borderGlowPct = obj.optInt("border_glow_pct", 72).coerceIn(0, 100),
                    cornerDp = obj.optInt("corner_dp", 14).coerceIn(6, 18),
                    customAccentHex = obj.optString("custom_accent_hex", "#2F80ED"),
                    useCustomAccent = obj.optBoolean("use_custom_accent", false),
                    appUiThemeMode = obj.optInt("app_ui_theme_mode", 0).coerceIn(0, 2)
                )
            } else if (obj.has("glass_preset") || obj.has("panel_opacity_pct") || obj.has("key_opacity_pct")) {
                // Direct bridge from ColorOS 17 Liquid Glass Keyboard JSON!
                val kbThemeMode = obj.optInt("theme_mode", 0).coerceIn(0, 2)
                val kbPreset = obj.optInt("glass_preset", 0)
                val mappedPreset = when (kbPreset) {
                    1 -> "porcelain_ice"
                    2 -> "glacier_blue"
                    3 -> "slate_glass_kb"
                    4 -> "aurora_lavender"
                    else -> if (kbThemeMode == 2) "slate_glass_kb" else "liquid_clear_v3"
                }
                val accentIdx = obj.optInt("accent_preset_index", 0)
                val hexFromKb = obj.optString("custom_accent_hex", "").ifBlank {
                    GlobalCategoryPalette.unifiedAccentSwatches.getOrNull(accentIdx)?.startHex ?: "#2E3A4E"
                }
                ImportedThemeState(
                    sourceType = "COLOROS17_KEYBOARD",
                    presetId = mappedPreset,
                    panelOpacityPct = obj.optInt("panel_opacity_pct", 55).coerceIn(10, 95),
                    blurRadius = obj.optInt("glass_blur_radius", 45).coerceIn(0, 80),
                    borderGlowPct = obj.optInt("border_glow_pct", 70).coerceIn(0, 100),
                    cornerDp = obj.optInt("key_corner_dp", 14).coerceIn(6, 18),
                    customAccentHex = hexFromKb,
                    useCustomAccent = true,
                    appUiThemeMode = kbThemeMode
                )
            } else {
                null
            }
        } catch (_: Throwable) {
            null
        }
    }

    fun applyImportedState(prefs: IconStudioPrefs, state: ImportedThemeState) {
        prefs.activePresetId = state.presetId
        prefs.panelOpacityPct = state.panelOpacityPct
        prefs.glassBlurRadius = state.blurRadius
        prefs.borderGlowPct = state.borderGlowPct
        prefs.cornerDp = state.cornerDp
        prefs.customAccentHex = state.customAccentHex
        prefs.useCustomAccent = state.useCustomAccent
        prefs.appUiThemeMode = state.appUiThemeMode
    }
}
