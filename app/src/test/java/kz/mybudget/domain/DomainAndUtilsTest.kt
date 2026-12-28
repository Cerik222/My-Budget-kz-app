package kz.mybudget.domain

import kz.mybudget.data.local.Converters
import kz.mybudget.data.mapper.toDomain
import kz.mybudget.data.mapper.toEntities
import kz.mybudget.data.mapper.toEntity
import kz.mybudget.data.remote.dto.RatesResponseDto
import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.Transaction
import kz.mybudget.domain.model.TransactionType
import kz.mybudget.util.cleanNote
import kz.mybudget.util.formatMoney
import kz.mybudget.util.formatSignedMoney
import kz.mybudget.util.isValidCurrencyCode
import kz.mybudget.util.toAmountOrNull
import kz.mybudget.util.toDateText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class DomainAndUtilsTest {

    private val zone = ZoneOffset.UTC
    private val rates = mapOf("USD" to 1.0, "KZT" to 500.0, "EUR" to 0.92)

    @Test
    fun currencyConverter_convertsViaUsdAndHandlesMissing() {
        assertEquals(50000.0, CurrencyConverter.convert(100.0, "USD", "KZT", rates)!!, 0.001)
        assertEquals(100.0, CurrencyConverter.convert(50000.0, "KZT", "USD", rates)!!, 0.001)
        assertEquals(100.0, CurrencyConverter.convert(100.0, "KZT", "KZT", emptyMap())!!, 0.001)
        assertNull(CurrencyConverter.convert(10.0, "XYZ", "KZT", rates))
    }

    @Test
    fun analytics_groupsByCategoryAndFiltersPeriod() {
        val dec = LocalDate.of(2026, 12, 20).atStartOfDay(zone).toInstant().toEpochMilli()
        val nov = LocalDate.of(2026, 11, 15).atStartOfDay(zone).toInstant().toEpochMilli()
        val txs = listOf(
            Transaction(1, 100.0, "USD", TransactionType.INCOME, Category.SALARY, dateMillis = dec),
            Transaction(2, 15000.0, "KZT", TransactionType.EXPENSE, Category.FOOD, dateMillis = dec),
            Transaction(3, 5000.0, "KZT", TransactionType.EXPENSE, Category.FOOD, dateMillis = dec),
            Transaction(4, 10000.0, "KZT", TransactionType.EXPENSE, Category.TRANSPORT, dateMillis = dec),
            Transaction(5, 25000.0, "KZT", TransactionType.EXPENSE, Category.HOUSING, dateMillis = nov)
        )

        val month = Analytics.calculate(txs, rates, "KZT", Period.THIS_MONTH, dec, zone)
        assertEquals(50000.0, month.income, 0.001)
        assertEquals(30000.0, month.expense, 0.001)
        assertEquals(20000.0, month.balance, 0.001)
        assertEquals(Category.FOOD, month.categories.first().category)
        assertEquals(66.67f, month.categories.first().percent, 0.1f)

        val all = Analytics.calculate(txs, rates, "KZT", Period.ALL_TIME, dec, zone)
        assertEquals(55000.0, all.expense, 0.001)
    }

    @Test
    fun analytics_buildsTopCategoryAndPositiveSavingsInsights() {
        val dec = LocalDate.of(2026, 12, 20).atStartOfDay(zone).toInstant().toEpochMilli()
        val txs = listOf(
            Transaction(1, 50000.0, "KZT", TransactionType.INCOME, Category.SALARY, dateMillis = dec),
            Transaction(2, 20000.0, "KZT", TransactionType.EXPENSE, Category.FOOD, dateMillis = dec),
            Transaction(3, 10000.0, "KZT", TransactionType.EXPENSE, Category.TRANSPORT, dateMillis = dec)
        )

        val summary = Analytics.calculate(txs, rates, "KZT", Period.THIS_MONTH, dec, zone)
        assertEquals(2, summary.insights.size)
        assertEquals(AnalyticsInsight.TopExpenseCategory(Category.FOOD, 67), summary.insights[0])
        assertEquals(AnalyticsInsight.SavingsRate(40), summary.insights[1])
    }

    @Test
    fun analytics_buildsNegativeSavingsInsightWhenExpenseExceedsIncome() {
        val dec = LocalDate.of(2026, 12, 20).atStartOfDay(zone).toInstant().toEpochMilli()
        val txs = listOf(
            Transaction(1, 20000.0, "KZT", TransactionType.INCOME, Category.SALARY, dateMillis = dec),
            Transaction(2, 30000.0, "KZT", TransactionType.EXPENSE, Category.HOUSING, dateMillis = dec)
        )

        val summary = Analytics.calculate(txs, rates, "KZT", Period.THIS_MONTH, dec, zone)
        val savings = summary.insights.filterIsInstance<AnalyticsInsight.SavingsRate>().single()
        assertEquals(-50, savings.percent)
    }

    @Test
    fun analytics_buildInsights_skipsSavingsWhenNoIncome() {
        val emptySummary = AnalyticsSummary(0.0, 0.0, 0.0, emptyList(), 0)
        assertTrue(Analytics.buildInsights(emptySummary).isEmpty())

        val expenseOnly = AnalyticsSummary(
            income = 0.0,
            expense = 15000.0,
            balance = -15000.0,
            categories = listOf(CategoryShare(Category.FOOD, 15000.0, 100f)),
            skippedCount = 0
        )
        assertEquals(
            listOf(AnalyticsInsight.TopExpenseCategory(Category.FOOD, 100)),
            Analytics.buildInsights(expenseOnly)
        )
    }

    @Test
    fun mappersAndConverters_roundTripCleanly() {
        val conv = Converters()
        Category.entries.forEach { assertEquals(it, conv.toCategory(conv.fromCategory(it))) }
        TransactionType.entries.forEach { assertEquals(it, conv.toType(conv.fromType(it))) }

        val tx = Transaction(5, 3500.0, "KZT", TransactionType.EXPENSE, Category.FOOD, "Шай", 1000L)
        assertEquals(tx, tx.toEntity().toDomain())

        val dto = RatesResponseDto("success", "USD", 1700000000L, mapOf("KZT" to 500.0, "BAD" to -1.0))
        val entities = dto.toEntities()
        assertEquals(1, entities.size)
        assertEquals("KZT", entities.first().code)
    }

    @Test
    fun extensions_parseAndFormatProperly() {
        assertEquals(1000.5, "1 000,50".toAmountOrNull()!!, 0.0001)
        assertNull("abc".toAmountOrNull())
        assertNull("5d".toAmountOrNull())
        assertNull("1e5".toAmountOrNull())
        assertEquals(0.5, ".5".toAmountOrNull()!!, 0.0001)
        assertEquals("0 ₸", (-0.001).formatMoney("KZT"))
        assertEquals("15 000 ₸", 15000.0.formatMoney("KZT"))
        assertEquals("-3 200 ₸", 3200.0.formatSignedMoney(TransactionType.EXPENSE, "KZT"))
        assertEquals("25.12.2026", 1798156800000L.toDateText(ZoneOffset.UTC))
        assertTrue("KZT".isValidCurrencyCode())
        assertFalse("XXX".isValidCurrencyCode())
        assertEquals("Түскі ас", "  Түскі   ас ".cleanNote())
    }
}
