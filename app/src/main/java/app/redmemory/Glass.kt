package app.redmemory

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Build
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.roundToInt

/** 红色绸面与玻璃控件。透镜只采样所属面板的底图，文字始终由 View 在上层绘制。 */
internal object Glass {
    fun ruby(ctx: Context, radius: Int = 0): Drawable =
        Ruby(radius * ctx.resources.displayMetrics.density)

    fun button(view: View, panel: View? = null) {
        view.background = Lens(view.resources.displayMetrics.density, panel, sheet = false)
        view.elevation = 2f * view.resources.displayMetrics.density
    }

    fun thumb(ctx: Context): Drawable =
        Lens(ctx.resources.displayMetrics.density, null, sheet = false, thumb = true)

    fun sheet(ctx: Context): Drawable =
        Lens(ctx.resources.displayMetrics.density, null, sheet = true)

    private abstract class Surface : Drawable() {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        override fun setAlpha(alpha: Int) { paint.alpha = alpha; invalidateSelf() }
        override fun getAlpha() = paint.alpha
        override fun setColorFilter(filter: ColorFilter?) { paint.colorFilter = filter; invalidateSelf() }
        @Deprecated("Deprecated in Java")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    /** 静态渐变与弧线只在尺寸改变时重建。 */
    private class Ruby(val radius: Float) : Surface() {
        val shape = Path()
        val fold = Path()
        val glint = Path()
        lateinit var base: Shader
        lateinit var light: Shader
        lateinit var edge: Shader

        override fun onBoundsChange(bounds: Rect) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return
            shape.rewind()
            shape.addRoundRect(0f, 0f, w, h, radius, radius, Path.Direction.CW)
            base = LinearGradient(0f, 0f, w * .55f, h,
                intArrayOf(0xFFB51D2C.toInt(), 0xFF9C1021.toInt(), 0xFF720C1D.toInt()),
                null, Shader.TileMode.CLAMP)
            light = RadialGradient(.82f * w, -.1f * h, .62f * w,
                0xB6FF6346.toInt(), 0x00FD3230, Shader.TileMode.CLAMP)
            fold.rewind()
            fold.moveTo(0f, h * .94f)
            fold.cubicTo(w * .58f, h * 1.06f, w * .50f, h * .1f, w * 1.08f, -h * .06f)
            fold.lineTo(w * 1.08f, h)
            fold.lineTo(0f, h)
            fold.close()
            glint.rewind()
            glint.moveTo(w * .44f, h)
            glint.cubicTo(w * .72f, h * .8f, w * .64f, h * .10f, w * 1.04f, h * .02f)
            edge = LinearGradient(w * .53f, h * .8f, w, 0f,
                intArrayOf(0x00F38D62, 0x58FFAB83, 0xADFFE9B9.toInt()), null, Shader.TileMode.CLAMP)
        }

        override fun draw(canvas: Canvas) {
            if (bounds.isEmpty) return
            val save = canvas.save()
            canvas.translate(bounds.left.toFloat(), bounds.top.toFloat())
            canvas.clipPath(shape)
            paint.shader = base
            canvas.drawPaint(paint)
            paint.shader = light
            canvas.drawPaint(paint)
            paint.shader = null
            val alpha = paint.alpha
            paint.color = 0x320E0009
            canvas.drawPath(fold, paint)
            paint.alpha = alpha
            paint.style = Paint.Style.STROKE
            paint.shader = edge
            paint.strokeWidth = (bounds.width() / 490f).coerceAtLeast(1f)
            canvas.drawPath(glint, paint)
            canvas.translate(0f, bounds.height() * .052f)
            paint.alpha = alpha / 3
            canvas.drawPath(glint, paint)
            paint.style = Paint.Style.FILL
            paint.alpha = alpha
            canvas.restoreToCount(save)
        }
    }

    private class Lens(val dp: Float, val panel: View?, val sheet: Boolean, val thumb: Boolean = false) : Surface() {
        val area = RectF()
        val rim = RectF()
        val inside = RectF()
        val clip = Path()
        var radius = 0f
        lateinit var fill: Shader
        lateinit var shine: Shader
        lateinit var bevel: Shader
        val glow = RadialGradient(0f, 0f, 36f * dp, 0x8AFFFFFF.toInt(), 0x00FFFFFF, Shader.TileMode.CLAMP)
        val glowMatrix = Matrix()
        var power = 0f
        var touchX = 0f
        var touchY = 0f
        val animator = ValueAnimator().apply {
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                power = it.animatedValue as Float
                invalidateSelf()
            }
        }
        private val lens = panel?.let { Refraction(it) }

        override fun onBoundsChange(bounds: Rect) {
            if (bounds.isEmpty) return
            area.set(bounds)
            if (thumb) area.inset(2f * dp, 2f * dp)
            inside.set(area)
            inside.inset(1.8f * dp, 1.8f * dp)
            radius = minOf(if (sheet) 28f * dp else Float.MAX_VALUE, area.height() / 2, area.width() / 2)
            rim.set(area)
            rim.inset(.55f * dp, .55f * dp)
            clip.rewind()
            clip.addRoundRect(area, radius, radius, Path.Direction.CW)
            touchX = area.centerX()
            touchY = area.centerY()
            val colors = when {
                thumb -> intArrayOf(0xFFFFFFFF.toInt(), 0xCEF9F6F7.toInt(), 0xF0FFFFFF.toInt())
                sheet && Build.VERSION.SDK_INT < 31 -> intArrayOf(0xFEFFFFFF.toInt(), 0xFCFFF9F7.toInt())
                sheet -> intArrayOf(0xDEFFFFFF.toInt(), 0xD1FFFBF9.toInt(), 0xF4FFFFFF.toInt())
                panel != null -> intArrayOf(0x52FFFFFF, 0x1AFFFFFF, 0x100E0004, 0x38FFF6EA)
                else -> intArrayOf(0xF9FFFFFF.toInt(), 0xBCE5E2E7.toInt(), 0xF2FFFDFC.toInt())
            }
            fill = LinearGradient(0f, area.top, 0f, area.bottom, colors, null, Shader.TileMode.CLAMP)
            shine = LinearGradient(area.left, area.top, area.right, area.bottom,
                intArrayOf(0xFAFFFFFF.toInt(), 0x40FFFFFF, 0x17FFFFFF, 0xCDFFF7E9.toInt()),
                floatArrayOf(0f, .36f, .64f, 1f), Shader.TileMode.CLAMP)
            bevel = LinearGradient(0f, area.top, 0f, area.bottom,
                intArrayOf(0x30FFFFFF, 0x00FFFFFF, 0x00FFFFFF, 0x45FFFFFF),
                floatArrayOf(0f, .20f, .78f, 1f), Shader.TileMode.CLAMP)
        }

        override fun getOutline(outline: Outline) {
            outline.setRoundRect(bounds, radius)
            outline.alpha = if (sheet) .65f else .38f
        }

        override fun getIntrinsicWidth() = if (thumb) (34 * dp).roundToInt() else -1
        override fun getIntrinsicHeight() = if (thumb) (30 * dp).roundToInt() else -1
        override fun isStateful() = !sheet

        override fun setHotspot(x: Float, y: Float) {
            touchX = x
            touchY = y
            if (power > 0f) invalidateSelf()
        }

        override fun onStateChange(state: IntArray): Boolean {
            if (sheet) return false
            val active = android.R.attr.state_pressed in state || android.R.attr.state_focused in state
            val target = if (active) 1f else 0f
            animator.cancel()
            if (target == power) return false
            animator.setFloatValues(power, target)
            animator.duration = if (active) 105L else 260L
            animator.start()
            return true
        }

        override fun jumpToCurrentState() {
            if (animator.isStarted) animator.end()
        }

        override fun draw(canvas: Canvas) {
            if (bounds.isEmpty) return
            val view = callback as? View
            if (lens != null && view != null) {
                val save = canvas.save()
                canvas.clipPath(clip)
                lens.draw(canvas, view, power)
                canvas.restoreToCount(save)
            }
            paint.shader = fill
            canvas.drawRoundRect(area, radius, radius, paint)
            if (power > 0f) {
                glowMatrix.setTranslate(if (thumb) area.centerX() else touchX, if (thumb) area.centerY() else touchY)
                glow.setLocalMatrix(glowMatrix)
                paint.shader = glow
                val alpha = paint.alpha
                paint.alpha = (power * alpha * .72f).roundToInt()
                canvas.drawRoundRect(area, radius, radius, paint)
                paint.alpha = alpha
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp * (1.05f + .5f * power)
            paint.shader = shine
            canvas.drawRoundRect(rim, radius - .55f * dp, radius - .55f * dp, paint)
            if (!sheet) {
                paint.strokeWidth = dp * 3.6f
                paint.shader = bevel
                canvas.drawRoundRect(inside, radius - 1.8f * dp, radius - 1.8f * dp, paint)
            }
            paint.style = Paint.Style.FILL
        }
    }

    /**
     * 缓存按钮下方的一小块底纹，用网格让中心放大、边缘压缩。
     * 按下时只改变网格，不截屏、不重绘面板上的其他控件。
     */
    private class Refraction(private val panel: View) {
        private val mesh = FloatArray((N + 1) * (N + 1) * 2)
        private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        private var tile: Bitmap? = null
        private val last = Rect()
        private var lastW = 0
        private var lastH = 0

        fun draw(canvas: Canvas, view: View, power: Float) {
            val w = view.width
            val h = view.height
            val bg = panel.background ?: return
            if (w <= 0 || h <= 0 || bg.bounds.isEmpty) return
            var x = 0
            var y = 0
            var child = view
            while (child !== panel) {
                x += child.left
                y += child.top
                child = child.parent as? View ?: return
            }
            if (last.left != x || last.top != y || last.width() != w || last.height() != h ||
                lastW != panel.width || lastH != panel.height) {
                last.set(x, y, x + w, y + h)
                lastW = panel.width
                lastH = panel.height
                val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val local = Canvas(bitmap)
                local.translate(-x.toFloat(), -y.toFloat())
                bg.draw(local)
                tile = bitmap
            }
            var index = 0
            for (j in 0..N) for (i in 0..N) {
                val u = 2f * i / N - 1f
                val v = 2f * j / N - 1f
                val k = 1f + (.29f + power * .18f) * (1f - u * u) * (1f - v * v)
                mesh[index++] = (1f + u * k) * w * .5f
                mesh[index++] = (1f + v * k) * h * .5f
            }
            tile?.let { canvas.drawBitmapMesh(it, N, N, mesh, 0, null, 0, paint) }
        }

        companion object { const val N = 16 }
    }
}
