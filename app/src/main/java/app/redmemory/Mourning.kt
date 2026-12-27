package app.redmemory

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View

/**
 * 缅怀模式：
 * 当天若有伟人逝世纪念日（id 以 _passing 结尾），整个界面转为灰白，
 * 用 ColorMatrix 把饱和度降为 0，覆盖所有界面与卡片。
 */
object Mourning {

    /** 今天是否为悼念日 */
    fun isActive(): Boolean {
        NativeCore.init()
        val today = Today.now()
        return NativeCore.all().any {
            it.id.endsWith("_passing") && it.m == today.m && it.d == today.d
        }
    }

    /** 今天的悼念对象（无则 null） */
    fun todayEvent(): Event? {
        NativeCore.init()
        val today = Today.now()
        return NativeCore.all().firstOrNull {
            it.id.endsWith("_passing") && it.m == today.m && it.d == today.d
        }
    }

    /** 把整个视图树去色 */
    fun apply(root: View) {
        if (!isActive()) return
        val matrix = ColorMatrix().apply { setSaturation(0f) }
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        root.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
    }
}
