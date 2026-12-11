package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 업데이트 후 바뀐 점 안내 (#151) */
class WhatsNewUseCasesTest {
    private val transaction = Transaction(
        id = 1,
        amount = 5_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        date = LocalDate.of(2026, 11, 13),
        createdAt = Instant.parse("2026-11-13T03:00:00Z")
    )

    private val settingsRepository = FakeSettingsRepository()
    private val items = listOf("백업 파일로 데이터를 저장하고 복원할 수 있어요")

    private fun shouldShow(
        versionCode: Int = 4,
        whatsNew: List<String> = items,
        transactions: List<Transaction> = emptyList()
    ) = ShouldShowWhatsNewUseCase(
        settingsRepository,
        IsExistingUserUseCase(FakeTransactionRepository(transactions), FakeBudgetRepository()),
        versionCode,
        whatsNew
    )

    @Test
    fun newInstall_hidesAndSavesCurrentVersion() = runTest {
        assertFalse(shouldShow(versionCode = 4)())
        // 다음 실행부터는 저장값으로 판단한다
        assertEquals(4, settingsRepository.whatsNewSeenVersionCode)
    }

    @Test
    fun updateFrom10_withData_shows() = runTest {
        // 1.0에는 온보딩·안내 저장값이 모두 없고 거래만 있다
        assertTrue(shouldShow(transactions = listOf(transaction))())
        // 보여 줄 때는 저장하지 않는다. 닫을 때 저장한다
        assertNull(settingsRepository.whatsNewSeenVersionCode)
    }

    @Test
    fun updateFrom11_withOnboardingSavedButNoData_shows() = runTest {
        // 1.1에서 온보딩을 보고 아직 기록하지 않은 사용자
        settingsRepository.onboardingCompleted = true

        assertTrue(shouldShow()())
        assertNull(settingsRepository.whatsNewSeenVersionCode)
    }

    @Test
    fun alreadySeenThisVersion_hides() = runTest {
        settingsRepository.whatsNewSeenVersionCode = 4

        assertFalse(shouldShow(versionCode = 4, transactions = listOf(transaction))())
    }

    @Test
    fun nextVersion_showsAgain() = runTest {
        settingsRepository.whatsNewSeenVersionCode = 4

        assertTrue(shouldShow(versionCode = 5)())
    }

    @Test
    fun emptyWhatsNew_hidesAndSavesCurrentVersion() = runTest {
        settingsRepository.whatsNewSeenVersionCode = 4

        assertFalse(shouldShow(versionCode = 5, whatsNew = emptyList())())
        assertEquals(5, settingsRepository.whatsNewSeenVersionCode)
    }

    @Test
    fun emptyWhatsNew_updateWithData_stillHidesAndSaves() = runTest {
        // 버그 수정 판으로 업데이트한 기존 사용자도 건너뛰고, 다음 판에서는 저장값으로 판단한다
        assertFalse(
            shouldShow(
                versionCode = 4,
                whatsNew = emptyList(),
                transactions = listOf(transaction)
            )()
        )
        assertEquals(4, settingsRepository.whatsNewSeenVersionCode)
        assertTrue(shouldShow(versionCode = 5, transactions = listOf(transaction))())
    }

    @Test
    fun setSeen_savesCurrentVersion_andHidesUntilNextVersion() = runTest {
        val existing = listOf(transaction)
        assertTrue(shouldShow(versionCode = 4, transactions = existing)())

        SetWhatsNewSeenUseCase(settingsRepository, 4)()

        assertEquals(4, settingsRepository.whatsNewSeenVersionCode)
        assertFalse(shouldShow(versionCode = 4, transactions = existing)())
        assertTrue(shouldShow(versionCode = 5, transactions = existing)())
    }
}
