package app.redmemory

import android.content.Context

/** 本地设置 */
class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("redmemory", Context.MODE_PRIVATE)

    /** 是否开启纪念日提醒 */
    var remind: Boolean
        get() = sp.getBoolean("remind", true)
        set(v) = sp.edit().putBoolean("remind", v).apply()

    /** 上次自动展开卡片的日期（yyyy-M-d），保证当天只自动弹一次 */
    var lastAutoCard: String
        get() = sp.getString("lastAutoCard", "") ?: ""
        set(v) = sp.edit().putString("lastAutoCard", v).apply()

    /** 锁屏常驻：把当日纪念日显示在锁屏上 */
    var lockScreen: Boolean
        get() = sp.getBoolean("lockScreen", true)
        set(v) = sp.edit().putBoolean("lockScreen", v).apply()

    /** 早晚提醒开关与时间 */
    var morningRemind: Boolean
        get() = sp.getBoolean("morningRemind", true)
        set(v) = sp.edit().putBoolean("morningRemind", v).apply()

    var morningHour: Int
        get() = sp.getInt("morningHour", 7)
        set(v) = sp.edit().putInt("morningHour", v).apply()

    var morningMinute: Int
        get() = sp.getInt("morningMinute", 30)
        set(v) = sp.edit().putInt("morningMinute", v).apply()

    var eveningRemind: Boolean
        get() = sp.getBoolean("eveningRemind", true)
        set(v) = sp.edit().putBoolean("eveningRemind", v).apply()

    var eveningHour: Int
        get() = sp.getInt("eveningHour", 21)
        set(v) = sp.edit().putInt("eveningHour", v).apply()

    var eveningMinute: Int
        get() = sp.getInt("eveningMinute", 0)
        set(v) = sp.edit().putInt("eveningMinute", v).apply()

    /** 横屏台历待机界面 */
    var standby: Boolean
        get() = sp.getBoolean("standby", false)
        set(v) = sp.edit().putBoolean("standby", v).apply()

    /** 台历模式防烧屏：内容每 15 秒轻移 1 像素 */
    var antiBurn: Boolean
        get() = sp.getBoolean("antiBurn", true)
        set(v) = sp.edit().putBoolean("antiBurn", v).apply()

    /** 已订阅的纪念日 id 集合 */
    fun subscribed(): MutableSet<String> =
        (sp.getStringSet("subscribed", emptySet()) ?: emptySet()).toMutableSet()

    fun isSubscribed(id: String): Boolean = id in subscribed()

    fun toggleSubscribe(id: String): Boolean {
        val set = subscribed()
        val on = if (id in set) { set.remove(id); false } else { set.add(id); true }
        sp.edit().putStringSet("subscribed", set).apply()
        return on
    }

    /** 常驻通知：显示每日一句与最近纪念日 */
    var ongoing: Boolean
        get() = sp.getBoolean("ongoing", true)
        set(v) = sp.edit().putBoolean("ongoing", v).apply()

    /** 提醒时间（小时/分钟，24 小时制） */
    var remindHour: Int
        get() = sp.getInt("hour", 9)
        set(v) = sp.edit().putInt("hour", v).apply()

    var remindMinute: Int
        get() = sp.getInt("minute", 0)
        set(v) = sp.edit().putInt("minute", v).apply()
}
