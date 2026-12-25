package kz.mybudget.domain

import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.CurrencyRate
import kz.mybudget.domain.model.Transaction
import kz.mybudget.domain.model.TransactionType
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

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

/** Қарапайым қаржылық кеңестер (3-дәріс: sealed class). */
sealed class AnalyticsInsight {
    /** Ең көп шығыс кеткен санат және оның пайызы. */
    data class TopExpenseCategory(
        val category: Category,
        val percent: Int
    ) : AnalyticsInsight()

    /** Кірістен сақталған жинақ үлесі (%) — теріс болса, шығыс кірістен асты. */
    data class SavingsRate(
        val percent: Int
    ) : AnalyticsInsight()
}

/** Аналитика қорытындысы. */
data class AnalyticsSummary(
    val income: Double,
    val expense: Double,
    val balance: Double,
    val categories: List<CategoryShare>,
    val skippedCount: Int,
    val insights: List<AnalyticsInsight> = emptyList()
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

        val baseSummary = AnalyticsSummary(income, expense, income - expense, shares, skipped)
        return baseSummary.copy(insights = buildInsights(baseSummary))
    }

    /** Қорытынды бойынша қарапайым қаржылық кеңестерді құрастыру. */
    fun buildInsights(summary: AnalyticsSummary): List<AnalyticsInsight> {
        val result = mutableListOf<AnalyticsInsight>()

        // 1. Ең көп шығыс кеткен санат (тізім кему ретімен сұрыпталған)
        val topCategory = summary.categories.firstOrNull()
        if (topCategory != null && topCategory.amount > 0.0) {
            result.add(
                AnalyticsInsight.TopExpenseCategory(
                    category = topCategory.category,
                    percent = topCategory.percent.roundToInt()
                )
            )
        }

        // 2. Жинақ үлесі: (кіріс - шығыс) / кіріс * 100%
        if (summary.income > 0.0) {
            val savingsPercent = (((summary.income - summary.expense) / summary.income) * 100.0).roundToInt()
            result.add(AnalyticsInsight.SavingsRate(percent = savingsPercent))
        }

        return result
    }
}
