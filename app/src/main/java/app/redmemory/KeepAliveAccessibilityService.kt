package app.redmemory

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/**
 * 只用于保活的无障碍服务：
 * 不读取任何界面内容、不代替用户操作，仅维持进程存活，
 * 让「提醒时间」的摘要推送更可靠。
 */
class KeepAliveAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        // 顺手把前台服务也点亮一层，双保险（有纪念日时才会显示通知）
        runCatching {
            NativeCore.init()
            val today = Today.now()
            val hasToday = NativeCore.all().any { it.m == today.m && it.d == today.d }
            if (hasToday && Prefs(this).ongoing) KeepAliveService.start(this)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 不处理任何事件
    }

    override fun onInterrupt() {
        // 不需要中断处理
    }

    companion object {
        /** 服务是否已在系统里开启 */
        fun isEnabled(ctx: android.content.Context): Boolean = runCatching {
            val am = ctx.getSystemService(android.content.Context.ACCESSIBILITY_SERVICE)
                as android.view.accessibility.AccessibilityManager
            am.getEnabledAccessibilityServiceList(android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { it.resolveInfo.serviceInfo.packageName == ctx.packageName }
        }.getOrDefault(false)

        fun openSettings(ctx: android.content.Context) {
            runCatching {
                ctx.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }
}
