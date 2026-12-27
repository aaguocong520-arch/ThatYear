package app.redmemory

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/** 每天定时唤醒一次，检查当天是否为纪念日 */
object AlarmScheduler {

    private const val REQ = 9001

    fun ensureScheduled(ctx: Context, events: List<Event>) {
        val prefs = Prefs(ctx)
        if (!prefs.remind) { cancel(ctx); return }

        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = pending(ctx)

        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, prefs.remindHour)
            set(java.util.Calendar.MINUTE, prefs.remindMinute)
            set(java.util.Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(java.util.Calendar.DAY_OF_YEAR, 1)
        }

        val exact = try {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
                true
            } else false
        } catch (_: SecurityException) {
            // 权限可能在检查与调用之间被撤回。
            false
        }
        if (!exact) runCatching { am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi) }
    }

    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        runCatching { am.cancel(pending(ctx)) }
    }

    private fun pending(ctx: Context): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
        return PendingIntent.getBroadcast(
            ctx, REQ, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
