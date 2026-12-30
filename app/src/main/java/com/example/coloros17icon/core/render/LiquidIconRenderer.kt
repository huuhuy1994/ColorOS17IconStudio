package com.example.coloros17icon.core.render

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LightingColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

data class RenderConfig(
    val preset: GlassPreset,
    val panelOpacityPct: Int = preset.panelOpacity,
    val blurRadius: Int = preset.blurRadius,
    val borderGlowPct: Int = preset.borderGlowPct,
    val cornerDp: Int = preset.cornerDp,
    val shapeMode: IconShapeMode = preset.shapeMode,
    val glyphStyle: GlyphStyle = preset.glyphStyle,
    val glyphScalePct: Int = preset.glyphScalePct,
    val lightAngleDeg: Int = 90,
    val shadowDepthPct: Int = preset.shadowDepthPct,
    val prismaticStrengthPct: Int = preset.prismaticStrengthPct,
    val wallpaperTintArgb: Int? = null,
    val customAccentArgb: Int? = null,
    val solidGlassFallback: Boolean = false,
    val showCloneBadge: Boolean = false,
    val showNotificationDot: Boolean = false,
    val customTextOrEmoji: String? = null,
    val forceStrategy: IconRenderStrategy? = null
)

/**
 * Dựng icon kính ColorOS 17 trên Canvas. Công thức nền, trường sáng và viền trùng với
 * tools/iconforge/forge.py nên icon dựng trên máy khớp với icon có sẵn trong gói.
 */
object LiquidIconRenderer {

    /** Lề quanh khung icon, giống hệt icon tĩnh trong gói (6/192). */
    const val PAD = 0.03125f

    /** Tỉ lệ nét của các lớp gl_* khi xuất từ bộ dựng. */
    private const val FRAMED_SCALE = 66f

    private class Look(
        val top: Int,
        val bottom: Int,
        val alpha: Int,
        val light: Boolean,
        val dark: Boolean
    )

    private class Frame(val size: Int, cfg: RenderConfig) {
        val pad = size * PAD
        val rect = RectF(pad, pad, size - pad, size - pad)
        val path: Path = SquirclePathFactory.createShapePath(rect, cfg.shapeMode, cfg.cornerDp)
        val cx = size * 0.5f
        val cy = size * 0.5f
    }

    fun render(art: IconArt, cfg: RenderConfig, size: Int): Bitmap = draw(cfg, size, lookFor(art, cfg)) { canvas, frame, look ->
        val text = cfg.customTextOrEmoji?.trim().orEmpty()
        when {
            text.isNotEmpty() -> drawText(canvas, frame, text, cfg, look)
            usesArtwork(art, cfg) -> drawArtwork(canvas, frame, art.artwork!!, cfg)
            art.glyph != null -> drawGlyph(canvas, frame, art.glyph, art, cfg, look)
            art.artwork != null -> drawInsetArtwork(canvas, frame, art.artwork, cfg, look)
        }
    }

    /** Icon Lịch sống: hiện đúng thứ và ngày hôm nay. */
    fun renderCalendar(cfg: RenderConfig, size: Int, date: Calendar = Calendar.getInstance()): Bitmap =
        renderCalendarDay(cfg, size, date.get(Calendar.DAY_OF_MONTH), vietnameseWeekday(date))

    /** [dayOfMonth] = 0 vẽ lưới ngày không số, dùng cho ảnh tĩnh để không bao giờ sai ngày. [weekday] rỗng cho bộ 31 ảnh ngày của gói icon: launcher chỉ đổi theo ngày, không biết thứ. */
    fun renderCalendarDay(cfg: RenderConfig, size: Int, dayOfMonth: Int, weekday: String = ""): Bitmap {
        val glass = cfg.preset.style == TileStyle.SLATE || cfg.preset.style == TileStyle.CLEAR
        val look = if (glass) lookForStyle(cfg, Color.WHITE, 0xFFE3EAF5.toInt(), IconTone.LIGHT)
        else Look(Color.WHITE, 0xFFE3EAF5.toInt(), 255, light = true, dark = false)
        return draw(cfg, size, look) { canvas, f, _ ->
            val r = f.rect
            val header = cfg.customAccentArgb ?: 0xFFFF5A50.toInt()
            val bandBottom = r.top + r.height() * 0.30f
            canvas.drawRect(r.left, r.top, r.right, bandBottom, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, r.top, 0f, bandBottom,
                    GlassMath.blendArgb(header, Color.WHITE, 0.18f), header, Shader.TileMode.CLAMP)
            })
            val bandY = (r.top + bandBottom) / 2f + size * 0.008f
            if (weekday.isNotEmpty()) {
                drawCentered(canvas, weekday, f.cx, bandY, textPaint(size * 0.118f, Color.WHITE).apply { letterSpacing = 0.03f }, r.width() * 0.8f)
            } else {
                val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawCircle(r.left + r.width() * 0.33f, bandY, r.width() * 0.046f, dot)
                canvas.drawCircle(r.left + r.width() * 0.67f, bandY, r.width() * 0.046f, dot)
            }
            if (dayOfMonth == 0) {
                val dot = Paint(Paint.ANTI_ALIAS_FLAG)
                for (row in 0 until 3) for (col in 0 until 4) {
                    val today = row == 1 && col == 2
                    dot.color = if (today) header else if (glass) 0xE6FFFFFF.toInt() else 0xFF8494AD.toInt()
                    canvas.drawCircle(r.left + r.width() * (0.23f + col * 0.18f), r.top + r.height() * (0.455f + row * 0.165f), r.width() * (if (today) 0.064f else 0.040f), dot)
                }
                return@draw
            }
            val day = textPaint(size * 0.44f, if (glass) Color.WHITE else 0xFF223046.toInt())
            if (glass) day.setShadowLayer(size * 0.02f, 0f, size * 0.012f, 0x55000000)
            drawCentered(canvas, dayOfMonth.toString(), f.cx, (bandBottom + r.bottom) / 2f - size * 0.012f, day, r.width() * 0.8f)
        }
    }

    /** Icon Đồng hồ: ảnh tĩnh luôn chỉ 10:09. [withHands] = false khi kim do AnalogClock của widget vẽ và tự chạy. */
    fun renderClock(cfg: RenderConfig, size: Int, withHands: Boolean = true): Bitmap =
        draw(cfg, size, lookForStyle(cfg, 0xFF5B6B86.toInt(), 0xFF1D2738.toInt(), IconTone.DARK)) { canvas, f, look ->
            val radius = size * 0.292f
            shadowOf(canvas, size, cfg, look) { c, p -> c.drawCircle(f.cx, f.cy, radius, p) }
            canvas.drawCircle(f.cx, f.cy, radius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, f.cy - radius, 0f, f.cy + radius, Color.WHITE, 0xFFE9EEF6.toInt(), Shader.TileMode.CLAMP)
            })
            val ink = 0xFF263349.toInt()
            val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ink }
            for (i in 0 until 12) {
                val a = i * PI / 6
                val rr = if (i % 3 == 0) size * 0.0135f else size * 0.0065f
                canvas.drawCircle(f.cx + (cos(a) * radius * 0.82f).toFloat(), f.cy + (sin(a) * radius * 0.82f).toFloat(), rr, tick)
            }
            if (withHands) {
                hand(canvas, f, 10.15 * 30, size * 0.155f, size * 0.036f, ink)
                hand(canvas, f, 9.0 * 6, size * 0.225f, size * 0.028f, ink)
                canvas.drawCircle(f.cx, f.cy, size * 0.026f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFF6B2C.toInt() })
            }
        }

    /** Thư mục kính 2x2. */
    fun renderFolder(minis: List<Bitmap>, cfg: RenderConfig, size: Int): Bitmap {
        val glass = cfg.copy(customTextOrEmoji = null)
        val look = Look(0xFFF4F8FF.toInt(), 0xFFB9C9E4.toInt(), 96, light = false, dark = false)
        return draw(glass, size, look) { canvas, f, _ ->
            val inner = f.rect.width() * 0.105f
            val gap = f.rect.width() * 0.05f
            val cell = (f.rect.width() - inner * 2 - gap) / 2f
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            minis.take(4).forEachIndexed { i, bmp ->
                val l = f.rect.left + inner + (i % 2) * (cell + gap)
                val t = f.rect.top + inner + (i / 2) * (cell + gap)
                canvas.drawBitmap(bmp, null, RectF(l, t, l + cell, t + cell), paint)
            }
        }
    }

    // ------------------------------------------------------------------ khung dựng chung

    private inline fun draw(cfg: RenderConfig, size: Int, look: Look, content: (Canvas, Frame, Look) -> Unit): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val f = Frame(size, cfg)
        drawDropShadow(canvas, f, cfg, look)

        val layer = canvas.saveLayer(0f, 0f, size.toFloat(), size.toFloat(), null)
        drawTile(canvas, f, cfg, look)
        content(canvas, f, look)
        drawContour(canvas, f, cfg, look)
        // Cắt mép bằng fill nghịch đảo để viền luôn khử răng cưa.
        val outside = Path(f.path).apply { fillType = Path.FillType.INVERSE_WINDING }
        canvas.drawPath(outside, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        canvas.restoreToCount(layer)

        if (cfg.showCloneBadge) drawCloneBadge(canvas, f)
        if (cfg.showNotificationDot) drawDot(canvas, f)
        return out
    }

    private fun usesArtwork(art: IconArt, cfg: RenderConfig): Boolean {
        if (art.artwork == null) return false
        return when (cfg.forceStrategy) {
            IconRenderStrategy.FULL_BLEED_GLASS -> true
            IconRenderStrategy.FLOATING_GLYPH -> art.glyph == null
            null -> when (cfg.preset.style) {
                TileStyle.FLUID, TileStyle.GLOSS -> true
                else -> art.preferArtwork
            }
        }
    }

    private fun lookFor(art: IconArt, cfg: RenderConfig): Look = lookForStyle(cfg, art.top, art.bottom, art.tone)

    private fun lookForStyle(cfg: RenderConfig, top: Int, bottom: Int, tone: IconTone): Look {
        val p = cfg.preset
        var pct = cfg.panelOpacityPct
        // Tiết kiệm pin: hệ thống tắt hiệu ứng mờ nên kính trong được làm đặc hơn cho dễ đọc.
        if (cfg.solidGlassFallback && p.style == TileStyle.CLEAR) pct = max(pct, 58)
        val alpha = (pct.coerceIn(10, 100) * 255) / 100
        val accent = cfg.customAccentArgb
        return when (p.style) {
            TileStyle.FLUID, TileStyle.GLOSS ->
                if (accent != null) Look(GlassMath.blendArgb(accent, Color.WHITE, 0.26f), GlassMath.blendArgb(accent, Color.BLACK, 0.12f), alpha, false, false)
                else Look(top, bottom, alpha, tone == IconTone.LIGHT, tone == IconTone.DARK)
            TileStyle.CLEAR -> {
                val tint = accent ?: cfg.wallpaperTintArgb
                val base = 0xFFF3F7FF.toInt()
                Look(if (tint != null) GlassMath.blendArgb(base, tint, 0.18f) else base,
                    if (tint != null) GlassMath.blendArgb(0xFFC6D5EE.toInt(), tint, 0.30f) else 0xFFC6D5EE.toInt(), alpha, false, false)
            }
            TileStyle.SLATE -> {
                val a = GlassMath.parseHexColorOrNull(p.bgTop.orEmpty()) ?: 0xFF3B485E.toInt()
                val b = GlassMath.parseHexColorOrNull(p.bgBottom.orEmpty()) ?: 0xFF1B2433.toInt()
                if (accent != null) Look(GlassMath.blendArgb(a, accent, 0.35f), GlassMath.blendArgb(b, accent, 0.25f), alpha, false, true)
                else Look(a, b, alpha, false, true)
            }
            TileStyle.MONET -> {
                val tint = accent ?: cfg.wallpaperTintArgb ?: 0xFF2F80ED.toInt()
                val vivid = ensureMidTone(tint)
                Look(GlassMath.blendArgb(vivid, Color.WHITE, 0.30f), GlassMath.blendArgb(vivid, Color.BLACK, 0.18f), alpha, false, false)
            }
        }
    }

    /** Kéo màu quá sáng hoặc quá tối về vùng giữa để biểu tượng trắng luôn đọc được. */
    private fun ensureMidTone(argb: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(argb, hsv)
        hsv[1] = hsv[1].coerceIn(0.28f, 0.82f)
        hsv[2] = hsv[2].coerceIn(0.46f, 0.80f)
        return Color.HSVToColor(hsv)
    }

    private fun drawDropShadow(canvas: Canvas, f: Frame, cfg: RenderConfig, look: Look) {
        val depth = cfg.shadowDepthPct.coerceIn(0, 100) / 50f
        if (depth <= 0.02f) return
        val rad = (cfg.lightAngleDeg * PI / 180.0)
        val dx = (-cos(rad) * f.size * 0.008 * depth).toFloat()
        val dy = (sin(rad) * f.size * 0.008 * depth).toFloat()
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GlassMath.withAlpha(GlassMath.blendArgb(Color.BLACK, look.bottom, if (look.light) 0.55f else 0.30f), (78 * min(depth, 1.6f)).toInt())
            maskFilter = BlurMaskFilter(f.size * 0.022f, BlurMaskFilter.Blur.NORMAL)
        }
        canvas.save()
        canvas.translate(dx, dy)
        canvas.drawPath(f.path, p)
        canvas.restore()
        if (look.alpha < 250) {
            canvas.drawPath(f.path, Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        }
    }

    private fun drawTile(canvas: Canvas, f: Frame, cfg: RenderConfig, look: Look) {
        val r = f.rect
        val w = r.width()
        fun x(u: Float) = r.left + u * w
        fun y(v: Float) = r.top + v * w
        val big = RectF(r.left - w * 0.5f, r.top - w * 0.5f, r.right + w * 0.5f, r.bottom + w * 0.5f)

        canvas.save()
        canvas.rotate(cfg.lightAngleDeg - 90f, f.cx, f.cy)
        val base = Paint(Paint.ANTI_ALIAS_FLAG)
        val stops = floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val colors = IntArray(5) { i ->
            val t = stops[i]
            GlassMath.withAlpha(GlassMath.blendArgb(look.top, look.bottom, t * t * (3 - 2 * t)), look.alpha)
        }
        base.shader = LinearGradient(x(0f), y(0f), x(0.2188f), y(1.1488f), colors, stops, Shader.TileMode.CLAMP)
        canvas.drawRect(big, base)

        // Trường sáng: quầng trắng phía nguồn sáng, sắc sáng dội lên từ đáy.
        val k = look.alpha / 255f
        val tl = (if (look.light) 0.75f else if (look.dark) 0.20f else 0.34f) * k
        falloff(canvas, big, x(0.20f), y(-0.06f), w * 0.86f, Color.WHITE, tl)
        val bounce = GlassMath.blendArgb(look.top, Color.WHITE, 0.30f)
        falloff(canvas, big, x(0.74f), y(1.10f), w * 0.74f, bounce, (if (look.dark) 0.22f else 0.50f) * k)
        canvas.restore()

        val frost = (cfg.blurRadius.coerceIn(0, 80) / 80f)
        if (frost > 0.02f && look.alpha < 250) {
            canvas.drawRect(r, Paint().apply { color = Color.argb((46 * frost).toInt(), 255, 255, 255) })
        }
    }

    private fun falloff(canvas: Canvas, area: RectF, cx: Float, cy: Float, radius: Float, color: Int, strength: Float) {
        if (strength <= 0.01f) return
        val a = (strength * 255)
        val colors = intArrayOf(
            GlassMath.withAlpha(color, a.toInt()), GlassMath.withAlpha(color, (a * 0.613f).toInt()),
            GlassMath.withAlpha(color, (a * 0.308f).toInt()), GlassMath.withAlpha(color, (a * 0.095f).toInt()), GlassMath.withAlpha(color, 0)
        )
        canvas.drawRect(area, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, cy, radius, colors, floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f), Shader.TileMode.CLAMP)
        })
    }

    private fun contourShader(f: Frame, cfg: RenderConfig, color: Int, strength: Float, hi: Float, lo: Float, end: Float): Shader {
        fun c(a: Float) = GlassMath.withAlpha(color, (a * strength * 255).toInt().coerceIn(0, 255))
        return LinearGradient(
            f.rect.left, f.rect.top, f.rect.right, f.rect.bottom,
            intArrayOf(c(hi), c(hi * 0.42f), c(lo), c(lo * 1.8f), c(end)),
            floatArrayOf(0f, 0.30f, 0.55f, 0.78f, 1f), Shader.TileMode.CLAMP
        ).apply { setLocalMatrix(Matrix().apply { setRotate(cfg.lightAngleDeg - 90f, f.cx, f.cy) }) }
    }

    private fun drawContour(canvas: Canvas, f: Frame, cfg: RenderConfig, look: Look) {
        val glow = cfg.borderGlowPct.coerceIn(0, 100) / 90f
        if (glow <= 0.02f) return
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        if (look.light) {
            stroke.strokeWidth = f.size * 0.010f
            stroke.color = Color.argb((107 * min(glow, 1f)).toInt(), 158, 176, 204)
            canvas.drawPath(f.path, stroke)
            stroke.color = Color.BLACK
        } else {
            stroke.strokeWidth = f.size * 0.080f
            stroke.maskFilter = BlurMaskFilter(f.size * 0.026f, BlurMaskFilter.Blur.NORMAL)
            stroke.shader = contourShader(f, cfg, Color.WHITE, 0.62f * glow, 0.62f, 0.08f, 0.46f)
            canvas.drawPath(f.path, stroke)
            stroke.maskFilter = null
        }
        val prism = cfg.prismaticStrengthPct.coerceIn(0, 100) / 100f
        if (prism > 0.02f) {
            val a = (230 * prism * min(glow, 1f)).toInt()
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = f.size * 0.040f
                maskFilter = BlurMaskFilter(f.size * 0.008f, BlurMaskFilter.Blur.NORMAL)
                shader = SweepGradient(f.cx, f.cy, intArrayOf(
                    GlassMath.withAlpha(0xFF38D9D9.toInt(), a), GlassMath.withAlpha(0xFFF5C469.toInt(), a / 2),
                    GlassMath.withAlpha(0xFFF26BAE.toInt(), a), GlassMath.withAlpha(0xFF8B7BFF.toInt(), a / 2),
                    GlassMath.withAlpha(0xFF38D9D9.toInt(), a)), null)
            }
            canvas.drawPath(f.path, p)
        }
        stroke.strokeWidth = f.size * 0.015f
        stroke.shader = contourShader(f, cfg, Color.WHITE, if (look.light) 0.8f * glow else glow, 0.95f, 0.10f, 0.58f)
        canvas.drawPath(f.path, stroke)
    }

    // ------------------------------------------------------------------ nội dung

    private fun drawArtwork(canvas: Canvas, f: Frame, artwork: Bitmap, cfg: RenderConfig) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        colorFilterForArtwork(cfg)?.let { paint.colorFilter = it }
        val bleed = f.size * 0.004f
        canvas.drawBitmap(artwork, null, RectF(f.rect.left - bleed, f.rect.top - bleed, f.rect.right + bleed, f.rect.bottom + bleed), paint)
        val w = f.rect.width()
        falloff(canvas, f.rect, f.rect.left + w * 0.20f, f.rect.top - w * 0.06f, w * 0.86f, Color.WHITE, 0.16f)
        if (cfg.preset.isDark) {
            canvas.drawRect(f.rect, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(f.cx, f.cy, w * 0.72f, Color.TRANSPARENT, 0x66080C16, Shader.TileMode.CLAMP)
            })
        }
    }

    private fun drawInsetArtwork(canvas: Canvas, f: Frame, artwork: Bitmap, cfg: RenderConfig, look: Look) {
        val half = f.rect.width() * (cfg.glyphScalePct.coerceIn(45, 96) + 4) / 200f
        val r = RectF(f.cx - half, f.cy - half, f.cx + half, f.cy + half)
        val path = SquirclePathFactory.createShapePath(r, cfg.shapeMode, cfg.cornerDp)
        shadowOf(canvas, f.size, cfg, look) { c, p -> c.drawPath(path, p) }
        val layer = canvas.saveLayer(r, null)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        colorFilterForArtwork(cfg)?.let { paint.colorFilter = it }
        canvas.drawBitmap(artwork, null, r, paint)
        canvas.drawPath(Path(path).apply { fillType = Path.FillType.INVERSE_WINDING },
            Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR) })
        canvas.restoreToCount(layer)
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = f.size * 0.007f
            shader = contourShader(f, cfg, Color.WHITE, 0.9f, 0.8f, 0.15f, 0.5f)
        })
    }

    private fun colorFilterForArtwork(cfg: RenderConfig) = when (cfg.glyphStyle) {
        GlyphStyle.MUTED_BRAND -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.78f) })
        GlyphStyle.MONO_TINT -> {
            val gray = ColorMatrix().apply { setSaturation(0f) }
            val t = cfg.customAccentArgb ?: if (cfg.preset.isDark) 0xFF9CC7FF.toInt() else 0xFF5C8DF0.toInt()
            gray.postConcat(ColorMatrix().apply { setScale(0.35f + Color.red(t) / 392f, 0.35f + Color.green(t) / 392f, 0.35f + Color.blue(t) / 392f, 1f) })
            ColorMatrixColorFilter(gray)
        }
        else -> null
    }

    private fun drawGlyph(canvas: Canvas, f: Frame, glyph: Bitmap, art: IconArt, cfg: RenderConfig, look: Look) {
        val darkTile = look.dark || cfg.preset.style == TileStyle.CLEAR
        val style = if (art.isDarkGlyph && darkTile && cfg.glyphStyle != GlyphStyle.MONO_TINT) GlyphStyle.WHITE_3D else cfg.glyphStyle
        val whiteCatalogGlyph = art.framed && art.tone != IconTone.LIGHT
        val oneColor = style == GlyphStyle.WHITE_3D || style == GlyphStyle.MONO_TINT
        val src = if (oneColor && !whiteCatalogGlyph) art.flatGlyph ?: glyph else glyph
        val scale = cfg.glyphScalePct.coerceIn(45, 96)
        val dst = if (art.framed) {
            val side = f.size * scale / FRAMED_SCALE
            RectF(f.cx - side / 2, f.cy - side / 2, f.cx + side / 2, f.cy + side / 2)
        } else {
            val maxDim = f.rect.width() * scale / 100f * 0.94f
            val k = min(maxDim / src.width.coerceAtLeast(1), maxDim / src.height.coerceAtLeast(1))
            RectF(f.cx - src.width * k / 2, f.cy - src.height * k / 2, f.cx + src.width * k / 2, f.cy + src.height * k / 2)
        }
        val w = dst.width().roundToInt().coerceAtLeast(1)
        val h = dst.height().roundToInt().coerceAtLeast(1)
        val scaled = if (w == src.width && h == src.height) src else Bitmap.createScaledBitmap(src, w, h, true)
        drawBitmapShadow(canvas, scaled, dst, f.size, cfg, look)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = when (style) {
            GlyphStyle.WHITE_3D -> if (whiteCatalogGlyph) null else PorterDuffColorFilter(0xFFF7FAFF.toInt(), PorterDuff.Mode.SRC_IN)
            GlyphStyle.MONO_TINT -> PorterDuffColorFilter(
                cfg.customAccentArgb ?: if (look.light) 0xFF2B62E8.toInt() else 0xFFA9CEFF.toInt(), PorterDuff.Mode.SRC_IN)
            GlyphStyle.ORIGINAL_BRAND, GlyphStyle.MUTED_BRAND -> when {
                // Nét trắng của gói trên nền kính tối: nhuộm theo màu riêng của ứng dụng.
                whiteCatalogGlyph && cfg.preset.style == TileStyle.SLATE -> {
                    val soft = if (style == GlyphStyle.MUTED_BRAND) 0.34f else 0.16f
                    LightingColorFilter(GlassMath.blendArgb(brighten(art.top), Color.WHITE, soft), 0)
                }
                style == GlyphStyle.MUTED_BRAND -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.78f) })
                else -> null
            }
        }
        canvas.drawBitmap(scaled, dst.left, dst.top, paint)
        if (scaled !== src) scaled.recycle()
    }

    private fun brighten(argb: Int): Int {
        val hsv = FloatArray(3)
        Color.colorToHSV(argb, hsv)
        hsv[2] = max(hsv[2], 0.92f)
        return Color.HSVToColor(hsv)
    }

    private fun drawBitmapShadow(canvas: Canvas, bmp: Bitmap, dst: RectF, size: Int, cfg: RenderConfig, look: Look) {
        val depth = cfg.shadowDepthPct.coerceIn(0, 100) / 50f
        if (depth <= 0.02f) return
        val off = IntArray(2)
        val blur = Paint().apply { maskFilter = BlurMaskFilter(size * 0.030f, BlurMaskFilter.Blur.NORMAL) }
        val alpha = bmp.extractAlpha(blur, off)
        canvas.drawBitmap(alpha, dst.left + off[0], dst.top + off[1] + size * 0.017f * depth, shadowPaint(look, depth))
        alpha.recycle()
    }

    private fun shadowPaint(look: Look, depth: Float) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        val base = GlassMath.blendArgb(Color.BLACK, look.bottom, if (look.light) 0.55f else 0.42f)
        color = GlassMath.withAlpha(base, ((if (look.light) 70 else 104) * min(depth, 1.7f)).toInt().coerceAtMost(200))
    }

    private inline fun shadowOf(canvas: Canvas, size: Int, cfg: RenderConfig, look: Look, shape: (Canvas, Paint) -> Unit) {
        val depth = cfg.shadowDepthPct.coerceIn(0, 100) / 50f
        if (depth <= 0.02f) return
        val p = shadowPaint(look, depth).apply { maskFilter = BlurMaskFilter(size * 0.030f, BlurMaskFilter.Blur.NORMAL) }
        canvas.save()
        canvas.translate(0f, size * 0.017f * depth)
        shape(canvas, p)
        canvas.restore()
    }

    private fun drawText(canvas: Canvas, f: Frame, text: String, cfg: RenderConfig, look: Look) {
        val shown = text.take(8)
        val factor = when {
            shown.codePointCount(0, shown.length) <= 1 -> 0.56f
            shown.length <= 2 -> 0.46f
            shown.length <= 4 -> 0.31f
            else -> 0.21f
        }
        val color = when {
            cfg.glyphStyle == GlyphStyle.MONO_TINT -> cfg.customAccentArgb ?: 0xFFA9CEFF.toInt()
            look.light -> 0xFF1B2940.toInt()
            else -> Color.WHITE
        }
        val p = textPaint(f.rect.width() * factor * cfg.glyphScalePct / 66f, color)
        p.setShadowLayer(f.size * 0.03f, 0f, f.size * 0.015f, 0x50000000)
        drawCentered(canvas, shown, f.cx, f.cy, p, f.rect.width() * 0.86f)
    }

    private fun textPaint(size: Float, argb: Int) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        color = argb
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        textSize = size
    }

    private fun drawCentered(canvas: Canvas, text: String, cx: Float, cy: Float, p: Paint, maxWidth: Float) {
        val w = p.measureText(text)
        if (w > maxWidth) p.textSize *= maxWidth / w
        val b = android.graphics.Rect()
        p.getTextBounds(text, 0, text.length, b)
        canvas.drawText(text, cx, cy - b.exactCenterY(), p)
    }

    private fun hand(canvas: Canvas, f: Frame, deg: Double, length: Float, width: Float, argb: Int) {
        val a = (deg - 90) * PI / 180
        canvas.drawLine(f.cx, f.cy, f.cx + (cos(a) * length).toFloat(), f.cy + (sin(a) * length).toFloat(),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb; strokeWidth = width; strokeCap = Paint.Cap.ROUND })
    }

    fun vietnameseWeekday(date: Calendar): String = when (date.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "THỨ 2"
        Calendar.TUESDAY -> "THỨ 3"
        Calendar.WEDNESDAY -> "THỨ 4"
        Calendar.THURSDAY -> "THỨ 5"
        Calendar.FRIDAY -> "THỨ 6"
        Calendar.SATURDAY -> "THỨ 7"
        else -> "CN"
    }

    // ------------------------------------------------------------------ huy hiệu

    private fun drawCloneBadge(canvas: Canvas, f: Frame) {
        val r = f.size * 0.115f
        val cx = f.rect.right - r * 0.92f
        val cy = f.rect.bottom - r * 0.92f
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - r, cx, cy + r, 0xFFFFC25A.toInt(), 0xFFFF8A1F.toInt(), Shader.TileMode.CLAMP)
        }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = f.size * 0.016f; color = Color.WHITE }
        canvas.drawCircle(cx, cy, r, fill)
        canvas.drawCircle(cx, cy, r, line)
        line.strokeWidth = f.size * 0.014f
        canvas.drawCircle(cx - r * 0.24f, cy, r * 0.34f, line)
        canvas.drawCircle(cx + r * 0.24f, cy, r * 0.34f, line)
    }

    private fun drawDot(canvas: Canvas, f: Frame) {
        val r = f.size * 0.078f
        val cx = f.rect.right - r * 0.95f
        val cy = f.rect.top + r * 0.95f
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cx, cy - r, cx, cy + r, 0xFFFF7A86.toInt(), 0xFFF0263F.toInt(), Shader.TileMode.CLAMP)
        })
        canvas.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = f.size * 0.014f; color = Color.WHITE
        })
    }
}
