package app.redmemory

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

/**
 * 横屏台历待机界面。
 *
 * 布局仿桌面台历：上方装订条，左侧日历页（月/日/星期），右侧语录页（每日一句 + 最近纪念日）。
 * 强制横屏、保持常亮，点任意处返回。
 */
class StandbyActivity : Activity() {

    private val red = 0xFFB01F24.toInt()
    private val deepRed = 0xFF8E1A1E.toInt()
    private val gold = 0xFFC9A227.toInt()
    private val paper = 0xFFFBF6EA.toInt()
    private val ink = 0xFF2B2B2E.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useCutoutArea()
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Fullscreen.apply(this)
        NativeCore.init()

        val root = StandbyUi.build(this, onExit = { finish() })
        setContentView(root)
        runCatching { Mourning.apply(root) }
        StandbyUi.startAntiBurn(this, root)
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onDestroy() {
        super.onDestroy()
        runCatching { StandbyUi.stopTicker(); StandbyUi.stopAntiBurn() }
    }
}
