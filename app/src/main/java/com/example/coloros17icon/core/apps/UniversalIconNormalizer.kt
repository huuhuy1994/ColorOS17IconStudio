package com.example.coloros17icon.core.apps

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import com.example.coloros17icon.core.render.GlassMath
import com.example.coloros17icon.core.render.GlobalCategoryPalette
import com.example.coloros17icon.core.render.IconArt
import com.example.coloros17icon.core.render.IconTone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Phân tích biểu tượng gốc của ứng dụng bất kỳ thành nét tách nền và ảnh tràn khung,
 * để logo thật nằm gọn trong khung kính.
 */
object UniversalIconNormalizer {

    private const val SIZE = 288
    private const val DEFAULT_TINT = 0xFF2F80ED.toInt()

    /** Trả về null nếu hình trong suốt hoàn toàn, không có gì để vẽ. */
    fun analyze(drawable: Drawable, isGame: Boolean): IconArt? =
        if (drawable is AdaptiveIconDrawable) fromAdaptive(drawable, isGame) else fromLegacy(draw(drawable, SIZE), isGame)

    private fun fromAdaptive(icon: AdaptiveIconDrawable, isGame: Boolean): IconArt? {
        // Vùng nhìn thấy là 72/108 ở giữa, nên vẽ mỗi lớp rộng 1,5 lần khung.
        val bg = icon.background?.let { drawLayer(it) }
        val fg = icon.foreground?.let { drawLayer(it) }
        val shape = fg?.let { trim(it) }
        if (shape == null && bg?.let { trim(it) } == null) return null
        val art = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(art)
        canvas.drawColor(Color.WHITE)
        bg?.let { canvas.drawBitmap(it, 0f, 0f, null) }
        fg?.let { canvas.drawBitmap(it, 0f, 0f, null) }

        val tile = bg?.let { dominant(it) } ?: Color.WHITE
        var glyph: Bitmap? = null
        if (shape != null && !isGame && coverage(shape) in 0.03f..0.86f && min(shape.width, shape.height) > SIZE / 12) glyph = shape
        return result(glyph, art, tile, isGame, if (isGame) "Logo thật · Game" else "Logo thật")
    }

    private fun fromLegacy(full: Bitmap, isGame: Boolean): IconArt? {
        // Ngưỡng alpha cao để bỏ bóng đổ mềm vẽ sẵn trong icon cũ.
        val body = trim(full, 150) ?: if (trim(full) == null) return null else full
        val cover = coverage(body)
        val aspect = min(body.width, body.height).toFloat() / max(body.width, body.height).coerceAtLeast(1)

        // Icon cũ dạng khối kín (vuông, bo góc, tròn): phóng khối ra hết khung.
        if (cover > 0.70f && aspect > 0.86f) {
            val edge = edgeColor(body)
            val art = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(art)
            canvas.drawColor(edge)
            val zoom = SIZE * 0.012f
            if (cover < 0.86f) {
                // Hình tròn: bỏ vành ngoài (viền, bóng) để nền tràn khung không lộ đường tròn.
                val cut = SIZE * 0.045f
                canvas.clipPath(Path().apply { addOval(cut, cut, SIZE - cut, SIZE - cut, Path.Direction.CW) })
            }
            canvas.drawBitmap(body, null, RectF(-zoom, -zoom, SIZE + zoom, SIZE + zoom), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
            var glyph: Bitmap? = null
            if (!isGame) {
                val bg = uniformBorder(art)
                if (bg != null) {
                    val stripped = trim(stripBackground(art, bg, 34))
                    if (stripped != null && coverage(stripped) in 0.05f..0.88f) glyph = stripped
                }
            }
            return result(glyph, art, edge, isGame, "Logo thật")
        }

        // Logo rời trên nền trong suốt.
        val main = dominant(body)
        return IconArt(
            glyph = body, framed = false, artwork = null,
            top = Color.WHITE, bottom = GlassMath.blendArgb(0xFFE6ECF6.toInt(), main, 0.14f), tone = IconTone.LIGHT,
            isDarkGlyph = mostlyDark(body), preferArtwork = false, sourceLabel = "Logo thật"
        )
    }

    private fun result(glyph: Bitmap?, art: Bitmap, tile: Int, isGame: Boolean, label: String): IconArt {
        val light = GlassMath.relativeLuminance(tile) > 0.86
        val dark = GlassMath.relativeLuminance(tile) < 0.16 && GlobalCategoryPalette.isNeutralColor(tile)
        return IconArt(
            glyph = glyph, framed = false, artwork = art,
            top = if (light) Color.WHITE else GlassMath.blendArgb(tile, Color.WHITE, 0.18f),
            bottom = if (light) 0xFFE3EAF5.toInt() else GlassMath.blendArgb(tile, Color.BLACK, 0.10f),
            tone = if (light) IconTone.LIGHT else if (dark) IconTone.DARK else IconTone.COLOR,
            isDarkGlyph = glyph != null && mostlyDark(glyph), preferArtwork = isGame || glyph == null && !light, sourceLabel = label,
            ground = tile
        )
    }

    /** Không có nét nào và ảnh nền chỉ một màu: logo không dùng được. */
    fun isBlank(art: IconArt): Boolean {
        if (art.glyph != null) return false
        val px = pixels(art.artwork ?: return true)
        return (px.indices step 5).all { distance(px[0], px[it]) < 10 }
    }

    fun fromCustomImage(bitmap: Bitmap): IconArt {
        val k = SIZE.toFloat() / max(bitmap.width, bitmap.height).coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, (bitmap.width * k).toInt().coerceAtLeast(1), (bitmap.height * k).toInt().coerceAtLeast(1), true)
        val body = trim(scaled) ?: scaled
        val aspect = min(body.width, body.height).toFloat() / max(body.width, body.height).coerceAtLeast(1)
        val main = dominant(body)
        // Ảnh chụp, ảnh nền kín: lấp đầy khung. Logo trong suốt: đặt nổi giữa khung kính.
        if (coverage(body) > 0.93f) {
            val side = min(body.width, body.height)
            val square = if (aspect > 0.98f) body else Bitmap.createBitmap(body, (body.width - side) / 2, (body.height - side) / 2, side, side)
            return IconArt(null, false, square, GlassMath.blendArgb(main, Color.WHITE, 0.2f), main, IconTone.COLOR, false, true, "Ảnh của bạn")
        }
        return IconArt(body, false, null, Color.WHITE, GlassMath.blendArgb(0xFFE6ECF6.toInt(), main, 0.14f), IconTone.LIGHT, mostlyDark(body), false, "Ảnh của bạn")
    }

    fun draw(drawable: Drawable, size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bmp))
        return bmp
    }

    private fun drawLayer(layer: Drawable): Bitmap {
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val extra = SIZE / 4
        layer.setBounds(-extra, -extra, SIZE + extra, SIZE + extra)
        layer.draw(Canvas(bmp))
        return bmp
    }

    private fun pixels(b: Bitmap): IntArray = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    private fun uniformBorder(bmp: Bitmap): Int? {
        val w = bmp.width
        val inset = w / 20
        val far = w - 1 - inset
        val mid = w / 2
        val pts = intArrayOf(
            bmp.getPixel(inset, inset), bmp.getPixel(far, inset), bmp.getPixel(inset, far), bmp.getPixel(far, far),
            bmp.getPixel(mid, inset / 2), bmp.getPixel(mid, w - 1 - inset / 2), bmp.getPixel(inset / 2, mid), bmp.getPixel(w - 1 - inset / 2, mid)
        )
        if (pts.any { Color.alpha(it) < 230 }) return null
        return if (pts.all { distance(pts[0], it) < 26 }) pts[0] else null
    }

    /** Loang từ mép vào để xoá nền phẳng, giữ nguyên vùng cùng màu nằm bên trong logo. */
    private fun stripBackground(src: Bitmap, bg: Int, tolerance: Int): Bitmap {
        val w = src.width
        val h = src.height
        val px = pixels(src)
        val seen = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0
        fun visit(x: Int, y: Int) {
            val i = y * w + x
            if (seen[i]) return
            val d = distance(px[i], bg)
            if (Color.alpha(px[i]) < 20 || d <= tolerance) { seen[i] = true; queue[tail++] = i }
            else if (d <= tolerance * 3) {
                // Điểm mép bị pha màu nền: giảm độ đục để không còn quầng.
                seen[i] = true
                val a = 255 * (d - tolerance) / (tolerance * 2)
                px[i] = GlassMath.withAlpha(px[i], min(Color.alpha(px[i]), a))
            }
        }
        for (x in 0 until w) { visit(x, 0); visit(x, h - 1) }
        for (y in 0 until h) { visit(0, y); visit(w - 1, y) }
        while (head < tail) {
            val i = queue[head++]
            px[i] = 0
            val x = i % w
            val y = i / w
            if (x > 0) visit(x - 1, y)
            if (x < w - 1) visit(x + 1, y)
            if (y > 0) visit(x, y - 1)
            if (y < h - 1) visit(x, y + 1)
        }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun trim(src: Bitmap, minAlpha: Int = 20): Bitmap? {
        val w = src.width
        val h = src.height
        val px = pixels(src)
        var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
        for (y in 0 until h) for (x in 0 until w) {
            if ((px[y * w + x] ushr 24) > minAlpha) {
                if (x < x0) x0 = x
                if (x > x1) x1 = x
                if (y < y0) y0 = y
                if (y > y1) y1 = y
            }
        }
        if (x1 <= x0 || y1 <= y0) return null
        return if (x0 == 0 && y0 == 0 && x1 == w - 1 && y1 == h - 1) src else Bitmap.createBitmap(src, x0, y0, x1 - x0 + 1, y1 - y0 + 1)
    }

    private fun edgeColor(body: Bitmap): Int {
        val w = body.width
        val h = body.height
        var r = 0L; var g = 0L; var b = 0L; var n = 0L
        for (i in 0 until 48) {
            val a = i * Math.PI / 24
            val x = (w / 2 + Math.cos(a) * w * 0.44).toInt().coerceIn(0, w - 1)
            val y = (h / 2 + Math.sin(a) * h * 0.44).toInt().coerceIn(0, h - 1)
            val c = body.getPixel(x, y)
            if (Color.alpha(c) < 200) continue
            r += Color.red(c); g += Color.green(c); b += Color.blue(c); n++
        }
        return if (n == 0L) dominant(body) else Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    private fun dominant(bmp: Bitmap): Int {
        var r = 0L; var g = 0L; var b = 0L; var sum = 0L
        val hsv = FloatArray(3)
        val px = pixels(bmp)
        for (i in px.indices step 7) {
            val c = px[i]
            if (Color.alpha(c) < 160) continue
            Color.colorToHSV(c, hsv)
            val weight = if (hsv[1] > 0.25f && hsv[2] > 0.2f) 6L else 1L
            r += Color.red(c) * weight; g += Color.green(c) * weight; b += Color.blue(c) * weight; sum += weight
        }
        return if (sum == 0L) DEFAULT_TINT else Color.rgb((r / sum).toInt(), (g / sum).toInt(), (b / sum).toInt())
    }

    private fun coverage(bmp: Bitmap): Float {
        val px = pixels(bmp)
        return px.count { (it ushr 24) > 40 }.toFloat() / px.size.coerceAtLeast(1)
    }

    private fun mostlyDark(bmp: Bitmap): Boolean {
        var sum = 0.0
        var n = 0
        val px = pixels(bmp)
        for (i in px.indices step 5) if ((px[i] ushr 24) >= 100) { sum += GlassMath.relativeLuminance(px[i]); n++ }
        return n > 0 && sum / n < 0.26
    }

    private fun distance(a: Int, b: Int): Int = max(
        abs(Color.red(a) - Color.red(b)), max(abs(Color.green(a) - Color.green(b)), abs(Color.blue(a) - Color.blue(b)))
    )
}
