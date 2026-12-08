package com.namhs.cashnote.data.remote.dto

import java.math.BigDecimal
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExchangeRateDtoTest {
    // NetworkModule의 Json 설정과 같게 둔다
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun parsesPagesItem() {
        // Pages exchange-rates.json의 항목(2026-12-08). API 응답 항목에서 result만 빠졌다
        val body = """
            {"cur_unit":"BHD","ttb":"3,497.94","tts":"3,568.61",
            "deal_bas_r":"3,533.28","bkpr":"3,533","yy_efee_r":"0","ten_dd_efee_r":"0",
            "kftc_bkpr":"3,533","kftc_deal_bas_r":"3,533.28","cur_nm":"바레인 디나르"}
        """.trimIndent()

        val dto = json.decodeFromString<ExchangeRateDto>(body)

        assertEquals("BHD", dto.currencyUnit)
        assertEquals("바레인 디나르", dto.currencyName)
        assertEquals(BigDecimal("3533.28"), dto.dealBaseRate?.toRateOrNull())
        assertEquals(BigDecimal("3497.94"), dto.telegraphicTransferBuying?.toRateOrNull())
        assertEquals(BigDecimal("3568.61"), dto.telegraphicTransferSelling?.toRateOrNull())
    }

    @Test
    fun itemWithMissingFields_parsesAsNull() {
        val dto = json.decodeFromString<ExchangeRateDto>("""{"cur_unit":"USD"}""")

        assertEquals("USD", dto.currencyUnit)
        assertNull(dto.currencyName)
        assertNull(dto.dealBaseRate)
    }

    @Test
    fun responseWithoutRates_parsesAsEmptyList() {
        val response = json.decodeFromString<ExchangeRatesResponseDto>("""{"date":"2026-12-08"}""")

        assertEquals("2026-12-08", response.date)
        assertTrue(response.rates.isEmpty())
    }
}
