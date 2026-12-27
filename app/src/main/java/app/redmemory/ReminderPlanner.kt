package app.redmemory

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * 每日提醒的文案生成 + 历史版本遗留闹钟的清理。
 * 现在的提醒只有「设置里的提醒时间」一条（9001 由 AlarmScheduler 负责）。
 */
object ReminderPlanner {

    private const val REQ_MORNING = 9003
    private const val REQ_EVENING = 9004

    /** 清理旧版本遗留的早晚闹钟 */
    fun cancelAll(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        listOf(REQ_MORNING, REQ_EVENING).forEach { req ->
            runCatching {
                am.cancel(
                    PendingIntent.getBroadcast(
                        ctx, req,
                        Intent(ctx, AlarmReceiver::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                )
            }
        }
    }

    /** 早/晚提醒内容：当天纪念日 + 订阅倒计时 */
    fun digestText(ctx: Context): Pair<String, String> {
        NativeCore.init()
        val today = Today.now()
        val events = NativeCore.all()
        val prefs = Prefs(ctx)

        val todayList = events.filter { it.m == today.m && it.d == today.d }
        val subs = events.filter { it.id in prefs.subscribed() }
            .sortedBy { NativeCore.daysUntil(it.m, it.d, today) }

        val title = when {
            todayList.isNotEmpty() -> "今天是 ${todayList.joinToString("、") { it.title }}"
            subs.isNotEmpty() -> "距最近的纪念日还有 ${NativeCore.daysUntil(subs[0].m, subs[0].d, today)} 天"
            else -> "那年"
        }

        val lines = buildList {
            todayList.forEach { e ->
                val y = NativeCore.yearsSince(e, today)
                add(if (y > 0) "${e.title} · ${y}周年" else e.title)
            }
            if (subs.isNotEmpty()) {
                if (isNotEmpty()) add("")
                subs.take(5).forEach { e ->
                    val d = NativeCore.daysUntil(e.m, e.d, today)
                    val y = NativeCore.yearsAtNext(e, today)
                    add("${e.title}  ${y}周年 · " + if (d == 0) "今天" else "${d}天后")
                }
            }
        }.joinToString("\n")

        return title to (lines.ifBlank { "打开看看今天的纪念日" })
    }
}
