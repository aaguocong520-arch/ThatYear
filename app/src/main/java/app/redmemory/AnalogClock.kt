package app.redmemory

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import java.util.Calendar

/**
 * 指针时钟：表盘 + 时针 / 分针 / 秒针 + 12 个刻度。
 * 颜色与台历整体一致（砖红指针、米色表盘）。
 */
class AnalogClock(context: Context) : View(context) {

    private val dial = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF9E1B1E.toInt()
        strokeWidth = dp(3f)
    }
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFFFDF7.toInt()
    }
    private val tickBig = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF9E1B1E.toInt()
        strokeWidth = dp(2.4f)
        strokeCap = Paint.Cap.ROUND
    }
    private val tickSmall = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0x669E1B1E
        strokeWidth = dp(1.4f)
        strokeCap = Paint.Cap.ROUND
    }
    private val hourHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF7E1316.toInt()
        strokeWidth = dp(6f)
        strokeCap = Paint.Cap.ROUND
    }
    private val minuteHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF9E1B1E.toInt()
        strokeWidth = dp(4f)
        strokeCap = Paint.Cap.ROUND
    }
    private val secondHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFFC9A227.toInt()
        strokeWidth = dp(1.8f)
        strokeCap = Paint.Cap.ROUND
    }
    private val center = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFF9E1B1E.toInt()
    }

    private val numeral = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7E1316.toInt()
        textAlign = Paint.Align.CENTER
    }

    private fun dp(v: Float) = v * resources.displayMetrics.density

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = minOf(cx, cy) - dp(6f)

        canvas.drawCircle(cx, cy, r, rim)
        canvas.drawCircle(cx, cy, r, dial)

        // 刻度
        for (i in 0 until 60) {
            val ang = Math.toRadians(i * 6.0 - 90)
            val big = i % 5 == 0
            val r1 = r - if (big) dp(14f) else dp(8f)
            val r2 = r - dp(4f)
            val p = if (big) tickBig else tickSmall
            canvas.drawLine(
                cx + (r1 * Math.cos(ang)).toFloat(), cy + (r1 * Math.sin(ang)).toFloat(),
                cx + (r2 * Math.cos(ang)).toFloat(), cy + (r2 * Math.sin(ang)).toFloat(),
                p
            )
        }

        // 1-12 数字刻度
        numeral.textSize = r * 0.115f
        val fontMetrics = numeral.fontMetrics
        val numR = r - dp(26f)
        for (n in 1..12) {
            val ang = Math.toRadians(n * 30.0 - 90)
            val nx = cx + (numR * Math.cos(ang)).toFloat()
            val ny = cy + (numR * Math.sin(ang)).toFloat() - (fontMetrics.ascent + fontMetrics.descent) / 2f
            canvas.drawText("$n", nx, ny, numeral)
        }

        val c = Calendar.getInstance()
        val h = c.get(Calendar.HOUR)
        val m = c.get(Calendar.MINUTE)
        val s = c.get(Calendar.SECOND)

        fun hand(deg: Double, len: Float, paint: Paint, back: Float = 0f) {
            val a = Math.toRadians(deg - 90)
            canvas.drawLine(
                cx - (back * Math.cos(a)).toFloat(), cy - (back * Math.sin(a)).toFloat(),
                cx + (len * Math.cos(a)).toFloat(), cy + (len * Math.sin(a)).toFloat(),
                paint
            )
        }

        hand((h + m / 60.0) * 30.0, r * 0.5f, hourHand)
        hand((m + s / 60.0) * 6.0, r * 0.72f, minuteHand)
        hand(s * 6.0, r * 0.86f, secondHand, back = r * 0.14f)

        canvas.drawCircle(cx, cy, dp(5f), center)
    }
}
