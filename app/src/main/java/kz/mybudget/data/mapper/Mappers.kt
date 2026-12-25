package kz.mybudget.data.mapper

import kz.mybudget.data.local.entity.RateEntity
import kz.mybudget.data.local.entity.TransactionEntity
import kz.mybudget.data.remote.dto.RatesResponseDto
import kz.mybudget.domain.model.CurrencyRate
import kz.mybudget.domain.model.Transaction

/** 3 және 13-дәріс: Dto / Entity / Domain модельдерін бөлек ұстап, маппермен түрлендіру. */
fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    amount = amount,
    currency = currency,
    type = type,
    category = category,
    note = note,
    dateMillis = dateMillis
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    amount = amount,
    currency = currency,
    type = type,
    category = category,
    note = note,
    dateMillis = dateMillis
)

fun RateEntity.toDomain(): CurrencyRate = CurrencyRate(
    code = code,
    perUsd = perUsd,
    updatedAtMillis = updatedAtMillis
)

fun RatesResponseDto.toEntities(fallbackNowMillis: Long = System.currentTimeMillis()): List<RateEntity> {
    val map = rates ?: return emptyList()
    val updatedAt = timeLastUpdateUnix?.takeIf { it > 0L }?.times(1000L) ?: fallbackNowMillis
    return map.entries
        .filter { (code, value) -> code.isNotBlank() && value.isFinite() && value > 0.0 }
        .map { (code, value) -> RateEntity(code = code.uppercase(), perUsd = value, updatedAtMillis = updatedAt) }
}
