package app.redmemory

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 闹钟触发：检查今天是否有纪念日，然后安排明天 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        NativeCore.init()


        val today = Today.now()
        val events = NativeCore.all()

        // 单条每日提醒：当天纪念日 + 订阅倒计时摘要
        val (title, body) = ReminderPlanner.digestText(ctx)
        NotificationHelper.notify(ctx, title, body, 8001)

        runCatching { Widgets.updateAll(ctx) }

        // 刷新常驻通知（每日一句会随日期变化）
        runCatching { NotificationHelper.showOngoing(ctx) }

        // 安排下一天的检查
        AlarmScheduler.ensureScheduled(ctx, events)
    }
}
