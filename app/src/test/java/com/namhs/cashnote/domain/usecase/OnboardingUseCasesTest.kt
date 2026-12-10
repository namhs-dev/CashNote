package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingUseCasesTest {
    private val transaction = Transaction(
        id = 1,
        amount = 5_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        date = LocalDate.of(2026, 11, 13),
        createdAt = Instant.parse("2026-11-13T03:00:00Z")
    )

    private val settingsRepository = FakeSettingsRepository()

    private fun isExistingUser(
        transactions: List<Transaction> = emptyList(),
        budgets: Map<YearMonth, Long> = emptyMap()
    ) = IsExistingUserUseCase(
        FakeTransactionRepository(transactions),
        FakeBudgetRepository(budgets)
    )

    private fun shouldShow(existingUser: IsExistingUserUseCase = isExistingUser()) =
        ShouldShowOnboardingUseCase(settingsRepository, existingUser)

    // 기존 사용자 판단

    @Test
    fun isExistingUser_noData_isFalse() = runTest {
        assertFalse(isExistingUser()())
    }

    @Test
    fun isExistingUser_hasTransaction_isTrue() = runTest {
        assertTrue(isExistingUser(transactions = listOf(transaction))())
    }

    @Test
    fun isExistingUser_hasBudgetOnly_isTrue() = runTest {
        assertTrue(isExistingUser(budgets = mapOf(YearMonth.of(2026, 11) to 500_000L))())
    }

    // 온보딩 표시 여부: 저장값 있음/없음 × 기존 데이터 있음/없음

    @Test
    fun noSavedValue_newInstall_shows_andDoesNotSave() = runTest {
        assertTrue(shouldShow()())
        // 끝까지 봤을 때만 저장한다
        assertNull(settingsRepository.onboardingCompleted)
    }

    @Test
    fun noSavedValue_existingUser_hides_andSavesCompleted() = runTest {
        // 1.0에서 업데이트한 사용자: 저장값은 없지만 기록이 있다
        val useCase = shouldShow(isExistingUser(transactions = listOf(transaction)))

        assertFalse(useCase())
        assertEquals(true, settingsRepository.onboardingCompleted)
    }

    @Test
    fun savedCompleted_noData_hides() = runTest {
        // 안내를 본 뒤 기록을 모두 지운 사용자에게도 다시 보여 주지 않는다
        settingsRepository.onboardingCompleted = true

        assertFalse(shouldShow()())
    }

    @Test
    fun savedCompleted_existingUser_hides() = runTest {
        settingsRepository.onboardingCompleted = true

        assertFalse(shouldShow(isExistingUser(transactions = listOf(transaction)))())
    }

    @Test
    fun setOnboardingCompleted_saves() = runTest {
        SetOnboardingCompletedUseCase(settingsRepository)()

        assertEquals(true, settingsRepository.onboardingCompleted)
        assertFalse(shouldShow()())
    }
}
