package com.example.coloros17icon.ui.widget

import android.animation.TimeInterpolator
import android.annotation.SuppressLint
import android.content.Context
import androidx.recyclerview.widget.RecyclerView
import androidx.core.widget.NestedScrollView
import android.graphics.drawable.Drawable
import android.graphics.Rect
import android.graphics.PixelFormat
import android.graphics.ColorFilter
import android.graphics.Color
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.example.coloros17icon.R

/** Nền chung của ứng dụng: màu phẳng, ba quầng sáng và dải sáng uốn lượn cho kính bẻ cong. */
class AuroraDrawable(private val context: Context) : Drawable() {
    private val paints = List(3) { Paint(Paint.ANTI_ALIAS_FLAG) }
    private val base = ContextCompat.getColor(context, R.color.bg_base)

    override fun onBoundsChange(b: Rect) {
        val w = b.width().toFloat(); val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val c = intArrayOf(R.color.aurora_a, R.color.aurora_b, R.color.aurora_c).map { ContextCompat.getColor(context, it) }
        val r = maxOf(w, h) * 0.62f
        paints[0].shader = RadialGradient(w * 0.05f, h * 0.02f, r, c[0], c[0] and 0xFFFFFF, Shader.TileMode.CLAMP)
        paints[1].shader = RadialGradient(w * 1.05f, h * 0.38f, r, c[1], c[1] and 0xFFFFFF, Shader.TileMode.CLAMP)
        paints[2].shader = RadialGradient(w * 0.15f, h * 1.02f, r, c[2], c[2] and 0xFFFFFF, Shader.TileMode.CLAMP)
    }

    override fun draw(canvas: Canvas) {
        canvas.save(); canvas.clipRect(bounds)
        canvas.drawColor(base)
        paints.forEach { canvas.drawRect(bounds, it) }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) = Unit
    override fun setColorFilter(colorFilter: ColorFilter?) = Unit
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE

    companion object {
        fun isDark(c: Context) = c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

        /** Nền đầy đủ cho một màn hình hoặc một bảng trượt. */
        fun scene(c: Context): LiquidSceneDrawable = LiquidSceneDrawable(AuroraDrawable(c),
            if (isDark(c)) LiquidRibbons(true, 0xFF19A38A.toInt(), 0xFF5B4FD0.toInt(), 0xFFB0528F.toInt())
            else LiquidRibbons(false, 0xFF9CEADB.toInt(), 0xFFC9BBFB.toInt(), 0xFFF3B9DC.toInt()))
    }
}

/** Khung nền của trang, kính bên trong tự nhìn thấy nền này. */
class AuroraFrame @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs) {
    init { LiquidScene.attach(this, AuroraDrawable.scene(context)) }
}

/** Trang cuộn mờ dần ở mép trên, để nội dung không cắt cụt dưới hình xem trước. */
class TopFadeScrollView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : NestedScrollView(context, attrs) {
    init {
        isVerticalFadingEdgeEnabled = true; setFadingEdgeLength((18f * resources.displayMetrics.density).toInt())
        // Thanh chọn phía trên cần nhô ra ngoài khung nên trang cha không cắt; khung cuộn phải tự cắt để thẻ không trượt đè lên hình xem trước
        outlineProvider = android.view.ViewOutlineProvider.BOUNDS; clipToOutline = true
    }
    override fun getBottomFadingEdgeStrength() = 0f
    override fun isPaddingOffsetRequired() = true
    override fun getTopPaddingOffset() = -paddingTop
}

/** Cả lưới icon nằm trên một tấm kính, các ô cách nhau bằng vạch mảnh. */
class GridGlass(private val columns: Int, private val headers: Int) : RecyclerView.ItemDecoration() {
    private val box = RectF()
    private val line = Paint()

    override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val total = (parent.adapter?.itemCount ?: 0) - headers
        if (total <= 0) return
        val ctx = parent.context
        val d = ctx.resources.displayMetrics.density
        var top = Float.NaN; var bottom = 0f; var left = Float.MAX_VALUE; var right = 0f; var cell = 0f
        val rows = java.util.TreeMap<Int, Float>()
        for (i in 0 until parent.childCount) {
            val v = parent.getChildAt(i)
            val at = parent.getChildAdapterPosition(v) - headers
            if (at < 0) continue
            val y = v.top + v.translationY
            if (at % columns == 0) { rows[at / columns] = y; left = minOf(left, v.left.toFloat()) }
            right = maxOf(right, v.right.toFloat()); cell = v.width.toFloat()
            top = if (top.isNaN()) y else minOf(top, y); bottom = maxOf(bottom, v.bottom + v.translationY)
        }
        if (top.isNaN() || rows.isEmpty()) return
        val firstRow = rows.firstKey(); val lastRow = rows.lastKey()
        // Hàng nằm ngoài màn hình vẫn thuộc cùng một tấm kính nên mép kính phải nằm ngoài tầm nhìn
        val over = 70f * d
        box.set(left, if (firstRow == 0) top - 4f * d else minOf(top, 0f) - over, maxOf(right, left + cell * columns),
            if (lastRow == (total - 1) / columns) bottom + 4f * d else maxOf(bottom, parent.height.toFloat()) + over)
        val dark = AuroraDrawable.isDark(ctx)
        LiquidGlass.draw(c, parent, box, 28f * d, ctx.getColor(R.color.card), ctx.getColor(R.color.card_low), LiquidStyle.alpha(Color.WHITE, 0.22f), d, dark)
        line.color = LiquidStyle.alpha(if (dark) Color.WHITE else 0xFF17304F.toInt(), if (dark) 0.11f else 0.085f)
        val t = 0.8f * d
        for ((row, y) in rows) if (row > 0) c.drawRect(box.left + 14f * d, y - t / 2, box.right - 14f * d, y + t / 2, line)
        val y0 = maxOf(box.top + 14f * d, 0f); val y1 = minOf(box.bottom - 14f * d, parent.height.toFloat())
        if (y1 > y0) for (k in 1 until columns) { val x = box.left + box.width() * k / columns; c.drawRect(x - t / 2, y0, x + t / 2, y1, line) }
    }

    override fun getItemOffsets(out: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
        val at = parent.getChildAdapterPosition(view) - headers
        if (at < 0) return
        if (at < columns) out.top = (4f * view.resources.displayMetrics.density).toInt()
    }
}

/**
 * Khung có lớp kính mờ thật (Android 12+): con đầu tiên là nội dung, mọi [GlassPane] nằm trên sẽ thấy nội dung
 * bên dưới được làm mờ trực tiếp bằng GPU. Máy cũ hơn dùng nền gần đặc để vẫn dễ đọc.
 */
class GlassScaffold @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : FrameLayout(context, attrs), LiquidSource {

    internal val panes = ArrayList<GlassPane>()

    /** Chiều cao thanh trạng thái: vùng này được làm mờ dần để nội dung cuộn qua không đè lên giờ và biểu tượng. */
    var topInset = 0
        set(v) { if (field != v) { field = v; invalidate() } }
    private val topScrim = Paint()
    private val blur: Any? = if (Build.VERSION.SDK_INT >= 31) BlurLayer(this) else null

    override val liquidNode: Any? get() = if (Build.VERSION.SDK_INT >= 31) (blur as? BlurLayer)?.recorded else null
    override val liquidView: View get() = this

    override fun dispatchDraw(canvas: Canvas) {
        val layer = blur
        if (Build.VERSION.SDK_INT >= 31 && layer is BlurLayer && canvas.isHardwareAccelerated && childCount > 0) layer.draw(canvas)
        else {
            super.dispatchDraw(canvas)
            if (topInset > 0) {
                val h = topInset * 1.35f
                val c = ContextCompat.getColor(context, R.color.bg_base)
                topScrim.shader = LinearGradient(0f, 0f, 0f, h, intArrayOf(c, (c and 0xFFFFFF) or (0xD9 shl 24), c and 0xFFFFFF), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, width.toFloat(), h, topScrim)
            }
        }
    }

    internal fun drawOne(canvas: Canvas, index: Int) {
        val child = getChildAt(index)
        if (child.visibility == VISIBLE || child.animation != null) drawChild(canvas, child, drawingTime)
    }

    @RequiresApi(31)
    private class BlurLayer(private val host: GlassScaffold) {
        private val content = RenderNode("glass-content")
        private val nodes = HashMap<GlassPane, RenderNode>()
        private val lensKeys = HashMap<GlassPane, String>()

        /** Nội dung đã vẽ ít nhất một lần, dock dùng lại để khúc xạ. */
        var recorded: RenderNode? = null
            private set
        private val at = IntArray(2)
        private val origin = IntArray(2)
        private val d = host.resources.displayMetrics.density
        private val top = RenderNode("glass-top").apply { setRenderEffect(RenderEffect.createBlurEffect(14f * d, 14f * d, Shader.TileMode.CLAMP)) }
        private val mask = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
        private val shape = Path()
        private val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF9FB2D0.toInt()
            setShadowLayer(16f * d, 0f, 7f * d, ContextCompat.getColor(host.context, R.color.pane_shadow))
        }

        fun draw(canvas: Canvas) {
            content.setPosition(0, 0, host.width, host.height)
            host.drawOne(content.beginRecording(), 0)
            content.endRecording()
            recorded = content
            canvas.drawRenderNode(content)
            drawTop(canvas)
            host.getLocationInWindow(origin)
            for (pane in host.panes) {
                if (!pane.isShown || pane.width == 0 || pane.height == 0) continue
                pane.getLocationInWindow(at)
                drawPane(canvas, pane, (at[0] - origin[0]).toFloat(), (at[1] - origin[1]).toFloat())
            }
            for (i in 1 until host.childCount) host.drawOne(canvas, i)
        }

        private fun drawTop(canvas: Canvas) {
            if (host.topInset <= 0) return
            val h = (host.topInset * 1.45f).toInt()
            top.setPosition(0, 0, host.width, h)
            top.beginRecording().drawRenderNode(content)
            top.endRecording()
            val w = host.width.toFloat()
            val layer = canvas.saveLayer(0f, 0f, w, h.toFloat(), null)
            canvas.drawRenderNode(top)
            mask.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(-0x1000000, -0x1000000, 0), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h.toFloat(), mask)
            canvas.restoreToCount(layer)
        }

        private fun drawPane(canvas: Canvas, pane: GlassPane, x: Float, y: Float) {
            val node = nodes.getOrPut(pane) { RenderNode("glass-pane").apply { clipToOutline = true } }
            val key = "${pane.width}x${pane.height}"
            if (lensKeys[pane] != key) {
                lensKeys[pane] = key
                val radius = 12f * d
                val vivid = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.45f) })
                val soft = RenderEffect.createChainEffect(
                    RenderEffect.createColorFilterEffect(vivid),
                    RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
                val box = RectF(0f, 0f, pane.width.toFloat(), pane.height.toFloat())
                val round = minOf(pane.radius, pane.height / 2f)
                val deep = minOf(18f * d, pane.height / 2f)
                node.setRenderEffect(
                    if (Build.VERSION.SDK_INT >= 33) RenderEffect.createChainEffect(LiquidLens.effect(box, round, deep, deep * 1.25f, 0.35f), soft) else soft)
            }
            node.setPosition(0, 0, pane.width, pane.height)
            node.setOutline(Outline().apply { setRoundRect(0, 0, pane.width, pane.height, pane.radius) })
            node.alpha = pane.alpha
            node.beginRecording().let { rec ->
                rec.translate(-x, -y)
                rec.drawRenderNode(content)
            }
            node.endRecording()
            canvas.save()
            canvas.translate(x, y)
            // Bóng chỉ vẽ bên ngoài tấm kính, nếu không sẽ thấy vệt tối xuyên qua mặt kính.
            shape.rewind()
            shape.addRoundRect(0f, 0f, pane.width.toFloat(), pane.height.toFloat(), pane.radius, pane.radius, Path.Direction.CW)
            canvas.save()
            canvas.clipOutPath(shape)
            canvas.drawPath(shape, shadow)
            canvas.restore()
            canvas.drawRenderNode(node)
            canvas.restore()
        }
    }
}

/** Tấm kính nổi: lớp phủ trong, viền contour glow sáng ở góc trên trái và dưới phải. */
class GlassPane @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : LinearLayout(context, attrs) {

    val radius: Float
    private val accent: Boolean
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.GlassPane)
        radius = a.getDimension(R.styleable.GlassPane_glassRadius, 28f * resources.displayMetrics.density)
        accent = a.getBoolean(R.styleable.GlassPane_glassAccent, false)
        a.recycle()
        setWillNotDraw(false)
        outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                outline.setRoundRect(0, 0, view.width, view.height, radius)
                outline.alpha = 1f
            }
        }
        // Android 12+ dùng bóng do GlassScaffold vẽ; máy cũ có nền đặc nên dùng bóng hệ thống.
        if (Build.VERSION.SDK_INT < 31) elevation = 10f * resources.displayMetrics.density
        if (Build.VERSION.SDK_INT in 28..30) {
            outlineAmbientShadowColor = 0x33203A66
            outlineSpotShadowColor = 0x66203A66
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        host()?.panes?.add(this)
    }

    override fun onDetachedFromWindow() {
        host()?.panes?.remove(this)
        super.onDetachedFromWindow()
    }

    private fun host(): GlassScaffold? {
        var p = parent
        while (p is ViewGroup) { if (p is GlassScaffold) return p; p = p.parent }
        return null
    }

    override fun onDraw(canvas: Canvas) {
        fun col(id: Int) = ContextCompat.getColor(context, id)
        val d = resources.displayMetrics.density
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        val r = minOf(radius, rect.height() / 2, rect.width() / 2)
        if (accent) LiquidGlass.draw(canvas, this, rect, r, col(R.color.accent_top), col(R.color.accent_bottom), LiquidStyle.alpha(Color.WHITE, 0.45f), d, true)
        else {
            fill.color = col(if (Build.VERSION.SDK_INT >= 31) R.color.glass_bar else R.color.glass_bar_solid)
            canvas.drawRoundRect(rect, r, r, fill)
            LiquidGlass.skin(canvas, rect, r, LiquidStyle.alpha(Color.WHITE, 0.25f), d, AuroraDrawable.isDark(context))
        }
    }
}

/** Phản hồi chạm mềm kiểu ColorOS 17: nhún xuống khi chạm, bật lại khi thả. */
object Squish {
    private val down: TimeInterpolator = PathInterpolator(0.3f, 0f, 0.2f, 1f)
    private val up: TimeInterpolator = OvershootInterpolator(2.6f)

    @SuppressLint("ClickableViewAccessibility")
    fun attach(view: View, scale: Float = 0.95f) {
        view.setOnTouchListener { v, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(scale).scaleY(scale).setDuration(110).setInterpolator(down).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(260).setInterpolator(up).start()
            }
            false
        }
    }
}
