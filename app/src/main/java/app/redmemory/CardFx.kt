package app.redmemory

import android.app.Activity
import android.app.Dialog
import android.os.Build
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

/**
 * 卡片开合动画（展开卡片与搜索卡片共用同一套）。
 *
 *  - 显示：窗口全屏，卡片居中；以点击处为起点放大平移到中央
 *  - 关闭：缩回点击处后再 dismiss
 */
object CardFx {

    /**
     * 把卡片放进全屏窗口并挂上开合动画。
     * @return 关闭函数（外部按钮/返回键调用）
     */
    fun attach(
        activity: Activity,
        dialog: Dialog,
        card: View,
        anchorX: Float = -1f,
        anchorY: Float = -1f,
        widthRatio: Float = 0.92f,
        maxHeightRatio: Float = 0.72f,
        backdrop: View = activity.findViewById(android.R.id.content)
    ): () -> Unit {
        val metrics = activity.resources.displayMetrics
        val width = minOf((metrics.widthPixels * widthRatio).toInt(), dp(activity, 420))
        val maxH = (metrics.heightPixels * maxHeightRatio).toInt()

        card.background = Glass.sheet(activity)
        card.elevation = dp(activity, 14).toFloat()
        val wrapper = FrameLayout(activity).apply {
            clipToPadding = false
            val inset = (metrics.heightPixels - maxH) / 2
            setPadding(0, inset, 0, inset)
        }
        wrapper.addView(card, FrameLayout.LayoutParams(width, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        dialog.setContentView(wrapper)
        if (Build.VERSION.SDK_INT >= 31) {
            // 每个弹窗只模糊它的下层，避免关闭分享菜单时把详情背后的模糊也清掉。
            wrapper.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    val r = dp(activity, 9).toFloat()
                    backdrop.setRenderEffect(android.graphics.RenderEffect.createBlurEffect(
                        r, r, android.graphics.Shader.TileMode.CLAMP
                    ))
                }
                override fun onViewDetachedFromWindow(v: View) {
                    backdrop.setRenderEffect(null)
                }
            })
        }

        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.MATCH_PARENT)
            attributes = attributes.apply { dimAmount = if (Build.VERSION.SDK_INT >= 31) .29f else .43f }
            addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }

        // 动画前先隐藏，避免闪一下
        card.alpha = 0f

        var closing = false
        fun close() {
            if (closing) return
            closing = true
            val loc = IntArray(2)
            card.getLocationOnScreen(loc)
            val cx = loc[0] + card.width / 2f
            val cy = loc[1] + card.height / 2f
            val endX = if (anchorX >= 0) anchorX else cx
            val endY = if (anchorY >= 0) anchorY else cy
            card.animate()
                .scaleX(0.42f).scaleY(0.42f)
                .translationX(endX - cx).translationY(endY - cy)
                .alpha(0f)
                .setDuration(200)
                .setInterpolator(android.view.animation.AccelerateInterpolator(1.2f))
                .withEndAction { runCatching { dialog.dismiss() } }
                .start()
        }

        wrapper.setOnClickListener { close() }
        card.isClickable = true
        card.setOnClickListener { }

        dialog.setOnKeyListener { _, keyCode, event ->
            if (keyCode == android.view.KeyEvent.KEYCODE_BACK &&
                event.action == android.view.KeyEvent.ACTION_UP
            ) { close(); true } else false
        }
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        // 布局完成后播放展开
        card.viewTreeObserver.addOnGlobalLayoutListener(object :
            android.view.ViewTreeObserver.OnGlobalLayoutListener {
            override fun onGlobalLayout() {
                card.viewTreeObserver.removeOnGlobalLayoutListener(this)
                if (closing || card.width == 0 || card.height == 0) return
                val loc = IntArray(2)
                card.getLocationOnScreen(loc)
                val cx = loc[0] + card.width / 2f
                val cy = loc[1] + card.height / 2f
                val startX = if (anchorX >= 0) anchorX else cx
                val startY = if (anchorY >= 0) anchorY else cy + dp(activity, 120)
                card.pivotX = card.width / 2f
                card.pivotY = card.height / 2f
                card.scaleX = 0.42f
                card.scaleY = 0.42f
                card.translationX = startX - cx
                card.translationY = startY - cy
                card.animate()
                    .scaleX(1f).scaleY(1f)
                    .translationX(0f).translationY(0f)
                    .alpha(1f)
                    .setDuration(330)
                    .setInterpolator(android.view.animation.OvershootInterpolator(.65f))
                    .start()
            }
        })

        return ::close
    }

    private fun dp(ctx: Activity, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()
}
