package app.redmemory

import android.app.Activity
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.widget.Toast
import java.util.Calendar

/**
 * 一键跳转到系统日历 / 系统闹钟，标题与备注已填好（只有纪念日名，不带"多少天后"）。
 */
object SysCalendar {

    /** 下一次该纪念日的 0 点 */
    private fun nextDate(e: Event): Long {
        val now = Calendar.getInstance()
        val cal = Calendar.getInstance().apply {
            set(now.get(Calendar.YEAR), e.m - 1, e.d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis < System.currentTimeMillis()) cal.add(Calendar.YEAR, 1)
        return cal.timeInMillis
    }

    /** 标题：事件名 + 第N周年（N 按那一天的年份算） */
    private fun titleFor(e: Event): String {
        val year = Calendar.getInstance().apply { timeInMillis = nextDate(e) }.get(Calendar.YEAR)
        val n = year - e.y
        return if (n > 0) "${e.title}第${n}周年" else e.title
    }

    /** 打开日历新建事件页，标题=纪念日名 */
    fun addToCalendar(activity: Activity, e: Event) {
        val start = nextDate(e)
        val end = start + 24L * 3600 * 1000
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, titleFor(e))
            putExtra(CalendarContract.Events.DESCRIPTION, e.summary)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, start)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, end)
            putExtra(CalendarContract.EXTRA_EVENT_ALL_DAY, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launch(activity, intent)) {
            Toast.makeText(activity, "没有找到可用的日历应用", Toast.LENGTH_SHORT).show()
        }
    }

    /** 打开系统闹钟新建页，备注=纪念日名，时间取当天对应的早上 9 点 */
    fun addAlarm(activity: Activity, e: Event) {
        val cal = Calendar.getInstance().apply { timeInMillis = nextDate(e); set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0) }
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, cal.get(Calendar.HOUR_OF_DAY))
            putExtra(AlarmClock.EXTRA_MINUTES, cal.get(Calendar.MINUTE))
            putExtra(AlarmClock.EXTRA_MESSAGE, titleFor(e))
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!launch(activity, intent)) {
            Toast.makeText(activity, "没有找到可用的闹钟应用", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launch(activity: Activity, i: Intent): Boolean =
        runCatching { activity.startActivity(i); true }.getOrDefault(false)
}
