package com.namhs.cashnote.data.remote

import com.namhs.cashnote.data.remote.api.ExchangeRatesApi
import com.namhs.cashnote.data.remote.dto.ExchangeRateDto
import java.time.LocalDate
import javax.inject.Inject

/**
 * GitHub Pages의 환율 JSON을 받는다.
 *
 * 주말·공휴일이면 직전 영업일을 찾는 일은 JSON을 만드는 워크플로가 하므로(.github/scripts/fetch-exchange-rates.sh)
 * 여기서는 한 번만 받는다.
 */
class ExchangeRateRemoteDataSource @Inject constructor(private val api: ExchangeRatesApi) {
    /**
     * @return 환율이 고시된 날짜와 그날의 환율
     * @throws retrofit2.HttpException 404·5xx 등 HTTP 오류
     * @throws java.io.IOException 연결 끊김·타임아웃
     * @throws kotlinx.serialization.SerializationException JSON 형식이 맞지 않음
     * @throws java.time.format.DateTimeParseException date가 yyyy-MM-dd가 아님
     */
    suspend fun fetchLatest(): FetchedExchangeRates {
        val response = api.getExchangeRates()
        return FetchedExchangeRates(LocalDate.parse(response.date), response.rates)
    }
}

/** 실제로 환율 데이터가 있었던 날짜와 그날의 환율 */
data class FetchedExchangeRates(val date: LocalDate, val rates: List<ExchangeRateDto>)
