package cn.edufy.week

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class Habit(val id: Long, val name: String, val color: Int, val created: LocalDate)
data class CheckIn(val habitId: Long, val day: LocalDate)
data class HabitLog(val habits: List<Habit>, val records: Set<CheckIn>)

fun LocalDate.monday(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

enum class DayState(val label: String) {
    BEFORE("尚未创建"), FUTURE("尚未到来"), DONE("已打卡"), MISSED("未打卡"), PENDING("今日待打卡");

    val counts get() = this != BEFORE && this != FUTURE
}

data class HabitWeek(val habit: Habit, val states: List<DayState>) {
    val done = states.count { it == DayState.DONE }
    val planned = states.count { it.counts }
}

data class DailyTotal(val date: LocalDate, val done: Int, val planned: Int)

data class WeekReport(val start: LocalDate, val today: LocalDate, val rows: List<HabitWeek>) {
    val days = (0L..6L).map { offset ->
        val states = rows.map { it.states[offset.toInt()] }
        DailyTotal(start.plusDays(offset), states.count { it == DayState.DONE }, states.count { it.counts })
    }
    val done = rows.sumOf { it.done }
    val planned = rows.sumOf { it.planned }
    val percent = completion(done, planned)
}

fun completion(done: Int, planned: Int): String =
    if (planned > 0) (100.0 * done / planned).roundToInt().toString() + "%" else "—"

// 每个习惯每天至多算一次。只对已创建且已经到来的日期计分，今天仍有补上进度的机会。
fun HabitLog.reportFor(date: LocalDate, today: LocalDate): WeekReport {
    val start = date.monday().coerceAtMost(today.monday())
    val end = start.plusDays(6).coerceAtMost(today)
    val rows = habits.filter { it.created <= end }.sortedBy { it.id }.map { habit ->
        val states = (0L..6L).map { offset ->
            val day = start.plusDays(offset)
            when {
                day < habit.created -> DayState.BEFORE
                day > today -> DayState.FUTURE
                CheckIn(habit.id, day) in records -> DayState.DONE
                day == today -> DayState.PENDING
                else -> DayState.MISSED
            }
        }
        HabitWeek(habit, states)
    }
    return WeekReport(start, today, rows)
}

// 双引号负责 CSV 转义，危险前缀另外转为纯文本，避免表格软件把自定义习惯名当作公式。
private fun csvCell(value: String): String {
    val first = value.firstOrNull { !it.isWhitespace() && !it.isISOControl() && it != '\uFEFF' }
    val protect = (first != null && first in "=+-@＝＋－＠") || value.startsWith('\t') ||
        value.startsWith('\r') || value.startsWith('\n')
    val safe = if (protect) "'" + value else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

fun WeekReport.toCsv(): String = buildString {
    append('\uFEFF')
    fun line(fields: List<String>) {
        append(fields.joinToString(",", transform = ::csvCell)).append("\r\n")
    }
    line(listOf("习惯", "已打卡次数", "应打卡次数", "完成率") + days.map { it.date.toString() })
    for (row in rows) {
        line(listOf(row.habit.name, row.done.toString(), row.planned.toString(),
            completion(row.done, row.planned)) + row.states.map { it.label })
    }
    line(listOf("合计", done.toString(), planned.toString(), percent) +
        days.map { if (it.planned == 0) "—" else it.done.toString() + "/" + it.planned })
}
