package com.example.coloros17icon.core.render

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import com.example.coloros17icon.core.apps.IconRenderStrategy
import com.example.coloros17icon.core.apps.NormalizedIconResult
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class RenderConfig(
    val preset: GlassPreset,
    val panelOpacityPct: Int = preset.panelOpacity,
    val blurRadius: Int = preset.blurRadius,
    val borderGlowPct: Int = preset.borderGlowPct,
    val cornerDp: Int = preset.cornerDp,
    val shapeMode: IconShapeMode = preset.shapeMode,
    val glyphStyle: GlyphStyle = preset.glyphStyle,
    val glyphScalePct: Int = 64,           // 45..100
    val lightAngleDeg: Int = 90,          // 0..360
    val shadowDepthPct: Int = preset.shadowDepthPct,
    val prismaticStrengthPct: Int = preset.prismaticStrengthPct,
    val wallpaperTintArgb: Int? = null,    // Optional Wallpaper-Aware Caustic tint
    val customAccentArgb: Int? = null,     // Optional unified accent color
    val powerSaverAcrylicFallback: Boolean = false,
    val showCloneBadge: Boolean = false,
    val showNotificationDot: Boolean = false,
    val customTextOrEmoji: String? = null,
    val forceStrategy: IconRenderStrategy? = null
)

/**
 * High-precision Multi-Layer Optical Liquid Glass Icon Renderer:
 * - Supports Smoked Slate Glass matching ColorOS 17 Keyboard, Full-Bleed Gloss, Dynamic Monet,
 *   and 3D Convex Prism Liquid Crystal (dispersion rim + suspended glyph + colored caustics).
 * - Supports Live Dynamic Calendar & Clock icons and 2x2 Glass Folder rendering.
 */
object LiquidIconRenderer {

    fun renderIcon(
        normalized: NormalizedIconResult,
        config: RenderConfig,
        outputSize: Int = 512,
        androidCategory: Int = -1
    ): Bitmap {
        val out = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val pad = outputSize * 0.065f
        val tileRect = RectF(pad, pad, outputSize - pad, outputSize - pad)
        val clipPath = SquirclePathFactory.createShapePath(tileRect, config.shapeMode, config.cornerDp)
        val strategy = config.forceStrategy ?: if (config.preset.isFullBleedGloss) IconRenderStrategy.FULL_BLEED_GLASS else normalized.strategy
        val isPrism = config.preset.isPrismCrystal || config.prismaticStrengthPct >= 35

        // Compute harmonized tint colors
        val brandColor = if (GlobalCategoryPalette.isNeutralColor(normalized.brandColor)) {
            val catTint = GlobalCategoryPalette.fallbackTintForCategory(androidCategory, config.preset.isDark)
            catTint.endArgb
        } else {
            normalized.brandColor
        }

        val effectiveCausticColor = when {
            config.wallpaperTintArgb != null -> GlassMath.blendArgb(brandColor, config.wallpaperTintArgb, 0.35f)
            config.customAccentArgb != null -> GlassMath.blendArgb(brandColor, config.customAccentArgb, 0.30f)
            else -> brandColor
        }

        // LAYER 0: Ambient Drop Shadow OR Prism Colored Caustic Projection beneath tile
        drawBaseShadowOrCaustic(canvas, tileRect, clipPath, config, effectiveCausticColor, isPrism, outputSize)

        // Clip everything inside the mathematical Squircle / Cushion-3D contour
        val saveClip = canvas.save()
        canvas.clipPath(clipPath)

        // LAYER 1: Multi-Layer Glass Body (or Full-Bleed Game Artwork)
        if (strategy == IconRenderStrategy.FULL_BLEED_GLASS && config.customTextOrEmoji.isNullOrBlank()) {
            drawFullBleedArtwork(canvas, tileRect, normalized.bitmap, config)
        } else {
            drawGlassBackdrop(canvas, tileRect, config, brandColor, androidCategory, isPrism)
            // LAYER 2: Floating / Suspended 3D Glyph (or custom text/emoji)
            if (!config.customTextOrEmoji.isNullOrBlank()) {
                drawCustomTextGlyph(canvas, tileRect, config.customTextOrEmoji.trim(), config)
            } else {
                drawFloatingGlyph(canvas, tileRect, normalized, config, isPrism)
            }
        }

        // LAYER 3: Optical Surface Sheen & Convex 3D Dome Specular Highlight
        drawSurfaceSheen(canvas, tileRect, config, isPrism)

        // LAYER 4: Specular Bevel Rim (or Iridescent Prismatic Dispersion Rim)
        drawSpecularOrPrismaticRim(canvas, tileRect, clipPath, config, effectiveCausticColor, isPrism, outputSize)

        canvas.restoreToCount(saveClip)

        // LAYER 5: Optional App Cloner Glass Micro-Badge (bottom-right)
        if (config.showCloneBadge) {
            drawCloneGlassBadge(canvas, tileRect, outputSize)
        }

        // LAYER 6: Optional Live Glass Notification Dot (top-right, for 1x1 Widget)
        if (config.showNotificationDot) {
            drawNotificationGlassDot(canvas, tileRect, effectiveCausticColor, outputSize)
        }

        return out
    }

    /**
     * Renders a Live Dynamic Calendar icon displaying today's real Vietnamese weekday & day number.
     */
    fun renderDynamicCalendarIcon(config: RenderConfig, outputSize: Int = 512): Bitmap {
        val cal = Calendar.getInstance()
        val dayNum = cal.get(Calendar.DAY_OF_MONTH).toString()
        val weekday = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "THỨ 2"
            Calendar.TUESDAY -> "THỨ 3"
            Calendar.WEDNESDAY -> "THỨ 4"
            Calendar.THURSDAY -> "THỨ 5"
            Calendar.FRIDAY -> "THỨ 6"
            Calendar.SATURDAY -> "THỨ 7"
            else -> "CHỦ NHẬT"
        }

        val out = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pad = outputSize * 0.065f
        val tileRect = RectF(pad, pad, outputSize - pad, outputSize - pad)
        val clipPath = SquirclePathFactory.createShapePath(tileRect, config.shapeMode, config.cornerDp)
        val accent = config.customAccentArgb ?: Color.parseColor("#E53935")
        val isPrism = config.preset.isPrismCrystal || config.prismaticStrengthPct >= 35

        drawBaseShadowOrCaustic(canvas, tileRect, clipPath, config, accent, isPrism, outputSize)
        val save = canvas.save()
        canvas.clipPath(clipPath)
        drawGlassBackdrop(canvas, tileRect, config, accent, 7, isPrism)

        // Top translucent header band
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GlassMath.withAlpha(accent, if (config.preset.isDark) 150 else 190)
        }
        canvas.drawRect(tileRect.left, tileRect.top, tileRect.right, tileRect.top + tileRect.height() * 0.30f, headerPaint)

        val wdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            textSize = tileRect.height() * 0.125f
        }
        canvas.drawText(weekday, tileRect.centerX(), tileRect.top + tileRect.height() * 0.21f, wdPaint)

        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (config.preset.isDark) Color.WHITE else Color.parseColor("#162133")
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            textSize = tileRect.height() * 0.44f
            setShadowLayer(outputSize * 0.02f, 0f, outputSize * 0.015f, Color.argb(65, 0, 0, 0))
        }
        val fm = dayPaint.fontMetrics
        val textY = tileRect.top + tileRect.height() * 0.66f - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(dayNum, tileRect.centerX(), textY, dayPaint)

        drawSurfaceSheen(canvas, tileRect, config, isPrism)
        drawSpecularOrPrismaticRim(canvas, tileRect, clipPath, config, accent, isPrism, outputSize)
        canvas.restoreToCount(save)
        return out
    }

    /**
     * Renders a Live Dynamic Clock icon with real-time hour & minute hands on Liquid Glass.
     */
    fun renderDynamicClockIcon(config: RenderConfig, outputSize: Int = 512): Bitmap {
        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR)
        val minute = cal.get(Calendar.MINUTE)

        val out = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pad = outputSize * 0.065f
        val tileRect = RectF(pad, pad, outputSize - pad, outputSize - pad)
        val clipPath = SquirclePathFactory.createShapePath(tileRect, config.shapeMode, config.cornerDp)
        val accent = config.customAccentArgb ?: Color.parseColor("#2F80ED")
        val isPrism = config.preset.isPrismCrystal || config.prismaticStrengthPct >= 35

        drawBaseShadowOrCaustic(canvas, tileRect, clipPath, config, accent, isPrism, outputSize)
        val save = canvas.save()
        canvas.clipPath(clipPath)
        drawGlassBackdrop(canvas, tileRect, config, accent, 7, isPrism)

        val cx = tileRect.centerX()
        val cy = tileRect.centerY()
        val dialR = tileRect.width() * 0.36f
        val fg = if (config.preset.isDark) Color.WHITE else Color.parseColor("#182438")

        // Subtle glass dial ring
        val dialPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = if (config.preset.isDark) Color.argb(40, 255, 255, 255) else Color.argb(110, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, dialR, dialPaint)

        // 12 hour ticks
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GlassMath.withAlpha(fg, 175)
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 12) {
            val angle = (i * 30.0 - 90.0) * PI / 180.0
            val major = i % 3 == 0
            tickPaint.strokeWidth = outputSize * (if (major) 0.011f else 0.006f)
            val rIn = dialR * (if (major) 0.78f else 0.85f)
            val rOut = dialR * 0.94f
            canvas.drawLine(
                (cx + cos(angle) * rIn).toFloat(),
                (cy + sin(angle) * rIn).toFloat(),
                (cx + cos(angle) * rOut).toFloat(),
                (cy + sin(angle) * rOut).toFloat(),
                tickPaint
            )
        }

        // Hour hand
        val hAngle = ((hour + minute / 60.0) * 30.0 - 90.0) * PI / 180.0
        val handPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            strokeCap = Paint.Cap.ROUND
            strokeWidth = outputSize * 0.022f
        }
        canvas.drawLine(cx, cy, (cx + cos(hAngle) * dialR * 0.52f).toFloat(), (cy + sin(hAngle) * dialR * 0.52f).toFloat(), handPaint)

        // Minute hand
        val mAngle = (minute * 6.0 - 90.0) * PI / 180.0
        handPaint.strokeWidth = outputSize * 0.015f
        handPaint.color = accent
        canvas.drawLine(cx, cy, (cx + cos(mAngle) * dialR * 0.74f).toFloat(), (cy + sin(mAngle) * dialR * 0.74f).toFloat(), handPaint)

        // Center pivot
        val pivotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(cx, cy, outputSize * 0.02f, pivotPaint)

        drawSurfaceSheen(canvas, tileRect, config, isPrism)
        drawSpecularOrPrismaticRim(canvas, tileRect, clipPath, config, accent, isPrism, outputSize)
        canvas.restoreToCount(save)
        return out
    }

    /**
     * Renders a ColorOS 17 Glass Folder icon containing up to 4 miniature rendered glass icons (2x2).
     */
    fun renderGlassFolder(miniIcons: List<Bitmap>, config: RenderConfig, outputSize: Int = 512): Bitmap {
        val out = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pad = outputSize * 0.055f
        val tileRect = RectF(pad, pad, outputSize - pad, outputSize - pad)
        val clipPath = SquirclePathFactory.createShapePath(tileRect, config.shapeMode, config.cornerDp)
        val isPrism = config.preset.isPrismCrystal || config.prismaticStrengthPct >= 35
        val accent = config.customAccentArgb ?: Color.parseColor("#3B82F6")

        drawBaseShadowOrCaustic(canvas, tileRect, clipPath, config, accent, isPrism, outputSize)
        val save = canvas.save()
        canvas.clipPath(clipPath)

        // Folder frosted container (slightly softer translucent backdrop)
        val folderCfg = config.copy(panelOpacityPct = (config.panelOpacityPct * 0.78f).toInt().coerceIn(28, 82))
        drawGlassBackdrop(canvas, tileRect, folderCfg, accent, -1, isPrism)

        val innerPad = tileRect.width() * 0.11f
        val gap = tileRect.width() * 0.06f
        val cell = (tileRect.width() - innerPad * 2 - gap) / 2f
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        for (idx in 0 until min(4, miniIcons.size)) {
            val col = idx % 2
            val row = idx / 2
            val left = tileRect.left + innerPad + col * (cell + gap)
            val top = tileRect.top + innerPad + row * (cell + gap)
            canvas.drawBitmap(miniIcons[idx], null, RectF(left, top, left + cell, top + cell), bmpPaint)
        }

        drawSurfaceSheen(canvas, tileRect, config, isPrism)
        drawSpecularOrPrismaticRim(canvas, tileRect, clipPath, config, accent, isPrism, outputSize)
        canvas.restoreToCount(save)
        return out
    }

    private fun drawBaseShadowOrCaustic(
        canvas: Canvas,
        rect: RectF,
        clipPath: Path,
        config: RenderConfig,
        causticColor: Int,
        isPrism: Boolean,
        size: Int
    ) {
        val depth = config.shadowDepthPct.coerceIn(0, 100) / 100f
        if (depth <= 0.01f) return
        val rad = config.lightAngleDeg * PI / 180.0
        val dx = (-cos(rad) * size * 0.022f * depth).toFloat()
        val dy = (-sin(rad) * size * 0.024f * depth + size * 0.014f * depth).toFloat()

        if (isPrism) {
            // Colored optical caustic light projection beneath the crystal block
            val causticPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.centerX() + dx * 1.4f,
                    rect.bottom - size * 0.02f,
                    rect.width() * 0.56f,
                    intArrayOf(
                        GlassMath.withAlpha(causticColor, (125 * depth).toInt()),
                        GlassMath.withAlpha(Color.parseColor("#38D9D9"), (72 * depth).toInt()),
                        Color.TRANSPARENT
                    ),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawOval(
                rect.left - size * 0.02f + dx,
                rect.bottom - size * 0.14f,
                rect.right + size * 0.02f + dx,
                rect.bottom + size * 0.06f,
                causticPaint
            )
        } else {
            // Soft ambient ColorOS depth shadow
            val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((68 * depth).toInt(), 8, 14, 28)
                setShadowLayer(size * 0.045f * depth, dx, dy, Color.argb((95 * depth).toInt(), 8, 14, 28))
            }
            canvas.save()
            canvas.translate(dx * 0.4f, dy * 0.5f)
            canvas.drawPath(clipPath, shadowPaint)
            canvas.restore()
        }
    }

    private fun drawGlassBackdrop(
        canvas: Canvas,
        rect: RectF,
        config: RenderConfig,
        brandColor: Int,
        androidCategory: Int,
        isPrism: Boolean
    ) {
        val preset = config.preset
        val (rawStart, rawEnd) = when {
            preset.useDynamicWallpaper && config.wallpaperTintArgb != null -> {
                val pair = GlobalCategoryPalette.harmonizeBrandGlass(config.wallpaperTintArgb, preset.isDark)
                pair.startArgb to pair.endArgb
            }
            preset.useBrandGradient && preset.overrideBgStart == null -> {
                val pair = GlobalCategoryPalette.harmonizeBrandGlass(brandColor, preset.isDark)
                pair.startArgb to pair.endArgb
            }
            preset.overrideBgStart != null && preset.overrideBgEnd != null -> {
                val s = GlassMath.parseHexColorOrNull(preset.overrideBgStart) ?: Color.parseColor("#18202F")
                val e = GlassMath.parseHexColorOrNull(preset.overrideBgEnd) ?: Color.parseColor("#0D121D")
                s to e
            }
            else -> {
                val pair = GlobalCategoryPalette.fallbackTintForCategory(androidCategory, preset.isDark)
                pair.startArgb to pair.endArgb
            }
        }

        // Power-saver Acrylic Fallback boosts opacity smoothly so transparent widgets stay crisp when blur is disabled
        val blurBoost = if (config.powerSaverAcrylicFallback) (config.blurRadius * 0.28f).toInt() else (config.blurRadius * 0.08f).toInt()
        val effectiveOpacity = (config.panelOpacityPct + blurBoost).coerceIn(18, 98)
        val alpha = (effectiveOpacity * 255 / 100).coerceIn(40, 250)

        val startCol = GlassMath.withAlpha(rawStart, alpha)
        val endCol = GlassMath.withAlpha(rawEnd, (alpha * 0.94f).toInt().coerceIn(36, 250))

        val angleRad = config.lightAngleDeg * PI / 180.0
        val gx = (cos(angleRad) * rect.width() * 0.5f).toFloat()
        val gy = (sin(angleRad) * rect.height() * 0.5f).toFloat()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.centerX() - gx, rect.centerY() - gy,
                rect.centerX() + gx, rect.centerY() + gy,
                startCol, endCol, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, bgPaint)

        // Brand inner color glow / Wallpaper-aware refraction glow
        val glowAlpha = when {
            preset.isNeonEdge -> 115
            isPrism -> 95
            preset.isDark -> 68
            else -> 58
        }
        val glowCenterColor = config.wallpaperTintArgb?.let {
            GlassMath.blendArgb(brandColor, it, 0.30f)
        } ?: brandColor

        val innerGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                rect.centerX(),
                rect.centerY() + rect.height() * 0.08f,
                rect.width() * 0.62f,
                GlassMath.withAlpha(glowCenterColor, glowAlpha),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, innerGlowPaint)

        // Subtle frosted acrylic micro-scatter layer proportional to blurRadius
        val frostStrength = (config.blurRadius / 80f).coerceIn(0f, 1f)
        if (frostStrength > 0.05f && !isPrism) {
            val frostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                val frostCol = if (preset.isDark) Color.WHITE else Color.parseColor("#FFFFFF")
                color = GlassMath.withAlpha(frostCol, ((if (preset.isDark) 14 else 38) * frostStrength).toInt())
            }
            canvas.drawRect(rect, frostPaint)
        }
    }

    private fun drawFullBleedArtwork(
        canvas: Canvas,
        rect: RectF,
        artwork: Bitmap,
        config: RenderConfig
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        // Slight 3% zoom bleed to eliminate any thin edge seams on full-bleed icons
        val bleed = rect.width() * 0.02f
        val bleedRect = RectF(rect.left - bleed, rect.top - bleed, rect.right + bleed, rect.bottom + bleed)
        canvas.drawBitmap(artwork, null, bleedRect, paint)

        // Subtle vignette so full-bleed games sit harmoniously beside glass system icons
        val vignette = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                rect.centerX(), rect.centerY(), rect.width() * 0.68f,
                Color.TRANSPARENT,
                Color.argb(if (config.preset.isDark) 90 else 45, 8, 12, 22),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(rect, vignette)
    }

    private fun drawFloatingGlyph(
        canvas: Canvas,
        rect: RectF,
        normalized: NormalizedIconResult,
        config: RenderConfig,
        isPrism: Boolean
    ) {
        val src = normalized.bitmap
        val scaleFactor = config.glyphScalePct.coerceIn(45, 96) / 100f
        val maxDim = rect.width() * scaleFactor
        val ratio = min(maxDim / src.width.coerceAtLeast(1), maxDim / src.height.coerceAtLeast(1))
        val drawW = src.width * ratio
        val drawH = src.height * ratio
        val dst = RectF(
            rect.centerX() - drawW * 0.5f,
            rect.centerY() - drawH * 0.5f,
            rect.centerX() + drawW * 0.5f,
            rect.centerY() + drawH * 0.5f
        )

        val shadowShift = rect.width() * 0.022f * (config.shadowDepthPct / 100f)

        // Auto Contrast Guard: protect dark logos (X, ChatGPT, Notion, Uber, GitHub) on dark glass!
        val effectiveGlyphStyle = if (
            (config.glyphStyle == GlyphStyle.ORIGINAL_BRAND || config.glyphStyle == GlyphStyle.MUTED_BRAND) &&
            config.preset.isDark &&
            normalized.isDarkGlyph
        ) {
            GlyphStyle.WHITE_3D
        } else {
            config.glyphStyle
        }

        // Contact shadow under floating glyph
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(
                Color.argb(if (isPrism) 95 else 68, 5, 10, 20),
                PorterDuff.Mode.SRC_IN
            )
        }
        val shadowRect = RectF(dst).apply { offset(shadowShift * 0.7f, shadowShift * 1.15f) }
        canvas.drawBitmap(src, null, shadowRect, shadowPaint)

        // Subtle luminous halo for suspended 3D crystal look
        if (isPrism || config.preset.isNeonEdge) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.centerX(), rect.centerY(), drawW * 0.65f,
                    GlassMath.withAlpha(normalized.brandColor, 76),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawCircle(rect.centerX(), rect.centerY(), drawW * 0.65f, haloPaint)
        }

        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        when (effectiveGlyphStyle) {
            GlyphStyle.MUTED_BRAND -> {
                // Proposal #3: Desaturate ~22% so brand hues stay calm & cohesive with Smoked Slate Keyboard
                val cm = ColorMatrix().apply { setSaturation(0.78f) }
                glyphPaint.colorFilter = ColorMatrixColorFilter(cm)
            }
            GlyphStyle.ORIGINAL_BRAND -> {
                val cm = ColorMatrix().apply { setSaturation(1.06f) }
                glyphPaint.colorFilter = ColorMatrixColorFilter(cm)
            }
            GlyphStyle.WHITE_3D -> {
                glyphPaint.colorFilter = PorterDuffColorFilter(Color.parseColor("#F5F9FF"), PorterDuff.Mode.SRC_IN)
            }
            GlyphStyle.MONO_TINT -> {
                val tint = config.customAccentArgb ?: if (config.preset.isDark) Color.parseColor("#93C5FD") else Color.parseColor("#1D4ED8")
                glyphPaint.colorFilter = PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN)
            }
        }
        canvas.drawBitmap(src, null, dst, glyphPaint)
    }

    private fun drawCustomTextGlyph(
        canvas: Canvas,
        rect: RectF,
        text: String,
        config: RenderConfig
    ) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            color = if (config.preset.isDark) Color.WHITE else Color.parseColor("#142033")
            val factor = when {
                text.length <= 2 -> 0.44f
                text.length <= 4 -> 0.30f
                else -> 0.21f
            }
            textSize = rect.width() * factor * (config.glyphScalePct / 68f)
            setShadowLayer(rect.width() * 0.03f, 0f, rect.width() * 0.015f, Color.argb(80, 0, 0, 0))
        }
        val fm = p.fontMetrics
        val y = rect.centerY() - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text.take(8), rect.centerX(), y, p)
    }

    private fun drawSurfaceSheen(
        canvas: Canvas,
        rect: RectF,
        config: RenderConfig,
        isPrism: Boolean
    ) {
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (isPrism) {
            // Convex 3D optical glass dome specular arc across upper-left curve
            sheenPaint.shader = LinearGradient(
                rect.left, rect.top,
                rect.centerX() + rect.width() * 0.15f, rect.centerY() + rect.height() * 0.10f,
                intArrayOf(
                    Color.argb(145, 255, 255, 255),
                    Color.argb(46, 230, 246, 255),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
            val domeRect = RectF(
                rect.left + rect.width() * 0.05f,
                rect.top + rect.height() * 0.04f,
                rect.right - rect.width() * 0.05f,
                rect.top + rect.height() * 0.54f
            )
            canvas.drawOval(domeRect, sheenPaint)

            // Secondary bottom-right internal refraction bounce
            val bouncePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    rect.right - rect.width() * 0.18f,
                    rect.bottom - rect.height() * 0.16f,
                    rect.width() * 0.34f,
                    Color.argb(62, 180, 232, 255),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(rect, bouncePaint)
        } else {
            // Classic ColorOS 17 sleek top-half liquid sheen
            val alphaTop = if (config.preset.isDark) 58 else 110
            sheenPaint.shader = LinearGradient(
                rect.left, rect.top,
                rect.left, rect.top + rect.height() * 0.48f,
                Color.argb(alphaTop, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.48f, sheenPaint)
        }
    }

    private fun drawSpecularOrPrismaticRim(
        canvas: Canvas,
        rect: RectF,
        clipPath: Path,
        config: RenderConfig,
        brandColor: Int,
        isPrism: Boolean,
        size: Int
    ) {
        val glow = config.borderGlowPct.coerceIn(0, 100) / 100f
        if (glow <= 0.02f) return

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
        }

        if (isPrism) {
            val pStrength = (config.prismaticStrengthPct.coerceIn(20, 100) / 100f) * glow
            // Thick outer crystal wall refraction
            rimPaint.strokeWidth = size * 0.032f
            rimPaint.shader = SweepGradient(
                rect.centerX(), rect.centerY(),
                intArrayOf(
                    GlassMath.withAlpha(Color.parseColor("#38D9D9"), (220 * pStrength).toInt()),
                    GlassMath.withAlpha(Color.parseColor("#F5C469"), (205 * pStrength).toInt()),
                    GlassMath.withAlpha(Color.parseColor("#FFFFFF"), (190 * pStrength).toInt()),
                    GlassMath.withAlpha(Color.parseColor("#F26BAE"), (215 * pStrength).toInt()),
                    GlassMath.withAlpha(Color.parseColor("#FFFFFF"), (245 * pStrength).toInt()),
                    GlassMath.withAlpha(Color.parseColor("#38D9D9"), (220 * pStrength).toInt())
                ),
                floatArrayOf(0f, 0.22f, 0.42f, 0.62f, 0.80f, 1f)
            )
            canvas.drawPath(clipPath, rimPaint)

            // Inner meniscus thickness ring
            val inset = size * 0.028f
            val innerRect = RectF(rect.left + inset, rect.top + inset, rect.right - inset, rect.bottom - inset)
            val innerPath = SquirclePathFactory.createShapePath(innerRect, config.shapeMode, config.cornerDp)
            val innerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = size * 0.008f
                shader = LinearGradient(
                    innerRect.left, innerRect.top, innerRect.right, innerRect.bottom,
                    Color.argb((175 * glow).toInt(), 255, 255, 255),
                    Color.argb((45 * glow).toInt(), 160, 220, 255),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(innerPath, innerPaint)
        } else {
            // Proposal #2: Top-Edge Specular Rim matching ColorOS 17 Keyboard keycap highlight
            rimPaint.strokeWidth = size * (if (config.preset.isNeonEdge) 0.022f else 0.015f)
            val topCol = if (config.preset.isNeonEdge) {
                GlassMath.withAlpha(brandColor, (240 * glow).toInt())
            } else {
                Color.argb((235 * glow).toInt(), 255, 255, 255)
            }
            val midCol = Color.argb((58 * glow).toInt(), 220, 234, 255)
            val botCol = Color.argb((22 * glow).toInt(), 200, 220, 250)

            if (config.preset.topEdgeSpecular && config.lightAngleDeg in 60..160) {
                rimPaint.shader = LinearGradient(
                    rect.centerX(), rect.top,
                    rect.centerX(), rect.bottom,
                    intArrayOf(topCol, midCol, botCol),
                    floatArrayOf(0f, 0.36f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                val rad = config.lightAngleDeg * PI / 180.0
                val dx = (cos(rad) * rect.width() * 0.5f).toFloat()
                val dy = (sin(rad) * rect.height() * 0.5f).toFloat()
                rimPaint.shader = LinearGradient(
                    rect.centerX() - dx, rect.centerY() - dy,
                    rect.centerX() + dx, rect.centerY() + dy,
                    intArrayOf(topCol, midCol, botCol),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(clipPath, rimPaint)
        }
    }

    private fun drawCloneGlassBadge(canvas: Canvas, rect: RectF, size: Int) {
        val r = size * 0.115f
        val cx = rect.right - r * 0.85f
        val cy = rect.bottom - r * 0.85f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 24, 34, 52)
        }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.01f
            color = Color.argb(220, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, r, bg)
        canvas.drawCircle(cx, cy, r, stroke)

        // Two interlocking glass mini-rings representing App Cloner
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.011f
            color = Color.parseColor("#7DD3FC")
        }
        canvas.drawCircle(cx - r * 0.24f, cy, r * 0.34f, ring)
        ring.color = Color.WHITE
        canvas.drawCircle(cx + r * 0.24f, cy, r * 0.34f, ring)
    }

    private fun drawNotificationGlassDot(canvas: Canvas, rect: RectF, accent: Int, size: Int) {
        val r = size * 0.088f
        val cx = rect.right - r * 0.7f
        val cy = rect.top + r * 0.7f

        val halo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, r * 1.9f,
                Color.argb(145, 255, 76, 98),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r * 1.9f, halo)

        val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                Color.parseColor("#FF6B81"),
                GlassMath.blendArgb(Color.parseColor("#FF2D55"), accent, 0.15f),
                Shader.TileMode.CLAMP
            )
        }
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = size * 0.01f
            color = Color.argb(235, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, r, dot)
        canvas.drawCircle(cx, cy, r, rim)
    }
}
