package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.InstallmentRound
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.ExportMonthlyCsvUseCase.Companion.escapeCsv
import com.namhs.cashnote.domain.usecase.ExportMonthlyCsvUseCase.Companion.neutralizeFormula
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportMonthlyCsvUseCaseTest {
    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val salary = Category(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784)

    private val bom = Char(0xFEFF).toString()
    private val header = "날짜,유형,카테고리,결제수단,금액(원),통화,외화 금액,적용 환율,메모,할부\r\n"

    private fun transaction(
        id: Long,
        date: LocalDate,
        amount: Long,
        category: Category,
        memo: String = "",
        foreign: ForeignAmount? = null,
        createdAt: Instant = Instant.parse("2026-11-01T00:00:00Z"),
        paymentMethod: PaymentMethod = PaymentMethod.OTHER,
        installment: InstallmentRound? = null
    ) = Transaction(
        id = id,
        amount = amount,
        type = category.type,
        categoryId = category.id,
        memo = memo,
        date = date,
        createdAt = createdAt,
        foreign = foreign,
        paymentMethod = paymentMethod,
        installment = installment
    )

    /** BOM을 뗀 CSV 줄들. 마지막 빈 줄은 뺀다 */
    private fun lines(content: String): List<String> =
        content.removePrefix(bom).split("\r\n").dropLast(1)

    private fun useCase(vararg transactions: Transaction) = ExportMonthlyCsvUseCase(
        FakeTransactionRepository(transactions.toList()),
        FakeCategoryRepository(listOf(food, salary))
    )

    @Test
    fun export_writesBomHeaderAndRowsInDateOrder() = runTest {
        val usd = ForeignAmount("USD", BigDecimal("12.50"), BigDecimal("1450.5000"))
        val csv = useCase(
            transaction(
                1,
                LocalDate.of(2026, 11, 5),
                3_000_000,
                salary,
                paymentMethod = PaymentMethod.BANK_TRANSFER
            ),
            transaction(
                2,
                LocalDate.of(2026, 11, 3),
                18_131,
                food,
                "점심",
                usd,
                paymentMethod = PaymentMethod.CARD
            ),
            // 다른 달 거래는 빠진다
            transaction(3, LocalDate.of(2026, 10, 31), 5_000, food)
        )(YearMonth.of(2026, 11))

        assertEquals("pocketjangbu-2026-11.csv", csv.fileName)
        assertEquals(2, csv.rowCount)
        assertEquals(
            bom + header +
                // 외화 지출: 결제수단 뒤로 금액·통화·외화 금액·환율·메모가 한 칸씩 밀린다
                "2026-11-03,지출,식비,카드,18131,USD,12.50,1450.5,점심,\r\n" +
                // 수입도 같은 결제수단 열에 입금 방법을 그대로 쓴다
                "2026-11-05,수입,급여,계좌이체,3000000,KRW,,,,\r\n",
            csv.content
        )
    }

    @Test
    fun export_header_hasPaymentMethodAfterCategory() = runTest {
        val csv = useCase()(YearMonth.of(2026, 11))

        assertEquals(
            listOf(
                "날짜",
                "유형",
                "카테고리",
                "결제수단",
                "금액(원)",
                "통화",
                "외화 금액",
                "적용 환율",
                "메모",
                "할부"
            ),
            lines(csv.content).first().split(",")
        )
    }

    @Test
    fun export_paymentMethods_useScreenNames() = runTest {
        val day = LocalDate.of(2026, 11, 3)
        val transactions = PaymentMethod.entries.mapIndexed { index, method ->
            transaction(
                id = index + 1L,
                date = day.plusDays(index.toLong()),
                amount = 1_000,
                category = food,
                paymentMethod = method
            )
        }
        val csv = useCase(*transactions.toTypedArray())(YearMonth.of(2026, 11))

        val paymentColumn = lines(csv.content).drop(1).map { it.split(",")[3] }
        val expected = mapOf(
            PaymentMethod.CARD to "카드",
            PaymentMethod.BANK_TRANSFER to "계좌이체",
            PaymentMethod.CASH to "현금",
            PaymentMethod.OTHER to "기타"
        )
        // 결제수단이 늘면 여기 기대값도 채워야 한다
        assertEquals(PaymentMethod.entries.toSet(), expected.keys)
        assertEquals(PaymentMethod.entries.map { expected.getValue(it) }, paymentColumn)
    }

    @Test
    fun export_sameDay_keepsInputOrder() = runTest {
        val day = LocalDate.of(2026, 11, 3)
        val csv = useCase(
            transaction(
                2,
                day,
                2_000,
                food,
                "저녁",
                createdAt = Instant.parse("2026-11-03T10:00:00Z")
            ),
            transaction(
                1,
                day,
                1_000,
                food,
                "아침",
                createdAt = Instant.parse("2026-11-03T01:00:00Z")
            )
        )(YearMonth.of(2026, 11))

        val lines = csv.content.removePrefix(bom).split("\r\n")
        assertTrue(lines[1].endsWith("아침,"))
        assertTrue(lines[2].endsWith("저녁,"))
    }

    @Test
    fun export_emptyMonth_hasOnlyHeader() = runTest {
        val csv = useCase()(YearMonth.of(2026, 11))

        assertEquals(0, csv.rowCount)
        assertEquals(bom + header, csv.content)
    }

    @Test
    fun export_memoWithSpecialCharacters_isQuoted() = runTest {
        val csv = useCase(
            transaction(1, LocalDate.of(2026, 11, 3), 10_000, food, "점심, \"맛집\"\n동료와")
        )(YearMonth.of(2026, 11))

        assertTrue(csv.content.endsWith(",\"점심, \"\"맛집\"\"\n동료와\",\r\n"))
    }

    @Test
    fun escapeCsv_plainText_isUnchanged() {
        assertEquals("점심", "점심".escapeCsv())
    }

    @Test
    fun neutralizeFormula_prefixesFormulaStarters() {
        assertEquals("'=SUM(A1)", "=SUM(A1)".neutralizeFormula())
        assertEquals("'+82", "+82".neutralizeFormula())
        assertEquals("'-환불", "-환불".neutralizeFormula())
        assertEquals("'@멘션", "@멘션".neutralizeFormula())
        assertEquals("점심", "점심".neutralizeFormula())
        assertEquals("", "".neutralizeFormula())
    }

    @Test
    fun export_formulaMemo_isNeutralized() = runTest {
        val csv = useCase(
            transaction(1, LocalDate.of(2026, 11, 3), 10_000, food, "=HYPERLINK(\"x\")")
        )(YearMonth.of(2026, 11))

        assertTrue(csv.content.endsWith(",\"'=HYPERLINK(\"\"x\"\")\",\r\n"))
    }

    @Test
    fun export_installmentRound_isWrittenInLastColumn() = runTest {
        val csv = useCase(
            transaction(
                1,
                LocalDate.of(2026, 11, 3),
                333_333,
                food,
                "노트북",
                paymentMethod = PaymentMethod.CARD,
                installment = InstallmentRound(installmentId = 1, round = 2, months = 3)
            )
        )(YearMonth.of(2026, 11))

        // "2/3"만 쓰면 엑셀이 날짜로 바꾸므로 "회"를 붙인다 (#307)
        assertEquals(
            "2026-11-03,지출,식비,카드,333333,KRW,,,노트북,2/3회",
            lines(csv.content).last()
        )
    }
}
