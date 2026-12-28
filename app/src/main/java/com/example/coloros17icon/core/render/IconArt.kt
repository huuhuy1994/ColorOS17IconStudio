package com.example.coloros17icon.core.render

import android.graphics.Bitmap

enum class IconTone { COLOR, LIGHT, DARK }

enum class IconRenderStrategy(val label: String) {
    FLOATING_GLYPH("Tách nét nổi"),
    FULL_BLEED_GLASS("Phủ kính nguyên khung")
}

/**
 * Nguyên liệu để dựng một icon.
 * [glyph] là nét đã tách nền; [artwork] là ảnh vuông tràn khung. Ít nhất một trong hai khác null.
 */
data class IconArt(
    val glyph: Bitmap?,
    /** Nét đã nằm đúng khung chuẩn của gói icon (không cần căn lại). */
    val framed: Boolean,
    val artwork: Bitmap?,
    val top: Int,
    val bottom: Int,
    val tone: IconTone,
    val isDarkGlyph: Boolean,
    val preferArtwork: Boolean,
    val sourceLabel: String
)
