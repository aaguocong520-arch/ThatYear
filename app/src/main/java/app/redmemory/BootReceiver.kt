package app.redmemory

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** 开机后重新安排提醒（系统会清空闹钟） */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            NativeCore.init()
            runCatching { ReminderPlanner.cancelAll(ctx) }
        AlarmScheduler.ensureScheduled(ctx, NativeCore.all())
        }
    }
}
