package com.example.coloros17icon.core.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import kotlin.math.abs
import kotlin.math.max

enum class IconRenderStrategy(val label: String) {
    FLOATING_GLYPH("Tách nền nổi 3D"),
    FULL_BLEED_GLASS("Phủ kính toàn khung")
}

data class NormalizedIconResult(
    val bitmap: Bitmap,
    val strategy: IconRenderStrategy,
    val brandColor: Int,
    val isDarkGlyph: Boolean,
    val sourceTierLabel: String
)

/**
 * 3-Tier Universal Global Sync Normalizer:
 * - Tier 1: AdaptiveIconDrawable foreground extraction
 * - Tier 2: Edge-Flood BFS background stripper for legacy/banking boxed icons
 * - Tier 3: Full-Bleed Artwork detector for games & rich illustrated tiles
 */
object UniversalIconNormalizer {

    private const val WORK_SIZE = 256

    fun extractAndNormalize(drawable: Drawable, isGameCategory: Boolean): NormalizedIconResult {
        // Tier 1: AdaptiveIconDrawable (Android 8+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val fg = drawable.foreground
            val bg = drawable.background
            if (fg != null && !isGameCategory) {
                val fgBmp = drawableToBitmap(fg, WORK_SIZE)
                val bgColor = bg?.let { extractDominantColor(drawableToBitmap(it, 64)) }
                    ?: extractDominantColor(fgBmp)
                val trimmed = trimTransparentBounds(fgBmp)
                val coverage = computeOpaqueRatio(trimmed)
                if (coverage < 0.88f) {
                    return NormalizedIconResult(
                        bitmap = trimmed,
                        strategy = IconRenderStrategy.FLOATING_GLYPH,
                        brandColor = bgColor,
                        isDarkGlyph = isMostlyDark(trimmed),
                        sourceTierLabel = "Tầng 1 · Tách Adaptive"
                    )
                }
            }
        }

        val fullBmp = drawableToBitmap(drawable, WORK_SIZE)
        val dominant = extractDominantColor(fullBmp)

        // Tier 3: Game / Full-Bleed complex artwork
        if (isGameCategory || isComplexFullBleedArtwork(fullBmp)) {
            return NormalizedIconResult(
                bitmap = fullBmp,
                strategy = IconRenderStrategy.FULL_BLEED_GLASS,
                brandColor = dominant,
                isDarkGlyph = false,
                sourceTierLabel = "Tầng 3 · Toàn khung Game"
            )
        }

        // Tier 2: Legacy boxed icon with uniform border color (banks, older apps)
        val cornerColor = detectUniformCornerColor(fullBmp)
        if (cornerColor != null) {
            val stripped = stripEdgeBackground(fullBmp, cornerColor, tolerance = 34)
            val trimmed = trimTransparentBounds(stripped)
            if (computeOpaqueRatio(trimmed) in 0.08f..0.85f) {
                return NormalizedIconResult(
                    bitmap = trimmed,
                    strategy = IconRenderStrategy.FLOATING_GLYPH,
                    brandColor = extractDominantColor(trimmed),
                    isDarkGlyph = isMostlyDark(trimmed),
                    sourceTierLabel = "Tầng 2 · Bóc nền Legacy"
                )
            }
        }

        val trimmed = trimTransparentBounds(fullBmp)
        return NormalizedIconResult(
            bitmap = trimmed,
            strategy = IconRenderStrategy.FLOATING_GLYPH,
            brandColor = dominant,
            isDarkGlyph = isMostlyDark(trimmed),
            sourceTierLabel = "Tầng 1 · Logo tách sẵn"
        )
    }

    fun normalizeCustomBitmap(bitmap: Bitmap): NormalizedIconResult {
        val scaled = Bitmap.createScaledBitmap(bitmap, WORK_SIZE, WORK_SIZE, true)
        val trimmed = trimTransparentBounds(scaled)
        return NormalizedIconResult(
            bitmap = trimmed,
            strategy = IconRenderStrategy.FLOATING_GLYPH,
            brandColor = extractDominantColor(trimmed),
            isDarkGlyph = isMostlyDark(trimmed),
            sourceTierLabel = "Ảnh PNG tùy chọn"
        )
    }

    fun drawableToBitmap(drawable: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(canvas)
        return bmp
    }

    private fun isComplexFullBleedArtwork(bmp: Bitmap): Boolean {
        val w = bmp.width
        val h = bmp.height
        val inset = max(2, w / 24)
        var opaqueEdgeCount = 0
        var totalSampled = 0
        val borderColors = ArrayList<Int>(160)

        for (i in inset until (w - inset) step 8) {
            val samples = intArrayOf(
                bmp.getPixel(i, inset),
                bmp.getPixel(i, h - 1 - inset),
                bmp.getPixel(inset, i),
                bmp.getPixel(w - 1 - inset, i)
            )
            for (px in samples) {
                totalSampled++
                if (Color.alpha(px) > 220) {
                    opaqueEdgeCount++
                    borderColors.add(px)
                }
            }
        }
        if (totalSampled == 0 || opaqueEdgeCount.toFloat() / totalSampled < 0.85f) return false

        var transitions = 0
        for (i in 1 until borderColors.size) {
            if (colorDistance(borderColors[i - 1], borderColors[i]) > 42) transitions++
        }
        return transitions > borderColors.size * 0.35f
    }

    private fun detectUniformCornerColor(bmp: Bitmap): Int? {
        val w = bmp.width
        val h = bmp.height
        val pad = max(2, w / 20)
        val corners = intArrayOf(
            bmp.getPixel(pad, pad),
            bmp.getPixel(w - 1 - pad, pad),
            bmp.getPixel(pad, h - 1 - pad),
            bmp.getPixel(w - 1 - pad, h - 1 - pad)
        )
        if (corners.any { Color.alpha(it) < 230 }) return null
        val ref = corners[0]
        return if (corners.all { colorDistance(ref, it) < 22 }) ref else null
    }

    private fun stripEdgeBackground(src: Bitmap, bgColor: Int, tolerance: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun enqueueIfBg(x: Int, y: Int) {
            val idx = y * w + x
            if (visited[idx]) return
            val px = pixels[idx]
            if (Color.alpha(px) < 20 || colorDistance(px, bgColor) <= tolerance) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            enqueueIfBg(x, 0)
            enqueueIfBg(x, h - 1)
        }
        for (y in 0 until h) {
            enqueueIfBg(0, y)
            enqueueIfBg(w - 1, y)
        }

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            if (x > 0) enqueueIfBg(x - 1, y)
            if (x < w - 1) enqueueIfBg(x + 1, y)
            if (y > 0) enqueueIfBg(x, y - 1)
            if (y < h - 1) enqueueIfBg(x, y + 1)
        }

        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun trimTransparentBounds(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if ((pixels[row + x] ushr 24) > 18) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX <= minX || maxY <= minY) return src
        val rect = Rect(minX, minY, maxX + 1, maxY + 1)
        return Bitmap.createBitmap(src, rect.left, rect.top, rect.width(), rect.height())
    }

    private fun extractDominantColor(bmp: Bitmap): Int {
        val w = bmp.width
        val h = bmp.height
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var weightSum = 0L
        val hsv = FloatArray(3)

        for (y in 0 until h step 4) {
            for (x in 0 until w step 4) {
                val px = bmp.getPixel(x, y)
                if (Color.alpha(px) < 160) continue
                Color.colorToHSV(px, hsv)
                val weight = if (hsv[1] > 0.25f && hsv[2] > 0.2f) 6L else 1L
                rSum += Color.red(px) * weight
                gSum += Color.green(px) * weight
                bSum += Color.blue(px) * weight
                weightSum += weight
            }
        }
        if (weightSum == 0L) return Color.parseColor("#2F80ED")
        return Color.rgb((rSum / weightSum).toInt(), (gSum / weightSum).toInt(), (bSum / weightSum).toInt())
    }

    private fun computeOpaqueRatio(bmp: Bitmap): Float {
        var opaque = 0
        var total = 0
        for (y in 0 until bmp.height step 4) {
            for (x in 0 until bmp.width step 4) {
                total++
                if (Color.alpha(bmp.getPixel(x, y)) > 40) opaque++
            }
        }
        return if (total == 0) 0f else opaque.toFloat() / total
    }

    private fun isMostlyDark(bmp: Bitmap): Boolean {
        var lumSum = 0.0
        var count = 0
        for (y in 0 until bmp.height step 4) {
            for (x in 0 until bmp.width step 4) {
                val px = bmp.getPixel(x, y)
                if (Color.alpha(px) < 100) continue
                val lum = (0.299 * Color.red(px) + 0.587 * Color.green(px) + 0.114 * Color.blue(px)) / 255.0
                lumSum += lum
                count++
            }
        }
        return count > 0 && (lumSum / count) < 0.26
    }

    private fun colorDistance(c1: Int, c2: Int): Int {
        return max(
            abs(Color.red(c1) - Color.red(c2)),
            max(abs(Color.green(c1) - Color.green(c2)), abs(Color.blue(c1) - Color.blue(c2)))
        )
    }
}
