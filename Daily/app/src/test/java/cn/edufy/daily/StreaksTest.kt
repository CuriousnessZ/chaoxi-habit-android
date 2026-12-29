package cn.edufy.daily

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreaksTest {
    @Test fun emptyHistory() {
        assertEquals(0, Streaks.longest(emptySet()))
        assertEquals(0, Streaks.current(emptySet(), 10))
    }

    @Test fun notYetCheckedToday() {
        assertEquals(2, Streaks.current(setOf(8, 9), 10))
        assertEquals(3, Streaks.current(setOf(8, 9, 10), 10))
    }

    @Test fun gapResetsCurrentButPreservesBest() {
        val history = setOf(2L, 4L, 3L, 6L)
        assertEquals(0, Streaks.current(history, 8))
        assertEquals(3, Streaks.longest(history))
    }

    @Test fun leapDayAndMonthTransition() {
        val feb = LocalDate.of(2024, 2, 28).toEpochDay()
        val march = LocalDate.of(2024, 3, 1).toEpochDay()
        val days = setOf(feb, feb + 1, march)
        assertEquals(3, Streaks.current(days, march))
        assertEquals(3, Streaks.longest(days))
    }
}
