package app.redmemory

import android.app.Activity
import android.os.Build
import android.view.WindowManager

/** 横屏使用挖孔区域，避免左侧被系统留出黑边、内容整体右移 */
fun Activity.useCutoutArea() {
    runCatching {
        if (Build.VERSION.SDK_INT >= 28) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
    }
}
