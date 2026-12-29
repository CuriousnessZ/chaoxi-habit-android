package cn.edufy.week

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WeekReportTest {
    private val monday = LocalDate.of(2026, 12, 28)
    private val today = monday.plusDays(2)
    private val first = Habit(1, "读书", 0, monday.minusDays(2))
    private val second = Habit(2, "散步", 0, monday.plusDays(1))

    @Test fun weekStartsOnMondayAndCanCrossTheNewYear() {
        assertEquals(monday, LocalDate.of(2027, 1, 3).monday())
        assertEquals(monday.plusDays(7), LocalDate.of(2027, 1, 4).monday())
        val empty = HabitLog(emptyList(), emptySet()).reportFor(today.plusYears(1), today)
        assertEquals(monday, empty.start)
        assertEquals(0, empty.planned)
        assertEquals("—", empty.percent)
    }

    @Test fun onlyEligibleDaysCountAndDuplicatesAreIgnored() {
        val records = listOf(
            CheckIn(1, monday), CheckIn(1, monday), CheckIn(1, today.plusDays(1)),
            CheckIn(2, monday), CheckIn(2, today), CheckIn(99, today)
        ).toSet()
        val report = HabitLog(listOf(second, first), records).reportFor(today, today)
        assertEquals(2, report.done)
        assertEquals(5, report.planned)
        assertEquals("40%", report.percent)
        assertEquals(listOf(1, 2, 2, 0, 0, 0, 0), report.days.map { it.planned })
        assertEquals(listOf(1, 0, 1, 0, 0, 0, 0), report.days.map { it.done })
        assertEquals(DayState.MISSED, report.rows[0].states[1])
        assertEquals(DayState.PENDING, report.rows[0].states[2])
        assertEquals(DayState.FUTURE, report.rows[0].states[3])
        assertEquals(DayState.BEFORE, report.rows[1].states[0])
    }

    @Test fun historicalWeeksHaveTheirOwnPopulation() {
        val report = HabitLog(listOf(first, second), emptySet()).reportFor(monday.minusDays(2), today)
        assertEquals(listOf(first), report.rows.map { it.habit })
        assertEquals(2, report.planned)
        assertEquals("0%", report.percent)
        assertEquals("67%", completion(2, 3))
    }

    @Test fun csvPreservesUnicodeAndQuotesAndProtectsFormulaPrefixes() {
        val names = listOf("读书,\"摘要\"\n二十分钟", "  =1+2", "+7", "-3", "@SUM", "\t=1", "＝1")
        val habits = names.mapIndexed { i, name -> first.copy(id = i.toLong(), name = name) }
        val csv = HabitLog(habits, emptySet()).reportFor(today, today).toCsv()
        assertTrue(csv.startsWith("\uFEFF\"习惯\""))
        assertTrue(csv.contains("\"读书,\"\"摘要\"\"\n二十分钟\""))
        names.drop(1).forEach { assertTrue(csv.contains("\"'" + it + "\"")) }
        assertTrue(csv.contains("\"2027-01-03\""))
        assertTrue(csv.endsWith("\r\n"))
    }
}
