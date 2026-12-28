package com.example.coloros17icon.core.render

/** Màu nhấn dùng chung với ColorOS17 Keyboard. */
object GlobalCategoryPalette {

    data class AccentSwatch(
        val name: String,
        val startHex: String,
        val endHex: String
    )

    // Unified with ColorOS 17 Liquid Glass Keyboard accent tokens
    val unifiedAccentSwatches = listOf(
        AccentSwatch("Graphite", "#2E3A4E", "#1D2636"),
        AccentSwatch("Obsidian", "#161D2B", "#0B101A"),
        AccentSwatch("Xanh ColorOS", "#2F80ED", "#1D5FC4"),
        AccentSwatch("Xanh Băng", "#0EA5E9", "#0369A1"),
        AccentSwatch("Tím Cực Quang", "#8B5CF6", "#6D28D9"),
        AccentSwatch("Hồng Pha Lê", "#EC4899", "#BE185D"),
        AccentSwatch("Ngọc Lục Bảo", "#10B981", "#047857"),
        AccentSwatch("Vàng Hổ Phách", "#F59E0B", "#B45309")
    )

    fun isNeutralColor(argb: Int): Boolean {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return (maxOf(r, g, b) - minOf(r, g, b)) < 24
    }
}
