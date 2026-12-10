package `in`.devh.mail.feature.inbox.design

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class DayGroupTest {
    @Test fun groups() {
        val today = LocalDate.of(2026, 12, 20)
        fun at(y: Int, m: Int, d: Int) = dayGroup(LocalDate.of(y, m, d), today)
        assertEquals("", at(2026, 12, 20))
        assertEquals("yesterday", at(2026, 12, 19))
        assertEquals("this week", at(2026, 12, 14))
        assertEquals("this month", at(2026, 12, 13))
        assertEquals("november", at(2026, 11, 30))
        assertEquals("december 2025", at(2025, 12, 20))
    }
}
