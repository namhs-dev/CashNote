package com.namhs.cashnote.data.remote

import com.namhs.cashnote.data.remote.api.ExchangeRatesApi
import com.namhs.cashnote.di.NetworkModule
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.SerializationException
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException

/** Pages 환율 JSON을 실제 HTTP(MockWebServer)와 앱과 같은 Json 설정으로 받아 본다 */
class ExchangeRateRemoteDataSourceHttpTest {
    private lateinit var server: MockWebServer
    private lateinit var dataSource: ExchangeRateRemoteDataSource

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val retrofit = NetworkModule.createRetrofit(
            baseUrl = server.url("/CashNote/").toString(),
            okHttpClient = NetworkModule.provideOkHttpClient(),
            json = NetworkModule.provideJson()
        )
        dataSource = ExchangeRateRemoteDataSource(retrofit.create(ExchangeRatesApi::class.java))
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueue(body: String, code: Int = 200) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    @Test
    fun publishedJson_isParsed() = runBlocking {
        // 실제 공개 파일과 같은 모양(2026-12-08). 앱이 쓰지 않는 필드도 그대로 둔다
        enqueue(
            """
            {
              "date": "2026-12-08",
              "generatedAt": "2026-12-08T11:17:22Z",
              "source": "한국수출입은행",
              "rates": [
                {"cur_unit": "AED", "ttb": "354.49", "tts": "361.66", "deal_bas_r": "358.08",
                 "bkpr": "358", "yy_efee_r": "0", "ten_dd_efee_r": "0", "kftc_bkpr": "358",
                 "kftc_deal_bas_r": "358.08", "cur_nm": "아랍에미리트 디르함"},
                {"cur_unit": "JPY(100)", "deal_bas_r": "935.12", "cur_nm": "일본 옌"},
                {"cur_unit": "USD", "deal_bas_r": "1,450.5", "cur_nm": "미국 달러"}
              ]
            }
            """.trimIndent()
        )

        val result = dataSource.fetchLatest()

        assertEquals(LocalDate.of(2026, 12, 8), result.date)
        assertEquals(listOf("AED", "JPY(100)", "USD"), result.rates.map { it.currencyUnit })
        assertEquals("1,450.5", result.rates[2].dealBaseRate)
        assertEquals("/CashNote/exchange-rates.json", server.takeRequest().url.encodedPath)
    }

    @Test
    fun unknownFields_areIgnored() = runBlocking {
        // 워크플로가 나중에 필드를 더해도 앱이 깨지지 않는다
        enqueue(
            """{"date": "2026-12-08", "version": 2, "rates": [{"cur_unit": "USD", "deal_bas_r": "1", "new_field": true}]}"""
        )

        assertEquals("USD", dataSource.fetchLatest().rates.single().currencyUnit)
    }

    @Test
    fun emptyRates_returnsEmptyList() = runBlocking {
        enqueue("""{"date": "2026-12-08", "rates": []}""")

        assertTrue(dataSource.fetchLatest().rates.isEmpty())
    }

    @Test
    fun notFound_throwsHttpException() = runBlocking {
        enqueue("Not Found", code = 404)

        val error = runCatching { dataSource.fetchLatest() }.exceptionOrNull()

        assertEquals(404, (error as HttpException).code())
    }

    @Test
    fun serverError_throwsHttpException() = runBlocking {
        enqueue("Service Unavailable", code = 503)

        val error = runCatching { dataSource.fetchLatest() }.exceptionOrNull()

        assertEquals(503, (error as HttpException).code())
    }

    @Test
    fun brokenJson_throwsSerializationException() = runBlocking {
        enqueue("<html>Page not found</html>")

        val error = runCatching { dataSource.fetchLatest() }.exceptionOrNull()

        assertTrue(error is SerializationException)
    }

    @Test
    fun missingDate_throwsSerializationException() = runBlocking {
        enqueue("""{"rates": []}""")

        val error = runCatching { dataSource.fetchLatest() }.exceptionOrNull()

        assertTrue(error is SerializationException)
    }

    @Test
    fun invalidDate_throwsDateTimeParseException() = runBlocking {
        enqueue("""{"date": "20261208", "rates": []}""")

        val error = runCatching { dataSource.fetchLatest() }.exceptionOrNull()

        assertTrue(error is DateTimeParseException)
    }
}
