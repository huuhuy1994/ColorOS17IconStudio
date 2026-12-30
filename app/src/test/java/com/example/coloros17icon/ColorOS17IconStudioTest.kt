package com.example.coloros17icon

import com.example.coloros17icon.core.apps.InstalledAppsRepository
import com.example.coloros17icon.core.pack.AppFilterXmlBuilder
import com.example.coloros17icon.core.pack.BinaryXml
import com.example.coloros17icon.core.pack.IconCatalog
import com.example.coloros17icon.core.render.GlassMath
import com.example.coloros17icon.core.render.GlyphStyle
import com.example.coloros17icon.core.render.IconRenderStrategy
import com.example.coloros17icon.core.render.LiquidIconRenderer
import com.example.coloros17icon.core.render.MonoGlyph
import com.example.coloros17icon.core.render.PresetCatalog
import com.example.coloros17icon.core.storage.IconSource
import com.example.coloros17icon.core.storage.IconStudioPrefs
import com.example.coloros17icon.core.storage.PerAppOverride
import com.example.coloros17icon.core.storage.ThemeBridgeBackupManager
import com.example.coloros17icon.core.update.InAppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Calendar
import javax.xml.parsers.DocumentBuilderFactory

class ColorOS17IconStudioTest {

    private val main = File("src/main")
    private fun xml(path: String) = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(main, path)).documentElement
    private fun items(path: String, tag: String) = xml(path).getElementsByTagName(tag).let { n -> List(n.length) { n.item(it).attributes } }
    private val drawables = File(main, "res/drawable-nodpi").list()!!.map { it.substringBeforeLast('.') }.toSet()
    private val catalog = IconCatalog.parseEntries(File(main, "assets/catalog.json").readText())

    // ---------------------------------------------------------------- logo một màu

    private val red = 0xFFFF0000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private fun paint(color: (dx: Int, dy: Int, r: Double) -> Int) = IntArray(96 * 96) {
        val dx = it % 96 - 48
        val dy = it / 96 - 48
        color(dx, dy, Math.hypot(dx.toDouble(), dy.toDouble()))
    }
    private fun IntArray.solidAt(dx: Int, dy: Int) = this[(48 + dy) * 96 + 48 + dx] ushr 24 > 200
    private fun play(dx: Int, dy: Int) = dx in -6..12 && Math.abs(dy) <= (12 - dx) * 0.7

    @Test
    fun oneColorLogoKeepsDetailsInsideSolidDisc() {
        // Đĩa đỏ, vòng trắng, nút phát trắng như YouTube Music.
        val logo = paint { dx, dy, r -> if (r > 48) 0 else if (r in 26.0..31.0 || play(dx, dy)) white else red }
        val cut = MonoGlyph.cut(logo, 96, 96)!!
        assertTrue(cut.solidAt(40, 0) && cut.solidAt(0, 20))
        assertFalse(cut.solidAt(28, 0) || cut.solidAt(0, 0))
        // Cùng logo nhưng chỉ có vòng trắng ngoài cùng, trên nền đỏ: phần đỏ là nền, vòng và nút phát phải còn.
        val ring = paint { dx, dy, r -> if (r > 48) 0 else if (r >= 40 || play(dx, dy)) white else red }
        val open = MonoGlyph.cut(ring, 96, 96, red)!!
        assertTrue(open.solidAt(43, 0) && open.solidAt(0, 0))
        assertFalse(open.solidAt(25, 0))
        // Hai sắc xanh đậm nhạt, không có nét trắng nào.
        val tonal = paint { dx, dy, r -> if (r > 48) 0 else if (play(dx, dy)) 0xFF113388.toInt() else 0xFF77AAFF.toInt() }
        assertFalse(MonoGlyph.cut(tonal, 96, 96)!!.solidAt(0, 0))
    }

    @Test
    fun oneColorLogoLeavesOtherLogosAlone() {
        val colors = intArrayOf(0xFFEA4335.toInt(), 0xFF4285F4.toInt(), 0xFFFBBC05.toInt(), 0xFF34A853.toInt())
        assertNull(MonoGlyph.cut(paint { dx, dy, r -> if (r > 48) 0 else colors[(if (dx < 0) 0 else 1) + (if (dy < 0) 0 else 2)] }, 96, 96))
        assertNull(MonoGlyph.cut(paint { _, _, r -> if (r > 48) 0 else white }, 96, 96, red))
        // Nét chính màu trắng có viền màu mảnh.
        assertNull(MonoGlyph.cut(paint { _, _, r -> if (r > 48) 0 else if (r > 41) red else white }, 96, 96))
    }

    // ---------------------------------------------------------------- gói icon

    @Test
    fun everyMappedIconExistsAndNothingIsMappedTwice() {
        val rows = items("res/xml/appfilter.xml", "item")
        assertTrue("Quá ít ánh xạ: ${rows.size}", rows.size >= 3500)
        val comps = rows.map { it.getNamedItem("component").nodeValue }
        assertEquals("Ánh xạ trùng", comps.size, comps.toSet().size)
        rows.forEach {
            val c = it.getNamedItem("component").nodeValue
            assertTrue(c, Regex("ComponentInfo\\{[\\w.]+/[\\w.$]+\\}").matches(c))
            assertTrue("Thiếu ảnh ${it.getNamedItem("drawable").nodeValue}", it.getNamedItem("drawable").nodeValue in drawables)
        }
        listOf("iconback", "iconmask", "iconupon").forEach { assertTrue(it in drawables) }
        (1..31).forEach { assertTrue("ic_calendar_$it" in drawables) }
    }

    @Test
    fun catalogMatchesDrawableListAndAssets() {
        val listed = items("res/xml/drawable.xml", "item").map { it.getNamedItem("drawable").nodeValue }
        assertEquals(catalog.map { it.drawableName }.toSet(), listed.toSet())
        assertEquals(listed.size, listed.toSet().size)
        catalog.forEach { assertTrue(it.drawableName, it.drawableName in drawables) }
        catalog.filterNot { it.key == "google_calendar" }.forEach { assertTrue(it.glyphName, it.glyphName in drawables) }
        assertEquals(File(main, "assets/appfilter.xml").readText(), File(main, "res/xml/appfilter.xml").readText())
        assertEquals(File(main, "assets/drawable.xml").readText(), File(main, "res/xml/drawable.xml").readText())
    }

    @Test
    fun knownScreensAndUnknownScreensFindTheRightIcon() {
        val comps = Regex("component=\"ComponentInfo\\{([^}]+)\\}\" drawable=\"ic_app_([a-z0-9_]+)\"")
            .findAll(File(main, "res/xml/appfilter.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val data = IconCatalog.Data(catalog, comps)
        // Icon mùa lễ và icon thay đổi được trong ứng dụng.
        assertEquals("green_sm", data.find("com.gsm.customer", "com.gsm.customer.launcher.Christmas")?.key)
        listOf("Slate", "Emerald", "Crystal").forEach {
            assertEquals("dialer17", data.find("com.example.coloros17dialer", "com.example.coloros17dialer.Launcher${it}Glass")?.key)
        }
        assertEquals("sim_1", data.find("com.android.stk", "com.android.stk.OplusStkLauncherActivity1")?.key)
        assertEquals("sim_2", data.find("com.android.stk", "com.android.stk.OplusStkLauncherActivity2")?.key)
        // Tên màn hình chưa từng gặp: khớp theo tên gói.
        assertEquals("sim_toolkit", data.find("com.android.stk", "com.android.stk.TenLa")?.key)
        assertEquals("camera", data.find("com.android.gallery3d", "com.android.camera.CameraMoi")?.key)
        assertEquals("gallery", data.find("com.android.gallery3d", "com.android.gallery3d.app.Moi")?.key)
        assertEquals("ocb", data.find("vn.com.ocb.awe", "bat.ky.Man")?.key)
        // Mỗi gói chỉ được nhiều icon khi đã có luật phân biệt.
        val shared = catalog.flatMap { e -> e.packages.map { it to e.key } }.groupBy({ it.first }, { it.second }).filterValues { it.toSet().size > 1 }
        shared.values.forEach { ks -> assertTrue("$ks", ks.toSet() in setOf(setOf("phone", "contacts"), setOf("gallery", "camera"), setOf("sim_1", "sim_2", "sim_toolkit"))) }
    }

    @Test
    fun phoneAndContactsShareAPackageButKeepDifferentIcons() {
        val data = IconCatalog.Data(catalog, emptyMap())
        assertEquals("phone", data.find("com.android.contacts", "com.android.contacts.DialtactsActivityAlias")?.key)
        assertEquals("contacts", data.find("com.android.contacts", "com.android.contacts.PeopleActivityAlias")?.key)
        assertEquals("zalo", data.find("com.zing.zalo", "com.zing.zalo.ui.TenMoi")?.key)
        assertNull(data.find("com.khong.co", "A"))
    }

    @Test
    fun downloadedAppsUseTheRealLogoAndSystemAppsKeepTheDrawnIcon() {
        val data = IconCatalog.Data(catalog, emptyMap())
        fun choose(pkg: String, act: String = "A", ov: PerAppOverride? = null, real: Boolean = true) = data.choose(pkg, act, ov, real)?.key
        listOf("com.instagram.android", "com.netflix.mediaclient", "com.zing.zalo", "com.facebook.katana", "vn.com.ocb.awe").forEach {
            assertNotNull(it, data.find(it, "A"))
            assertNull(it, choose(it))
        }
        listOf("instagram", "netflix", "techcombank", "bidv", "vcb", "mbbank", "threads", "x_social", "gmail").forEach {
            assertTrue(it, catalog.single { e -> e.key == it }.usesRealLogo)
        }
        catalog.filter { it.category == "Hệ thống" }.forEach { assertFalse(it.key, it.usesRealLogo) }
        listOf("gg_phone", "gg_messages", "soluna", "linguaflow_kids").forEach { assertFalse(it, catalog.single { e -> e.key == it }.usesRealLogo) }
        assertEquals("settings", choose("com.android.settings"))
        assertEquals("phone", choose("com.android.contacts", "com.android.contacts.DialtactsActivityAlias"))
        // Tắt công tắc, chọn riêng từng ứng dụng và gán icon khác vẫn thắng mặc định.
        assertEquals("instagram", choose("com.instagram.android", real = false))
        assertEquals("instagram", choose("com.instagram.android", ov = PerAppOverride("k", source = IconSource.PACK)))
        assertEquals("camera", choose("com.instagram.android", ov = PerAppOverride("k", catalogKey = "camera")))
        assertNull(choose("com.android.settings", ov = PerAppOverride("k", source = IconSource.DEVICE)))
        assertNull(choose("com.khong.co"))
    }

    // ---------------------------------------------------------------- xuất gói

    @Test
    fun exportedDrawableNamesNeverCollide() {
        val names = AppFilterXmlBuilder.NameAllocator()
        val made = listOf(
            names.allocate("Điện thoại", "com.android.contacts"), names.allocate("Điện thoại", "com.android.contacts"),
            names.allocate("1688", "com.alibaba.wireless"), names.allocate("微信", "com.tencent.mm"))
        assertEquals(made.size, made.toSet().size)
        assertEquals("dien_thoai", made[0])
        made.forEach { assertTrue(it, Regex("[a-z][a-z0-9_]*").matches(it)) }
    }

    @Test
    fun appFilterTextIsWellFormedAndEscaped() {
        val tree = AppFilterXmlBuilder.appFilter(listOf(AppFilterXmlBuilder.Entry("a.b", "a.b.C\$D&\"", "x")), listOf("a.b/a.b.C" to "ic_calendar_"))
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(tree.toText().byteInputStream())
        assertEquals("ComponentInfo{a.b/a.b.C\$D&\"}", doc.getElementsByTagName("item").item(0).attributes.getNamedItem("component").nodeValue)
        assertEquals(1, doc.getElementsByTagName("calendar").length)
    }

    @Test
    fun binaryXmlHasConsistentChunks() {
        val tree = AppFilterXmlBuilder.appFilter(List(40) { AppFilterXmlBuilder.Entry("p$it", "p$it.Màn", "s%03d".format(it)) })
        val bytes = BinaryXml.encode(tree)
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(0x0003, buf.getShort(0).toInt())
        assertEquals(bytes.size, buf.getInt(4))
        var at = 8
        var open = 0
        var elements = 0
        while (at < bytes.size) {
            val size = buf.getInt(at + 4)
            assertEquals(0, size % 4)
            when (buf.getShort(at).toInt()) { 0x0102 -> { open++; elements++ }; 0x0103 -> open-- }
            at += size
        }
        assertEquals(bytes.size, at)
        assertEquals(0, open)
        assertEquals(1 + 4 + 40, elements)
    }

    // ---------------------------------------------------------------- cập nhật

    @Test
    fun updaterComparesVersionsInsteadOfUnrelatedCodes() {
        assertTrue(InAppUpdateManager.isNewer("v4.0.1", "4.0.0.36"))
        assertTrue(InAppUpdateManager.isNewer("v4.0.0.41", "4.0.0.39"))
        assertTrue(InAppUpdateManager.isNewer("v10.0", "9.9.9.900"))
        assertFalse(InAppUpdateManager.isNewer("v4.0.0", "4.0.0.36"))
        assertFalse(InAppUpdateManager.isNewer("v3.5.1", "4.0.0"))
        assertFalse(InAppUpdateManager.isNewer("ban-moi", "4.0.0"))
        assertEquals("huuhuy1994/ColorOS17IconStudio", InAppUpdateManager.normalizeRepoSlug("https://github.com/huuhuy1994/ColorOS17IconStudio/"))
    }

    // ---------------------------------------------------------------- cấu hình

    @Test
    fun perAppOverridesSurviveARoundTrip() {
        val full = PerAppOverride("a/b", 70, IconRenderStrategy.FLOATING_GLYPH, GlyphStyle.WHITE_3D, "Tên", "🎵", IconSource.DEVICE, "phone", true)
        val map = mapOf("a/b" to full, "c/d" to PerAppOverride("c/d"))
        val back = PerAppOverride.parseAll(PerAppOverride.toJson(map).toString())
        assertEquals(mapOf("a/b" to full), back)
        assertTrue(PerAppOverride.parseAll("không phải json").isEmpty())
        // Bản 3.x luôn ghi scale, label, emoji.
        val old = PerAppOverride.parseAll("""{"com.x":{"scale":80,"label":"","emoji":""}}""").getValue("com.x")
        assertEquals(80, old.scalePct)
        assertNull(old.catalogKey)
    }

    @Test
    fun profilesPointingToRemovedPresetsStillOpen() {
        val p = IconStudioPrefs.parseProfiles("""[{"id":"x","name":"Cũ","presetId":"coloros_fresh","opacity":62}]""").single()
        assertEquals(PresetCatalog.DEFAULT_ID, PresetCatalog.findById(p.presetId).id)
        assertEquals(62, p.panelOpacityPct)
        assertEquals(listOf(p), IconStudioPrefs.parseProfiles(IconStudioPrefs.profilesToJson(listOf(p)).toString()))
    }

    @Test
    fun keyboardBackupMapsOnlyToPresetsThatExist() {
        for (preset in 0..6) for (mode in 0..2) {
            val s = ThemeBridgeBackupManager.parseAnyThemeJson("""{"theme_mode":$mode,"glass_preset":$preset,"key_corner_dp":14}""")
            assertNotNull(s)
            assertEquals(ThemeBridgeBackupManager.SourceType.COLOROS17_KEYBOARD, s!!.sourceType)
            assertTrue(s.presetId, PresetCatalog.exists(s.presetId))
        }
        assertNull(ThemeBridgeBackupManager.parseAnyThemeJson("""{"khac":1}"""))
        assertNull(ThemeBridgeBackupManager.parseAnyThemeJson("hỏng"))
    }

    // ---------------------------------------------------------------- hình học, chữ

    @Test
    fun squircleStaysInsideItsBounds() {
        val pts = GlassMath.generateSquirclePoints(256f, 256f, 200f, 200f, GlassMath.cornerDpToSquircleExponent(12), 144)
        assertEquals(144, pts.size)
        pts.forEach { assertTrue(it.x in 55.9f..456.1f && it.y in 55.9f..456.1f) }
    }

    @Test
    fun searchIgnoresVietnameseMarks() {
        assertEquals("dien thoai", InstalledAppsRepository.fold("Điện Thoại"))
        assertEquals("thu vien anh", InstalledAppsRepository.fold("Thư viện ảnh"))
    }

    @Test
    fun weekdayFollowsTheCalendar() {
        val cal = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 28) }
        assertEquals("THỨ 2", LiquidIconRenderer.vietnameseWeekday(cal))
        cal.add(Calendar.DAY_OF_MONTH, 6)
        assertEquals("CN", LiquidIconRenderer.vietnameseWeekday(cal))
    }

    @Test
    fun presetIdsAreUniqueAndKeepOldOnes() {
        val ids = PresetCatalog.presets.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        listOf("slate_glass_kb", "slate_glass_mono", "full_bleed_gloss", "dynamic_monet").forEach { assertTrue(it, it in ids) }
    }
}
