package app.redmemory

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** 纪念日详情 */
class DetailActivity : Activity() {

    private val red = 0xFFB01F24.toInt()
    private val ink = 0xFF1C1C1C.toInt()
    private val gray = 0xFF8A8A8E.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NativeCore.init()
        val index = intent.getIntExtra(EXTRA_INDEX, -1)
        val e = NativeCore.event(index) ?: run { finish(); return }
        val today = Today.now()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        // 顶栏
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Glass.ruby(context)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        bar.addView(TextView(this).apply {
            text = "‹"
            textSize = 28f
            setTextColor(Color.WHITE)
            contentDescription = "返回"
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(3))
            Glass.button(this, bar)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(14) })
        bar.addView(TextView(this).apply {
            text = e.category + "纪念日"
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))

        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(28))
        }

        body.addView(TextView(this).apply {
            text = e.title
            textSize = 21f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ink)
            setLineSpacing(0f, 1.2f)
        })

        body.addView(TextView(this).apply {
            text = e.dateText
            textSize = 14f
            setTextColor(red)
            setPadding(0, dp(8), 0, 0)
        })

        // 倒计时卡片
        val days = NativeCore.daysUntil(e.m, e.d, today)
        val years = NativeCore.yearsSince(e, today)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(0x0FB01F24)
            }
        }
        card.addView(TextView(this).apply {
            text = when {
                days == 0 -> "今天是第 ${years} 周年"
                years > 0 -> "已过去 ${years} 周年 · 下一个纪念日还有 $days 天"
                else -> "距离纪念日还有 $days 天"
            }
            textSize = 14f
            setTextColor(red)
        })
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.topMargin = dp(16)
        body.addView(card, lp)

        body.addView(TextView(this).apply {
            text = e.detail
            textSize = 15f
            setTextColor(0xFF3A3A3C.toInt())
            setLineSpacing(dp(6).toFloat(), 1.0f)
            setPadding(0, dp(18), 0, 0)
        })

        body.addView(TextView(this).apply {
            text = "提示：以上为公开史料整理，仅供纪念与学习参考。"
            textSize = 12f
            setTextColor(gray)
            setPadding(0, dp(22), 0, 0)
        })

        root.addView(ScrollView(this).apply { addView(body) },
            LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)

        // 入场：正文上浮淡入，倒计时卡片轻微放大
        body.alpha = 0f
        body.translationY = dp(16).toFloat()
        body.animate().alpha(1f).translationY(0f).setDuration(360).start()

        card.scaleX = 0.94f
        card.scaleY = 0.94f
        card.animate().scaleX(1f).scaleY(1f).setStartDelay(120).setDuration(300).start()
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    companion object { const val EXTRA_INDEX = "index" }
}
