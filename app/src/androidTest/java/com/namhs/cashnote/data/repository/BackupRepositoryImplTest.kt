package com.namhs.cashnote.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.namhs.cashnote.data.backup.BackupContent
import com.namhs.cashnote.data.backup.BackupFormat
import com.namhs.cashnote.data.backup.BackupSettings
import com.namhs.cashnote.data.local.dao.BackupSnapshot
import com.namhs.cashnote.data.local.database.CashNoteDatabase
import com.namhs.cashnote.data.local.database.DefaultCategoryCallback
import com.namhs.cashnote.data.local.entity.BudgetEntity
import com.namhs.cashnote.data.local.entity.CategoryEntity
import com.namhs.cashnote.data.local.entity.ExchangeRateEntity
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.BackupSummary
import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.model.Installment
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.withRounds
import com.namhs.cashnote.domain.usecase.RecordDueRecurringTransactionsUseCase
import java.io.File
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith

/**
 * 실제 Room(인메모리)과 DataStore(임시 파일)로 백업 만들기·복원을 확인한다 (#124).
 */
@RunWith(AndroidJUnit4::class)
class BackupRepositoryImplTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: CashNoteDatabase
    private lateinit var settings: SettingsRepositoryImpl
    private lateinit var repository: BackupRepositoryImpl

    // 2026-12-11 12:15:30 (한국 시각)
    private val clock = Clock.fixed(Instant.parse("2026-12-11T03:15:30Z"), ZoneId.of("Asia/Seoul"))

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        // 앱처럼 기본 카테고리가 들어 있는 새 설치 상태에서 시작한다
        database = Room.inMemoryDatabaseBuilder(context, CashNoteDatabase::class.java)
            .addCallback(DefaultCategoryCallback())
            .build()
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { File(temporaryFolder.root, "settings.preferences_pb") }
        )
        settings = SettingsRepositoryImpl(dataStore)
        repository = BackupRepositoryImpl(database.backupDao(), settings, clock)
    }

    @After
    fun tearDown() {
        database.close()
        dataStoreScope.cancel()
    }

    // 다른 기기에서 만든 백업: 기본 카테고리 일부를 지우고 사용자 카테고리(id 12)를 맨 앞에 둔 상태
    private val food = CategoryEntity(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65, 1)
    private val salary = CategoryEntity(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784, 8)
    private val travel = CategoryEntity(12, "여행", TransactionType.EXPENSE, "etc", 0xFF4FC3F7, 0)

    private val backupContent = BackupContent(
        categories = listOf(food, salary, travel),
        transactions = listOf(
            TransactionEntity(
                id = 3,
                amount = 18_131,
                type = TransactionType.EXPENSE,
                categoryId = travel.id,
                memo = "호텔 \"조식\"\n🙂",
                date = LocalDate.of(2026, 12, 10),
                createdAt = Instant.parse("2026-12-10T03:00:00.456Z"),
                currencyCode = "USD",
                foreignAmount = BigDecimal("12.50"),
                appliedRate = BigDecimal("1450.5"),
                paymentMethod = PaymentMethod.CARD
            ),
            TransactionEntity(
                id = 40,
                amount = 3_000_000,
                type = TransactionType.INCOME,
                categoryId = salary.id,
                date = LocalDate.of(2026, 12, 1),
                createdAt = Instant.parse("2026-12-01T00:00:00Z"),
                paymentMethod = PaymentMethod.BANK_TRANSFER
            )
        ),
        budgets = listOf(
            BudgetEntity(YearMonth.of(2026, 10), 400_000),
            BudgetEntity(YearMonth.of(2026, 12), 500_000)
        ),
        settings = BackupSettings(
            defaultCurrency = "JPY",
            themeMode = ThemeMode.DARK,
            notification = NotificationSettings(
                reminderEnabled = true,
                reminderTime = LocalTime.of(22, 30),
                budgetAlertEnabled = true,
                statusBarEnabled = true
            )
        ),
        recurringTransactions = listOf(
            // 12월 10일 결제일까지 기록한 반복 거래
            RecurringTransactionEntity(
                id = 5,
                name = "여행 적금",
                amount = 100_000,
                type = TransactionType.EXPENSE,
                categoryId = travel.id,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                dayOfMonth = 10,
                startDate = LocalDate.of(2026, 10, 1),
                enabled = true,
                lastRecordedDate = LocalDate.of(2026, 12, 10)
            ),
            // 11월까지만 기록한 반복 거래. 12월 1일 결제일이 빠져 있다
            RecurringTransactionEntity(
                id = 6,
                name = "용돈",
                amount = 300_000,
                type = TransactionType.INCOME,
                categoryId = salary.id,
                paymentMethod = PaymentMethod.CASH,
                dayOfMonth = 1,
                startDate = LocalDate.of(2026, 10, 1),
                enabled = true,
                lastRecordedDate = LocalDate.of(2026, 11, 1)
            ),
            // 11월 20일까지 처리한 금액 변동 반복 거래 (#187)
            RecurringTransactionEntity(
                id = 7,
                name = "가스비",
                amount = 40_000,
                type = TransactionType.EXPENSE,
                categoryId = travel.id,
                paymentMethod = PaymentMethod.CARD,
                dayOfMonth = 20,
                startDate = LocalDate.of(2026, 10, 1),
                enabled = true,
                lastRecordedDate = LocalDate.of(2026, 11, 20),
                amountVaries = true
            )
        ),
        // 가스비의 10·11월 결제가 입력 대기 중
        recurringPendingPayments = listOf(
            RecurringPendingPaymentEntity(recurringId = 7, dueDate = LocalDate.of(2026, 10, 20)),
            RecurringPendingPaymentEntity(recurringId = 7, dueDate = LocalDate.of(2026, 11, 20))
        )
    )

    /** 입력 대기는 복원할 때 행 id를 새로 만들므로 id를 빼고 비교한다 */
    private fun BackupSnapshot.withoutPendingIds() =
        copy(recurringPendingPayments = recurringPendingPayments.map { it.copy(id = 0) })

    private fun backupJson(content: BackupContent = backupContent) = BackupFormat.encode(
        content = content,
        appVersionName = "1.2.0",
        appVersionCode = 4,
        databaseVersion = CashNoteDatabase.VERSION,
        createdAt = Instant.parse("2026-12-10T12:00:00Z")
    )

    private val rate = ExchangeRateEntity(
        currencyCode = "USD",
        currencyName = "미국 달러",
        unit = 1,
        dealBaseRate = BigDecimal("1450.5"),
        rateDate = LocalDate.of(2026, 12, 11),
        updatedAt = Instant.parse("2026-12-11T03:00:00Z")
    )

    /** 이 기기에 원래 있던 데이터: 기본 카테고리, 거래 1건, 반복 거래 1건과 그 입력 대기, 예산, 환율, 설정 */
    private suspend fun putExistingData() {
        // 백업에 없는 카테고리(2)를 쓰므로, 복원할 때 카테고리보다 먼저 지워져야 한다
        val recurringId = database.recurringTransactionDao().insert(
            RecurringTransactionEntity(
                name = "교통카드",
                amount = 50_000,
                type = TransactionType.EXPENSE,
                categoryId = 2,
                paymentMethod = PaymentMethod.CARD,
                dayOfMonth = 20,
                startDate = LocalDate.of(2026, 12, 1),
                enabled = true,
                amountVaries = true
            )
        )
        database.recurringTransactionDao().insertPending(
            listOf(
                RecurringPendingPaymentEntity(
                    recurringId = recurringId,
                    dueDate = LocalDate.of(2026, 12, 20)
                )
            )
        )
        database.transactionDao().insert(
            TransactionEntity(
                amount = 9_000,
                type = TransactionType.EXPENSE,
                categoryId = 2,
                memo = "버스",
                date = LocalDate.of(2026, 12, 11),
                createdAt = Instant.parse("2026-12-11T01:00:00Z")
            )
        )
        database.budgetDao().upsert(BudgetEntity(YearMonth.of(2026, 11), 300_000))
        database.exchangeRateDao().insertAll(listOf(rate))
        settings.setThemeMode(ThemeMode.LIGHT)
        settings.setReminderTime(LocalTime.of(21, 0))
        settings.setReminderEnabled(false)
    }

    private suspend fun currentSettings() = BackupSettings(
        defaultCurrency = settings.observeDefaultCurrency().first(),
        themeMode = settings.observeThemeMode().first(),
        notification = settings.observeNotificationSettings().first()
    )

    @Test
    fun restore_replacesDataAndSettings_keepsExchangeRates() = runBlocking {
        putExistingData()

        val result = repository.restoreBackup(backupJson())

        assertEquals(RestoreBackupResult.Restored(transactionCount = 2, categoryCount = 3), result)
        // DB는 id 순(예산은 월 순)으로 읽으므로 백업과 같은 순서다
        assertEquals(
            BackupSnapshot(
                categories = listOf(food, salary, travel),
                transactions = backupContent.transactions,
                budgets = backupContent.budgets,
                recurringTransactions = backupContent.recurringTransactions,
                // 기기에 있던 대기는 지워지고, 백업의 대기가 같은 반복 거래(7)에 붙는다
                recurringPendingPayments = backupContent.recurringPendingPayments
            ),
            database.backupDao().snapshot().withoutPendingIds()
        )
        assertEquals(backupContent.settings, currentSettings())
        // 환율 캐시는 그대로
        assertEquals(listOf(rate), database.exchangeRateDao().observeAll().first())
    }

    @Test
    fun afterRestore_recordDue_doesNotRecordAlreadyRecordedMonths() = runBlocking {
        putExistingData()
        repository.restoreBackup(backupJson())
        val recordDue = RecordDueRecurringTransactionsUseCase(
            RecurringTransactionRepositoryImpl(database.recurringTransactionDao()),
            clock
        )

        // 오늘(12월 11일) 기준: 여행 적금은 12월 10일까지 기록했으므로 없음, 용돈은 빠진 12월 1일만
        val recorded = recordDue().recorded

        assertEquals(
            listOf("용돈" to LocalDate.of(2026, 12, 1)),
            recorded.map { it.memo to it.date }
        )
        assertEquals(
            LocalDate.of(2026, 12, 10),
            database.recurringTransactionDao().getById(5)?.lastRecordedDate
        )
        // 한 번 더 돌려도 새로 기록되는 것이 없다
        assertTrue(recordDue().recorded.isEmpty())
    }

    @Test
    fun createThenRestore_bringsBackSameData() = runBlocking {
        putExistingData()
        val before = database.backupDao().snapshot()
        val beforeSettings = currentSettings()

        val backup = repository.createBackup()
        // 백업 뒤에 데이터를 바꾼다
        repository.restoreBackup(backupJson())
        val result = repository.restoreBackup(backup.content)

        assertEquals("pocketjangbu-backup-2026-12-11.json", backup.fileName)
        assertTrue(result is RestoreBackupResult.Restored)
        // 입력 대기도 같은 반복 거래·결제일로 돌아온다 (#187)
        assertEquals(1, before.recurringPendingPayments.size)
        assertEquals(
            before.withoutPendingIds(),
            database.backupDao().snapshot().withoutPendingIds()
        )
        assertEquals(beforeSettings, currentSettings())
    }

    @Test
    fun inspect_returnsSummaryWithoutChangingData() = runBlocking {
        putExistingData()
        val before = database.backupDao().snapshot()
        val beforeSettings = currentSettings()

        val result = repository.inspectBackup(backupJson())

        assertEquals(
            InspectBackupResult.Valid(
                BackupSummary(
                    createdAt = Instant.parse("2026-12-10T12:00:00Z"),
                    transactionCount = 2,
                    categoryCount = 3
                )
            ),
            result
        )
        assertEquals(InspectBackupResult.NotBackupFile, repository.inspectBackup("{}"))
        assertEquals(before, database.backupDao().snapshot())
        assertEquals(beforeSettings, currentSettings())
    }

    @Test
    fun invalidBackup_keepsExistingData() = runBlocking {
        putExistingData()
        val before = database.backupDao().snapshot()
        val beforeSettings = currentSettings()
        // 거래가 백업 안에 없는 카테고리(99)를 가리킨다
        val broken = backupJson(
            backupContent.copy(
                transactions = backupContent.transactions +
                    backupContent.transactions[0].copy(id = 41, categoryId = 99)
            )
        )

        assertEquals(RestoreBackupResult.InvalidData, repository.restoreBackup(broken))
        // 입력 대기가 백업 안에 없는 반복 거래(99)를 가리킨다 (#187)
        val orphanPending = backupJson(
            backupContent.copy(
                recurringPendingPayments = listOf(
                    RecurringPendingPaymentEntity(
                        recurringId = 99,
                        dueDate = LocalDate.of(2026, 11, 20)
                    )
                )
            )
        )
        assertEquals(RestoreBackupResult.InvalidData, repository.restoreBackup(orphanPending))
        assertEquals(RestoreBackupResult.NotBackupFile, repository.restoreBackup("{}"))
        val newer = backupJson().replace("\"formatVersion\":1", "\"formatVersion\":2")
        assertEquals(RestoreBackupResult.NewerFormat, repository.restoreBackup(newer))

        assertEquals(before, database.backupDao().snapshot())
        assertEquals(beforeSettings, currentSettings())
    }

    @Test
    fun afterRestore_newRowsGetNewIds() = runBlocking {
        putExistingData()
        repository.restoreBackup(backupJson())

        val gift = CategoryEntity(
            name = "선물",
            type = TransactionType.EXPENSE,
            icon = "etc",
            color = 0xFFF06292
        )
        val categoryId = database.categoryDao().insertAtEnd(gift)
        val transactionId = database.transactionDao().insert(
            TransactionEntity(
                amount = 20_000,
                type = TransactionType.EXPENSE,
                categoryId = categoryId,
                date = LocalDate.of(2026, 12, 11),
                createdAt = Instant.parse("2026-12-11T05:00:00Z")
            )
        )

        // 백업의 가장 큰 id(카테고리 12, 거래 40)와 겹치지 않는다
        assertTrue(categoryId > 12)
        assertTrue(transactionId > 40)
        // 새 카테고리는 지출의 맨 뒤 (여행 0, 식비 1 다음)
        val expense = database.categoryDao().observeByType(TransactionType.EXPENSE).first()
        assertEquals(listOf(12L, 1L, categoryId), expense.map { it.id })
    }

    // 할부 (#307)

    /** 100만 원 3개월 할부를 저장하고, 백업한 뒤 다른 데이터로 바꿨다가 다시 복원한다. 할부 id를 반환한다 */
    private suspend fun restoreInstallment(installments: InstallmentRepositoryImpl): Long {
        val id = installments.add(
            Installment(
                totalAmount = 1_000_000,
                months = 3,
                interestRate = BigDecimal("15"),
                firstDate = LocalDate.of(2026, 12, 25),
                createdAt = Instant.parse("2026-12-25T03:00:00Z")
            ).withRounds(listOf(345_834, 341_700, 337_499), categoryId = 1, memo = "노트북")
        )
        val before = database.backupDao().snapshot()
        val backup = repository.createBackup()
        repository.restoreBackup(backupJson())
        assertTrue(database.backupDao().snapshot().installments.isEmpty())

        assertTrue(repository.restoreBackup(backup.content) is RestoreBackupResult.Restored)

        assertEquals(before, database.backupDao().snapshot())
        return id
    }

    @Test
    fun restoredInstallment_updateChangesAllRounds() = runBlocking {
        val installments = InstallmentRepositoryImpl(database.installmentDao())
        val saved = installments.getInstallment(restoreInstallment(installments))!!.installment

        val changed = saved.copy(totalAmount = 600_000, months = 2, interestRate = null)
        assertTrue(installments.replace(changed.withRounds(listOf(300_000, 300_000), 1)))

        assertEquals(
            listOf(300_000L, 300_000L),
            database.backupDao().snapshot().transactions.map { it.amount }
        )
    }

    @Test
    fun restoredInstallment_deleteRemovesAllRounds() = runBlocking {
        val installments = InstallmentRepositoryImpl(database.installmentDao())

        installments.delete(restoreInstallment(installments))

        val snapshot = database.backupDao().snapshot()
        assertTrue(snapshot.installments.isEmpty())
        assertTrue(snapshot.transactions.isEmpty())
    }
}
