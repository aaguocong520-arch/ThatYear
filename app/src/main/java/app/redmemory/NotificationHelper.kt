package app.redmemory

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/** 通知渠道与权限 */
object NotificationHelper {

    const val CHANNEL = "memorial"
    const val CHANNEL_ONGOING = "ongoing_v3"
    const val ONGOING_ID = 1001

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL) == null) {
            val ch = NotificationChannel(CHANNEL, "纪念日提醒", NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "当天有纪念日时提醒"
            nm.createNotificationChannel(ch)
        }
        if (nm.getNotificationChannel(CHANNEL_ONGOING) == null) {
            val ch = NotificationChannel(CHANNEL_ONGOING, "当日纪念日", NotificationManager.IMPORTANCE_DEFAULT)
            ch.description = "锁屏与通知栏常驻显示当天的纪念日"
            ch.setShowBadge(false)
            ch.enableVibration(false)
            ch.setSound(null, null)
            ch.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            nm.createNotificationChannel(ch)
        }
    }

    /**
     * 常驻通知：只显示「当天」的纪念日；当天没有纪念日就不显示。
     * 返回 true 表示当前有通知在显示。
     */
    /** 只给「当天有纪念日」用的通知对象，供前台服务复用 */
    fun buildTodayNotification(ctx: Context): android.app.Notification? {
        NativeCore.init()
        val today = Today.now()
        val todayEvents = NativeCore.all().filter { it.m == today.m && it.d == today.d }
        if (todayEvents.isEmpty()) return null
        ensureChannel(ctx)

        val dateText = "${today.y}年${today.m}月${today.d}日"
        val title = "今天是 " + todayEvents.joinToString("、") { it.title }
        val body = todayEvents.joinToString("\n") { e ->
            val y = NativeCore.yearsSince(e, today)
            if (y > 0) "${e.title} · ${y}周年\n${e.summary}" else "${e.title}\n${e.summary}"
        }
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            ctx, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = if (Build.VERSION.SDK_INT >= 26)
            android.app.Notification.Builder(ctx, CHANNEL_ONGOING)
        else @Suppress("DEPRECATION") android.app.Notification.Builder(ctx)
        return b.setSmallIcon(R.drawable.ic_stat_na)
            .setContentTitle(title)
            .setContentText(todayEvents.first().summary)
            .setSubText(dateText)
            .setStyle(android.app.Notification.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(android.app.Notification.CATEGORY_EVENT)
            .setPriority(android.app.Notification.PRIORITY_HIGH)
            .setDefaults(0)
            .setVisibility(
                if (Prefs(ctx).lockScreen) android.app.Notification.VISIBILITY_PUBLIC
                else android.app.Notification.VISIBILITY_SECRET
            )
            .build()
    }

    fun showOngoing(ctx: Context): Boolean {
        if (!Prefs(ctx).ongoing) { hideOngoing(ctx); return false }
        NativeCore.init()
        val today = Today.now()
        val todayEvents = NativeCore.all().filter { it.m == today.m && it.d == today.d }
        if (todayEvents.isEmpty()) { hideOngoing(ctx); return false }

        ensureChannel(ctx)

        val dateText = "${today.y}年${today.m}月${today.d}日"
        val title = "今天是 " + todayEvents.joinToString("、") { it.title }
        val body = todayEvents.joinToString("\n") { e ->
            val y = NativeCore.yearsSince(e, today)
            if (y > 0) "${e.title} · ${y}周年\n${e.summary}" else "${e.title}\n${e.summary}"
        }

        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            ctx, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= 26)
            android.app.Notification.Builder(ctx, CHANNEL_ONGOING)
        else @Suppress("DEPRECATION") android.app.Notification.Builder(ctx)

        builder.setSmallIcon(R.drawable.ic_stat_na)
            .setContentTitle(title)
            .setContentText(todayEvents.first().summary)
            .setSubText(dateText)
            .setStyle(android.app.Notification.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(android.app.Notification.CATEGORY_STATUS)
            
            .setDefaults(0)
            .setVisibility(
                if (Prefs(ctx).lockScreen) android.app.Notification.VISIBILITY_PUBLIC
                else android.app.Notification.VISIBILITY_SECRET
            )

        ctx.getSystemService(NotificationManager::class.java).notify(ONGOING_ID, builder.build())
        return true
    }

    /** 通知自检：返回 (项目, 是否通过, 说明) 列表 */
    fun diagnose(ctx: Context): List<Triple<String, Boolean, String>> {
        val out = mutableListOf<Triple<String, Boolean, String>>()
        val nm = ctx.getSystemService(NotificationManager::class.java)

        val permOk = if (android.os.Build.VERSION.SDK_INT >= 33)
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        else true
        out += Triple("通知权限", permOk, if (permOk) "已授予" else "被拒绝，去系统设置里打开")

        val enabled = runCatching { nm.areNotificationsEnabled() }.getOrDefault(false)
        out += Triple("通知总开关", enabled, if (enabled) "已开启" else "被关闭，通知不会显示")

        if (Build.VERSION.SDK_INT < 26) return out
        ensureChannel(ctx)
        val ch = nm.getNotificationChannel(CHANNEL_ONGOING)
        val impOk = ch != null && ch.importance >= NotificationManager.IMPORTANCE_DEFAULT
        out += Triple(
            "渠道重要性",
            impOk,
            when {
                ch == null -> "渠道不存在"
                ch.importance == NotificationManager.IMPORTANCE_NONE -> "已关闭该类别"
                impOk -> "默认级别（锁屏可见）"
                else -> "静音级别（系统会从锁屏隐藏）"
            }
        )

        val vis = ch?.lockscreenVisibility ?: -1
        out += Triple(
            "锁屏可见性",
            vis == android.app.Notification.VISIBILITY_PUBLIC,
            if (vis == android.app.Notification.VISIBILITY_PUBLIC) "公开" else "非公开，锁屏不显示内容"
        )
        return out
    }

    /** 发一条测试通知，用于验证锁屏是否显示 */
    fun testLockScreen(ctx: Context) {
        ensureChannel(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val intent = Intent(ctx, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            ctx, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val b = if (Build.VERSION.SDK_INT >= 26)
            android.app.Notification.Builder(ctx, CHANNEL_ONGOING)
        else @Suppress("DEPRECATION") android.app.Notification.Builder(ctx)

        b.setSmallIcon(R.drawable.ic_stat_na)
            .setContentTitle("锁屏测试：那年")
            .setContentText("现在锁屏，看看这条通知是否显示")
            .setStyle(android.app.Notification.BigTextStyle().bigText("如果你能锁屏看到这条，说明锁屏常驻可用。"))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setVisibility(android.app.Notification.VISIBILITY_PUBLIC)
            .setCategory(android.app.Notification.CATEGORY_MESSAGE)
        nm.notify(9001, b.build())
    }

    fun hideOngoing(ctx: Context) {
        runCatching { ctx.getSystemService(NotificationManager::class.java).cancel(ONGOING_ID) }
    }

    fun requestPermission(activity: android.app.Activity) {
        if (Build.VERSION.SDK_INT >= 33) {
            val perm = android.Manifest.permission.POST_NOTIFICATIONS
            if (activity.checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                activity.requestPermissions(arrayOf(perm), 1001)
            }
        }
    }

    /** 发一条提醒通知 */
    fun notify(ctx: Context, title: String, text: String, index: Int) {
        ensureChannel(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val intent = Intent(ctx, DetailActivity::class.java).apply {
            putExtra(DetailActivity.EXTRA_INDEX, index)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            ctx, index, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = if (Build.VERSION.SDK_INT >= 26) {
            android.app.Notification.Builder(ctx, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            android.app.Notification.Builder(ctx)
        }
        n.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(android.app.Notification.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
        nm.notify(index + 1, n.build())
    }
}
