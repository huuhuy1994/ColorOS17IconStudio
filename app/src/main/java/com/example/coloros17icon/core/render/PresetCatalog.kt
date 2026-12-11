package com.example.coloros17icon.core.render

enum class PresetGroup(val title: String) {
    KEYBOARD_SYNC("Đồng bộ Bàn phím ColorOS 17"),
    CRYSTAL_CLEAR("Kính Trong Suốt & Nguyên Bản")
}

enum class GlyphStyle(val label: String) {
    MUTED_BRAND("Màu dịu (-22%)"),
    WHITE_3D("Trắng tinh 3D"),
    ORIGINAL_BRAND("Màu gốc"),
    MONO_TINT("Đơn sắc")
}

enum class IconShapeMode(val label: String) {
    SQUIRCLE("Squircle ColorOS"),
    CUSHION_3D("Thấu kính 3D"),
    CIRCLE("Tròn"),
    SOFT_ROUNDED("Bo mềm")
}

data class GlassPreset(
    val id: String,
    val name: String,
    val shortName: String,
    val group: PresetGroup,
    val description: String,
    val isDark: Boolean,
    val panelOpacity: Int,       // 10..95
    val blurRadius: Int,         // 0..80
    val borderGlowPct: Int,      // 0..100
    val cornerDp: Int,           // 6..18
    val shapeMode: IconShapeMode = IconShapeMode.SQUIRCLE,
    val useBrandGradient: Boolean = true,
    val useDynamicWallpaper: Boolean = false,
    val overrideBgStart: String? = null,
    val overrideBgEnd: String? = null,
    val glyphStyle: GlyphStyle = GlyphStyle.MUTED_BRAND,
    val isNeonEdge: Boolean = false,
    val isPrismCrystal: Boolean = false,
    val prismaticStrengthPct: Int = 0,
    val shadowDepthPct: Int = 58,
    val isFullBleedGloss: Boolean = false,
    val isSmokedSlate: Boolean = false,
    val topEdgeSpecular: Boolean = true
)

/**
 * Curated 5-Preset Studio Catalog (v3.2):
 * Trimmed redundant legacy styles to focus strictly on the 2 Keyboard-Matched Flagship styles
 * plus clean utility modes.
 */
object PresetCatalog {

    val presets: List<GlassPreset> = listOf(
        GlassPreset(
            id = "slate_glass_kb",
            name = "Slate Glass · Khớp Bàn Phím",
            shortName = "✦ Slate Bàn Phím",
            group = PresetGroup.KEYBOARD_SYNC,
            description = "Kính xanh than khói mịn (#2C374A → #1B2433), viền sáng mép trên & màu logo dịu (-22%)",
            isDark = true,
            panelOpacity = 84,
            blurRadius = 42,
            borderGlowPct = 82,
            cornerDp = 14,
            shapeMode = IconShapeMode.SQUIRCLE,
            useBrandGradient = false,
            overrideBgStart = "#2C374A",
            overrideBgEnd = "#1B2433",
            glyphStyle = GlyphStyle.MUTED_BRAND,
            shadowDepthPct = 70,
            isSmokedSlate = true,
            topEdgeSpecular = true
        ),
        GlassPreset(
            id = "slate_glass_mono",
            name = "Slate Glass · Trắng Tinh",
            shortName = "✦ Slate Trắng",
            group = PresetGroup.KEYBOARD_SYNC,
            description = "Nền kính xanh than khói khớp bàn phím + biểu tượng trắng tinh 100% tối giản",
            isDark = true,
            panelOpacity = 84,
            blurRadius = 42,
            borderGlowPct = 84,
            cornerDp = 14,
            shapeMode = IconShapeMode.SQUIRCLE,
            useBrandGradient = false,
            overrideBgStart = "#2C374A",
            overrideBgEnd = "#1B2433",
            glyphStyle = GlyphStyle.WHITE_3D,
            shadowDepthPct = 66,
            isSmokedSlate = true,
            topEdgeSpecular = true
        ),
        GlassPreset(
            id = "liquid_clear_v3",
            name = "Liquid Clear · Thủy Tinh",
            shortName = "✦ Liquid Clear",
            group = PresetGroup.CRYSTAL_CLEAR,
            description = "Thủy tinh trong suốt không màu kiểu VisionOS, viền sáng mép trên, tôn trọn hình nền",
            isDark = false,
            panelOpacity = 30,
            blurRadius = 24,
            borderGlowPct = 94,
            cornerDp = 14,
            shapeMode = IconShapeMode.SQUIRCLE,
            useBrandGradient = false,
            overrideBgStart = "#F5FAFF",
            overrideBgEnd = "#DCE8F6",
            glyphStyle = GlyphStyle.WHITE_3D,
            shadowDepthPct = 46,
            topEdgeSpecular = true
        ),
        GlassPreset(
            id = "full_bleed_gloss",
            name = "Full-Bleed Gloss · Nguyên Bản",
            shortName = "Full-Bleed",
            group = PresetGroup.CRYSTAL_CLEAR,
            description = "Giữ 100% màu logo gốc tràn viền, phủ men kính bóng & viền sáng mép trên",
            isDark = false,
            panelOpacity = 95,
            blurRadius = 12,
            borderGlowPct = 88,
            cornerDp = 14,
            shapeMode = IconShapeMode.SQUIRCLE,
            useBrandGradient = false,
            glyphStyle = GlyphStyle.ORIGINAL_BRAND,
            shadowDepthPct = 58,
            isFullBleedGloss = true,
            topEdgeSpecular = true
        ),
        GlassPreset(
            id = "dynamic_monet",
            name = "Dynamic Monet · Hình Nền",
            shortName = "Dynamic",
            group = PresetGroup.CRYSTAL_CLEAR,
            description = "Tự trích xuất bảng màu từ hình nền điện thoại đang dùng",
            isDark = false,
            panelOpacity = 62,
            blurRadius = 40,
            borderGlowPct = 78,
            cornerDp = 14,
            useBrandGradient = false,
            useDynamicWallpaper = true,
            glyphStyle = GlyphStyle.ORIGINAL_BRAND,
            shadowDepthPct = 50,
            topEdgeSpecular = true
        )
    )

    fun findById(id: String): GlassPreset = presets.firstOrNull { it.id == id } ?: presets.first()
}
