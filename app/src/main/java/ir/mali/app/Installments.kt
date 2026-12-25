package ir.mali.app

import android.content.Context
import java.time.LocalDate

data class MonthlyBalance(val total: Long, val paid: Long) {
    val remaining: Long get() = total - paid
}

object Installments {
    fun add(c: Context, title: String, bank: String, amount: Long, first: J, count: Int, alreadyPaid: Int = 0, interval: Int = 1) {
        Store.update(c) { list ->
            val series = maxOf(System.currentTimeMillis(), (list.maxOfOrNull { it.series } ?: 0L) + 1)
            require(interval in 1..12)
            list + schedule(series, title, bank, amount, first, count, alreadyPaid, System.currentTimeMillis()).mapIndexed { i, item ->
                val n = first.monthIndex + i * interval
                val y = n / 12
                val m = n % 12 + 1
                item.copy(due = Jalali.toDate(J(y, m, minOf(first.d, Jalali.length(y, m)))).toEpochDay())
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
            delete(list, target, future)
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
