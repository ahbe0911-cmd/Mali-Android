package ir.mali.app

import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

val ZONE: ZoneId = ZoneId.of("Asia/Tehran")
fun today(): LocalDate = LocalDate.now(ZONE)

data class J(val y: Int, val m: Int, val d: Int) {
    val monthIndex get() = y * 12 + m - 1
}
object Jalali {
    private val anchor = LocalDate.of(2024, 3, 20)
    private val leaps = setOf(1, 5, 9, 13, 17, 22, 26, 30)
    private fun yearDays(y: Int) = if (y % 33 in leaps) 366 else 365
    fun length(y: Int, m: Int) = when {
        m <= 6 -> 31
        m <= 11 -> 30
        yearDays(y) == 366 -> 30
        else -> 29
    }
    fun toDate(j: J): LocalDate {
        require(j.y in 1300..1470 && j.m in 1..12 && j.d in 1..length(j.y, j.m))
        var days = 0L
        for (y in 1403 until j.y) days += yearDays(y)
        for (y in j.y until 1403) days -= yearDays(y)
        for (m in 1 until j.m) days += length(j.y, m)
        return anchor.plusDays(days + j.d - 1)
    }
    fun from(date: LocalDate): J {
        var days = date.toEpochDay() - anchor.toEpochDay()
        var y = 1403
        while (days < 0) { y--; days += yearDays(y) }
        while (days >= yearDays(y)) { days -= yearDays(y); y++ }
        var m = 1
        while (days >= length(y, m)) { days -= length(y, m); m++ }
        return J(y, m, days.toInt() + 1)
    }
}
data class Item(
    val id: Long, val series: Long, val title: String, val bank: String,
    val amount: Long, val due: Long, val paidAt: Long? = null, val repeatDay: Int = 0
) {
    val date: J get() = Jalali.from(LocalDate.ofEpochDay(due))
}
fun schedule(series: Long, title: String, bank: String, amount: Long,
             first: J, count: Int, alreadyPaid: Int, now: Long): List<Item> {
    require(title.isNotBlank() && amount in 1..1_000_000_000_000L)
    require(count in 1..360 && alreadyPaid in 0..count)
    Jalali.toDate(first)
    return (0 until count).map { i ->
        val index = first.monthIndex + i
        val y = index / 12
        val m = index % 12 + 1
        val due = Jalali.toDate(J(y, m, minOf(first.d, Jalali.length(y, m))))
        Item(series * 1000 + i, series, title.trim(), bank.trim(), amount,
            due.toEpochDay(), if (i < alreadyPaid) now else null)
    }
}
private fun affected(it: Item, target: Item, future: Boolean) =
    it.id == target.id || (future && it.series == target.series && it.due > target.due && it.paidAt == null)
fun edit(items: List<Item>, target: Item, title: String, amount: Long, future: Boolean): List<Item> {
    require(title.isNotBlank() && amount in 1..1_000_000_000_000L)
    return items.map { if (affected(it, target, future)) it.copy(title = title.trim(), amount = amount) else it }
}
fun delete(items: List<Item>, target: Item, future: Boolean) = items.filterNot { affected(it, target, future) }
fun overdue(items: List<Item>, now: LocalDate) =
    items.filter { it.paidAt == null && it.due < now.toEpochDay() }
fun fa(s: String) = s.map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
fun money(n: Long) = fa(String.format(Locale.US, "%,d", n)).replace(",", "٬") + " تومان"
fun rial(n: Long) = fa(String.format(Locale.US, "%,d", Math.multiplyExact(n, 10L))).replace(",", "٬") + " ریال"
fun dateText(j: J) = fa("%d/%02d/%02d".format(Locale.US, j.y, j.m, j.d))
fun number(s: String): Long? = s.map {
    when (it) { in '۰'..'۹' -> '0' + (it - '۰'); in '٠'..'٩' -> '0' + (it - '٠'); else -> it }
}.joinToString("").replace(",", "").replace("٬", "").trim().toLongOrNull()
