package com.namhs.cashnote.data.backup

import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.InstallmentEntity
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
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
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    private val recurringTransactions = listOf(
        // 기록한 적이 있는 켜진 반복 거래
        RecurringTransactionEntity(
            id = 1,
            name = "관리비 \"12월\"",
            amount = 150_000,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            dayOfMonth = 15,
            startDate = LocalDate.of(2026, 3, 2),
            enabled = true,
            lastRecordedDate = LocalDate.of(2026, 11, 15)
        ),
        // 아직 기록하지 않은 꺼진 반복 거래
        RecurringTransactionEntity(
            id = 4,
            name = "용돈",
            amount = 200_000,
            type = TransactionType.INCOME,
            categoryId = salary.id,
            paymentMethod = PaymentMethod.CASH,
            dayOfMonth = 31,
            startDate = LocalDate.of(2026, 12, 5),
            enabled = false,
            lastRecordedDate = null
        ),
        // 예상 금액을 비워 둔(0) 금액 변동 반복 거래
        RecurringTransactionEntity(
            id = 9,
            name = "가스비",
            amount = 0,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            dayOfMonth = 20,
            startDate = LocalDate.of(2026, 6, 1),
            enabled = true,
            lastRecordedDate = LocalDate.of(2026, 11, 20),
            amountVaries = true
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
                budgetAlertEnabled = true,
                statusBarEnabled = true
            )
        ),
        recurringTransactions = recurringTransactions,
        // 가스비(9)의 10·11월 결제가 입력 대기 중. 파일에는 행 id를 쓰지 않으므로 읽으면 id가 0이다
        recurringPendingPayments = listOf(
            RecurringPendingPaymentEntity(recurringId = 9, dueDate = LocalDate.of(2026, 10, 20)),
            RecurringPendingPaymentEntity(recurringId = 9, dueDate = LocalDate.of(2026, 11, 20))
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

    // 반복 거래 검증: 거래와 같은 규칙

    @Test
    fun recurring_missingCategory_isInvalid() {
        val broken = content.copy(
            recurringTransactions = listOf(recurringTransactions[0].copy(categoryId = 99))
        )

        assertInvalid(BackupFormat.decode(encode(broken)))
    }

    @Test
    fun recurring_typeMismatch_isInvalid() {
        // 수입 카테고리(급여)를 쓰는 지출 반복 거래
        val broken = content.copy(
            recurringTransactions = listOf(recurringTransactions[0].copy(categoryId = salary.id))
        )

        assertInvalid(BackupFormat.decode(encode(broken)))
    }

    @Test
    fun recurring_duplicateIds_areInvalid() {
        val broken = content.copy(
            recurringTransactions = recurringTransactions + recurringTransactions[1]
        )

        assertInvalid(BackupFormat.decode(encode(broken)))
    }

    @Test
    fun recurring_dayOfMonthOutOfRange_isInvalid() {
        listOf(0, 32).forEach { day ->
            val broken = content.copy(
                recurringTransactions = listOf(recurringTransactions[0].copy(dayOfMonth = day))
            )

            assertInvalid(BackupFormat.decode(encode(broken)))
        }
    }

    // 입력 대기 검증 (#187)

    @Test
    fun pending_unknownRecurring_isInvalid() {
        // 백업에 없는 반복 거래를 가리키면 복원 뒤 엉뚱한 반복 거래에 붙거나 외래 키로 실패하므로 막는다
        val broken = content.copy(
            recurringPendingPayments = listOf(
                RecurringPendingPaymentEntity(
                    recurringId = 99,
                    dueDate = LocalDate.of(2026, 11, 20)
                )
            )
        )

        assertInvalid(BackupFormat.decode(encode(broken)))
    }

    @Test
    fun pending_duplicate_isInvalid() {
        val broken = content.copy(
            recurringPendingPayments = content.recurringPendingPayments +
                content.recurringPendingPayments[0]
        )

        assertInvalid(BackupFormat.decode(encode(broken)))
    }

    @Test
    fun pending_badDate_isInvalid() {
        val text = encode().replace("\"dueDate\":\"2026-10-20\"", "\"dueDate\":\"10월 20일\"")

        assertInvalid(BackupFormat.decode(text))
    }

    @Test
    fun pending_isWrittenWithoutRowId() {
        val text = encode()

        assertTrue(text.contains("{\"recurringId\":9,\"dueDate\":\"2026-10-20\"}"))
    }

    @Test
    fun recurring_badDate_isInvalid() {
        val text = encode()

        assertInvalid(BackupFormat.decode(text.replace("\"2026-03-02\"", "\"2026-02-30\"")))
        assertInvalid(BackupFormat.decode(text.replace("\"2026-11-15\"", "\"11월 15일\"")))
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
        // 반복 거래(#104)를 넣기 전에 만든 백업도 읽힌다
        assertEquals(emptyList<RecurringTransactionEntity>(), result.content.recurringTransactions)
        // 할부(#307)를 넣기 전(1.7 이하)에 만든 백업도 읽힌다
        assertEquals(emptyList<InstallmentEntity>(), result.content.installments)
        assertEquals(null, transaction.installmentId)
        assertEquals(null, transaction.installmentRound)
    }

    @Test
    fun settingsWithoutStatusBar_readsStatusBarAsOff() {
        // 알림창 표시(#261)를 넣기 전(1.5 이하)에 만든 백업은 설정에 이 값이 없다
        val text = """
            {
              "app": "pocketjangbu",
              "formatVersion": 1,
              "settings": {
                "defaultCurrency": null,
                "themeMode": "DARK",
                "reminderEnabled": true,
                "reminderTime": "22:30",
                "budgetAlertEnabled": true
              }
            }
        """.trimIndent()

        val result = BackupFormat.decode(text) as BackupDecodeResult.Success
        val notification = result.content.settings.notification
        assertTrue(notification.reminderEnabled)
        assertTrue(notification.budgetAlertEnabled)
        assertFalse(notification.statusBarEnabled)
    }

    @Test
    fun recurring_missingOptionalFields_useDefaults() {
        val text = """
            {
              "app": "pocketjangbu",
              "formatVersion": 1,
              "categories": [
                {"id": 1, "name": "식비", "type": "EXPENSE", "icon": "food", "color": 4294937189}
              ],
              "recurringTransactions": [
                {"id": 3, "name": "구독", "amount": 9900, "type": "EXPENSE", "categoryId": 1,
                 "dayOfMonth": 31, "startDate": "2026-12-11"}
              ]
            }
        """.trimIndent()

        val result = BackupFormat.decode(text) as BackupDecodeResult.Success
        val recurring = result.content.recurringTransactions.single()
        assertEquals(PaymentMethod.OTHER, recurring.paymentMethod)
        assertTrue(recurring.enabled)
        assertEquals(null, recurring.lastRecordedDate)
        // 금액 변동 옵션(#104) 전에 만든 백업은 금액 고정으로 읽는다
        assertFalse(recurring.amountVaries)
        // 입력 대기(#187) 전에 만든 1.2 백업은 대기 없이 읽는다
        assertEquals(
            emptyList<RecurringPendingPaymentEntity>(),
            result.content.recurringPendingPayments
        )
    }

    @Test
    fun recurring_amountVaries_isWrittenAndRead() {
        val text = encode()

        assertTrue(text.contains("\"amountVaries\":true"))
        val result = BackupFormat.decode(text) as BackupDecodeResult.Success
        val gas = result.content.recurringTransactions.single { it.id == 9L }
        assertTrue(gas.amountVaries)
        assertEquals(0L, gas.amount)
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
        assertEquals(PaymentMethod.OTHER, result.content.recurringTransactions[0].paymentMethod)
        assertEquals(ThemeMode.SYSTEM, result.content.settings.themeMode)
    }

    // 앱 잠금 (#150)

    @Test
    fun settingsBackup_hasNoAppLockValues() {
        // 백업을 복원해도 잠금 설정·PIN은 지금 기기 그대로여야 하므로 설정 백업 항목에 넣지 않는다
        val keys = Json { encodeDefaults = true }
            .encodeToJsonElement(SettingsBackupDto.serializer(), SettingsBackupDto())
            .jsonObject.keys

        assertEquals(
            setOf(
                "defaultCurrency",
                "themeMode",
                "reminderEnabled",
                "reminderTime",
                "budgetAlertEnabled",
                "statusBarEnabled"
            ),
            keys
        )
    }

    private fun assertInvalid(result: BackupDecodeResult) {
        assertTrue(result.toString(), result is BackupDecodeResult.InvalidData)
    }

    // 할부 (#307)

    private val installment = InstallmentEntity(
        id = 5,
        totalAmount = 1_000_000,
        months = 3,
        interestRate = BigDecimal("15.50"),
        firstDate = LocalDate.of(2026, 12, 25),
        createdAt = Instant.parse("2026-12-25T03:00:00.123Z")
    )

    private fun round(round: Int, installmentId: Long = installment.id) = TransactionEntity(
        id = 100L + round,
        amount = 340_000L + round,
        type = TransactionType.EXPENSE,
        categoryId = food.id,
        date = LocalDate.of(2026, 12, 25).plusMonths(round - 1L),
        createdAt = installment.createdAt,
        paymentMethod = PaymentMethod.CARD,
        installmentId = installmentId,
        installmentRound = round
    )

    private fun decodeInstallments(
        rounds: List<TransactionEntity>,
        installments: List<InstallmentEntity> = listOf(installment)
    ) = BackupFormat.decode(
        encode(content.copy(transactions = rounds, installments = installments))
    )

    /** 할부 연결만 떼고 금액·날짜는 그대로 남았는지 확인한다 */
    private fun assertPlain(rounds: List<TransactionEntity>, result: BackupDecodeResult) {
        val restored = (result as BackupDecodeResult.Success).content
        assertEquals(
            rounds.map { it.copy(installmentId = null, installmentRound = null) },
            restored.transactions
        )
        assertEquals(emptyList<InstallmentEntity>(), restored.installments)
    }

    @Test
    fun roundTrip_keepsInstallments() {
        val interestFree = installment.copy(id = 6, months = 2, interestRate = null)
        val full = content.copy(
            transactions = transactions + (1..3).map { round(it) } +
                (1..2).map { round(it, installmentId = 6).copy(id = 200L + it) },
            installments = listOf(installment, interestFree)
        )

        assertEquals(
            BackupDecodeResult.Success(full, createdAt),
            BackupFormat.decode(encode(full))
        )
    }

    @Test
    fun installment_missingInFile_restoresRoundsAsPlain() {
        val rounds = (1..3).map { round(it) }

        assertPlain(rounds, decodeInstallments(rounds, installments = emptyList()))
    }

    @Test
    fun installment_missingOrRepeatedRounds_restoresRoundsAsPlain() {
        val missing = listOf(round(1), round(3))
        val repeated = listOf(round(1), round(2), round(2).copy(id = 150))

        assertPlain(missing, decodeInstallments(missing))
        assertPlain(repeated, decodeInstallments(repeated))
        // 회차가 하나도 없는 할부는 남기지 않는다
        assertPlain(emptyList(), decodeInstallments(emptyList()))
    }

    @Test
    fun installment_badValues_areInvalid() {
        val rounds = (1..3).map { round(it) }

        assertInvalid(decodeInstallments(rounds, listOf(installment, installment)))
        assertInvalid(decodeInstallments(rounds, listOf(installment.copy(months = 1))))
        assertInvalid(decodeInstallments(rounds, listOf(installment.copy(months = 61))))
        val text = encode(content.copy(transactions = rounds, installments = listOf(installment)))
        assertInvalid(BackupFormat.decode(text.replace("\"15.50\"", "\"십오\"")))
        assertInvalid(
            BackupFormat.decode(
                text.replace("\"firstDate\":\"2026-12-25\"", "\"firstDate\":\"2026-13-25\"")
            )
        )
    }
}
