package app.redmemory

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.view.View
import android.view.Window
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** 纪念日详情弹窗。导出图使用同一份内容，单独排版并保留标识。 */
object EventCard {

    fun show(activity: Activity, event: Event, anchorX: Float = -1f, anchorY: Float = -1f) {
        val prefs = Prefs(activity)
        val today = Today.now()
        val days = NativeCore.daysUntil(event.m, event.d, today)
        val passedDays = passedDays(event, today)

        val dialog = Dialog(activity, android.R.style.Theme_Material_Light_NoActionBar)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        fun content(sharing: Boolean): View {
            val card = activity.layoutInflater.inflate(R.layout.note_card, android.widget.FrameLayout(activity), false)
            card.findViewById<View>(R.id.card_header).background = Glass.ruby(activity, 16)
            card.findViewById<View>(R.id.card_toolbar).visibility = if (sharing) View.GONE else View.VISIBLE
            card.findViewById<View>(R.id.card_logo).visibility = if (sharing) View.VISIBLE else View.GONE
            val title = card.findViewById<TextView>(R.id.card_title)
            val date = card.findViewById<TextView>(R.id.card_date)
            if (!sharing) {
                title.setPadding(0, 0, 0, 0)
                date.setPadding(0, 0, 0, 0)
            }
            val isToday = days == 0
            val nextYears = NativeCore.yearsAtNext(event, today)
            title.text = if (isToday) "今日 · ${event.title}" else event.title
            date.text = if (isToday) "今天是纪念日 · ${event.dateText}"
                        else "${event.dateText} · 已过去 ${passedDays} 天"
            card.findViewById<TextView>(R.id.card_number).text = if (isToday) "$nextYears" else "$days"
            card.findViewById<TextView>(R.id.card_unit).text = if (isToday) "周年纪念日" else "天后"
            card.findViewById<TextView>(R.id.card_extra).text = if (isToday) "" else "第 $nextYears 周年"
            card.findViewById<TextView>(R.id.card_summary).text = event.summary
            card.findViewById<TextView>(R.id.card_detail).text = event.detail
            return card
        }

        val view = content(sharing = false)
        for (id in intArrayOf(R.id.card_close, R.id.card_share, R.id.card_add_calendar, R.id.card_subscribe)) {
            val action = view.findViewById<TextView>(id)
            Glass.button(action)
            action.setTextColor(0xFF53474C.toInt())
        }
        // 订阅按钮
        val sub = view.findViewById<TextView>(R.id.card_subscribe)
        fun renderSub() {
            val on = prefs.isSubscribed(event.id)
            sub.text = if (on) "已订阅" else "订阅"
            sub.setTextColor(if (on) 0xFFB01F24.toInt() else 0xFF53474C.toInt())
            sub.setTypeface(null, if (on) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
        renderSub()
        sub.setOnClickListener {
            val on = prefs.toggleSubscribe(event.id)
            renderSub()
            Toast.makeText(activity, if (on) "已订阅，主界面显示倒计时" else "已取消订阅", Toast.LENGTH_SHORT).show()
            (activity as? MainActivity)?.refreshSubscriptions()
        }

        val close = CardFx.attach(activity, dialog, view, anchorX, anchorY, maxHeightRatio = .92f)
        view.findViewById<TextView>(R.id.card_close).setOnClickListener { close() }
        runCatching { Mourning.apply(view) }
        dialog.show()

        // 单独渲染分享图，避免临时移动弹窗、截到下面的列表或把透明玻璃带到相册。
        view.findViewById<TextView>(R.id.card_share).setOnClickListener {
            val bitmap = runCatching {
                val card = content(sharing = true)
                card.background = android.graphics.drawable.GradientDrawable().apply {
                    cornerRadius = dp(activity, 28).toFloat()
                    setColor(android.graphics.Color.WHITE)
                }
                val width = dp(activity, 360)
                card.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                card.layout(0, 0, width, card.measuredHeight)
                val scale = 1080f / width
                val height = kotlin.math.ceil(card.height * scale).toInt()
                val image = android.graphics.Bitmap.createBitmap(1080, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(image)
                canvas.scale(scale, scale)
                card.draw(canvas)
                image
            }.getOrElse {
                Toast.makeText(activity, "无法生成分享图片", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            showShareMenu(activity, bitmap, event, view)
        }

        // 一键跳到系统日历 / 闹钟（标题已填好）
        view.findViewById<TextView>(R.id.card_add_calendar)?.setOnClickListener {
            SysCalendar.addToCalendar(activity, event)
        }

        // 打开卡片时隐藏状态栏/导航栏，避免系统在顶部叠一层遮罩（表现为"状态栏凸显"）
        runCatching {
            val win = dialog.window ?: return@runCatching
            if (android.os.Build.VERSION.SDK_INT >= 30) win.setDecorFitsSystemWindows(false)
            win.setFlags(
                android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                android.view.WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            )
            win.statusBarColor = android.graphics.Color.TRANSPARENT
            win.navigationBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            win.decorView.systemUiVisibility =
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_FULLSCREEN or
                android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        }
        dialog.setOnDismissListener {
            // 关闭后恢复：铺满但不隐藏状态栏
            runCatching {
                @Suppress("DEPRECATION")
                activity.window.decorView.systemUiVisibility =
                    android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                    android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            }
        }
    }

    /** 距离该日期已经过去多少天（未到则为负） */
    private fun passedDays(e: Event, today: Today): Int {
        val c1 = java.util.Calendar.getInstance().apply {
            set(e.y, e.m - 1, e.d)
        }
        val c2 = java.util.Calendar.getInstance().apply {
            set(today.y, today.m - 1, today.d)
        }
        val diff = (c2.timeInMillis - c1.timeInMillis) / (24L * 3600 * 1000)
        return diff.toInt()
    }

    private fun dp(ctx: Context, v: Int): Int =
        (v * ctx.resources.displayMetrics.density).toInt()

    /** 保存图片到相册（Pictures/那年） */
    private fun saveToGallery(activity: Activity, bmp: android.graphics.Bitmap, title: String) {
        val name = "那年_${title}_${System.currentTimeMillis()}.png"
        val ok = runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, name)
                    put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/那年")
                    put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = activity.contentResolver.insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
                ) ?: return@runCatching false
                activity.contentResolver.openOutputStream(uri)?.use {
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                values.clear()
                values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
                activity.contentResolver.update(uri, values, null, null)
                true
            } else {
                val dir = java.io.File(
                    android.os.Environment.getExternalStoragePublicDirectory(
                        android.os.Environment.DIRECTORY_PICTURES
                    ), "那年"
                ).apply { mkdirs() }
                val f = java.io.File(dir, name)
                java.io.FileOutputStream(f).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                android.media.MediaScannerConnection.scanFile(
                    activity, arrayOf(f.absolutePath), arrayOf("image/png"), null
                )
                true
            }
        }.getOrDefault(false)

        android.widget.Toast.makeText(
            activity,
            if (ok) "已保存到相册 Pictures/那年" else "保存失败，请检查存储权限",
            android.widget.Toast.LENGTH_LONG
        ).show()
    }

    /** 分享图片 */
    private fun shareBitmap(activity: Activity, bmp: android.graphics.Bitmap, event: Event) {
        runCatching {
            val dir = java.io.File(activity.cacheDir, "shared").apply { mkdirs() }
            val file = java.io.File(dir, "redmemory_${System.currentTimeMillis()}.png")
            java.io.FileOutputStream(file).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            val uri = ShareProvider.uriFor(activity, file)
            val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                putExtra(android.content.Intent.EXTRA_TEXT, "${event.title} · ${event.dateText}")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(android.content.Intent.createChooser(send, "分享纪念日卡片"))
        }.onFailure {
            android.widget.Toast.makeText(activity, "分享失败：${it.message}", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    /** 分享菜单：与纪念日卡片同一套圆角卡片 + 开合动画 */
    private fun showShareMenu(
        activity: Activity,
        bmp: android.graphics.Bitmap,
        event: Event,
        backdrop: View
    ) {
        val dialog = Dialog(activity, android.R.style.Theme_Material_Light_NoActionBar)
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(activity, 6), dp(activity, 10), dp(activity, 6), dp(activity, 8))
        }

        card.addView(TextView(activity).apply {
            text = "纪念日卡片"
            textSize = 16f
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
            setTextColor(0xFF1C1C1C.toInt())
            setPadding(dp(activity, 16), dp(activity, 4), dp(activity, 16), dp(activity, 10))
        })

        fun item(text: String, color: Int, onClick: () -> Unit) {
            card.addView(TextView(activity).apply {
                this.text = text
                textSize = 15f
                setTextColor(color)
                setPadding(dp(activity, 16), dp(activity, 14), dp(activity, 16), dp(activity, 14))
                setOnClickListener { onClick() }
            }, LinearLayout.LayoutParams(-1, -2))
        }

        item("保存到相册", 0xFF1C1C1C.toInt()) { saveToGallery(activity, bmp, event.title); dialog.dismiss() }
        card.addView(View(activity).apply { setBackgroundColor(0x14000000) },
            LinearLayout.LayoutParams(-1, dp(activity, 1)))
        item("分享给…", 0xFF1C1C1C.toInt()) { shareBitmap(activity, bmp, event); dialog.dismiss() }
        card.addView(View(activity).apply { setBackgroundColor(0x14000000) },
            LinearLayout.LayoutParams(-1, dp(activity, 1)))
        item("取消", 0xFF8A8A8E.toInt()) { dialog.dismiss() }

        CardFx.attach(activity, dialog, card, widthRatio = 0.82f, maxHeightRatio = 0.8f, backdrop = backdrop)
        dialog.show()
    }
}
