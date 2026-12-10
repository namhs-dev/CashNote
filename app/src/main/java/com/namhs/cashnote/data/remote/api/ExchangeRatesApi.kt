package com.namhs.cashnote.data.remote.api

import com.namhs.cashnote.data.remote.dto.ExchangeRatesResponseDto
import retrofit2.http.GET

/**
 * GitHub Pages에 올라간 환율 JSON (#141).
 *
 * 앱은 한국수출입은행 API를 직접 부르지 않아 인증키가 필요 없다.
 * 1.0은 예전처럼 API를 직접 부른다.
 */
interface ExchangeRatesApi {
    @GET("exchange-rates.json")
    suspend fun getExchangeRates(): ExchangeRatesResponseDto
}
