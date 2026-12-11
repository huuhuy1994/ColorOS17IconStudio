package com.example.coloros17icon

import com.example.coloros17icon.core.apply.AppFilterXmlBuilder
import com.example.coloros17icon.core.apply.GlassSlateWidgetProvider
import com.example.coloros17icon.core.render.GlassMath
import com.example.coloros17icon.core.render.GlobalCategoryPalette
import com.example.coloros17icon.core.render.GlyphStyle
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.render.PresetGroup
import com.example.coloros17icon.core.storage.ThemeBridgeBackupManager
import com.example.coloros17icon.core.update.InAppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ColorOS17IconStudioTest {

    @Test
    fun squircleGeometryIsSymmetricAndBounded() {
        val pts = GlassMath.generateSquirclePoints(cx = 256f, cy = 256f, rx = 200f, ry = 200f, exponent = 4.4f, steps = 144)
        assertEquals(144, pts.size)
        for (p in pts) {
            assertTrue("X out of bounds: ${p.x}", p.x in 55.9f..456.1f)
            assertTrue("Y out of bounds: ${p.y}", p.y in 55.9f..456.1f)
        }
    }

    @Test
    fun curatedV32CatalogMatchesKeyboardAndPlanA() {
        assertEquals(5, PresetCatalog.presets.size)
        val slate = PresetCatalog.findById("slate_glass_kb")
        assertEquals("slate_glass_kb", slate.id)
        assertTrue(slate.isSmokedSlate)
        assertTrue(slate.topEdgeSpecular)
        assertEquals(GlyphStyle.MUTED_BRAND, slate.glyphStyle)
        assertEquals("#2C374A", slate.overrideBgStart)
        assertEquals("#1B2433", slate.overrideBgEnd)

        val clear = PresetCatalog.findById("liquid_clear_v3")
        assertEquals("liquid_clear_v3", clear.id)
        assertTrue(clear.topEdgeSpecular)
        assertTrue(PresetCatalog.presets.any { it.group == PresetGroup.KEYBOARD_SYNC })
    }

    @Test
    fun globalCategoryPaletteHarmonizesBrandAndNeutralColors() {
        assertTrue(GlobalCategoryPalette.isNeutralColor(0xFF1A1A1A.toInt()))
        assertFalse(GlobalCategoryPalette.isNeutralColor(0xFF2F80ED.toInt()))
        val darkPair = GlobalCategoryPalette.harmonizeBrandGlass(0xFF2F80ED.toInt(), isDarkGlass = true)
        assertFalse(GlassMath.isLightColor(darkPair.endArgb))
    }

    @Test
    fun themeBridgeMapsKeyboardBackupDirectlyToSlateGlass() {
        val kbJson = """
            {
              "theme_mode": 2,
              "glass_preset": 3,
              "panel_opacity_pct": 52,
              "glass_blur_radius": 45,
              "border_glow_pct": 78,
              "key_corner_dp": 14,
              "accent_preset_index": 0,
              "custom_accent_hex": "#2E3A4E"
            }
        """.trimIndent()
        val parsed = ThemeBridgeBackupManager.parseAnyThemeJson(kbJson)
        assertNotNull(parsed)
        assertEquals("COLOROS17_KEYBOARD", parsed!!.sourceType)
        assertEquals("slate_glass_kb", parsed.presetId)
    }

    @Test
    fun slateWidgetFormatsVietnameseShortDateCleanly() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10) }
        assertEquals("Th 5, 10/12", GlassSlateWidgetProvider.formatVietnameseShortDate(cal))
    }

    @Test
    fun updaterAndAppFilterHelpersWork() {
        assertEquals(30205, InAppUpdateManager.parseVersionCodeFromTag("v3.2.5"))
        assertEquals("huydev/ColorOS17IconStudio", InAppUpdateManager.normalizeRepoSlug("https://github.com/huydev/ColorOS17IconStudio/"))
        val xml = AppFilterXmlBuilder.buildAppFilterXml(
            listOf(AppFilterXmlBuilder.Entry("com.zing.zalo", "com.zing.zalo.ui.ZaloActivity", "com_zing_zalo"))
        )
        assertTrue(xml.contains("ComponentInfo{com.zing.zalo/com.zing.zalo.ui.ZaloActivity}"))
    }
}
