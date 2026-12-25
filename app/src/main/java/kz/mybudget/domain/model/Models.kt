package kz.mybudget.domain.model

/** Операция түрі: кіріс немесе шығыс (3-дәріс: enum class). */
enum class TransactionType {
    INCOME,
    EXPENSE
}

/** Операция санаттары. */
enum class Category(val type: TransactionType) {
    FOOD(TransactionType.EXPENSE),
    TRANSPORT(TransactionType.EXPENSE),
    HOUSING(TransactionType.EXPENSE),
    HEALTH(TransactionType.EXPENSE),
    EDUCATION(TransactionType.EXPENSE),
    ENTERTAINMENT(TransactionType.EXPENSE),
    SHOPPING(TransactionType.EXPENSE),
    OTHER_EXPENSE(TransactionType.EXPENSE),
    SALARY(TransactionType.INCOME),
    SCHOLARSHIP(TransactionType.INCOME),
    GIFT(TransactionType.INCOME),
    OTHER_INCOME(TransactionType.INCOME);

    companion object {
        fun forType(type: TransactionType): List<Category> = entries.filter { it.type == type }
    }
}

/** Қолдау көрсетілетін валюталар. */
object Currencies {
    const val DEFAULT = "KZT"
    val supported: List<String> = listOf("KZT", "USD", "EUR", "RUB", "CNY", "GBP", "TRY", "KGS", "UZS", "AED")
}

/** Домен моделі: операция (Room-ға тәуелді емес). */
data class Transaction(
    val id: Long = 0,
    val amount: Double,
    val currency: String,
    val type: TransactionType,
    val category: Category,
    val note: String = "",
    val dateMillis: Long
)

/** Домен моделі: 1 USD-ге шаққандағы валюта бағамы. */
data class CurrencyRate(
    val code: String,
    val perUsd: Double,
    val updatedAtMillis: Long
)

/** Желі және дерек қателерінің түрлері (10 және 13-дәріс). */
enum class AppError {
    NO_INTERNET,
    TIMEOUT,
    SERVER,
    EMPTY_RESPONSE,
    UNKNOWN
}

/** Бағамды жаңарту нәтижесі (3-дәріс: sealed class). */
sealed class RefreshResult {
    data class Success(val count: Int) : RefreshResult()
    data class Failure(val error: AppError) : RefreshResult()
}
