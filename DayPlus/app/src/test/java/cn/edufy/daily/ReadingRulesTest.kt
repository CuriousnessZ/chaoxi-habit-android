package cn.edufy.daily

import org.junit.Test
import org.junit.Assert.assertEquals

class ReadingRulesTest {
    @Test fun noCatalog() = assertEquals(-1, ReadingRules.index(9, 0, 0))
    @Test fun aDayChoosesOnePoem() = assertEquals(2, ReadingRules.index(12, 0, 5))
    @Test fun wrapOnNextDay() = assertEquals(0, ReadingRules.index(15, 0, 5))
    @Test fun browseThenReturnToToday() {
        assertEquals(0, ReadingRules.index(14, 1, 5))
        assertEquals(4, ReadingRules.index(14, 0, 5))
    }
}
