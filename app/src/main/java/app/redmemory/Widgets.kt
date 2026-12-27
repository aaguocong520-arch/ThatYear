package app.redmemory

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import java.util.Calendar

/**
 * 4×4 桌面小组件：照搬横屏台历的三栏结构
 * 左「时钟」中「月历」右「红色卡片（语录 + 纪念日倒计时）」
 */
object Widgets {

    fun build(ctx: Context, layout: Int): RemoteViews {
        NativeCore.init()
        val rv = RemoteViews(ctx.packageName, layout)
        val today = Today.now()
        val weekCn = arrayOf("星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六")

        // 中间：今日
        rv.setTextViewText(R.id.wt_day, "${today.d}")
        rv.setTextViewText(R.id.wt_month, "${today.m}月 ${weekCn[weekdayIndex(today.y, today.m, today.d)]}")
        rv.setTextViewText(R.id.wt_lunar, "农历 " + NativeCore.lunar(today.y, today.m, today.d))

        // 红色卡片：语录 + 两条纪念日
        rv.setTextViewText(R.id.wt_quote, "「${NativeCore.todayQuote().text}」")

        val prefs = Prefs(ctx)
        val all = NativeCore.all()
        val subs = all.filter { it.id in prefs.subscribed() }
            .sortedBy { NativeCore.daysUntil(it.m, it.d, today) }
        val nearest = all.sortedBy { NativeCore.daysUntil(it.m, it.d, today) }
        val merged = (subs + nearest).distinctBy { it.id }.take(2)

        val ids = intArrayOf(R.id.wc_c1, R.id.wc_c2)
        ids.forEachIndexed { index, id ->
            val e = merged.getOrNull(index)
            rv.setTextViewText(
                id,
                if (e == null) "" else {
                    val d = NativeCore.daysUntil(e.m, e.d, today)
                    val y = NativeCore.yearsAtNext(e, today)
                    "${e.title} ${y}周年 " + if (d == 0) "就是今天" else "${d}天后"
                }
            )
        }

        val pi = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, SplashActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        rv.setOnClickPendingIntent(R.id.wc_root, pi)
        return rv
    }

    private fun weekdayIndex(y: Int, m: Int, d: Int): Int {
        val c = Calendar.getInstance().apply { set(y, m - 1, d) }
        return (c.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
    }

    fun updateAll(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx) ?: return
        runCatching {
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, CalendarWidget::class.java))
            ids?.forEach { id -> runCatching { mgr.updateAppWidget(id, build(ctx, R.layout.widget_calendar)) } }
        }
    }
}

/** 4×4 台历小组件 */
class CalendarWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { id ->
            runCatching { mgr.updateAppWidget(id, Widgets.build(ctx, R.layout.widget_calendar)) }
        }
    }

    override fun onEnabled(ctx: Context) {
        runCatching { Widgets.updateAll(ctx) }
    }
}
