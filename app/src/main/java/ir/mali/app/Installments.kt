package ir.mali.app

import android.content.Context
import java.time.LocalDate

data class MonthlyBalance(val total: Long, val paid: Long) {
    val remaining: Long get() = total - paid
}

object Installments {
    fun add(c: Context, title: String, bank: String, amount: Long, first: J, count: Int, alreadyPaid: Int = 0, interval: Int = 1, unlimited: Boolean = false) {
        Store.update(c) { list ->
            val series = maxOf(System.currentTimeMillis(), (list.maxOfOrNull { it.series } ?: 0L) + 1)
            require(interval in 1..12 && (!unlimited || interval == 1))
            list + schedule(series, title, bank, amount, first, if (unlimited) 12 else count, alreadyPaid, System.currentTimeMillis()).mapIndexed { i, item ->
                val n = first.monthIndex + i * interval
                val y = n / 12
                val m = n % 12 + 1
                item.copy(repeatDay = if (unlimited && i == 11) first.d else 0, due = Jalali.toDate(J(y, m, minOf(first.d, Jalali.length(y, m)))).toEpochDay())
            }
        }
    }

    fun setPaid(c: Context, id: Long, paid: Boolean) {
        Store.update(c) { list ->
            list.map { if (it.id == id) it.copy(paidAt = if (paid) it.paidAt ?: System.currentTimeMillis() else null) else it }
        }
    }

    fun change(c: Context, id: Long, title: String, amount: Long, future: Boolean = false) {
        Store.update(c) { list ->
            val target = list.firstOrNull { it.id == id } ?: error("Installment not found")
            edit(list, target, title, amount, future)
        }
    }

    fun remove(c: Context, id: Long, future: Boolean = false) {
        Store.update(c) { list ->
            val target = list.firstOrNull { it.id == id } ?: error("Installment not found")
            if (future) delete(list.map { if (it.series == target.series) it.copy(repeatDay = 0) else it }, target, true) else if (target.repeatDay > 0) {
                val next = nextRecurring(target)
                delete(list, target, false) + listOfNotNull(next)
            } else delete(list, target, false)
        }
    }

    private fun nextRecurring(item: Item): Item? {
        val n = item.date.monthIndex + 1
        val y = n / 12
        val m = n % 12 + 1
        if (y > 1470) return null
        return item.copy(id = item.id + 1, due = Jalali.toDate(J(y,m,minOf(item.repeatDay,Jalali.length(y,m)))).toEpochDay(), paidAt = null)
    }
    fun extendRecurring(c: Context) {
        val horizon = Jalali.from(today()).monthIndex + 11
        if (Store.items.value.none { it.repeatDay > 0 && it.date.monthIndex < horizon && it.date.y < 1470 }) return
        Store.update(c) { list ->
            val result = list.toMutableList()
            list.filter { it.repeatDay > 0 }.forEach { marker ->
                var last = marker
                while (last.date.monthIndex < horizon) {
                    val next = nextRecurring(last) ?: break
                    if (result.any { it.id == next.id }) break
                    result[result.indexOf(last)] = last.copy(repeatDay = 0)
                    result.add(next)
                    last = next
                }
            }
            result
        }
    }
    fun monthly(list: List<Item>, month: J): List<Item> =
        list.filter { it.date.monthIndex == month.monthIndex }.sortedBy { it.due }

    fun balance(list: List<Item>, month: J): MonthlyBalance {
        val records = monthly(list, month)
        return MonthlyBalance(records.sumOf { it.amount }, records.filter { it.paidAt != null }.sumOf { it.amount })
    }

    fun currentBalance(list: List<Item>) = balance(list, Jalali.from(today()))

    fun outstanding(list: List<Item>): Long = list.filter { it.paidAt == null }.sumOf { it.amount }

    fun late(list: List<Item>, date: LocalDate = today()) = overdue(list, date)
}
