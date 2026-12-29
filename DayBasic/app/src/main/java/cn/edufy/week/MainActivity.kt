package cn.edufy.week

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val model by viewModels<WeekViewModel>()
    private val chooseFile = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        model.save(it)
    }
    private val monthDay = DateTimeFormatter.ofPattern("MM.dd")
    private lateinit var content: LinearLayout
    private lateinit var export: TextView
    private lateinit var scroll: ScrollView

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(this).apply { setBackgroundColor(paper) }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val safe = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
            insets
        }

        val page = column()
        val limit = if (resources.configuration.screenWidthDp > 620) dp(620) else MATCH_PARENT
        root.addView(page, FrameLayout.LayoutParams(limit, MATCH_PARENT, Gravity.CENTER_HORIZONTAL))
        export = action("导出 CSV", indigo, white) {
            val filename = model.beginExport() ?: return@action
            try {
                chooseFile.launch(filename)
            } catch (_: Exception) {
                model.save(null)
                toast("系统文件选择器不可用")
            }
        }
        val header = row().apply {
            setPadding(dp(18), dp(14), dp(18), dp(12))
            addView(action("‹", pale, indigo, 28) { finish() }.apply {
                contentDescription = "返回打卡首页"
            }, square(48))
            addView(label(" 打卡周报", 21, ink, true), flex())
            addView(export)
        }
        page.addView(header)
        content = column().apply { setPadding(dp(16), dp(2), dp(16), dp(28)) }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        page.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(root)
        // Android 16 上要等窗口安装好根视图，再取系统栏控制器。
        WindowCompat.getInsetsController(window, root).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        model.screen.observe(this) { render(it) }
        model.saving.observe(this) { updateExport() }
        model.notice.observe(this) { message ->
            if (message != null) {
                toast(message)
                model.notice.value = null
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }

    private fun updateExport() {
        val report = (model.screen.value as? WeekScreen.Ready)?.report
        val busy = model.saving.value == true
        export.isEnabled = report != null && report.rows.isNotEmpty() && !busy
        export.alpha = if (export.isEnabled) 1f else .45f
        export.text = if (busy) "保存中…" else "导出 CSV"
    }

    private fun render(state: WeekScreen) {
        updateExport()
        content.removeAllViews()
        when (state) {
            WeekScreen.Loading -> {
                content.addView(ProgressBar(this), wide(48, 42))
                content.addView(centered("正在读取打卡记录…", 15, softInk), wide(14))
            }
            is WeekScreen.Error -> messageCard(state.title, state.message, "重新读取") { model.refresh() }
            is WeekScreen.Ready -> {
                val report = state.report
                if (!state.hasHabits) {
                    messageCard("从一个小习惯开始", "回到首页添加习惯后，就能查看这周的打卡进度。",
                        "返回首页") { finish() }
                    return
                }
                content.addView(summary(report), wide())
                if (report.rows.isEmpty()) {
                    messageCard("这周还没有习惯", "这段时间里没有已创建的习惯，换一周看看。", "回到本周") {
                        model.showWeek()
                    }
                    return
                }
                content.addView(chartCard(report), wide(14))
                content.addView(row().apply {
                    addView(label("习惯明细", 18, ink, true), flex())
                    addView(label("点击查看每天记录", 12, softInk))
                }, wide(22))
                for (entry in report.rows) content.addView(habitCard(report, entry), wide(10))
                content.addView(centered("数据保存在本机，返回本页自动更新", 12, softInk), wide(20))
            }
        }
    }

    private fun summary(report: WeekReport): View {
        val thisWeek = report.start == report.today.monday()
        val card = column().apply {
            clipToOutline = true
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR, intArrayOf(ink, 0xFF3F4B96.toInt())
            ).apply { cornerRadius = dp(24).toFloat() }
        }
        val navigation = row().apply { setPadding(dp(10), dp(10), dp(10), dp(4)) }
        fun arrow(symbol: String, title: String, delta: Long) = action(symbol, 0x19FFFFFF, white, 26) {
            model.showWeek(report.start.plusWeeks(delta))
        }.apply {
            contentDescription = title
            setPadding(0, 0, 0, 0)
        }
        navigation.addView(arrow("‹", "上一周", -1), square(48))
        val last = report.start.plusDays(6)
        val years = if (last.year == report.start.year) report.start.year.toString()
            else report.start.year.toString() + "–" + last.year
        val range = column()
        range.addView(centered(monthDay.format(report.start) + " — " + monthDay.format(last), 17, white, true), wide())
        range.addView(centered(years + if (thisWeek) " · 本周" else " · 回到本周", 12, 0xFFE1E5FF.toInt()), wide(2))
        if (!thisWeek) range.setOnClickListener { model.showWeek() }
        navigation.addView(range, flex())
        navigation.addView(arrow("›", "下一周", 1).apply {
            isEnabled = !thisWeek
            alpha = if (thisWeek) .25f else 1f
        }, square(48))
        card.addView(navigation, wide())
        val stats = row().apply { gravity = Gravity.BOTTOM }
        stats.addView(column().apply {
            setPadding(dp(20), dp(12), 0, dp(20))
            addView(label("完成率", 14, 0xFFD9DFFF.toInt()))
            addView(label(report.percent, 42, white, true))
            addView(label("已打卡 " + report.done + " / " + report.planned + " 次", 14, white), wide(4))
        })
        stats.addView(Sunrise(this), LinearLayout.LayoutParams(0, dp(110), 1f))
        card.addView(stats, wide())
        return card
    }

    private fun chartCard(report: WeekReport) = column().apply {
        background = shape(white, 22)
        setPadding(dp(16), dp(16), dp(16), dp(14))
        addView(row().apply {
            addView(label("每日打卡", 17, ink, true), flex())
            addView(label("● ", 12, indigo))
            addView(label("完成   ", 12, softInk))
            addView(label("● ", 12, pale))
            addView(label("待完成", 12, softInk))
        }, wide())
        addView(WeekChart(this@MainActivity, report), wide(12, 155))
        addView(label("按次统计，创建前和未来的日期不计入完成率。", 12, softInk), wide(10))
    }

    private fun habitCard(report: WeekReport, entry: HabitWeek) = row().apply {
        background = ripple(white, 18)
        setPadding(dp(16), dp(15), dp(14), dp(15))
        addView(View(this@MainActivity).apply { background = shape(entry.habit.color, 7) }, square(12))
        val group = column().apply {
            setPadding(dp(12), 0, dp(14), 0)
            addView(label(entry.habit.name, 16, ink, true).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }, wide())
            addView(row().apply {
                for (state in entry.states) {
                    val color = when (state) {
                        DayState.DONE -> indigo
                        DayState.BEFORE, DayState.FUTURE -> 0xFFF3F4F8.toInt()
                        else -> pale
                    }
                    addView(View(this@MainActivity).apply { background = shape(color, 3) },
                        LinearLayout.LayoutParams(0, dp(5), 1f).apply { marginEnd = dp(3) })
                }
            }, wide(9))
        }
        addView(group, flex())
        addView(label(entry.done.toString() + " / " + entry.planned, 15, indigo, true))
        addView(label("  ›", 22, softInk))
        contentDescription = entry.habit.name + "，已打卡 " + entry.done + " 次，共 " + entry.planned + " 次，查看详情"
        setOnClickListener { showDetails(report, entry) }
    }

    private fun showDetails(report: WeekReport, entry: HabitWeek) {
        val body = column().apply { setPadding(dp(24), dp(18), dp(24), dp(4)) }
        body.addView(label(entry.habit.name, 21, ink, true), wide())
        body.addView(label("完成率 " + completion(entry.done, entry.planned) + "   ·   " +
            entry.done + " / " + entry.planned + " 次", 15, indigo, true), wide(6))
        entry.states.forEachIndexed { index, state ->
            val date = monthDay.format(report.days[index].date)
            body.addView(row().apply {
                addView(label(date + "   " + weekdays[index], 15, ink), flex())
                val color = when (state) {
                    DayState.DONE -> indigo
                    DayState.PENDING -> amber
                    else -> softInk
                }
                addView(label(state.label, 15, color, state == DayState.DONE))
            }, wide(14))
        }
        AlertDialog.Builder(this).setView(ScrollView(this).apply { addView(body) })
            .setNegativeButton("关闭", null)
            .apply {
                if (DayState.PENDING in entry.states) {
                    setPositiveButton("完成今日打卡") { _, _ -> model.completeToday(entry.habit.id, report.today) }
                }
            }.show()
    }

    private fun messageCard(title: String, description: String, button: String, onClick: () -> Unit) {
        content.addView(column().apply {
            background = shape(white, 24)
            setPadding(dp(22), dp(28), dp(22), dp(26))
            addView(centered(title, 20, ink, true), wide())
            addView(centered(description, 15, softInk).apply { setLineSpacing(dp(4).toFloat(), 1f) }, wide(12))
            addView(action(button, indigo, white, callback = onClick), wide(24))
        }, wide(14))
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private fun wide(top: Int = 0, height: Int? = null) =
        LinearLayout.LayoutParams(MATCH_PARENT, height?.let { dp(it) } ?: WRAP_CONTENT).apply { topMargin = dp(top) }
    private fun flex() = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
    private fun square(size: Int) = LinearLayout.LayoutParams(dp(size), dp(size))
    private fun row() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun shape(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }
    private fun ripple(color: Int, radius: Int) =
        RippleDrawable(ColorStateList.valueOf(0x254959B2), shape(color, radius), null)
    private fun label(value: String, size: Int, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
        includeFontPadding = false
    }
    private fun centered(value: String, size: Int, color: Int, bold: Boolean = false) =
        label(value, size, color, bold).apply { gravity = Gravity.CENTER }
    private fun action(value: String, fill: Int, color: Int, size: Int = 14, callback: () -> Unit) =
        centered(value, size, color, true).apply {
            background = ripple(fill, 24)
            minHeight = dp(48)
            setPadding(dp(17), dp(8), dp(17), dp(8))
            setOnClickListener { callback() }
        }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
