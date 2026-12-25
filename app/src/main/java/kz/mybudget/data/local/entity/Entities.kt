package kz.mybudget.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kz.mybudget.domain.model.Category
import kz.mybudget.domain.model.TransactionType

/** Room кестесі: кірістер мен шығыстар (13-дәріс). */
@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val currency: String,
    val type: TransactionType,
    val category: Category,
    val note: String = "",
    val dateMillis: Long
)

/** Room кестесі: кэштелген валюта бағамдары (13-дәріс). */
@Entity(tableName = "rates")
data class RateEntity(
    @PrimaryKey
    val code: String,
    val perUsd: Double,
    val updatedAtMillis: Long
)
