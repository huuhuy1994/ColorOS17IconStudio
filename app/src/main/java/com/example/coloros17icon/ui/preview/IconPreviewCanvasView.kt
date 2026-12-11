package com.example.coloros17icon.ui.preview

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

/**
 * Dual-mode real-time preview canvas:
 * 1) SINGLE_MACRO: Studio showcase of the active icon over selectable Light / Dark / Aurora backdrops.
 * 2) HOMESCREEN_SPLIT: Live 4x3 Homescreen Grid + Frosted Dock with an interactive draggable
 *    Before / After Split Slider comparing Original icons vs. ColorOS 17 Liquid Glass icons!
 */
class IconPreviewCanvasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class PreviewMode {
        SINGLE_MACRO,
        HOMESCREEN_SPLIT
    }

    enum class BackdropTheme(val label: String) {
        SLATE_STUDIO("Studio Xanh Đá"),
        OBSIDIAN_CARBON("Carbon Tối"),
        AURORA_DAY("Cực Quang Sáng"),
        WALLPAPER_TINT("Theo Hình Nền")
    }

    data class SandboxTile(
        val label: String,
        val originalBitmap: Bitmap,
        val glassBitmap: Bitmap
    )

    var previewMode: PreviewMode = PreviewMode.SINGLE_MACRO
        set(value) {
            field = value
            invalidate()
        }

    var backdropTheme: BackdropTheme = BackdropTheme.SLATE_STUDIO
        set(value) {
            field = value
            invalidate()
        }

    var wallpaperAccentColor: Int = Color.parseColor("#2F80ED")
        set(value) {
            field = value
            invalidate()
        }

    private var activeBitmap: Bitmap? = null
    private var activeAppLabel: String = "Ứng dụng"
    private var activeBadgeText: String = "ColorOS 17 Liquid Glass"
    private var sandboxTiles: List<SandboxTile> = emptyList()
    private var splitFraction: Float = 0.38f // 0..1 draggable before/after divider

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(230, 255, 255, 255)
        strokeWidth = 3f
    }
    private val dockPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val clipRect = RectF()
    private val tempRect = RectF()

    fun setSinglePreview(bitmap: Bitmap?, appLabel: String, badgeText: String) {
        activeBitmap = bitmap
        activeAppLabel = appLabel
        activeBadgeText = badgeText
        invalidate()
    }

    fun setSandboxTiles(tiles: List<SandboxTile>) {
        sandboxTiles = tiles
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (previewMode != PreviewMode.HOMESCREEN_SPLIT || width <= 0) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                splitFraction = (event.x / width.toFloat()).coerceIn(0.08f, 0.92f)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val d = resources.displayMetrics.density
        val radius = 22f * d
        clipRect.set(0f, 0f, w, h)

        val save = canvas.save()
        val clipPath = android.graphics.Path().apply {
            addRoundRect(clipRect, radius, radius, android.graphics.Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        drawStudioBackdrop(canvas, w, h)

        if (previewMode == PreviewMode.SINGLE_MACRO) {
            drawSingleMacro(canvas, w, h, d)
        } else {
            drawHomescreenSplit(canvas, w, h, d)
        }

        // Crisp glass frame border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * d
            color = Color.argb(90, 255, 255, 255)
        }
        canvas.drawRoundRect(clipRect, radius, radius, borderPaint)
        canvas.restoreToCount(save)
    }

    private fun drawStudioBackdrop(canvas: Canvas, w: Float, h: Float) {
        val colors = when (backdropTheme) {
            BackdropTheme.SLATE_STUDIO -> intArrayOf(
                Color.parseColor("#2A3B52"),
                Color.parseColor("#435A74"),
                Color.parseColor("#1D2A3D")
            )
            BackdropTheme.OBSIDIAN_CARBON -> intArrayOf(
                Color.parseColor("#161A22"),
                Color.parseColor("#0C0F14"),
                Color.parseColor("#141C2B")
            )
            BackdropTheme.AURORA_DAY -> intArrayOf(
                Color.parseColor("#DCEBFF"),
                Color.parseColor("#E9DDFC"),
                Color.parseColor("#D5ECFA")
            )
            BackdropTheme.WALLPAPER_TINT -> intArrayOf(
                wallpaperAccentColor,
                Color.parseColor("#1C2538"),
                Color.parseColor("#0F172A")
            )
        }
        bgPaint.shader = LinearGradient(0f, 0f, w, h, colors, floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)
    }

    private fun drawSingleMacro(canvas: Canvas, w: Float, h: Float, d: Float) {
        val iconSize = minOf(w * 0.44f, h * 0.56f)
        val cx = w * 0.5f
        val cy = h * 0.43f
        tempRect.set(cx - iconSize * 0.5f, cy - iconSize * 0.5f, cx + iconSize * 0.5f, cy + iconSize * 0.5f)
        activeBitmap?.let { bmp ->
            canvas.drawBitmap(bmp, null, tempRect, bmpPaint)
        }

        val isLightBg = backdropTheme == BackdropTheme.AURORA_DAY
        labelPaint.color = if (isLightBg) Color.parseColor("#152236") else Color.WHITE
        labelPaint.textSize = 14.5f * d
        canvas.drawText(activeAppLabel, cx, tempRect.bottom + 20f * d, labelPaint)

        // Subtle pill badge beneath app title
        val pillW = (activeBadgeText.length * 6.5f * d).coerceIn(135f * d, w * 0.84f)
        val pillH = 24f * d
        val pillTop = tempRect.bottom + 28f * d
        val pillRect = RectF(cx - pillW * 0.5f, pillTop, cx + pillW * 0.5f, pillTop + pillH)
        badgePaint.color = if (isLightBg) Color.argb(145, 255, 255, 255) else Color.argb(90, 10, 16, 28)
        canvas.drawRoundRect(pillRect, pillH * 0.5f, pillH * 0.5f, badgePaint)

        labelPaint.textSize = 11f * d
        labelPaint.color = if (isLightBg) Color.parseColor("#2A3B54") else Color.parseColor("#D6E4FF")
        val fm = labelPaint.fontMetrics
        canvas.drawText(activeBadgeText, cx, pillRect.centerY() - (fm.ascent + fm.descent) * 0.5f, labelPaint)
    }

    private fun drawHomescreenSplit(canvas: Canvas, w: Float, h: Float, d: Float) {
        val isLightBg = backdropTheme == BackdropTheme.AURORA_DAY
        val textCol = if (isLightBg) Color.parseColor("#142136") else Color.WHITE
        val cols = 4
        val padX = 14f * d
        val topPad = 24f * d
        val dockH = 54f * d
        val gridH = h - topPad - dockH - 12f * d
        val cellW = (w - padX * 2f) / cols
        val rows = 2
        val cellH = gridH / rows
        val iconSide = minOf(cellW * 0.64f, cellH * 0.60f)

        val splitX = w * splitFraction

        fun drawGrid(useGlass: Boolean) {
            labelPaint.textSize = 10.5f * d
            labelPaint.color = textCol
            val gridCount = minOf(8, sandboxTiles.size)
            for (i in 0 until gridCount) {
                val tile = sandboxTiles[i]
                val col = i % cols
                val row = i / cols
                val cx = padX + col * cellW + cellW * 0.5f
                val cy = topPad + row * cellH + iconSide * 0.5f
                tempRect.set(cx - iconSide * 0.5f, cy - iconSide * 0.5f, cx + iconSide * 0.5f, cy + iconSide * 0.5f)
                canvas.drawBitmap(if (useGlass) tile.glassBitmap else tile.originalBitmap, null, tempRect, bmpPaint)
                canvas.drawText(tile.label.take(10), cx, tempRect.bottom + 13f * d, labelPaint)
            }

            // Frosted Glass Bottom Dock (4 items)
            val dockRect = RectF(padX, h - dockH - 8f * d, w - padX, h - 8f * d)
            dockPaint.color = if (isLightBg) Color.argb(155, 255, 255, 255) else Color.argb(110, 18, 26, 40)
            canvas.drawRoundRect(dockRect, 20f * d, 20f * d, dockPaint)
            val dockIconSide = minOf(iconSide * 0.90f, dockRect.height() * 0.74f)
            val dockCount = minOf(4, sandboxTiles.size)
            for (i in 0 until dockCount) {
                val tile = sandboxTiles[i]
                val cx = dockRect.left + (i + 0.5f) * (dockRect.width() / 4f)
                val cy = dockRect.centerY()
                tempRect.set(cx - dockIconSide * 0.5f, cy - dockIconSide * 0.5f, cx + dockIconSide * 0.5f, cy + dockIconSide * 0.5f)
                canvas.drawBitmap(if (useGlass) tile.glassBitmap else tile.originalBitmap, null, tempRect, bmpPaint)
            }
        }

        // Left side = Original Icons
        val leftSave = canvas.save()
        canvas.clipRect(0f, 0f, splitX, h)
        drawGrid(useGlass = false)
        canvas.restoreToCount(leftSave)

        // Right side = ColorOS 17 Glass Icons
        val rightSave = canvas.save()
        canvas.clipRect(splitX, 0f, w, h)
        drawGrid(useGlass = true)
        canvas.restoreToCount(rightSave)

        // Draggable Split Divider + Handle
        dividerPaint.strokeWidth = 2f * d
        canvas.drawLine(splitX, 0f, splitX, h, dividerPaint)
        badgePaint.color = Color.WHITE
        canvas.drawCircle(splitX, h * 0.45f, 13f * d, badgePaint)
        labelPaint.color = Color.parseColor("#142136")
        labelPaint.textSize = 11f * d
        canvas.drawText("⇄", splitX, h * 0.45f + 4f * d, labelPaint)

        // Top corner tags: "Gốc" vs "ColorOS 17"
        badgePaint.color = Color.argb(135, 10, 16, 28)
        canvas.drawRoundRect(RectF(10f * d, 6f * d, 62f * d, 22f * d), 8f * d, 8f * d, badgePaint)
        canvas.drawRoundRect(RectF(w - 88f * d, 6f * d, w - 10f * d, 22f * d), 8f * d, 8f * d, badgePaint)
        labelPaint.color = Color.WHITE
        labelPaint.textSize = 9.5f * d
        canvas.drawText("Gốc", 36f * d, 17.5f * d, labelPaint)
        canvas.drawText("ColorOS 17", w - 49f * d, 17.5f * d, labelPaint)
    }
}
