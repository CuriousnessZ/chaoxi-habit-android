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

    @Test fun emptyOrNullTextIsRejected() {
        assertEquals(false, ReadingRules.validLine("", "登高"))
        assertEquals(false, ReadingRules.validLine("白日依山尽", "  "))
        assertEquals(false, ReadingRules.validLine("null", "登高"))
    }
    @Test fun acceptValidPoemOnlyWithinDisplayLimit() {
        assertEquals(true, ReadingRules.validLine("白日依山尽，黄河入海流。", "登鹳雀楼"))
        assertEquals(false, ReadingRules.validLine("诗".repeat(241), "登高"))
    }
}
