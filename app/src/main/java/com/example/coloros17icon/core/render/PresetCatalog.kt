package com.example.coloros17icon.core.render

/** Cách dựng nền kính của một kiểu icon. */
enum class TileStyle { FLUID, CLEAR, SLATE, GLOSS, MONET }

enum class GlyphStyle(val label: String) {
    ORIGINAL_BRAND("Màu gốc"),
    MUTED_BRAND("Màu dịu"),
    WHITE_3D("Trắng kính"),
    MONO_TINT("Đơn sắc")
}

enum class IconShapeMode(val label: String) {
    SQUIRCLE("Bo G2 ColorOS"),
    SOFT_ROUNDED("Bo mềm"),
    CUSHION_3D("Gối tròn"),
    CIRCLE("Tròn")
}

data class GlassPreset(
    val id: String,
    val name: String,
    val shortName: String,
    val description: String,
    val style: TileStyle,
    val isDark: Boolean,
    val panelOpacity: Int,          // 10..100
    val blurRadius: Int,            // 0..80: độ sương của mặt kính
    val borderGlowPct: Int,         // 0..100: viền contour glow
    val cornerDp: Int = 12,         // 6..18
    val shapeMode: IconShapeMode = IconShapeMode.SQUIRCLE,
    val glyphStyle: GlyphStyle = GlyphStyle.ORIGINAL_BRAND,
    val glyphScalePct: Int = 66,
    val shadowDepthPct: Int = 50,
    val prismaticStrengthPct: Int = 0,
    val bgTop: String? = null,
    val bgBottom: String? = null
)

object PresetCatalog {

    const val DEFAULT_ID = "fluid_glass_17"

    val presets: List<GlassPreset> = listOf(
        GlassPreset(
            id = DEFAULT_ID,
            name = "Fluid Glass · ColorOS 17",
            shortName = "Fluid 17",
            description = "Kính màu phát sáng, biểu tượng hai lớp, viền contour glow",
            style = TileStyle.FLUID, isDark = false,
            panelOpacity = 100, blurRadius = 20, borderGlowPct = 90
        ),
        GlassPreset(
            id = "clear_glass_17",
            name = "Clear Glass · Kính trong",
            shortName = "Kính trong",
            description = "Mặt kính trong suốt, nhìn xuyên hình nền",
            style = TileStyle.CLEAR, isDark = true,
            panelOpacity = 30, blurRadius = 34, borderGlowPct = 100,
            glyphStyle = GlyphStyle.WHITE_3D, shadowDepthPct = 34
        ),
        GlassPreset(
            id = "slate_glass_kb",
            name = "Slate Glass · Khớp bàn phím",
            shortName = "Slate màu",
            description = "Kính xanh than của ColorOS17 Keyboard, biểu tượng giữ màu dịu",
            style = TileStyle.SLATE, isDark = true,
            panelOpacity = 94, blurRadius = 42, borderGlowPct = 82,
            glyphStyle = GlyphStyle.MUTED_BRAND, shadowDepthPct = 62,
            bgTop = "#3B485E", bgBottom = "#1B2433"
        ),
        GlassPreset(
            id = "slate_glass_mono",
            name = "Slate Glass · Trắng tinh",
            shortName = "Slate trắng",
            description = "Kính xanh than, biểu tượng trắng tối giản",
            style = TileStyle.SLATE, isDark = true,
            panelOpacity = 94, blurRadius = 42, borderGlowPct = 84,
            glyphStyle = GlyphStyle.WHITE_3D, shadowDepthPct = 60,
            bgTop = "#3B485E", bgBottom = "#1B2433"
        ),
        GlassPreset(
            id = "full_bleed_gloss",
            name = "Nguyên bản phủ kính",
            shortName = "Nguyên bản",
            description = "Giữ nguyên logo thật tràn khung, thêm lớp kính và viền sáng",
            style = TileStyle.GLOSS, isDark = false,
            panelOpacity = 100, blurRadius = 12, borderGlowPct = 88
        ),
        GlassPreset(
            id = "dynamic_monet",
            name = "Theo hình nền",
            shortName = "Hình nền",
            description = "Nền kính lấy màu từ hình nền đang dùng",
            style = TileStyle.MONET, isDark = false,
            panelOpacity = 92, blurRadius = 30, borderGlowPct = 88,
            glyphStyle = GlyphStyle.WHITE_3D
        )
    )

    fun exists(id: String): Boolean = presets.any { it.id == id }

    fun findById(id: String): GlassPreset = presets.firstOrNull { it.id == id } ?: presets.first()
}
