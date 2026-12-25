package ir.mali.app

import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class FinanceTest {
    @Test fun knownDates() {
        assertEquals(LocalDate.of(2021, 3, 21), Jalali.toDate(J(1400, 1, 1)))
        assertEquals(LocalDate.of(2025, 3, 21), Jalali.toDate(J(1404, 1, 1)))
        assertEquals(LocalDate.of(2026, 3, 21), Jalali.toDate(J(1405, 1, 1)))
        assertEquals(J(1405, 10, 4), Jalali.from(LocalDate.of(2026, 12, 25)))
    }
    @Test fun roundTrip() {
        var d = LocalDate.of(2015, 1, 1)
        while (d.year < 2045) { assertEquals(d, Jalali.toDate(Jalali.from(d))); d = d.plusDays(1) }
    }
    @Test fun monthEndKeepsOriginalDay() {
        val days = schedule(1, "وام", "", 100, J(1404, 6, 31), 8, 0, 0).map { it.date.d }
        assertEquals(listOf(31, 30, 30, 30, 30, 30, 29, 31), days)
    }
    @Test fun editAndDeleteKeepPaidHistory() {
        val list = schedule(1, "وام", "", 100, J(1405, 1, 1), 4, 1, 5)
        val edited = edit(list, list[1], "وام", 200, true)
        assertEquals(listOf(100L, 200L, 200L, 200L), edited.map { it.amount })
        assertEquals(1, delete(list, list[1], true).size)
        assertEquals(4, delete(list, list[0], false).size + 1)
    }
    @Test fun currencyAndOverdue() {
        assertEquals("۱٬۰۰۰ تومان", money(1000))
        assertEquals("۱۰٬۰۰۰ ریال", rial(1000))
        assertEquals(1234L, number("۱٬۲۳۴"))
        val list = schedule(1, "وام", "", 100, J(1405, 1, 1), 3, 1, 5)
        assertEquals(1, overdue(list, Jalali.toDate(J(1405, 3, 1))).size)
    }
}
