package app.redmemory

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder

/**
 * 前台服务：把「当日纪念日」通知提升为前台服务通知，
 * 让进程获得更高优先级，降低被系统回收的概率（Android 官方唯一的保活方式）。
 * 当天没有纪念日时不启动，也不常驻。
 */
class KeepAliveService : Service() {

    companion object {
        const val NOTI_ID = 7001

        fun start(ctx: Context) {
            runCatching {
                val i = Intent(ctx, KeepAliveService::class.java)
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
            }
        }

        fun stop(ctx: Context) {
            runCatching { ctx.stopService(Intent(ctx, KeepAliveService::class.java)) }
            runCatching {
                ctx.getSystemService(android.app.NotificationManager::class.java).cancel(NOTI_ID)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        NativeCore.init()
        val today = Today.now()
        val todayEvents = NativeCore.all().filter { it.m == today.m && it.d == today.d }

        // 当天没有纪念日：直接退出，不留常驻通知
        if (todayEvents.isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val noti = NotificationHelper.buildTodayNotification(this)
        if (noti == null) { stopSelf(); return START_NOT_STICKY }

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTI_ID, noti, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTI_ID, noti)
        }
        return START_STICKY
    }

    override fun onDestroy() {
        runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        super.onDestroy()
    }
}
