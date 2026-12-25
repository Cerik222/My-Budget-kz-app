package kz.mybudget.domain

import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.CurrencyRate
import kz.mybudget.domain.model.Transaction
import kz.mybudget.domain.model.TransactionType
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** USD арқылы валюта айырбастау (таза Kotlin). */
object CurrencyConverter {
    fun convert(amount: Double, from: String, to: String, rates: Map<String, Double>): Double? {
        if (from == to) return amount
        val fromRate = rates[from] ?: return null
        val toRate = rates[to] ?: return null
        if (fromRate <= 0.0) return null
        return amount / fromRate * toRate
    }

    fun ratesMap(rates: List<CurrencyRate>): Map<String, Double> =
        rates.associate { it.code to it.perUsd }
}

/** Аналитика кезеңі. */
enum class Period {
    THIS_MONTH,
    ALL_TIME
}

/** Бір санаттың шығыс үлесі. */
data class CategoryShare(
    val category: Category,
    val amount: Double,
    val percent: Float
)

/** Аналитика қорытындысы. */
data class AnalyticsSummary(
    val income: Double,
    val expense: Double,
    val balance: Double,
    val categories: List<CategoryShare>,
    val skippedCount: Int
)

/** 4-дәріс: groupingBy { ... }.fold(...) арқылы санат бойынша шығыс аналитикасы. */
object Analytics {
    fun calculate(
        transactions: List<Transaction>,
        rates: Map<String, Double>,
        mainCurrency: String,
        period: Period,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): AnalyticsSummary {
        val currentMonth = Instant.ofEpochMilli(nowMillis).atZone(zoneId).let {
            YearMonth.of(it.year, it.month)
        }

        val filtered = when (period) {
            Period.ALL_TIME -> transactions
            Period.THIS_MONTH -> transactions.filter { tx ->
                val dt = Instant.ofEpochMilli(tx.dateMillis).atZone(zoneId)
                YearMonth.of(dt.year, dt.month) == currentMonth
            }
        }

        var income = 0.0
        var expense = 0.0
        var skipped = 0
        val expenses = mutableListOf<Pair<Category, Double>>()

        filtered.forEach { tx ->
            val converted = CurrencyConverter.convert(tx.amount, tx.currency, mainCurrency, rates)
            if (converted == null) {
                skipped++
            } else if (tx.type == TransactionType.INCOME) {
                income += converted
            } else {
                expense += converted
                expenses.add(tx.category to converted)
            }
        }

        val byCategory = expenses
            .groupingBy { it.first }
            .fold(0.0) { acc, (_, amount) -> acc + amount }

        val shares = byCategory.entries
            .sortedByDescending { it.value }
            .map { (cat, sum) ->
                val pct = if (expense > 0.0) ((sum / expense) * 100.0).toFloat() else 0f
                CategoryShare(cat, sum, pct)
            }

        return AnalyticsSummary(income, expense, income - expense, shares, skipped)
    }
}
