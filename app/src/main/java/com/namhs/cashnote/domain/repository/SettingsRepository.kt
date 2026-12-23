package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ThemeMode
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

/** 사용자 설정 */
interface SettingsRepository {
    /** 새 거래 입력 화면이 처음 고를 통화 코드를 구독한다. null이면 원화 */
    fun observeDefaultCurrency(): Flow<String?>

    /** 기본 통화를 바꾼다. null이면 원화 */
    suspend fun setDefaultCurrency(currencyCode: String?)

    /** 화면 테마를 구독한다. 저장한 적이 없거나 알 수 없는 값이면 [ThemeMode.SYSTEM] */
    fun observeThemeMode(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /** 첫 실행 안내(온보딩)를 끝까지 봤는지. 저장한 적이 없으면 null(1.0에는 이 값이 없다) */
    suspend fun getOnboardingCompleted(): Boolean?

    /** 첫 실행 안내를 봤다고 기록한다 */
    suspend fun setOnboardingCompleted()

    /** 바뀐 점 안내를 마지막으로 보거나 건너뛴 versionCode. 저장한 적이 없으면 null(1.0·1.1에는 이 값이 없다) */
    suspend fun getWhatsNewSeenVersionCode(): Int?

    suspend fun setWhatsNewSeenVersionCode(versionCode: Int)

    /** 알림 설정을 구독한다. 저장한 적이 없으면 기본값([NotificationSettings])이다 */
    fun observeNotificationSettings(): Flow<NotificationSettings>

    suspend fun setReminderEnabled(enabled: Boolean)

    suspend fun setReminderTime(time: LocalTime)

    suspend fun setBudgetAlertEnabled(enabled: Boolean)

    suspend fun setStatusBarEnabled(enabled: Boolean)

    /** [month]에 이미 보낸 가장 높은 예산 알림 단계. 그 달에 보낸 적이 없으면 null */
    suspend fun getBudgetAlertedLevel(month: YearMonth): BudgetLevel?

    /** [month]에 [level] 단계 알림을 보냈다고 기록한다. 다른 달의 기록은 덮어쓴다 */
    suspend fun setBudgetAlertedLevel(month: YearMonth, level: BudgetLevel)

    /** 홈의 입력 대기 카드를 닫을 때 있던 가장 큰 대기 id. 닫은 적이 없으면 null (#187) */
    fun observePendingCardDismissedId(): Flow<Long?>

    suspend fun setPendingCardDismissedId(pendingId: Long)

    /**
     * 카드 결제 알림으로 내역 자동 입력을 켰는지 (#130). 기본 꺼짐이고 사용자가 직접 켠다.
     * 앱 백업 파일에는 넣지 않는다. 알림 접근 권한은 기기마다 따로 받는다
     */
    fun observeCardNotificationEnabled(): Flow<Boolean>

    suspend fun setCardNotificationEnabled(enabled: Boolean)

    /** 홈의 카드 결제 대기 카드를 닫을 때 있던 가장 큰 대기 id. 닫은 적이 없으면 null (#130) */
    fun observeCardPaymentCardDismissedId(): Flow<Long?>

    suspend fun setCardPaymentCardDismissedId(pendingId: Long)

    /**
     * 카드 결제 알림을 받는 곳([channel])마다 마지막으로 처리한 메시지 시각 (#130). 처리한 적이 없으면 null.
     * 앱이 다시 시작된 뒤 다시 올라온 알림을 거를 때 쓴다. 앱 백업 파일에는 넣지 않는다
     */
    suspend fun getCardNotificationProcessedAt(channel: String): Instant?

    suspend fun setCardNotificationProcessedAt(channel: String, processedAt: Instant)
}
