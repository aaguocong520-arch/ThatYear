package app.redmemory

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

/**
 * 横屏台历待机界面（铺满整屏）。
 *
 * 三栏布局：
 *   左：时钟（时:分:秒，每秒跳动）+ 年月日 + 星期
 *   中：当月日历网格（今天高亮）
 *   右：那年标题 + 每日一句 + 订阅纪念日倒计时（精确到秒）
 */
object StandbyUi {

    private val brick = 0xFF9E1B1E.toInt()

    /** 右侧纪念日列表的总条数（订阅 + 最近补齐） */
    private const val TOTAL_COUNT = 10
    private val paper = 0xFFFBF6EA.toInt()
    private val ink = 0xFF2B2B2E.toInt()

    private val handler = Handler(Looper.getMainLooper())
    private var ticker: Runnable? = null
    private var burnRunnable: Runnable? = null

    fun build(activity: Activity, onExit: (() -> Unit)?): View {
        // ---------- 整屏：米黄纸底 ----------
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(paper)
            setPadding(dp(activity, 20), dp(activity, 18), dp(activity, 20), dp(activity, 14))
            if (onExit != null) setOnClickListener { onExit() }
        }

        // ================= 左：时钟 =================
        val left = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            setOnClickListener { SysApps.openClock(activity) }
        }
        // 指针表盘：宽度撑满左栏，保持正方形
        val dial = AnalogClock(activity)
        left.addView(dial, LinearLayout.LayoutParams(-1, 0, 1f).apply { bottomMargin = dp(activity, 6) })
        // 数字时钟（表盘下方）
        val digital = TextView(activity).apply {
            textSize = 34f
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            setTextColor(brick)
            gravity = Gravity.CENTER
            letterSpacing = 0.06f
            includeFontPadding = false
            setPadding(0, dp(activity, 8), 0, 0)
        }
        left.addView(digital, LinearLayout.LayoutParams(-1, -2))

        left.addView(View(activity).apply { setBackgroundColor(0x33B01F24) },
            LinearLayout.LayoutParams(-1, dp(activity, 1)).apply { topMargin = dp(activity, 8) })
        val dateLine = TextView(activity).apply {
            textSize = 17.5f
            setTextColor(ink)
            setPadding(0, dp(activity, 8), 0, 0)
            setLineSpacing(dp(activity, 3).toFloat(), 1f)
        }
        left.addView(dateLine)

        // ================= 中：日历卡 =================
        val middle = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
            background = GradientDrawable().apply {
                cornerRadius = dp(activity, 10).toFloat()
                setColor(0xFFFFFDF7.toInt())
                setStroke(dp(activity, 1), 0x33B01F24)
            }
            setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 8))
        }

        // 月份标题（左右各一条金线）
        val monthRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val monthTitle = TextView(activity).apply {
            textSize = 19f
            setTextColor(brick)
            typeface = Typeface.create("serif", Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(dp(activity, 10), 0, dp(activity, 10), 0)
        }
        monthRow.addView(View(activity).apply { setBackgroundColor(0x66C9A227) },
            LinearLayout.LayoutParams(0, dp(activity, 1), 1f))
        monthRow.addView(monthTitle, LinearLayout.LayoutParams(-2, -2))
        monthRow.addView(View(activity).apply { setBackgroundColor(0x66C9A227) },
            LinearLayout.LayoutParams(0, dp(activity, 1), 1f))
        middle.addView(monthRow, LinearLayout.LayoutParams(-1, -2))

        // 星期表头：固定在月份下方，不随日历网格浮动
        val weekRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(activity, 6), 0, dp(activity, 2))
            background = GradientDrawable().apply { setColor(0x14C9A227) }
        }
        val weekLabels = arrayOf("一", "二", "三", "四", "五", "六", "日")
        weekLabels.forEach { w ->
            weekRow.addView(TextView(activity).apply {
                text = w
                textSize = 13.5f
                setTextColor(0xFF8A5A1A.toInt())
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(0, dp(activity, 26), 1f))
        }
        middle.addView(weekRow, LinearLayout.LayoutParams(-1, -2))

        val grid = GridLayout(activity).apply {
            columnCount = 7
            setPadding(0, dp(activity, 2), 0, 0)
        }
        val gridWrap = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.TOP
        }
        gridWrap.addView(grid, LinearLayout.LayoutParams(-1, -2))
        middle.addView(gridWrap, LinearLayout.LayoutParams(-1, -2))
        // 剩余空间用空白撑开，使内容整体靠上
        middle.addView(View(activity), LinearLayout.LayoutParams(-1, 0, 1f))

        // ================= 右：红色卡片（语录 + 纪念日） =================
        val right = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            setOnClickListener { SysApps.openNotes(activity) }
            background = Glass.ruby(activity, 20)
            setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14))
        }
        right.addView(android.widget.ImageView(activity).apply {
            setImageResource(R.drawable.title_nanian)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(-1, dp(activity, 34)))



        // 语录：与主界面共用同一条，每秒同步一次
        val quote = QuoteSession.current()
        val quoteText = TextView(activity).apply {
            text = quote.text
            textSize = 12.5f
            setTextColor(0xFFFFF6E2.toInt())
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(activity, 4), dp(activity, 3), dp(activity, 4), 0)
            setLineSpacing(dp(activity, 2).toFloat(), 1.0f)
        }
        right.addView(quoteText, LinearLayout.LayoutParams(-1, -2))

        val quoteSource = TextView(activity).apply {
            text = "——《${quote.source}》".replace("《《", "《").replace("》》", "》")
            textSize = 10.5f
            setTextColor(0xFFD9B56A.toInt())
            gravity = Gravity.CENTER
            setPadding(0, dp(activity, 2), 0, 0)
        }
        right.addView(quoteSource, LinearLayout.LayoutParams(-1, -2))


        // 订阅倒计时（订阅优先，不足用最近的补齐，总数固定）
        val countdownBox = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(activity, 4), 0, 0)
        }
        val countdownScroll = android.widget.ScrollView(activity).apply {
            addView(countdownBox)
            isVerticalScrollBarEnabled = false
            setPadding(0, dp(activity, 4), 0, 0)
        }
        right.addView(countdownScroll, LinearLayout.LayoutParams(-1, 0, 1f))

        fun bindClick(v: View, action: () -> Unit) {
            if (v.tag == "no-bind") return          // 独立按钮不参与绑定
            v.isClickable = true
            v.setOnClickListener { action() }
            if (v is android.view.ViewGroup) {
                for (i in 0 until v.childCount) bindClick(v.getChildAt(i), action)
            }
        }
        bindClick(left) { SysApps.openClock(activity) }
        bindClick(middle) { SysApps.openCalendar(activity) }
        bindClick(right) { SysApps.openNotes(activity) }

        val settingsBtn = TextView(activity).apply {
            text = "设置"
            textSize = 15f
            letterSpacing = 0.1f
            setTextColor(0xFFFFF3D0.toInt())
            gravity = Gravity.CENTER
            Glass.button(this, right)
            tag = "no-bind"          // 不参与面板整体的「跳笔记」绑定
            isClickable = true
            setOnClickListener {
                activity.startActivity(android.content.Intent(activity, SettingsActivity::class.java))
            }
        }
        right.addView(settingsBtn, LinearLayout.LayoutParams(-1, dp(activity, 44)).apply {
            topMargin = dp(activity, 8)
        })

        root.addView(left, LinearLayout.LayoutParams(0, -1, 0.30f).apply { marginEnd = dp(activity, 14) })
        root.addView(middle, LinearLayout.LayoutParams(0, -1, 0.42f).apply { marginEnd = dp(activity, 14) })
        root.addView(right, LinearLayout.LayoutParams(0, -1, 0.28f))

        // ---------- 渲染 ----------
        fun renderCalendar() {
            val t = Today.now()
            monthTitle.text = "${t.y}年${t.m}月"
            grid.removeAllViews()

            val cal = Calendar.getInstance().apply { set(t.y, t.m - 1, 1) }
            val firstDow = ((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val weeks = (firstDow + daysInMonth + 6) / 7
            grid.rowCount = weeks

            repeat(firstDow) { grid.addView(View(activity), cellParams(activity)) }

            for (d in 1..daysInMonth) {
                val isToday = d == t.d
                val cell = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                }
                cell.addView(TextView(activity).apply {
                    text = "$d"
                    textSize = if (isToday) 16f else 17.5f
                    gravity = Gravity.CENTER
                    setTextColor(if (isToday) 0xFFFFFFFF.toInt() else ink)
                    if (isToday) background = CircleMark(brick)
                })
                // 农历日
                val lunar = NativeCore.lunar(t.y, t.m, d)
                if (lunar.isNotEmpty()) {
                    cell.addView(TextView(activity).apply {
                        text = lunar
                        textSize = 10f
                        gravity = Gravity.CENTER
                        setTextColor(if (isToday) 0xFFFFE9B0.toInt() else 0xFF9A8A80.toInt())
                        includeFontPadding = false
                    })
                }
                grid.addView(cell, cellParams(activity))
            }
        }

        fun renderCountdown() {
            val t = Today.now()
            val prefs = Prefs(activity)
            val subs = NativeCore.all().filter { it.id in prefs.subscribed() }
                .sortedBy { NativeCore.daysUntil(it.m, it.d, t) }
            val nearest = NativeCore.all().sortedBy { NativeCore.daysUntil(it.m, it.d, t) }
            // 订阅优先，不足 TOTAL_COUNT 条用最近的纪念日补齐
            val merged = (subs + nearest).distinctBy { it.id }.take(TOTAL_COUNT)

            countdownBox.removeAllViews()
            merged.forEach { e ->
                // 天数按日历天差；时分秒按剩余时间。当天显示「今天」，避免 160周年 + 364天 这种错位
                val dd = NativeCore.daysUntil(e.m, e.d, t)
                val leftSec = secondsToNext(e)
                val hh = ((leftSec % 86400) / 3600).toInt()
                val mm = ((leftSec % 3600) / 60).toInt()
                val ss = (leftSec % 60).toInt()
                val years = NativeCore.yearsAtNext(e, t)

                val item = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, dp(activity, 4), 0, 0)
                }
                item.addView(TextView(activity).apply {
                    text = e.title
                    textSize = 12f
                    setTextColor(0xFFE8C36A.toInt())
                    maxLines = 2
                    isSingleLine = false
                })
                item.addView(TextView(activity).apply {
                    text = if (dd == 0) "${years}周年 · 今天"
                           else "${years}周年 · ${dd}天 ${hh}:${pad(mm)}:${pad(ss)}"
                    textSize = 12.5f
                    typeface = Typeface.create("monospace", Typeface.BOLD)
                    setTextColor(0xFFFFF6E2.toInt())
                })
                countdownBox.addView(item, LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(activity, 6)
                })
            }
        }

        fun renderClock() {
            val c = Calendar.getInstance()
            dial.invalidate()
            digital.text = "%02d:%02d:%02d".format(
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND)
            )
            val weekCn = arrayOf("星期日", "星期一", "星期二", "星期三", "星期四", "星期五", "星期六")
            dateLine.text = "${c.get(Calendar.YEAR)}年${c.get(Calendar.MONTH) + 1}月" +
                "${c.get(Calendar.DAY_OF_MONTH)}日\n${weekCn[c.get(Calendar.DAY_OF_WEEK) - 1]}"
        }


        renderCalendar()
        renderCountdown()
        renderClock()

        stopTicker()
        val r = object : Runnable {
            override fun run() {
                if (activity.isFinishing || activity.isDestroyed) { stopTicker(); return }
                runCatching { renderClock() }
                runCatching { renderCountdown() }
                runCatching {
                    val q = QuoteSession.current()
                    if (quoteText.text != q.text) {
                        quoteText.text = q.text
                        quoteSource.text = "——《${q.source}》".replace("《《", "《").replace("》》", "》")
                    }
                }
                handler.postDelayed(this, 1_000)
            }
        }
        ticker = r
        handler.postDelayed(r, 1_000)

        return root
    }

    /** 距下一次纪念日（当天 00:00）还有多少秒 */
    private fun secondsToNext(e: Event): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(now.get(Calendar.YEAR), e.m - 1, e.d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis) {
            target.add(Calendar.YEAR, 1)
        }
        return ((target.timeInMillis - now.timeInMillis) / 1000).coerceAtLeast(0)
    }

    private fun pad(v: Int) = "%02d".format(v)

    private fun cellParams(activity: Activity) = GridLayout.LayoutParams().apply {
        width = 0
        height = dp(activity, 54)          // 固定行高，红圈与农历都放得下
        rowSpec = GridLayout.spec(GridLayout.UNDEFINED)
        columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
    }

    private fun panel(activity: Activity) = GradientDrawable().apply {
        cornerRadius = dp(activity, 14).toFloat()
        setColor(paper)
    }

    fun stopTicker() {
        ticker?.let { handler.removeCallbacks(it) }
        ticker = null
    }

    /** 防烧屏：每 15 秒在 ±1 像素内轻微漂移 */
    fun startAntiBurn(activity: Activity, root: View) {
        stopAntiBurn()
        if (!Prefs(activity).antiBurn) return
        var step = 0
        val offsets = listOf(0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1, 1 to -1)
        val r = object : Runnable {
            override fun run() {
                step = (step + 1) % offsets.size
                val (dx, dy) = offsets[step]
                val d = activity.resources.displayMetrics.density
                if (activity.isFinishing || activity.isDestroyed) { stopAntiBurn(); return }
                root.animate().translationX(dx * d).translationY(dy * d).setDuration(900).start()
                handler.postDelayed(this, 15_000)
            }
        }
        burnRunnable = r
        handler.postDelayed(r, 15_000)
    }

    fun stopAntiBurn() {
        burnRunnable?.let { handler.removeCallbacks(it) }
        burnRunnable = null
    }

    private fun dp(ctx: Activity, v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), ctx.resources.displayMetrics).toInt()
}

/** 当天日期标记：按控件最窄边画正圆，避免椭圆拉伸 */
private class CircleMark(private val color: Int) : android.graphics.drawable.Drawable() {
    private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
    }

    override fun draw(canvas: android.graphics.Canvas) {
        val r = minOf(bounds.width(), bounds.height()) / 2f - 2f
        if (r <= 0) return
        canvas.drawCircle(bounds.exactCenterX(), bounds.exactCenterY(), r, paint)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(cf: android.graphics.ColorFilter?) { paint.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}
