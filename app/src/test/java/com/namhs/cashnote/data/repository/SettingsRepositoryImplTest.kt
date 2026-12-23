package com.namhs.cashnote.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ThemeMode
import java.io.File
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** 실제 DataStore를 임시 파일에 만들어 읽고 쓴다 */
class SettingsRepositoryImplTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private val dataStoreScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private fun dataStore(file: File = File(temporaryFolder.root, "settings.preferences_pb")) =
        PreferenceDataStoreFactory.create(scope = dataStoreScope, produceFile = { file })

    private fun repository(dataStore: DataStore<Preferences> = dataStore()) =
        SettingsRepositoryImpl(dataStore)

    @After
    fun tearDown() {
        dataStoreScope.cancel()
    }

    @Test
    fun defaultCurrency_initiallyKrw() = runTest {
        assertNull(repository().observeDefaultCurrency().first())
    }

    @Test
    fun setDefaultCurrency_emitsSavedCode() = runTest {
        val repository = repository()

        repository.setDefaultCurrency("USD")

        assertEquals("USD", repository.observeDefaultCurrency().first())
    }

    @Test
    fun setDefaultCurrency_null_backToKrw() = runTest {
        val repository = repository()
        repository.setDefaultCurrency("JPY")

        repository.setDefaultCurrency(null)

        assertNull(repository.observeDefaultCurrency().first())
    }

    // 화면 테마

    @Test
    fun themeMode_initiallySystem() = runTest {
        assertEquals(ThemeMode.SYSTEM, repository().observeThemeMode().first())
    }

    @Test
    fun setThemeMode_emitsSavedMode() = runTest {
        val repository = repository()

        ThemeMode.entries.forEach { mode ->
            repository.setThemeMode(mode)

            assertEquals(mode, repository.observeThemeMode().first())
        }
    }

    @Test
    fun setThemeMode_savesEnumName() = runTest {
        val dataStore = dataStore()

        repository(dataStore).setThemeMode(ThemeMode.DARK)

        // 순서(ordinal)가 아니라 이름으로 저장해야 enum 순서를 바꿔도 값이 유지된다
        assertEquals("DARK", dataStore.data.first()[stringPreferencesKey("theme_mode")])
    }

    @Test
    fun themeMode_unknownSavedValue_fallsBackToSystem() = runTest {
        val dataStore = dataStore()
        dataStore.edit { it[stringPreferencesKey("theme_mode")] = "SEPIA" }

        assertEquals(ThemeMode.SYSTEM, repository(dataStore).observeThemeMode().first())
    }

    // 첫 실행 안내

    @Test
    fun onboardingCompleted_initiallyNull() = runTest {
        // 1.0에는 이 값이 없으므로 새 설치와 업데이트 모두 null에서 시작한다
        assertNull(repository().getOnboardingCompleted())
    }

    @Test
    fun setOnboardingCompleted_savesTrue() = runTest {
        val repository = repository()

        repository.setOnboardingCompleted()

        assertEquals(true, repository.getOnboardingCompleted())
    }

    // 알림 설정

    @Test
    fun notificationSettings_initiallyAllOffAt2100() = runTest {
        assertEquals(
            NotificationSettings(
                reminderEnabled = false,
                reminderTime = LocalTime.of(21, 0),
                budgetAlertEnabled = false,
                statusBarEnabled = false
            ),
            repository().observeNotificationSettings().first()
        )
    }

    @Test
    fun notificationSettings_savesEachValue() = runTest {
        val repository = repository()

        repository.setReminderEnabled(true)
        repository.setReminderTime(LocalTime.of(8, 30, 45))
        repository.setBudgetAlertEnabled(true)
        repository.setStatusBarEnabled(true)

        // 초는 버리고 분까지만 저장한다
        assertEquals(
            NotificationSettings(true, LocalTime.of(8, 30), true, true),
            repository.observeNotificationSettings().first()
        )
    }

    // 예산 알림 기록

    @Test
    fun budgetAlertedLevel_initiallyNull() = runTest {
        assertNull(repository().getBudgetAlertedLevel(YearMonth.of(2026, 11)))
    }

    @Test
    fun budgetAlertedLevel_returnsLevelForSameMonthOnly() = runTest {
        val repository = repository()

        repository.setBudgetAlertedLevel(YearMonth.of(2026, 11), BudgetLevel.WARNING)

        assertEquals(BudgetLevel.WARNING, repository.getBudgetAlertedLevel(YearMonth.of(2026, 11)))
        // 다음 달에는 다시 처음부터 알린다
        assertNull(repository.getBudgetAlertedLevel(YearMonth.of(2026, 12)))
    }

    @Test
    fun budgetAlertedLevel_newMonthOverwritesOldRecord() = runTest {
        val repository = repository()
        repository.setBudgetAlertedLevel(YearMonth.of(2026, 11), BudgetLevel.EXCEEDED)

        repository.setBudgetAlertedLevel(YearMonth.of(2026, 12), BudgetLevel.WARNING)

        assertNull(repository.getBudgetAlertedLevel(YearMonth.of(2026, 11)))
        assertEquals(BudgetLevel.WARNING, repository.getBudgetAlertedLevel(YearMonth.of(2026, 12)))
    }

    // 입력 대기 카드 닫기 (#187)

    @Test
    fun pendingCardDismissedId_initiallyNull() = runTest {
        assertNull(repository().observePendingCardDismissedId().first())
    }

    @Test
    fun setPendingCardDismissedId_emitsSavedId() = runTest {
        val repository = repository()

        repository.setPendingCardDismissedId(12)

        assertEquals(12L, repository.observePendingCardDismissedId().first())
    }

    @Test
    fun cardPaymentCardDismissedId_isSeparateFromPendingCard() = runTest {
        val repository = repository()
        assertNull(repository.observeCardPaymentCardDismissedId().first())

        repository.setCardPaymentCardDismissedId(7)

        assertEquals(7L, repository.observeCardPaymentCardDismissedId().first())
        assertNull(repository.observePendingCardDismissedId().first())
    }

    // 카드 결제 알림 자동 입력 (#130)

    @Test
    fun cardNotificationEnabled_initiallyOff() = runTest {
        assertEquals(false, repository().observeCardNotificationEnabled().first())
    }

    @Test
    fun cardNotificationProcessedAt_isKeptPerChannel() = runTest {
        val repository = repository()
        val at = Instant.parse("2026-12-15T03:34:00Z")
        assertNull(repository.getCardNotificationProcessedAt("SMS:SAMSUNG"))

        repository.setCardNotificationProcessedAt("SMS:SAMSUNG", at)

        assertEquals(at, repository.getCardNotificationProcessedAt("SMS:SAMSUNG"))
        assertNull(repository.getCardNotificationProcessedAt("SMS:HYUNDAI"))
        assertNull(repository.getCardNotificationProcessedAt("KAKAO_TALK:SAMSUNG"))
    }

    @Test
    fun setCardNotificationEnabled_emitsSavedValue() = runTest {
        val repository = repository()

        repository.setCardNotificationEnabled(true)
        assertEquals(true, repository.observeCardNotificationEnabled().first())

        repository.setCardNotificationEnabled(false)
        assertEquals(false, repository.observeCardNotificationEnabled().first())
    }
}
