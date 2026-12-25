package kz.mybudget.data.remote.dto

import com.google.gson.annotations.SerializedName

/** open.er-api.com API жауабының DTO моделі (13-дәріс). */
data class RatesResponseDto(
    @SerializedName("result")
    val result: String? = null,
    @SerializedName("base_code")
    val baseCode: String? = null,
    @SerializedName("time_last_update_unix")
    val timeLastUpdateUnix: Long? = null,
    @SerializedName("rates")
    val rates: Map<String, Double>? = null
)
