package com.namhs.cashnote.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.repository.SettingsRepository
import java.time.Instant
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * DataStore Preferences에 사용자 설정을 저장한다.
 *
 * 설정은 거래 데이터와 달리 값 몇 개뿐이라 Room 테이블 대신 DataStore에 둔다.
 */
class SettingsRepositoryImpl @Inject constructor(private val dataStore: DataStore<Preferences>) :
    SettingsRepository {
    override fun observeDefaultCurrency(): Flow<String?> =
        dataStore.data.map { it[DEFAULT_CURRENCY] }.distinctUntilChanged()

    override suspend fun setDefaultCurrency(currencyCode: String?) {
        dataStore.edit { preferences ->
            // 원화는 키를 지워 기본값(null)으로 되돌린다
            if (currencyCode == null) {
                preferences.remove(DEFAULT_CURRENCY)
            } else {
                preferences[DEFAULT_CURRENCY] = currencyCode
            }
        }
    }

    override fun observeThemeMode(): Flow<ThemeMode> = dataStore.data.map { preferences ->
        // 이후 버전에서 없앤 값처럼 모르는 이름이면 기본값으로 본다
        ThemeMode.entries.firstOrNull { it.name == preferences[THEME_MODE] } ?: ThemeMode.SYSTEM
    }.distinctUntilChanged()

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[THEME_MODE] = mode.name }
    }

    override suspend fun getOnboardingCompleted(): Boolean? =
        dataStore.data.first()[ONBOARDING_COMPLETED]

    override suspend fun setOnboardingCompleted() {
        dataStore.edit { it[ONBOARDING_COMPLETED] = true }
    }

    override suspend fun getWhatsNewSeenVersionCode(): Int? =
        dataStore.data.first()[WHATS_NEW_SEEN_VERSION_CODE]

    override suspend fun setWhatsNewSeenVersionCode(versionCode: Int) {
        dataStore.edit { it[WHATS_NEW_SEEN_VERSION_CODE] = versionCode }
    }

    override fun observeNotificationSettings(): Flow<NotificationSettings> =
        dataStore.data.map { preferences ->
            NotificationSettings(
                reminderEnabled = preferences[REMINDER_ENABLED] ?: false,
                reminderTime = preferences[REMINDER_TIME]?.toLocalTimeOrNull()
                    ?: NotificationSettings.DEFAULT_REMINDER_TIME,
                budgetAlertEnabled = preferences[BUDGET_ALERT_ENABLED] ?: false,
                statusBarEnabled = preferences[STATUS_BAR_ENABLED] ?: false
            )
        }.distinctUntilChanged()

    override suspend fun setReminderEnabled(enabled: Boolean) {
        dataStore.edit { it[REMINDER_ENABLED] = enabled }
    }

    override suspend fun setReminderTime(time: LocalTime) {
        // "21:00" 형식(ISO-8601). 초는 쓰지 않는다
        dataStore.edit { it[REMINDER_TIME] = time.withSecond(0).withNano(0).toString() }
    }

    override suspend fun setBudgetAlertEnabled(enabled: Boolean) {
        dataStore.edit { it[BUDGET_ALERT_ENABLED] = enabled }
    }

    override suspend fun setStatusBarEnabled(enabled: Boolean) {
        dataStore.edit { it[STATUS_BAR_ENABLED] = enabled }
    }

    override suspend fun getBudgetAlertedLevel(month: YearMonth): BudgetLevel? {
        val preferences = dataStore.data.first()
        // 기록이 다른 달 것이면 이번 달에는 아직 보낸 적이 없다
        if (preferences[BUDGET_ALERTED_MONTH] != month.toString()) return null
        return preferences[BUDGET_ALERTED_LEVEL]?.let { name ->
            BudgetLevel.entries.firstOrNull { it.name == name }
        }
    }

    override suspend fun setBudgetAlertedLevel(month: YearMonth, level: BudgetLevel) {
        // 월과 단계는 짝이 맞아야 하므로 한 번에 쓴다
        dataStore.edit {
            it[BUDGET_ALERTED_MONTH] = month.toString()
            it[BUDGET_ALERTED_LEVEL] = level.name
        }
    }

    override fun observePendingCardDismissedId(): Flow<Long?> =
        dataStore.data.map { it[PENDING_CARD_DISMISSED_ID] }.distinctUntilChanged()

    override suspend fun setPendingCardDismissedId(pendingId: Long) {
        dataStore.edit { it[PENDING_CARD_DISMISSED_ID] = pendingId }
    }

    override fun observeCardNotificationEnabled(): Flow<Boolean> =
        dataStore.data.map { it[CARD_NOTIFICATION_ENABLED] ?: false }.distinctUntilChanged()

    override suspend fun setCardNotificationEnabled(enabled: Boolean) {
        dataStore.edit { it[CARD_NOTIFICATION_ENABLED] = enabled }
    }

    override fun observeCardPaymentCardDismissedId(): Flow<Long?> =
        dataStore.data.map { it[CARD_PAYMENT_CARD_DISMISSED_ID] }.distinctUntilChanged()

    override suspend fun setCardPaymentCardDismissedId(pendingId: Long) {
        dataStore.edit { it[CARD_PAYMENT_CARD_DISMISSED_ID] = pendingId }
    }

    override suspend fun getCardNotificationProcessedAt(channel: String): Instant? =
        dataStore.data.first()[cardNotificationProcessedAtKey(channel)]?.let(Instant::ofEpochMilli)

    override suspend fun setCardNotificationProcessedAt(channel: String, processedAt: Instant) {
        dataStore.edit { it[cardNotificationProcessedAtKey(channel)] = processedAt.toEpochMilli() }
    }

    /** 받는 곳마다 키를 따로 둔다. 예: card_notification_processed_at.SMS:SAMSUNG */
    private fun cardNotificationProcessedAtKey(channel: String) =
        longPreferencesKey("$CARD_NOTIFICATION_PROCESSED_AT_PREFIX$channel")

    private fun String.toLocalTimeOrNull(): LocalTime? = try {
        LocalTime.parse(this)
    } catch (e: DateTimeParseException) {
        null
    }

    private companion object {
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val WHATS_NEW_SEEN_VERSION_CODE = intPreferencesKey("whats_new_seen_version_code")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_TIME = stringPreferencesKey("reminder_time")
        val BUDGET_ALERT_ENABLED = booleanPreferencesKey("budget_alert_enabled")
        val STATUS_BAR_ENABLED = booleanPreferencesKey("status_bar_enabled")
        val BUDGET_ALERTED_MONTH = stringPreferencesKey("budget_alerted_month")
        val BUDGET_ALERTED_LEVEL = stringPreferencesKey("budget_alerted_level")
        val PENDING_CARD_DISMISSED_ID = longPreferencesKey("pending_card_dismissed_id")
        val CARD_NOTIFICATION_ENABLED = booleanPreferencesKey("card_notification_enabled")
        val CARD_PAYMENT_CARD_DISMISSED_ID = longPreferencesKey("card_payment_card_dismissed_id")
        const val CARD_NOTIFICATION_PROCESSED_AT_PREFIX = "card_notification_processed_at."
    }
}
