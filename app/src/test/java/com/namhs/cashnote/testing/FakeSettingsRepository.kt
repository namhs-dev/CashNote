package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.repository.SettingsRepository
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * 설정을 메모리에 두는 가짜 Repository.
 * 기본 통화는 원화(null), 테마는 SYSTEM, 알림은 기본값(모두 꺼짐)으로 시작한다
 */
class FakeSettingsRepository(initialDefaultCurrency: String? = null) : SettingsRepository {
    val defaultCurrency = MutableStateFlow(initialDefaultCurrency)
    val notificationSettings = MutableStateFlow(NotificationSettings())
    val themeMode = MutableStateFlow(ThemeMode.SYSTEM)

    /** 마지막으로 기록한 예산 알림 (월, 단계) */
    var budgetAlerted: Pair<YearMonth, BudgetLevel>? = null

    override fun observeDefaultCurrency(): Flow<String?> = defaultCurrency

    override suspend fun setDefaultCurrency(currencyCode: String?) {
        defaultCurrency.value = currencyCode
    }

    override fun observeThemeMode(): Flow<ThemeMode> = themeMode

    override suspend fun setThemeMode(mode: ThemeMode) {
        themeMode.value = mode
    }

    /** 온보딩을 봤는지. null이면 저장한 적 없음(새 설치 또는 1.0에서 업데이트) */
    var onboardingCompleted: Boolean? = null

    override suspend fun getOnboardingCompleted(): Boolean? = onboardingCompleted

    override suspend fun setOnboardingCompleted() {
        onboardingCompleted = true
    }

    /** 바뀐 점 안내를 마지막으로 본 versionCode. null이면 저장한 적 없음 */
    var whatsNewSeenVersionCode: Int? = null

    override suspend fun getWhatsNewSeenVersionCode(): Int? = whatsNewSeenVersionCode

    override suspend fun setWhatsNewSeenVersionCode(versionCode: Int) {
        whatsNewSeenVersionCode = versionCode
    }

    override fun observeNotificationSettings(): Flow<NotificationSettings> = notificationSettings

    override suspend fun setReminderEnabled(enabled: Boolean) {
        notificationSettings.update { it.copy(reminderEnabled = enabled) }
    }

    override suspend fun setReminderTime(time: LocalTime) {
        notificationSettings.update { it.copy(reminderTime = time) }
    }

    override suspend fun setBudgetAlertEnabled(enabled: Boolean) {
        notificationSettings.update { it.copy(budgetAlertEnabled = enabled) }
    }

    override suspend fun setStatusBarEnabled(enabled: Boolean) {
        notificationSettings.update { it.copy(statusBarEnabled = enabled) }
    }

    override suspend fun getBudgetAlertedLevel(month: YearMonth): BudgetLevel? =
        budgetAlerted?.takeIf { it.first == month }?.second

    override suspend fun setBudgetAlertedLevel(month: YearMonth, level: BudgetLevel) {
        budgetAlerted = month to level
    }

    /** 홈의 입력 대기 카드를 닫을 때 저장한 가장 큰 대기 id */
    val pendingCardDismissedId = MutableStateFlow<Long?>(null)

    override fun observePendingCardDismissedId(): Flow<Long?> = pendingCardDismissedId

    override suspend fun setPendingCardDismissedId(pendingId: Long) {
        pendingCardDismissedId.value = pendingId
    }

    /** 카드 결제 알림 자동 입력 (#130). 기본 꺼짐 */
    val cardNotificationEnabled = MutableStateFlow(false)

    override fun observeCardNotificationEnabled(): Flow<Boolean> = cardNotificationEnabled

    override suspend fun setCardNotificationEnabled(enabled: Boolean) {
        cardNotificationEnabled.value = enabled
    }

    /** 홈의 카드 결제 대기 카드를 닫을 때 저장한 가장 큰 대기 id (#130) */
    val cardPaymentCardDismissedId = MutableStateFlow<Long?>(null)

    override fun observeCardPaymentCardDismissedId(): Flow<Long?> = cardPaymentCardDismissedId

    override suspend fun setCardPaymentCardDismissedId(pendingId: Long) {
        cardPaymentCardDismissedId.value = pendingId
    }

    /** 카드 결제 알림을 받는 곳마다 마지막으로 처리한 메시지 시각 (#130) */
    val cardNotificationProcessedAt = mutableMapOf<String, Instant>()

    override suspend fun getCardNotificationProcessedAt(channel: String): Instant? =
        cardNotificationProcessedAt[channel]

    override suspend fun setCardNotificationProcessedAt(channel: String, processedAt: Instant) {
        cardNotificationProcessedAt[channel] = processedAt
    }
}
