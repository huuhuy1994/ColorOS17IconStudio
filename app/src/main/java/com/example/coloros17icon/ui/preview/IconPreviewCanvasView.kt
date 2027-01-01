package com.example.coloros17icon.ui.preview

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewOutlineProvider
import androidx.core.content.ContextCompat
import com.example.coloros17icon.R
import kotlin.math.abs
import kotlin.math.min

/**
 * Khung xem trước trên nền hình nền giả lập:
 * SINGLE - một icon cỡ lớn; HOME - màn hình chính thu nhỏ; COMPARE - kéo vạch để so icon gốc với icon kính.
 */
class IconPreviewCanvasView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null, defStyleAttr: Int = 0) :
    View(context, attrs, defStyleAttr) {

    enum class Mode { SINGLE, HOME, COMPARE }

    enum class Backdrop(val label: String, val base: IntArray, val glow: IntArray) {
        OCEAN("Đại dương", intArrayOf(0xFF2E7FD6.toInt(), 0xFF5A4FCF.toInt()), intArrayOf(0xFF6FE3E1.toInt(), 0xFFC7A6FF.toInt(), 0xFFFF9AC2.toInt())),
        SUNSET("Hoàng hôn", intArrayOf(0xFFFF9A6B.toInt(), 0xFF8A3FA8.toInt()), intArrayOf(0xFFFFE08A.toInt(), 0xFFFF6FA5.toInt(), 0xFF5D6BFF.toInt())),
        MIST("Sương sớm", intArrayOf(0xFFDDEBFB.toInt(), 0xFFC5D3EE.toInt()), intArrayOf(0xFFFFFFFF.toInt(), 0xFFBFEFE3.toInt(), 0xFFE3D2FF.toInt())),
        NIGHT("Đêm", intArrayOf(0xFF152238.toInt(), 0xFF070B14.toInt()), intArrayOf(0xFF1E5E86.toInt(), 0xFF3C2C86.toInt(), 0xFF0E6B5C.toInt()));

        val light: Boolean get() = this == MIST
    }

    data class Tile(val label: String, val original: Bitmap?, val glass: Bitmap)

    var mode = Mode.SINGLE
        set(v) { field = v; invalidate() }
    var backdrop = Backdrop.OCEAN
        set(v) { field = v; buildBackdrop(); invalidate() }

    private var single: Bitmap? = null
    private var title = ""
    private var caption = ""
    private var tiles: List<Tile> = emptyList()
    private var split = 0.5f

    private val d = resources.displayMetrics.density
    private val sp = resources.configuration.fontScale.coerceAtMost(1.2f) * d
    private val radius = 28f * d
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }
    private val plain = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 1.4f * d }
    private val layers = ArrayList<Paint>()
    private val rect = RectF()
    private val handle = ContextCompat.getDrawable(context, R.drawable.ic_split)!!

    init {
        clipToOutline = true
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, radius)
        }
    }

    fun setSingle(bitmap: Bitmap?, title: String, caption: String) {
        single = bitmap
        this.title = title
        this.caption = caption
        contentDescription = "Xem trước icon $title"
        invalidate()
    }

    fun setTiles(list: List<Tile>) {
        tiles = list
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        buildBackdrop()
        rim.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xCCFFFFFF.toInt(), 0x22FFFFFF, 0x22FFFFFF, 0x99FFFFFF.toInt()), floatArrayOf(0f, 0.35f, 0.7f, 1f), Shader.TileMode.CLAMP)
    }

    private fun buildBackdrop() {
        layers.clear()
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        layers += Paint().apply { shader = LinearGradient(0f, 0f, w * 0.6f, h, backdrop.base, null, Shader.TileMode.CLAMP) }
        val spots = listOf(Triple(0.08f, 0.10f, 0.75f), Triple(0.95f, 0.30f, 0.62f), Triple(0.35f, 1.05f, 0.70f))
        spots.forEachIndexed { i, (x, y, r) ->
            val c = backdrop.glow[i]
            layers += Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(w * x, h * y, maxOf(w, h) * r, (c and 0xFFFFFF) or (0xB8 shl 24), c and 0xFFFFFF, Shader.TileMode.CLAMP)
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (mode != Mode.COMPARE) return super.onTouchEvent(e)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> if (abs(e.x - split * width) > 56 * d) return false
            MotionEvent.ACTION_MOVE -> Unit
            else -> { parent?.requestDisallowInterceptTouchEvent(false); return true }
        }
        parent?.requestDisallowInterceptTouchEvent(true)
        split = (e.x / width).coerceIn(0.06f, 0.94f)
        invalidate()
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        layers.forEach { canvas.drawRect(0f, 0f, w, h, it) }
        when (mode) {
            Mode.SINGLE -> drawSingle(canvas, w, h)
            Mode.HOME -> drawHome(canvas, w, h, original = false)
            Mode.COMPARE -> drawCompare(canvas, w, h)
        }
        rect.set(0f, 0f, w, h)
        rect.inset(rim.strokeWidth / 2, rim.strokeWidth / 2)
        canvas.drawRoundRect(rect, radius, radius, rim)
    }

    private val ink: Int get() = if (backdrop.light) 0xFF17263E.toInt() else Color.WHITE

    private fun label(canvas: Canvas, s: String, x: Float, y: Float, size: Float, max: Float, color: Int = ink) {
        text.textSize = size
        text.color = color
        if (backdrop.light) text.clearShadowLayer() else text.setShadowLayer(3f * d, 0f, 1f * d, 0x66000000)
        canvas.drawText(TextUtils.ellipsize(s, text, max, TextUtils.TruncateAt.END).toString(), x, y, text)
    }

    private fun drawSingle(canvas: Canvas, w: Float, h: Float) {
        val side = min(w * 0.52f, h * 0.60f)
        val top = h * 0.105f
        rect.set((w - side) / 2, top, (w + side) / 2, top + side)
        single?.let { canvas.drawBitmap(it, null, rect, bmpPaint) }
        label(canvas, title, w / 2, top + side + 30 * d, 18 * sp, w * 0.86f)
        label(canvas, caption, w / 2, top + side + 52 * d, 13 * sp, w * 0.86f, if (backdrop.light) 0xFF44546D.toInt() else 0xE6FFFFFF.toInt())
    }

    private fun drawHome(canvas: Canvas, w: Float, h: Float, original: Boolean) {
        if (tiles.isEmpty()) return
        val pad = 16f * d
        val cell = (w - pad * 2) / 4
        val dockH = h * 0.30f
        val rowH = (h - dockH - 22 * d) / 2
        val side = min(cell * 0.70f, rowH - 24 * d)
        for (i in 0 until min(8, tiles.size)) {
            val x = pad + cell * (i % 4) + cell / 2
            val y = 16 * d + rowH * (i / 4)
            drawTile(canvas, tiles[i], x, y, side, original)
            label(canvas, tiles[i].label, x, y + side + 14 * d, 11 * sp, cell - 6 * d)
        }
        rect.set(12 * d, h - dockH, w - 12 * d, h - 12 * d)
        plain.shader = null
        plain.color = if (backdrop.light) 0x80FFFFFF.toInt() else 0x40FFFFFF
        canvas.drawRoundRect(rect, 24 * d, 24 * d, plain)
        val dockSide = min(cell * 0.70f, rect.height() - 14 * d)
        val cy = rect.centerY() - dockSide / 2
        for (i in 8 until min(12, tiles.size)) drawTile(canvas, tiles[i], pad + cell * (i - 8) + cell / 2, cy, dockSide, original)
    }

    private fun drawTile(canvas: Canvas, t: Tile, cx: Float, top: Float, side: Float, original: Boolean) {
        val box = RectF(cx - side / 2, top, cx + side / 2, top + side)
        val before = t.original
        if (original && before != null) {
            box.inset(side * 0.04f, side * 0.04f)
            canvas.drawBitmap(before, null, box, bmpPaint)
        } else canvas.drawBitmap(t.glass, null, box, bmpPaint)
    }

    private fun drawCompare(canvas: Canvas, w: Float, h: Float) {
        val x = split * w
        canvas.save()
        canvas.clipRect(0f, 0f, x, h)
        drawHome(canvas, w, h, original = true)
        canvas.restore()
        canvas.save()
        canvas.clipRect(x, 0f, w, h)
        drawHome(canvas, w, h, original = false)
        canvas.restore()
        plain.color = Color.WHITE
        canvas.drawRect(x - 1.2f * d, 0f, x + 1.2f * d, h, plain)
        val r = 18 * d
        val y = h * 0.62f
        plain.setShadowLayer(6 * d, 0f, 2 * d, 0x55000000)
        canvas.drawCircle(x, y, r, plain)
        plain.clearShadowLayer()
        handle.setBounds((x - 12 * d).toInt(), (y - 12 * d).toInt(), (x + 12 * d).toInt(), (y + 12 * d).toInt())
        handle.draw(canvas)
    }
}
