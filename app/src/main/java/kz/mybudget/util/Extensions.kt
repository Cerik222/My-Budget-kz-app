package kz.mybudget.util

import kz.mybudget.domain.model.Currencies
import kz.mybudget.domain.model.TransactionType
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")
private val dateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")
private val moneySymbols = DecimalFormatSymbols(Locale.US).apply {
    groupingSeparator = ' '
    decimalSeparator = '.'
}

/** 2-дәріс: кеңейту функциялары (extension functions). */
fun String.toAmountOrNull(): Double? {
    val clean = replace(" ", "").replace("\u00A0", "").replace(',', '.').trim()
    val value = clean.toDoubleOrNull() ?: return null
    return if (value.isFinite()) value else null
}

fun String.currencySymbol(): String = when (trim().uppercase(Locale.US)) {
    "KZT" -> "₸"
    "USD" -> "$"
    "EUR" -> "€"
    "RUB" -> "₽"
    "GBP" -> "£"
    else -> trim().uppercase(Locale.US)
}

fun Double.formatMoney(currency: String): String {
    val isWhole = abs(this - this.toLong()) < 0.005
    val pattern = if (isWhole) "#,##0" else "#,##0.00"
    return "${DecimalFormat(pattern, moneySymbols).format(this)} ${currency.currencySymbol()}"
}

fun Double.formatSignedMoney(type: TransactionType, currency: String): String {
    val sign = if (type == TransactionType.INCOME) "+" else "-"
    return "$sign${abs(this).formatMoney(currency)}"
}

fun Long.toDateText(zoneId: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(this).atZone(zoneId).format(dateFormatter)

fun Long.toDateTimeText(zoneId: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(this).atZone(zoneId).format(dateTimeFormatter)

fun String.isValidCurrencyCode(): Boolean =
    trim().uppercase(Locale.US) in Currencies.supported

fun String.cleanNote(maxLength: Int = 120): String =
    trim().replace(Regex("\\s+"), " ").take(maxLength)
