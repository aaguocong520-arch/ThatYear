package app.redmemory

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.widget.Toast

/**
 * 跳转到系统应用：时钟 / 日历 / 便签。
 *
 * 便签在不同品牌名称与包名都不同（小米「笔记」、华为「备忘录」、OPPO「便签」…），
 * 所以先走系统标准分类 CATEGORY_APP_MEMO，再按应用名关键词兜底，最后交给系统选择器。
 */
object SysApps {

    private const val CATEGORY_MEMO = "android.intent.category.APP_MEMO"
    private const val CATEGORY_CALENDAR = "android.intent.category.APP_CALENDAR"

    // ---------------------------------------------------------------- 时钟
    fun openClock(activity: Activity) {
        val list = mutableListOf<Intent>()
        list += Intent(AlarmClock.ACTION_SHOW_ALARMS)
        list += Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        // 按名字找时钟类应用
        byLabel(activity, listOf("时钟", "闹钟", "clock", "alarm"))?.let { list.add(it) }

        if (!launchFirst(activity, list)) {
            Toast.makeText(activity, "没有找到系统时钟应用", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------------------------------------------------------- 日历
    fun openCalendar(activity: Activity) {
        val now = System.currentTimeMillis()
        val list = mutableListOf<Intent>()
        list += Intent(Intent.ACTION_VIEW, Uri.parse("content://com.android.calendar/time/$now"))
        categoryIntent(activity, CATEGORY_CALENDAR)?.let { list.add(it) }
        byLabel(activity, listOf("日历", "calendar", "日程"))?.let { list.add(it) }

        if (!launchFirst(activity, list)) {
            Toast.makeText(activity, "没有找到系统日历应用", Toast.LENGTH_SHORT).show()
        }
    }

    // ---------------------------------------------------------------- 便签
    fun openNotes(activity: Activity) {
        val list = mutableListOf<Intent>()

        // 1) 系统标准分类：MEMO（各品牌会把自家笔记声明到这个分类）
        categoryIntent(activity, CATEGORY_MEMO)?.let { list.add(it) }

        // 2) 按应用名关键词匹配：笔记 / 便签 / 记事本 / 备忘录 / 备忘录 …
        byLabel(
            activity,
            listOf("笔记", "便签", "记事本", "备忘录", "速记", "随手记",
                "note", "memo", "notes", "keep")
        )?.let { list.add(it) }

        if (launchFirst(activity, list)) return

        // 3) 最后一招：系统「新建文本」选择器
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "")
        }
        val ok = runCatching {
            activity.startActivity(Intent.createChooser(send, "选择笔记应用"))
            true
        }.getOrDefault(false)
        if (!ok) Toast.makeText(activity, "没有找到可用的笔记应用", Toast.LENGTH_SHORT).show()
    }

    // ---------------------------------------------------------------- 工具

    /** 用系统分类找应用 */
    private fun categoryIntent(activity: Activity, category: String): Intent? {
        val probe = Intent(Intent.ACTION_MAIN).addCategory(category)
        val resolved = activity.packageManager.queryIntentActivities(probe, 0)
        val first = resolved.firstOrNull() ?: return null
        // 优先用该应用的启动入口，最稳；否则按解析到的组件启动
        activity.packageManager.getLaunchIntentForPackage(first.activityInfo.packageName)?.let {
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return it
        }
        return Intent(Intent.ACTION_MAIN)
            .addCategory(category)
            .setClassName(first.activityInfo.packageName, first.activityInfo.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** 按应用显示名关键词找可启动应用 */
    private fun byLabel(activity: Activity, keywords: List<String>): Intent? {
        val pm = activity.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val all = pm.queryIntentActivities(main, 0)
        for (ri in all) {
            val label = runCatching { ri.loadLabel(pm).toString() }.getOrDefault("")
            if (label.isEmpty()) continue
            val lower = label.lowercase()
            if (keywords.any { lower.contains(it.lowercase()) }) {
                return Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return null
    }

    /** 依次尝试，成功一个就返回 */
    private fun launchFirst(activity: Activity, intents: List<Intent?>): Boolean {
        for (i in intents) {
            if (i == null) continue
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (runCatching { activity.startActivity(i); true }.getOrDefault(false)) return true
        }
        return false
    }
}
