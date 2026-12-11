package com.example.coloros17icon.core.render

/**
 * Global category-aware color harmonizer + unified ColorOS 17 Keyboard accent swatches.
 * Pure Kotlin for deterministic JVM unit tests.
 */
object GlobalCategoryPalette {

    data class TintPair(val startArgb: Int, val endArgb: Int)

    data class AccentSwatch(
        val name: String,
        val startHex: String,
        val endHex: String
    )

    // Unified with ColorOS 17 Liquid Glass Keyboard accent tokens
    val unifiedAccentSwatches = listOf(
        AccentSwatch("Tối Graphite", "#2E3A4E", "#1D2636"),
        AccentSwatch("Đen Obsidian", "#161D2B", "#0B101A"),
        AccentSwatch("Xanh ColorOS", "#2F80ED", "#1D5FC4"),
        AccentSwatch("Xanh Băng", "#0EA5E9", "#0369A1"),
        AccentSwatch("Tím Cực Quang", "#8B5CF6", "#6D28D9"),
        AccentSwatch("Hồng Pha Lê", "#EC4899", "#BE185D"),
        AccentSwatch("Ngọc Lục Bảo", "#10B981", "#047857"),
        AccentSwatch("Vàng Hổ Phách", "#F59E0B", "#B45309")
    )

    fun fallbackTintForCategory(androidCategory: Int, isDarkGlass: Boolean): TintPair {
        val hexPair = when (androidCategory) {
            0 -> if (isDarkGlass) "#1E2235" to "#111322" else "#EDE9FE" to "#C4B5FD" // GAME
            1 -> if (isDarkGlass) "#261830" to "#150D1C" else "#FCE7F3" to "#F9A8D4" // AUDIO
            2 -> if (isDarkGlass) "#2D1820" to "#180C11" else "#FFE4E6" to "#FDA4AF" // VIDEO
            3 -> if (isDarkGlass) "#1A2636" to "#0E1622" else "#E0F2FE" to "#7DD3FC" // IMAGE
            4 -> if (isDarkGlass) "#142638" to "#0B1622" else "#DBEAFE" to "#93C5FD" // SOCIAL
            5 -> if (isDarkGlass) "#282218" to "#17130D" else "#FEF3C7" to "#FCD34D" // NEWS
            6 -> if (isDarkGlass) "#122B24" to "#091814" else "#D1FAE5" to "#6EE7B7" // MAPS
            7 -> if (isDarkGlass) "#1B2434" to "#101622" else "#E2E8F0" to "#CBD5E1" // PRODUCTIVITY
            else -> if (isDarkGlass) "#18202F" to "#0E131D" else "#EEF4FC" to "#D6E4F7"
        }
        return TintPair(
            GlassMath.parseHexColorOrNull(hexPair.first) ?: 0xFFEEF4FC.toInt(),
            GlassMath.parseHexColorOrNull(hexPair.second) ?: 0xFFD6E4F7.toInt()
        )
    }

    fun harmonizeBrandGlass(brandArgb: Int, isDarkGlass: Boolean): TintPair {
        return if (isDarkGlass) {
            val baseStart = 0xFF131926.toInt()
            val baseEnd = 0xFF0A0E17.toInt()
            TintPair(
                GlassMath.blendArgb(baseStart, brandArgb, 0.25f),
                GlassMath.blendArgb(baseEnd, brandArgb, 0.14f)
            )
        } else {
            val baseStart = 0xFFF8FBFF.toInt()
            val baseEnd = 0xFFEAF2FC.toInt()
            TintPair(
                GlassMath.blendArgb(baseStart, brandArgb, 0.17f),
                GlassMath.blendArgb(baseEnd, brandArgb, 0.35f)
            )
        }
    }

    fun isNeutralColor(argb: Int): Boolean {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return (maxOf(r, g, b) - minOf(r, g, b)) < 24
    }
}
