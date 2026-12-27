package app.redmemory

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * 主界面：按「距今最近」排序的纪念日列表。
 *
 * 顶部是深红色标题区（应用名 + 今天日期 + 下一个纪念日倒计时），
 * 下面是白色列表，每行显示日期、标题、倒计时/周年。
 */
class MainActivity : Activity() {

    private val red = 0xFFB01F24.toInt()
    private val ink = 0xFF1C1C1C.toInt()
    private val gray = 0xFF8A8A8E.toInt()

    private lateinit var prefs: Prefs

    /** 当前是否以台历形态渲染（用于返回时判断是否需要重建） */
    private var showingCalendar = false

    /** 顶部红区，用于按屏幕内边距调整 padding（状态栏 / 挖孔） */
    private var headerView: LinearLayout? = null
    private lateinit var listBox: LinearLayout
    private lateinit var nextText: TextView
    private lateinit var subRow: LinearLayout
    private lateinit var quoteMain: TextView
    private lateinit var quoteFrom: TextView
    private var searchAnchor: View? = null

    private val today = Today.now()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useCutoutArea()
        NativeCore.init()
        prefs = Prefs(this)

        // 台历模式：开启后，屏幕横屏时主界面呈现为台历；竖屏仍为列表
        if (prefs.standby && isLandscape()) {
            showingCalendar = true
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            Fullscreen.apply(this)
            // 主界面台历模式：点击不退出，避免误触直接退出应用
            val cal = StandbyUi.build(this, onExit = null)
            setContentView(cal)
            runCatching { Mourning.apply(cal) }
            StandbyUi.startAntiBurn(this, cal)
            return
        }

        runCatching {
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFFF5F5F7.toInt()))
            window.decorView.setBackgroundColor(0xFFF5F5F7.toInt())
        }
        val content = build()
        setContentView(content)
        applyEdgeToEdge(content)
        fill()
        AlarmScheduler.ensureScheduled(this, NativeCore.all())
        runCatching { ReminderPlanner.cancelAll(this) }
        // 常驻通知 / 前台服务 / 定时提醒 均已移除，顺手清理历史残留
        runCatching { NotificationHelper.hideOngoing(this) }
        runCatching { KeepAliveService.stop(this) }
        runCatching { AlarmScheduler.cancel(this) }
        runCatching { ReminderPlanner.cancelAll(this) }
        runCatching { Widgets.updateAll(this) }
        runCatching { refreshSubscriptions() }

        // 当天有纪念日：进入主界面后自动展开一次（当天仅一次）
        runCatching { autoShowTodayIfNeeded() }
    }

    /** 当天有纪念日则自动弹出卡片；同一天只弹一次 */
    private fun autoShowTodayIfNeeded() {
        if (showingCalendar) return
        val today = Today.now()
        val e = NativeCore.all().firstOrNull { it.m == today.m && it.d == today.d } ?: return
        val key = "${today.y}-${today.m}-${today.d}"
        val prefs = Prefs(this)
        if (prefs.lastAutoCard == key) return
        prefs.lastAutoCard = key
        window.decorView.postDelayed({
            runCatching { EventCard.show(this, e) }
        }, 380)
    }

    /** 让内容铺满整屏（含挖孔区），状态栏与挖孔的内边距手动补到顶部红区 */
    private fun applyEdgeToEdge(root: View) {
        runCatching {
            window.setFlags(
                android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            )
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                window.setDecorFitsSystemWindows(false)
                window.attributes = window.attributes.apply {
                    layoutInDisplayCutoutMode =
                        android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
            }
            // NO_LIMITS 下 insets 常常报 0，这里直接读系统状态栏高度兜底
            val sbH = statusBarHeight()
            fun applyPad(topInset: Int, leftInset: Int) {
                val top = maxOf(topInset, sbH)
                // 状态栏高度 + 额外呼吸空间（10dp），避免贴着状态栏文字
                headerView?.setPadding(dp(22) + leftInset, dp(6) + top, dp(22), dp(22))
            }
            applyPad(sbH, cutoutLeft())

            root.setOnApplyWindowInsetsListener { _, insets ->
                @Suppress("DEPRECATION")
                val top = insets.systemWindowInsetTop
                val left = if (android.os.Build.VERSION.SDK_INT >= 28)
                    insets.displayCutout?.safeInsetLeft ?: 0 else 0
                applyPad(top, left)
                insets
            }
        }
    }

    /** 状态栏高度（系统资源），避免 NO_LIMITS 下 insets 为 0 */
    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else dp(24)
    }

    /** 左侧挖孔安全宽度 */
    private fun cutoutLeft(): Int = runCatching {
        if (android.os.Build.VERSION.SDK_INT >= 28)
            window.decorView.rootWindowInsets?.displayCutout?.safeInsetLeft ?: 0
        else 0
    }.getOrDefault(0)

    private fun build(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF5F5F7.toInt())
        }

        // ---------- 顶部红色区 ----------
        val header = LinearLayout(this).apply {
            headerView = this
            orientation = LinearLayout.VERTICAL
            background = Glass.ruby(context)
            setPadding(dp(22), dp(28), dp(22), dp(22))
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(android.widget.ImageView(this).apply {
            setImageResource(R.drawable.title_nanian)
            scaleType = android.widget.ImageView.ScaleType.FIT_START
        }, LinearLayout.LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(10) })

        val searchBtn = TextView(this).apply {
            text = "搜索"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_search, 0, 0, 0)
            compoundDrawablePadding = dp(6)
            setPadding(dp(15), 0, dp(16), 0)
            Glass.button(this, header)
            setOnClickListener { showSearch() }
        }
        searchAnchor = searchBtn
        titleRow.addView(searchBtn, LinearLayout.LayoutParams(-2, dp(48)))
        titleRow.addView(android.widget.ImageButton(this).apply {
            contentDescription = "设置"
            setImageResource(R.drawable.ic_settings)
            scaleType = android.widget.ImageView.ScaleType.CENTER
            setPadding(0, 0, 0, 0)
            Glass.button(this, header)
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginStart = dp(10) })
        header.addView(titleRow, LinearLayout.LayoutParams(-1, -2))

        header.addView(TextView(this).apply {
            text = "${today.y}年${today.m}月${today.d}日"
            textSize = 13f
            setTextColor(0xDBFFFFFF.toInt())
            setPadding(0, dp(4), 0, 0)
        }, LinearLayout.LayoutParams(-1, -2))

        // 每日一句卡片
        val quote = QuoteSession.current()
        val quoteBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(18), 0, 0)
        }
        quoteBox.addView(View(this).apply { background = GradientDrawable().apply {
            setColor(0xFFE8C36A.toInt())
        } }, LinearLayout.LayoutParams(dp(2), -1).apply { marginEnd = dp(12) })

        val quoteCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        quoteMain = TextView(this).apply {
            text = quote.text
            textSize = 15.5f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("serif", Typeface.NORMAL)
            setLineSpacing(dp(6).toFloat(), 1.0f)
        }
        quoteCol.addView(quoteMain, LinearLayout.LayoutParams(-1, -2))
        quoteFrom = TextView(this).apply {
            text = "—— ${quote.source}"
            textSize = 12f
            setTextColor(0xFFFFE1A0.toInt())
            setPadding(0, dp(8), 0, 0)
            gravity = Gravity.END
        }
        quoteCol.addView(quoteFrom, LinearLayout.LayoutParams(-1, -2))

        // 单击复制、双击换一句
        val detector = android.view.GestureDetector(this,
            object : android.view.GestureDetector.SimpleOnGestureListener() {
                override fun onSingleTapConfirmed(e: android.view.MotionEvent): Boolean {
                    val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                        as android.content.ClipboardManager
                    cm.setPrimaryClip(
                        android.content.ClipData.newPlainText(
                            "语录",
                            "${quoteMain.text}\n—— ${quoteFrom.text.toString().removePrefix("—— ")}"
                        )
                    )
                    android.widget.Toast.makeText(this@MainActivity, "语录已复制", android.widget.Toast.LENGTH_SHORT).show()
                    return true
                }

                override fun onDoubleTap(e: android.view.MotionEvent): Boolean {
                    val next = QuoteSession.shuffle()
                    quoteMain.text = next.text
                    quoteFrom.text = "—— ${next.source}"
                    quoteMain.alpha = 0.2f
                    quoteMain.animate().alpha(1f).setDuration(220).start()
                    return true
                }
            })
        quoteMain.setOnTouchListener { v, ev ->
            if (ev.actionMasked == android.view.MotionEvent.ACTION_UP) v.performClick()
            detector.onTouchEvent(ev)
        }
        quoteMain.isClickable = true
        quoteBox.addView(quoteCol, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(quoteBox, LinearLayout.LayoutParams(-1, -2))

        // 悼念日提示
        Mourning.todayEvent()?.let { m ->
            header.addView(TextView(this).apply {
                text = "深切缅怀 · ${m.title.replace("纪念日", "")}"
                textSize = 12.5f
                setTextColor(0xFFE0E0E0.toInt())
                setPadding(0, dp(10), 0, 0)
            }, LinearLayout.LayoutParams(-1, -2))
        }

        nextText = TextView(this).apply {
            textSize = 13.5f
            setTextColor(0xCCFFFFFF.toInt())
            setLineSpacing(0f, 1.2f)
        }
        // 「最近」在左，订阅倒计时在右，同一行
        val recentRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        // 「最近」文案不再显示，这里只放订阅倒计时
        nextText.visibility = View.GONE

        subRow = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }
        recentRow.addView(subRow, LinearLayout.LayoutParams(-1, -2))
        header.addView(recentRow, LinearLayout.LayoutParams(-1, -2))
        root.addView(header, LinearLayout.LayoutParams(-1, -2))

        // ---------- 列表 ----------
        listBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(24))
        }
        root.addView(ScrollView(this).apply { addView(listBox) },
            LinearLayout.LayoutParams(-1, 0, 1f))
        return root
    }

    private fun fill() {
        val events = NativeCore.all()
        if (events.isEmpty()) {
            nextText.text = "数据未加载"
            return
        }

        // 计算每条的天数并排序
        val rows = events.map { e -> Triple(e, NativeCore.daysUntil(e.m, e.d, today), NativeCore.yearsSince(e, today)) }
            .sortedBy { it.second }

        val next = rows.first()
        nextText.text = buildString {
            append("最近：")
            append(next.first.title)
            append("  ")
            append(if (next.second == 0) "就在今天" else "${next.second} 天后")
        }

        listBox.removeAllViews()
        rows.forEachIndexed { i, (e, days, years) ->
            val v = row(e, days, years)
            // 逐行错位淡入：每行比上一行晚 45ms
            v.alpha = 0f
            v.translationY = dp(18).toFloat()
            v.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(i.coerceAtMost(8) * 35L)
                .setDuration(320)
                .start()
            listBox.addView(v)
        }
    }

    /** 搜索纪念日：卡片式，样式与开合动画同展开卡片 */
    private fun showSearch() {
        val events = NativeCore.all()
        val today = Today.now()

        val dialog = android.app.Dialog(this, android.R.style.Theme_Material_Light_NoActionBar)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(14))
        }

        // 顶部：✕ + 标题
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val dismiss = TextView(this).apply {
            text = "✕"
            textSize = 17f
            setTextColor(0xFF5E5558.toInt())
            gravity = Gravity.CENTER
            contentDescription = "关闭搜索"
            Glass.button(this)
        }
        top.addView(dismiss, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(12) })
        top.addView(TextView(this).apply {
            text = "搜索纪念日"
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(ink())
        }, LinearLayout.LayoutParams(0, -2, 1f))
        card.addView(top, LinearLayout.LayoutParams(-1, -2))

        // 输入框
        val input = android.widget.EditText(this).apply {
            hint = "输入关键词、年份或分类…"
            textSize = 14.5f
            setTextColor(ink())
            setHintTextColor(0xFF71686B.toInt())
            setSingleLine()
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(0x100E0319)
                setStroke(dp(1), 0x160F0009)
            }
        }
        card.addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        // 结果列表
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = android.widget.ScrollView(this).apply {
            addView(results)
            isVerticalScrollBarEnabled = false
        }
        card.addView(scroll, LinearLayout.LayoutParams(-1, dp(300)).apply { topMargin = dp(8) })

        fun fill(keyword: String) {
            results.removeAllViews()
            val k = keyword.trim()
            val list = if (k.isEmpty()) events else events.filter { e ->
                e.title.contains(k, true) || e.summary.contains(k, true) ||
                    e.detail.contains(k, true) || e.category.contains(k, true) ||
                    e.dateText.contains(k, true) || e.y.toString().contains(k)
            }
            if (list.isEmpty()) {
                results.addView(TextView(this).apply {
                    text = "没有匹配的纪念日"
                    textSize = 13.5f
                    setTextColor(0xFF8A8A8E.toInt())
                    gravity = Gravity.CENTER
                    setPadding(0, dp(28), 0, 0)
                }, LinearLayout.LayoutParams(-1, -2))
                return
            }
            list.forEach { e ->
                val days = NativeCore.daysUntil(e.m, e.d, today)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(6), dp(11), dp(6), dp(11))
                    setOnClickListener {
                        dialog.dismiss()
                        EventCard.show(this@MainActivity, e)
                    }
                }
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(TextView(this).apply {
                    text = e.title
                    textSize = 14.5f
                    setTextColor(ink())
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                })
                col.addView(TextView(this).apply {
                    text = e.dateText
                    textSize = 12f
                    setTextColor(0xFF8A8A8E.toInt())
                    setPadding(0, dp(3), 0, 0)
                })
                row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(TextView(this).apply {
                    text = if (days == 0) "今天" else "${days}天"
                    textSize = 12f
                    setTextColor(0xFFB01F24.toInt())
                })
                results.addView(row, LinearLayout.LayoutParams(-1, -2))
                results.addView(View(this).apply { setBackgroundColor(0xFFEFEFF2.toInt()) },
                    LinearLayout.LayoutParams(-1, dp(1)))
            }
        }

        input.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) { fill(s?.toString() ?: "") }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        fill("")

        // 搜索按钮位置作为展开/收回的锚点
        val loc = IntArray(2)
        searchAnchor?.getLocationOnScreen(loc)
        val ax = if (searchAnchor != null) loc[0] + searchAnchor!!.width / 2f else -1f
        val ay = if (searchAnchor != null) loc[1] + searchAnchor!!.height / 2f else -1f

        val close = CardFx.attach(this, dialog, card, ax, ay, widthRatio = 0.9f, maxHeightRatio = 0.78f)

        dismiss.setOnClickListener { close() }
        dialog.show()
        input.requestFocus()
    }

    private fun isLandscape(): Boolean =
        resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    private fun ink() = 0xFF1C1C1C.toInt()

    /** 刷新订阅倒计时标签 */
    fun refreshSubscriptions() {
        if (!::subRow.isInitialized) return
        val prefs = Prefs(this)
        val ids = prefs.subscribed()
        val events = NativeCore.all().filter { it.id in ids }
        subRow.removeAllViews()
        if (events.isEmpty()) { subRow.visibility = View.GONE; return }

        val today = Today.now()
        subRow.visibility = View.VISIBLE
        events.sortedBy { NativeCore.daysUntil(it.m, it.d, today) }
            .take(3)
            .forEachIndexed { index, e ->
                val days = NativeCore.daysUntil(e.m, e.d, today)
                val nextYears = NativeCore.yearsAtNext(e, today)
                val chip = TextView(this).apply {
                    // 格式：事件 + X周年 + N天后
                    text = "${e.title} $nextYears 周年 " +
                        if (days == 0) "就是今天" else "$days 天后"
                    textSize = 13f
                    setTextColor(0xFFE8C36A.toInt())
                    setPadding(0, dp(if (index == 0) 4 else 3), 0, 0)
                    isSingleLine = false
                    maxLines = 3
                    setOnClickListener { EventCard.show(this@MainActivity, e) }
                }
                subRow.addView(chip, LinearLayout.LayoutParams(-2, -2))
            }
    }

    private fun row(e: Event, days: Int, years: Int): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setOnClickListener { v ->
                val loc = IntArray(2)
                v.getLocationOnScreen(loc)
                EventCard.show(
                    this@MainActivity, e,
                    loc[0] + v.width / 2f,
                    loc[1] + v.height / 2f
                )
            }
        }

        // 左侧日期块
        val dateBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }
        dateBox.addView(TextView(this).apply {
            text = "%02d".format(e.m)
            textSize = 18f
            setTextColor(red)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        })
        dateBox.addView(TextView(this).apply {
            text = "%02d".format(e.d)
            textSize = 13f
            setTextColor(gray)
            gravity = Gravity.CENTER
        })
        box.addView(dateBox, LinearLayout.LayoutParams(dp(44), -2))

        // 中间文字
        val mid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(8), 0)
        }
        mid.addView(TextView(this).apply {
            text = e.title
            textSize = 15f
            setTextColor(ink)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            maxLines = 2
        })
        mid.addView(TextView(this).apply {
            text = e.dateText
            textSize = 12f
            setTextColor(gray)
            setPadding(0, dp(3), 0, 0)
        })
        box.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))

        // 右侧倒计时
        val badge = TextView(this).apply {
            text = when {
                days == 0 -> "今天"
                days <= 30 -> "$days 天"
                else -> "$days 天"
            }
            textSize = if (days == 0) 14f else 13f
            setTextColor(if (days == 0) Color.WHITE else red)
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(5), dp(10), dp(5))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(if (days == 0) red else 0x1AB01F24)
            }
        }
        box.addView(badge, LinearLayout.LayoutParams(-2, -2))

        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(box, LinearLayout.LayoutParams(-1, -2))
            addView(View(this@MainActivity).apply { setBackgroundColor(0xFFEDEDF0.toInt()) },
                LinearLayout.LayoutParams(-1, dp(1)))
        }
        return wrapper
    }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    override fun onResume() {
        super.onResume()
        // 从设置页返回后，若「台历模式」开关或屏幕方向与当前渲染不符，重建界面
        val wantCalendar = prefs.standby && isLandscape()
        if (wantCalendar != showingCalendar) {
            recreate()
            return
        }
        // 从设置页（含订阅管理）返回时，同步刷新订阅倒计时标签
        if (!showingCalendar) {
            runCatching { refreshSubscriptions() }
            runCatching { Widgets.updateAll(this) }
        }
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        if (!prefs.standby) return
        runCatching { recreate() }
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { StandbyUi.stopTicker(); StandbyUi.stopAntiBurn() }
    }
}
