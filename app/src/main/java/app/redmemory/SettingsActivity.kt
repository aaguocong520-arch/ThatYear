package app.redmemory

import android.app.Activity
import android.app.TimePickerDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/** 设置：提醒开关、提醒时间 */
class SettingsActivity : Activity() {

    private lateinit var prefs: Prefs
    private lateinit var box: LinearLayout


    private val red = 0xFFB01F24.toInt()
    private val ink = 0xFF1C1C1C.toInt()
    private val gray = 0xFF8A8A8E.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        useCutoutArea()
        prefs = Prefs(this)
        setContentView(build())
        render()
        NotificationHelper.ensureChannel(this)
        NotificationHelper.requestPermission(this)
    }

    private fun build(): android.view.View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFF5F5F7.toInt())
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = Glass.ruby(context)
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        bar.addView(TextView(this).apply {
            text = "‹"
            textSize = 28f
            setTextColor(Color.WHITE)
            contentDescription = "返回"
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(3))
            Glass.button(this, bar)
            setOnClickListener { finish() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(14) })
        bar.addView(TextView(this).apply {
            text = "设置"
            textSize = 17f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(Color.WHITE)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))

        box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        // 内容可能超出一屏（尤其横屏），放进 ScrollView 才能下滑
        root.addView(
            android.widget.ScrollView(this).apply {
                isFillViewport = false
                addView(box, LinearLayout.LayoutParams(-1, -2))
            },
            LinearLayout.LayoutParams(-1, 0, 1f)
        )
        return root
    }

    private fun render() {
        box.removeAllViews()

        // ================= 显示 =================
        box.addView(sectionTitle("显示"))

        val standbyRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        standbyRow.addView(TextView(this).apply {
            text = "横屏台历待机"
            textSize = 16f
            setTextColor(ink)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        standbyRow.addView(switchView("横屏台历待机", prefs.standby) { prefs.standby = it })
        box.addView(standbyRow, LinearLayout.LayoutParams(-1, -2))

        val burnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(10), dp(20), dp(10))
        }
        burnRow.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SettingsActivity).apply {
                text = "防烧屏保护"
                textSize = 16f
                setTextColor(ink)
            })
            addView(TextView(this@SettingsActivity).apply {
                text = "仅台历模式生效"
                textSize = 11.5f
                setTextColor(gray)
                setPadding(0, dp(3), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        burnRow.addView(switchView("防烧屏保护", prefs.antiBurn) { prefs.antiBurn = it })
        box.addView(burnRow, LinearLayout.LayoutParams(-1, -2))

        // ================= 订阅 =================
        box.addView(sectionTitle("订阅"))

        val ids = prefs.subscribed()
        val today = Today.now()
        val subs = NativeCore.all().filter { it.id in ids }
            .sortedBy { NativeCore.daysUntil(it.m, it.d, today) }
        if (subs.isEmpty()) {
            box.addView(subRow("还没有订阅", "在纪念日卡片里点「订阅」即可添加"))
        } else {
            subs.forEach { e ->
                val d = NativeCore.daysUntil(e.m, e.d, today)
                box.addView(subRowWithAction(
                    e.title,
                    if (d == 0) "就是今天" else "还有 ${d} 天",
                    "取消"
                ) {
                    prefs.toggleSubscribe(e.id)
                    render()
                })
            }
        }

        // ================= 说明 =================
        box.addView(sectionTitle("说明"))
        box.addView(TextView(this).apply {
            text = "● 横屏台历：开启后主界面变为横屏台历（需返回主页生效）。\n" +
                "● 防烧屏：台历内容每 15 秒轻移 1 像素，只能降低烧屏风险。\n" +
                "● 数据全部内置，不联网、不收集任何信息。"
            textSize = 12f
            setTextColor(gray)
            setLineSpacing(dp(5).toFloat(), 1.0f)
            setPadding(dp(22), dp(8), dp(22), dp(32))
        }, LinearLayout.LayoutParams(-1, -2))
    }

    /** 开关行：打开即向下展开二级内容 */
    private fun switchRow(title: String, subtitle: String, checked: Boolean, onChange: () -> Unit): android.view.View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setOnClickListener { onChange() }
        }
        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SettingsActivity).apply {
                text = title
                textSize = 16f
                setTextColor(ink)
            })
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(gray)
                setPadding(0, dp(3), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(switchView(title, checked) { onChange() })
        return row
    }


    private fun rowWithArrow(title: String, subtitle: String, expanded: Boolean, onClick: () -> Unit): android.view.View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setOnClickListener { onClick() }
        }
        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SettingsActivity).apply {
                text = title
                textSize = 16f
                setTextColor(ink)
            })
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(gray)
                setPadding(0, dp(3), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = if (expanded) "▾" else "▸"
            textSize = 15f
            setTextColor(gray)
        })
        return row
    }


    private fun subRow(title: String, subtitle: String, checked: Boolean? = null, onClick: (() -> Unit)? = null): android.view.View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFFFAFAFA.toInt())
            setPadding(dp(26), dp(12), dp(20), dp(12))
            if (onClick != null) setOnClickListener { onClick() }
        }
        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SettingsActivity).apply {
                text = title
                textSize = 15f
                setTextColor(ink)
            })
            if (subtitle.isNotEmpty()) addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(gray)
                setPadding(0, dp(2), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        if (checked != null) {
            row.addView(TextView(this).apply {
                text = if (checked) "已开启" else ""
                textSize = 12f
                setTextColor(red)
            })
        }
        return row
    }

    private fun subRowWithAction(title: String, subtitle: String, action: String, onClick: () -> Unit): android.view.View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(0xFFFAFAFA.toInt())
            setPadding(dp(26), dp(12), dp(20), dp(12))
        }
        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SettingsActivity).apply {
                text = title
                textSize = 15f
                setTextColor(ink)
            })
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(gray)
                setPadding(0, dp(2), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = action
            textSize = 13.5f
            setTextColor(red)
            setPadding(dp(12), dp(6), 0, dp(6))
            setOnClickListener { onClick() }
        })
        return row
    }

    private fun sectionTitle(t: String): android.view.View =
        TextView(this).apply {
            text = t
            textSize = 12.5f
            setTextColor(gray)
            letterSpacing = 0.15f
            setPadding(dp(22), dp(18), dp(22), dp(8))
        }

    private fun rowWithArrow(title: String, subtitle: String, onClick: () -> Unit): android.view.View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(16), dp(20), dp(16))
            setOnClickListener { onClick() }
        }
        row.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@SettingsActivity).apply {
                text = title
                textSize = 16f
                setTextColor(ink)
            })
            addView(TextView(this@SettingsActivity).apply {
                text = subtitle
                textSize = 11.5f
                setTextColor(gray)
                setPadding(0, dp(3), 0, 0)
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply {
            text = "›"
            textSize = 18f
            setTextColor(gray)
        })
        return row
    }


    private fun showSubscriptions() {
        NativeCore.init()
        val events = NativeCore.all()
        val ids = prefs.subscribed()

        if (ids.isEmpty()) {
            android.app.AlertDialog.Builder(this)
                .setTitle("订阅管理")
                .setMessage("还没有订阅任何纪念日。\n在纪念日卡片右上角点「订阅」即可添加。")
                .setPositiveButton("知道了", null)
                .show()
            return
        }

        val today = Today.now()
        val list = events.filter { it.id in ids }
            .sortedBy { NativeCore.daysUntil(it.m, it.d, today) }

        val box2 = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val dlg = android.app.AlertDialog.Builder(this)
            .setTitle("订阅管理")
            .setView(android.widget.ScrollView(this).apply { addView(box2) })
            .setNegativeButton("关闭", null)
            .create()

        fun render() {
            box2.removeAllViews()
            val cur = prefs.subscribed()
            val items = NativeCore.all().filter { it.id in cur }
                .sortedBy { NativeCore.daysUntil(it.m, it.d, today) }
            if (items.isEmpty()) {
                box2.addView(TextView(this).apply {
                    text = "已全部取消订阅"
                    textSize = 14f
                    setTextColor(gray)
                    setPadding(dp(22), dp(20), dp(22), dp(20))
                })
                return
            }
            items.forEach { e ->
                val days = NativeCore.daysUntil(e.m, e.d, today)
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(22), dp(14), dp(14), dp(14))
                }
                val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                col.addView(TextView(this).apply {
                    text = e.title
                    textSize = 14.5f
                    setTextColor(ink)
                })
                col.addView(TextView(this).apply {
                    text = "还有 ${days} 天 · ${e.dateText}"
                    textSize = 12f
                    setTextColor(gray)
                    setPadding(0, dp(3), 0, 0)
                })
                row.addView(col, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(TextView(this).apply {
                    text = "取消"
                    textSize = 13.5f
                    setTextColor(0xFFB01F24.toInt())
                    setPadding(dp(12), dp(6), dp(8), dp(6))
                    setOnClickListener {
                        prefs.toggleSubscribe(e.id)
                        render()
                        render()
                    }
                })
                box2.addView(row, LinearLayout.LayoutParams(-1, -2))
                box2.addView(View(this).apply { setBackgroundColor(0xFFEDEDF0.toInt()) },
                    LinearLayout.LayoutParams(-1, dp(1)))
            }
        }

        render()
        dlg.setOnDismissListener { render() }
        dlg.show()
    }

    private fun switchView(label: String, on: Boolean, change: (Boolean) -> Unit) =
        android.widget.Switch(this).apply {
            contentDescription = label
            showText = false
            splitTrack = false
            switchMinWidth = dp(58)
            minHeight = dp(48)
            thumbTintList = null
            trackTintList = null
            thumbDrawable = Glass.thumb(context)
            trackDrawable = android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = dp(15).toFloat()
                setSize(dp(58), dp(30))
                setColor(android.content.res.ColorStateList(
                    arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                    intArrayOf(red, 0xFFBBB9C0.toInt())
                ))
            }
            isChecked = on
            setOnCheckedChangeListener { _, checked -> change(checked) }
        }

    private fun dp(v: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
