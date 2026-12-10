package com.namhs.cashnote.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * GitHub Pages의 exchange-rates.json (#141). GitHub Actions가 하루 두 번 한국수출입은행에서 받아 올린다.
 *
 * generatedAt·source 등 앱에서 쓰지 않는 필드는 받지 않는다(Json ignoreUnknownKeys).
 */
@Serializable
data class ExchangeRatesResponseDto(
    /** 실제로 환율이 고시된 영업일(yyyy-MM-dd). 주말·공휴일에는 직전 영업일이다 */
    @SerialName("date")
    val date: String,
    @SerialName("rates")
    val rates: List<ExchangeRateDto> = emptyList()
)
