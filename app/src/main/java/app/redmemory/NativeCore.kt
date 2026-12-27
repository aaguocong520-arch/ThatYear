package app.redmemory

import android.util.Log

/**
 * Rust 内核的 JNI 桥。
 *
 * 负责纪念日数据的读取与日期计算；库加载失败时退回 Kotlin 实现，
 * 保证界面永远可用。
 */
object NativeCore {

    private var loaded = false
    private var ready = false

    val isNative: Boolean get() = ready

    external fun eventCount(): Int
    external fun eventAt(index: Int): String?
    external fun daysUntil(month: Int, day: Int, ty: Int, tm: Int, td: Int): Int
    external fun yearsSince(ey: Int, em: Int, ed: Int, ty: Int, tm: Int, td: Int): Int
    external fun nextYear(month: Int, day: Int, ty: Int, tm: Int, td: Int): Int
    external fun lunarText(y: Int, m: Int, d: Int): String?

    external fun quoteCount(): Int
    external fun quoteAt(index: Int): String?
    external fun quoteIndexOfDay(dayOfYear: Int): Int

    fun init() {
        if (loaded) return
        loaded = true
        ready = runCatching {
            System.loadLibrary("redmemory_core")
            eventCount() > 0 && eventAt(0)?.contains('\u0001') == true
        }.getOrElse {
            Log.w("RedMemory", "原生内核不可用，使用 Kotlin 实现: ${it.message}")
            false
        }
    }

    // ---------------------------------------------------------- 对外接口

    fun count(): Int = if (ready) eventCount() else Fallback.count()

    fun event(index: Int): Event? {
        val raw = if (ready) eventAt(index) else Fallback.eventAt(index)
        return raw?.let { Event.parse(it) }
    }

    fun all(): List<Event> = (0 until count()).mapNotNull { event(it) }

    fun daysUntil(month: Int, day: Int, today: Today): Int =
        if (ready) daysUntil(month, day, today.y, today.m, today.d)
        else Fallback.daysUntil(month, day, today)

    /** 今日语录（同一天固定，逐日轮换） */
    fun todayQuote(): Quote {
        val dayOfYear = java.util.Calendar.getInstance()
            .get(java.util.Calendar.DAY_OF_YEAR)
        return if (ready) {
            val n = quoteCount()
            if (n <= 0) FallbackQuote.today(dayOfYear) else {
                val idx = quoteIndexOfDay(dayOfYear)
                quoteAt(idx)?.let { Quote.parse(it) } ?: FallbackQuote.today(dayOfYear)
            }
        } else FallbackQuote.today(dayOfYear)
    }

    /** 农历日文字（初一显示月名） */
    fun lunar(y: Int, m: Int, d: Int): String {
        if (!ready) return ""
        return runCatching { lunarText(y, m, d) ?: "" }.getOrDefault("")
    }

    /** 下一次纪念日对应的周年数（与 daysUntil 对齐） */
    fun yearsAtNext(event: Event, today: Today): Int {
        val ny = if (ready) nextYear(event.m, event.d, today.y, today.m, today.d)
                 else Fallback.nextYear(event, today)
        return (ny - event.y).coerceAtLeast(0)
    }

    fun yearsSince(event: Event, today: Today): Int =
        if (ready) yearsSince(event.y, event.m, event.d, today.y, today.m, today.d)
        else Fallback.yearsSince(event, today)

    // ---------------------------------------------------------- Kotlin 兜底

    private object Fallback {
        fun count() = BuiltinEvents.size
        fun eventAt(i: Int): String? = BuiltinEvents.getOrNull(i)?.encode()

        private fun isLeap(y: Int) = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
        private fun dim(y: Int, m: Int) = when (m) {
            2 -> if (isLeap(y)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }

        private fun toDays(y: Int, m: Int, d: Int): Long {
            val yy = if (m <= 2) y - 1 else y
            val era = (if (yy >= 0) yy else yy - 399) / 400
            val yoe = yy - era * 400
            val doy = (153 * (if (m > 2) m - 3 else m + 9) + 2) / 5 + d - 1
            val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
            return (era * 146097 + doe - 719468).toLong()
        }

        fun daysUntil(m: Int, d: Int, t: Today): Int {
            val today = toDays(t.y, t.m, t.d)
            val day = minOf(d, dim(t.y, m))
            val thisYear = toDays(t.y, m, day)
            if (thisYear >= today) return (thisYear - today).toInt()
            val next = toDays(t.y + 1, m, minOf(d, dim(t.y + 1, m)))
            return (next - today).toInt()
        }

        fun nextYear(e: Event, t: Today): Int {
            val today = toDays(t.y, t.m, t.d)
            val day = minOf(e.d, dim(t.y, e.m))
            return if (toDays(t.y, e.m, day) >= today) t.y else t.y + 1
        }

        fun yearsSince(e: Event, t: Today): Int {
            var y = t.y - e.y
            if (t.m < e.m || (t.m == e.m && t.d < e.d)) y -= 1
            return if (y < 0) 0 else y
        }
    }
}

/** 一条语录 */
data class Quote(val text: String, val source: String, val kind: String) {
    companion object {
        fun parse(raw: String): Quote? {
            val p = raw.split('\u0001')
            if (p.size < 3) return null
            return Quote(p[0], p[1], p[2])
        }
    }
}

/** 原生库不可用时的几条兜底语录 */
private object FallbackQuote {
    private val list = listOf(
        Quote("俱往矣，数风流人物，还看今朝。", "《沁园春·雪》", "诗词"),
        Quote("红军不怕远征难，万水千山只等闲。", "《七律·长征》", "诗词"),
        Quote("我们的同志在困难的时候，要看到成绩，要看到光明，要提高我们的勇气。", "《为人民服务》", "选集"),
        Quote("下定决心，不怕牺牲，排除万难，去争取胜利。", "《愚公移山》", "选集"),
        Quote("世上无难事，只要肯登攀。", "《水调歌头·重上井冈山》", "诗词")
    )
    fun today(dayOfYear: Int) = list[((dayOfYear % list.size) + list.size) % list.size]
}

/** 今天的日期 */
data class Today(val y: Int, val m: Int, val d: Int) {
    companion object {
        fun now(): Today {
            val c = java.util.Calendar.getInstance()
            return Today(
                c.get(java.util.Calendar.YEAR),
                c.get(java.util.Calendar.MONTH) + 1,
                c.get(java.util.Calendar.DAY_OF_MONTH)
            )
        }
    }
}

/** 一条纪念日 */
data class Event(
    val id: String,
    val y: Int,
    val m: Int,
    val d: Int,
    val title: String,
    val summary: String,
    val category: String,
    val detail: String
) {
    val dateText: String get() = "%d年%02d月%02d日".format(y, m, d)

    fun encode(): String =
        listOf(id, y, m, d, title, summary, category, detail).joinToString("\u0001")

    companion object {
        fun parse(raw: String): Event? {
            val p = raw.split('\u0001')
            if (p.size < 8) return null
            return Event(
                id = p[0],
                y = p[1].toIntOrNull() ?: return null,
                m = p[2].toIntOrNull() ?: return null,
                d = p[3].toIntOrNull() ?: return null,
                title = p[4],
                summary = p[5],
                category = p[6],
                detail = p[7]
            )
        }
    }
}
