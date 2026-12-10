package com.namhs.cashnote.data.backup

import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.model.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupFormatTest {
    private val food = CategoryEntity(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65, 1)
    private val travel = CategoryEntity(12, "여행 ✈️", TransactionType.EXPENSE, "etc", 0xFF4FC3F7, 0)
    private val salary = CategoryEntity(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784, 8)

    private val createdAt = Instant.parse("2026-12-11T03:15:30.123Z")

    private val transactions = listOf(
        // 외화 거래. 소수 자릿수(12.50)가 그대로 남아야 한다
        TransactionEntity(
            id = 1,
            amount = 18_131,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            memo = "커피 \"아아\"\n두 잔 🙂 \\ 끝",
            date = LocalDate.of(2026, 12, 11),
            createdAt = Instant.parse("2026-12-11T03:00:00.456Z"),
            currencyCode = "USD",
            foreignAmount = BigDecimal("12.50"),
            appliedRate = BigDecimal("1450.5"),
            paymentMethod = PaymentMethod.CARD
        ),
        // 빈 메모
        TransactionEntity(
            id = 2,
            amount = 32_000,
            type = TransactionType.EXPENSE,
            categoryId = travel.id,
            memo = "",
            date = LocalDate.of(2026, 12, 10),
            createdAt = Instant.parse("2026-12-10T12:00:00Z"),
            paymentMethod = PaymentMethod.CASH
        ),
        TransactionEntity(
            id = 3,
            amount = 3_000_000,
            type = TransactionType.INCOME,
            categoryId = salary.id,
            memo = "12월 급여",
            date = LocalDate.of(2026, 12, 1),
            createdAt = Instant.parse("2026-12-01T00:00:00Z"),
            paymentMethod = PaymentMethod.BANK_TRANSFER
        ),
        TransactionEntity(
            id = 7,
            amount = 5_000,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            memo = "'따옴표' 와 , 쉼표",
            date = LocalDate.of(2026, 11, 30),
            createdAt = Instant.parse("2026-11-30T09:30:00Z"),
            paymentMethod = PaymentMethod.OTHER
        )
    )

    private val content = BackupContent(
        categories = listOf(food, travel, salary),
        transactions = transactions,
        budgets = listOf(
            BudgetEntity(YearMonth.of(2026, 11), 500_000),
            BudgetEntity(YearMonth.of(2026, 12), 0)
        ),
        settings = BackupSettings(
            defaultCurrency = "USD",
            themeMode = ThemeMode.DARK,
            notification = NotificationSettings(
                reminderEnabled = true,
                reminderTime = LocalTime.of(22, 30),
                budgetAlertEnabled = true
            )
        )
    )

    private fun encode(content: BackupContent = this.content) = BackupFormat.encode(
        content = content,
        appVersionName = "1.2.0",
        appVersionCode = 4,
        databaseVersion = 6,
        createdAt = createdAt
    )

    // 왕복

    @Test
    fun roundTrip_keepsAllData() {
        val decoded = BackupFormat.decode(encode())

        assertEquals(BackupDecodeResult.Success(content, createdAt), decoded)
    }

    @Test
    fun roundTrip_emptyData() {
        val empty = BackupContent(emptyList(), emptyList(), emptyList(), BackupSettings())

        val decoded = BackupFormat.decode(encode(empty))

        assertEquals(BackupDecodeResult.Success(empty, createdAt), decoded)
    }

    @Test
    fun badCreatedAt_isNullButStillRestorable() {
        // 만든 시각은 참고용이라 형식이 틀려도 내용은 읽는다
        val text = encode().replace("2026-12-11T03:15:30.123Z", "어제")

        assertEquals(BackupDecodeResult.Success(content, null), BackupFormat.decode(text))
    }

    @Test
    fun encode_writesHeaderAndReadableValues() {
        val text = encode()

        assertTrue(text.contains("\"app\":\"pocketjangbu\""))
        assertTrue(text.contains("\"formatVersion\":1"))
        assertTrue(text.contains("\"appVersionName\":\"1.2.0\""))
        assertTrue(text.contains("\"databaseVersion\":6"))
        assertTrue(text.contains("\"createdAt\":\"2026-12-11T03:15:30.123Z\""))
        assertTrue(text.contains("\"date\":\"2026-12-11\""))
        assertTrue(text.contains("\"startMonth\":\"2026-11\""))
        assertTrue(text.contains("\"amount\":\"12.50\""))
        assertTrue(text.contains("\"reminderTime\":\"22:30\""))
        // 빈 메모도 빠지지 않는다
        assertTrue(text.contains("\"memo\":\"\""))
    }

    // 이 앱의 백업 파일이 아님

    @Test
    fun brokenJson_isNotBackupFile() {
        val text = encode()

        assertEquals(BackupDecodeResult.NotBackupFile, BackupFormat.decode(text.dropLast(10)))
        assertEquals(BackupDecodeResult.NotBackupFile, BackupFormat.decode(""))
        assertEquals(BackupDecodeResult.NotBackupFile, BackupFormat.decode("날짜,유형\n"))
    }

    @Test
    fun otherJson_isNotBackupFile() {
        listOf(
            "{}",
            "[]",
            """{"app":"otherapp","formatVersion":1}""",
            """{"app":1,"formatVersion":1}""",
            """{"app":"pocketjangbu"}""",
            """{"app":"pocketjangbu","formatVersion":0}"""
        ).forEach { text ->
            assertEquals(text, BackupDecodeResult.NotBackupFile, BackupFormat.decode(text))
        }
    }

    @Test
    fun newerFormatVersion_isNewerFormat() {
        val text = encode().replace("\"formatVersion\":1", "\"formatVersion\":2")

        assertEquals(BackupDecodeResult.NewerFormat(2), BackupFormat.decode(text))
    }

    // 내용 오류

    @Test
    fun missingCategory_isInvalid() {
        val broken = content.copy(categories = listOf(food, salary))

        assertInvalid(BackupFormat.decode(encode(broken)))
    }

    @Test
    fun typeMismatch_isInvalid() {
        // 수입 카테고리(급여)를 쓰는 지출 거래
        val broken = content.copy(
            transactions = transactions + transactions[0].copy(id = 99, categoryId = salary.id)
        )

        assertInvalid(BackupFormat.decode(encode(broken)))
    }

    @Test
    fun duplicateIds_areInvalid() {
        val duplicateCategory = content.copy(categories = content.categories + food)
        val duplicateTransaction = content.copy(transactions = transactions + transactions[1])
        val duplicateBudget = content.copy(budgets = content.budgets + content.budgets[0])

        assertInvalid(BackupFormat.decode(encode(duplicateCategory)))
        assertInvalid(BackupFormat.decode(encode(duplicateTransaction)))
        assertInvalid(BackupFormat.decode(encode(duplicateBudget)))
    }

    @Test
    fun badValues_areInvalid() {
        val text = encode()

        assertInvalid(BackupFormat.decode(text.replace("2026-12-11\"", "2026-13-11\"")))
        assertInvalid(BackupFormat.decode(text.replace("\"2026-11\"", "\"2026/11\"")))
        assertInvalid(BackupFormat.decode(text.replace("\"12.50\"", "\"12,50\"")))
        assertInvalid(BackupFormat.decode(text.replace("\"INCOME\"", "\"REFUND\"")))
        assertInvalid(BackupFormat.decode(text.replace("\"22:30\"", "\"밤 10시\"")))
        // 필수 필드(거래 금액)가 빠짐
        assertInvalid(BackupFormat.decode(text.replace("\"amount\":32000,", "")))
    }

    // 앞뒤 버전 호환

    @Test
    fun unknownFields_areIgnored() {
        val text = encode()
            .replace("\"formatVersion\":1,", "\"formatVersion\":1,\"deviceModel\":\"SM-S911N\",")
            .replace("\"memo\":\"\",", "\"memo\":\"\",\"tags\":[\"여행\"],")

        assertEquals(BackupDecodeResult.Success(content, createdAt), BackupFormat.decode(text))
    }

    @Test
    fun missingOptionalFields_useDefaults() {
        // 선택 필드(메모, 결제수단, 설정, 예산)를 뺀 최소 파일
        val text = """
            {
              "app": "pocketjangbu",
              "formatVersion": 1,
              "categories": [
                {"id": 1, "name": "식비", "type": "EXPENSE", "icon": "food", "color": 4294937189}
              ],
              "transactions": [
                {"id": 5, "amount": 1000, "type": "EXPENSE", "categoryId": 1,
                 "date": "2026-12-11", "createdAt": "2026-12-11T03:00:00Z"}
              ]
            }
        """.trimIndent()

        val result = BackupFormat.decode(text) as BackupDecodeResult.Success
        val transaction = result.content.transactions.single()
        assertEquals("", transaction.memo)
        assertEquals(PaymentMethod.OTHER, transaction.paymentMethod)
        assertEquals(null, transaction.currencyCode)
        assertEquals(0, result.content.categories.single().sortOrder)
        assertEquals(emptyList<BudgetEntity>(), result.content.budgets)
        assertEquals(BackupSettings(), result.content.settings)
        assertEquals(null, result.createdAt)
    }

    @Test
    fun unknownEnumNames_fallBackToDefaults() {
        // 나중 버전에서 추가된 결제수단·테마는 기본값으로 읽는다
        val text = encode()
            .replace("\"BANK_TRANSFER\"", "\"MOBILE_PAY\"")
            .replace("\"DARK\"", "\"SEPIA\"")

        val result = BackupFormat.decode(text) as BackupDecodeResult.Success
        val transfer = result.content.transactions.first { it.id == 3L }
        assertEquals(PaymentMethod.OTHER, transfer.paymentMethod)
        assertEquals(ThemeMode.SYSTEM, result.content.settings.themeMode)
    }

    private fun assertInvalid(result: BackupDecodeResult) {
        assertTrue(result.toString(), result is BackupDecodeResult.InvalidData)
    }
}
