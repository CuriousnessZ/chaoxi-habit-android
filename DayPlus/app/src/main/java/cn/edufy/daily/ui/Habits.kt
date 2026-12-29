package cn.edufy.daily.ui

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ProgressBar
import cn.edufy.daily.DailyState
import cn.edufy.daily.DailyViewModel
import cn.edufy.daily.Habit
import cn.edufy.daily.Streaks
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("M 月 d 日  EEEE", Locale.CHINA)
internal fun timeText(h: Int, m: Int) = "%02d:%02d".format(Locale.ROOT, h, m)

internal fun LinearLayout.home(
    state: DailyState, vm: DailyViewModel, notificationsAllowed: Boolean,
    navigate: (Screen, Long?) -> Unit, openReport: () -> Unit
) {
    val done = state.habits.count { state.today in state.checks[it.id].orEmpty() }
    val total = state.habits.size
    val reminder = state.reminder
    group(row = true) {
        group(weight = 1f) {
            label("朝夕打卡  增强版", 23, bold = true)
            caption(dateFormat.format(LocalDate.ofEpochDay(state.today)), top = 2)
        }
        iconButton(Symbol.BELL, "每日提醒") { navigate(Screen.REMINDER, null) }
    }
    group(top = 20) {
        surface(Colors.green, 24)
        inset(20, 16)
        group(row = true) {
            group(weight = 1f) {
                label("今日进度", 14, Colors.mint)
                label(if (total == 0) "第一天" else "$done / $total", 30, Colors.white, true, top = 3)
                label(when {
                    total == 0 -> "从一件小事开始"
                    done == total -> "全部完成，明天见"
                    else -> "还有 ${total - done} 项待完成"
                }, 13, Colors.mint, top = 3)
            }
            place(Sunrise(context), if (resources.configuration.screenWidthDp < 360) 90 else 118, 94)
        }
        if (total > 0) {
            place(ProgressBar(context, null, android.R.attr.progressBarStyleHorizontal), h = 8, top = 15).apply {
                max = total
                progress = done
                progressTintList = ColorStateList.valueOf(Colors.orange)
                progressBackgroundTintList = ColorStateList.valueOf(0x40FFFFFF)
            }
        }
    }
    group(row = true, top = 12) {
        val navy = 0xFF34478B.toInt()
        surface(0xFFE9EBFA.toInt(), 18) {
            context.startActivity(android.content.Intent(context, ReadingActivity::class.java))
        }
        inset(16, 13)
        place(Glyph(context, Symbol.LEAF, navy), 30, 30)
        group(weight = 1f, start = 12) {
            label("联网阅读", 17, navy, true)
            label("在线获取诗句、每日唐诗和离线收藏", 12, navy, top = 2)
        }
        place(Glyph(context, Symbol.NEXT, navy), 20, 20)
    }
    group(row = true, top = 10) {
        surface(0xFFE3EFE7.toInt(), 18, click = openReport)
        inset(16)
        val indigo = 0xFF14634E.toInt()
        place(Glyph(context, Symbol.BARS, indigo), 24, 24)
        group(weight = 1f, start = 12) {
            label("打卡周报", 16, indigo, true)
            label("伴生模块 · 周统计、打卡与 CSV 导出", 12, indigo, top = 2)
        }
        place(Glyph(context, Symbol.NEXT, indigo), 20, 20)
    }
    if (reminder.enabled && !notificationsAllowed && done < total) {
        group(row = true, top = 12) {
            surface(0xFFFFEDD6.toInt(), 16) { navigate(Screen.REMINDER, null) }
            inset(14, 12)
            place(Glyph(context, Symbol.CLOCK), 20, 20)
            label("每日 ${timeText(reminder.hour, reminder.minute)} · 仅应用内提醒",
                13, weight = 1f, start = 8)
            place(Glyph(context, Symbol.NEXT), 18, 18)
        }
    }
    if (total == 0) {
        group(top = 16) {
            surface(Colors.white)
            inset(20)
            label("想养成什么习惯？", 20, bold = true)
            caption("每次打卡都会点亮一格日历。试试阅读、散步，或写下你自己的小目标。")
            action("新建第一个习惯", top = 20) { navigate(Screen.EDITOR, null) }
            action("添加 3 个示例习惯", 10, Colors.mint, Colors.green) { vm.addExamples() }
        }
    } else {
        group(row = true, top = 20) {
            label("我的习惯", 20, bold = true, weight = 1f)
            iconButton(Symbol.ADD, "新建习惯") { navigate(Screen.EDITOR, null) }
        }
        for (habit in state.habits) {
            val days = state.checks[habit.id].orEmpty()
            val completed = state.today in days
            val current = Streaks.current(days, state.today)
            group(row = true, top = 10) {
                surface(Colors.white, 19) { navigate(Screen.DETAIL, habit.id) }
                inset(14, 15)
                place(View(context), 5, 39).surface(habit.color, 3)
                group(weight = 1f, start = 12) {
                    label(habit.name, 17, bold = true, single = true)
                    caption(when {
                        completed -> "今日已完成 · 连续 $current 天"
                        current > 0 -> "已连续 $current 天 · 今天待打卡"
                        else -> "今天待打卡"
                    }, top = 3)
                }
                val contentColor = if (completed) Colors.white else habit.color
                val fill = if (completed) habit.color else Colors.tint(habit.color)
                place(Glyph(context, Symbol.TICK, contentColor), 48, 48, start = 8).apply {
                    inset(12)
                    contentDescription = if (completed) "${habit.name}，撤销今日打卡" else "${habit.name}，今日打卡"
                    surface(fill, 24) { vm.toggle(habit.id, state.today) }
                }
            }
        }
        caption("点右侧对勾打卡或撤销，点习惯查看记录。")
    }

}

internal fun LinearLayout.detail(
    state: DailyState, habit: Habit, vm: DailyViewModel, back: () -> Unit, edit: () -> Unit
) {
    val days = state.checks[habit.id].orEmpty()
    val completed = state.today in days
    header("习惯详情", back) {
        label("编辑", 16, Colors.green, true).apply {
            inset(14, 12)
            minHeight = dp(48)
            gravity = Gravity.CENTER
            surface(Colors.mint, 18, click = edit)
        }
    }
    group(top = 22) {
        surface(Colors.white)
        inset(18)
        group(row = true) {
            place(Glyph(context, Symbol.LEAF, habit.color), 40, 40).apply {
                inset(8)
                surface(Colors.tint(habit.color), 20)
            }
            label(habit.name, 22, bold = true, weight = 1f, start = 12)
        }
        group(row = true, top = 22) {
            val stats = listOf(
                "当前连续" to Streaks.current(days, state.today),
                "最长连续" to Streaks.longest(days),
                "累计打卡" to days.size
            )
            stats.forEach { (title, count) ->
                group(weight = 1f) {
                    gravity = Gravity.CENTER_HORIZONTAL
                    label("$count 天", 19, Colors.green, true)
                    caption(title, top = 3)
                }
            }
        }
        action(
            if (completed) "已打卡 · 撤销今天的记录" else "今日打卡", 20,
            if (completed) Colors.mint else Colors.green,
            if (completed) Colors.green else Colors.white
        ) { vm.toggle(habit.id, state.today) }
        if (!completed && state.today - 1 in days) caption("今天还没打卡，当前连续天数统计到昨天。")
    }
    group(top = 14) {
        surface(Colors.white)
        inset(18)
        label("近 12 周", 18, bold = true)
        place(HeatMap(context, state.today, habit.createdDay, days, habit.color), h = 179, top = 16)
        group(row = true, top = 10) {
            legend(habit.color, "已打卡")
            legend(Colors.line, "未打卡")
            legend(0xFFF6F6F3.toInt(), "未开始")
        }
    }
    if (habit.createdDay > state.today) {
        caption("当前日期早于习惯创建日期，请检查手机日期和时区。")
        return
    }
    action("补签或修改记录", 14, Colors.white, Colors.green) {
        pickDay(habit.createdDay, state.today) { day ->
            val verb = when {
                day in days -> "撤销打卡"
                day == state.today -> "打卡"
                else -> "补签"
            }
            AlertDialog.Builder(context)
                .setTitle(verb)
                .setMessage("${habit.name}\n${LocalDate.ofEpochDay(day)}")
                .setNegativeButton("取消", null)
                .setPositiveButton("确定") { _, _ -> vm.toggle(habit.id, day) }
                .show()
        }
    }
    caption("可修改 ${LocalDate.ofEpochDay(habit.createdDay)} 创建习惯以来的记录。")
}

private fun LinearLayout.legend(color: Int, text: String) {
    place(View(context), 11, 11).surface(color, 3)
    label(text, 12, Colors.muted, weight = 1f, start = 4)
}

private fun LinearLayout.pickDay(from: Long, until: Long, selected: (Long) -> Unit) {
    val today = LocalDate.ofEpochDay(until)
    val zone = ZoneId.systemDefault()
    DatePickerDialog(context, { _, year, month, day ->
        val date = LocalDate.of(year, month + 1, day).toEpochDay()
        if (date in from..until) selected(date)
    }, today.year, today.monthValue - 1, today.dayOfMonth).apply {
        datePicker.minDate = LocalDate.ofEpochDay(from).atStartOfDay(zone).toInstant().toEpochMilli()
        datePicker.maxDate = today.atStartOfDay(zone).toInstant().toEpochMilli()
    }.show()
}
