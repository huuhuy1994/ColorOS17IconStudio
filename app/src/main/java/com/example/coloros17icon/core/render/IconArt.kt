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
    val sourceLabel: String,
    /** Màu nền phía sau [glyph]; null khi logo nằm trên nền trong suốt. */
    val ground: Int? = null
) {
    /** Nét dùng khi tô cả logo bằng một màu: chi tiết trong lòng hình đặc được khoét thủng để logo không thành khối trơn. */
    val flatGlyph: Bitmap? by lazy {
        val g = glyph ?: return@lazy null
        val px = IntArray(g.width * g.height).also { g.getPixels(it, 0, g.width, 0, 0, g.width, g.height) }
        MonoGlyph.cut(px, g.width, g.height, ground)?.let { Bitmap.createBitmap(it, g.width, g.height, Bitmap.Config.ARGB_8888) } ?: g
    }
}
