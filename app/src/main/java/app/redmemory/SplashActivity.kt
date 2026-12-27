package app.redmemory

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 开屏页：每天一条毛主席语录。
 *
 * 深红底 + 金色竖线 + 衬线感排版，2 秒后自动进入主界面，点击可跳过。
 */
class SplashActivity : Activity() {

    private val red = 0xFFB01F24.toInt()
    private val deepRed = 0xFF7E1316.toInt()
    private val gold = 0xFFE8C36A.toInt()

    private val handler = Handler(Looper.getMainLooper())
    private val goNext = Runnable {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useCutoutArea()
        NativeCore.init()
        // 状态栏与底部导航栏都贴合开屏底色，避免小横条突兀
        runCatching {
            window.statusBarColor = red
            window.navigationBarColor = deepRed
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility =
                    window.decorView.systemUiVisibility and
                    android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv() and
                    android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR.inv()
            }
        }
        val quote = QuoteSession.current()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(red, deepRed)
            )
            setPadding(dp(34), dp(30), dp(34), dp(40))
            setOnClickListener { handler.removeCallbacks(goNext); goNext.run() }
        }

        // 顶部：应用名（毛体图）与副标题
        val titleView = android.widget.ImageView(this).apply {
            setImageResource(R.drawable.title_nanian)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        }
        root.addView(titleView, LinearLayout.LayoutParams(-1, dp(58)))

        val subView = TextView(this).apply {
            text = "鉴往知来 · 向史而新"
            textSize = 12.5f
            setTextColor(0x8CFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }
        root.addView(subView, LinearLayout.LayoutParams(-1, -2))

        // 中间：语录
        val quoteBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        val lineView = View(this).apply {
            setBackgroundColor(gold)
            pivotY = 0f
        }
        quoteBox.addView(lineView,
            LinearLayout.LayoutParams(dp(2), dp(120)).apply { marginEnd = dp(18) })

        val textCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        textCol.addView(TextView(this).apply {
            text = quote.text
            textSize = 19f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            setLineSpacing(dp(8).toFloat(), 1.0f)
        })
        val sourceView = TextView(this).apply {
            text = "—— ${quote.source}"
            textSize = 13f
            setTextColor(gold)
            gravity = Gravity.END
            setPadding(0, dp(14), 0, 0)
        }
        textCol.addView(sourceView, LinearLayout.LayoutParams(-1, -2))
        quoteBox.addView(textCol, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(quoteBox, LinearLayout.LayoutParams(-1, -2))

        // 底部：提示
        val hintView = TextView(this).apply {
            text = "人民万岁"
            textSize = 14f
            letterSpacing = 0.22f
            setTextColor(0x99FFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(46), 0, 0)
        }
        root.addView(hintView, LinearLayout.LayoutParams(-1, -2))

        setContentView(root)
        runCatching { Mourning.apply(root) }

        // ---------- 入场动画 ----------
        // 标题与副标题：淡入 + 轻微下移
        titleView.alpha = 0f
        titleView.translationY = -dp(12).toFloat()
        titleView.animate().alpha(1f).translationY(0f).setDuration(620).start()

        subView.alpha = 0f
        subView.animate().alpha(1f).setStartDelay(180).setDuration(620).start()

        // 金色竖线从中间向上下展开
        lineView.scaleY = 0f
        lineView.animate().scaleY(1f).setStartDelay(260).setDuration(520).start()

        // 语录整体上浮淡入
        quoteBox.alpha = 0f
        quoteBox.translationY = dp(18).toFloat()
        quoteBox.animate().alpha(1f).translationY(0f).setStartDelay(320).setDuration(680).start()

        // 出处延迟淡入
        sourceView.alpha = 0f
        sourceView.animate().alpha(1f).setStartDelay(760).setDuration(520).start()

        // 底部提示最后淡入
        hintView.alpha = 0f
        hintView.animate().alpha(1f).setStartDelay(1000).setDuration(600).start()

        handler.postDelayed(goNext, 2600)
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(goNext)
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
