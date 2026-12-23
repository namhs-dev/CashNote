package com.namhs.cashnote.presentation.settings

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.BackupSummary
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.presentation.applock.AppLockPinMode
import com.namhs.cashnote.presentation.applock.AppLockPinResult
import java.time.LocalTime

/** 설정 화면 상태 */
data class SettingsUiState(
    /** 새 거래 입력 화면이 처음 고를 통화 코드. null이면 원화 */
    val defaultCurrency: String? = null,
    /** 화면 테마 */
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** 저장된 환율 목록. 기본 통화 선택지와 통화 이름 표시에 쓴다 */
    val exchangeRates: List<ExchangeRate> = emptyList(),
    /** 기록 리마인더·예산 알림 설정 */
    val notification: NotificationSettings = NotificationSettings(),
    /**
     * 저장된 알림 설정을 한 번이라도 읽었다. 읽기 전의 [notification]은 기본값(꺼짐)이라,
     * 이걸로 알림 시간 행이 화면에 들어올 때 펼쳐지지 않게 한다 (#241)
     */
    val isNotificationLoaded: Boolean = false,
    /**
     * 이 앱의 알림이 실제로 표시될 수 있다(Android 13+ 권한 허용, 앱 알림 켜짐).
     * 화면이 보일 때마다 Route가 확인해 알려 준다
     */
    val canPostNotifications: Boolean = true,
    /** 시스템 권한 창을 더 띄울 수 없어 설정 앱으로 안내하는 다이얼로그 */
    val isPermissionSettingsDialogVisible: Boolean = false,
    /** 앱 버전 이름(BuildConfig.VERSION_NAME). 앱 정보 묶음에 보여 준다 */
    val appVersion: String = "",
    /** 백업 만들기·파일 읽기·복원 중이다. 데이터 묶음 항목과 복원 확인 버튼을 막는다 */
    val isBackupWorking: Boolean = false,
    /** 검증을 통과한 백업 파일의 요약. null이 아니면 복원 확인 대화상자를 띄운다 */
    val restoreConfirm: BackupSummary? = null,
    /** 앱 잠금 켜짐과 지문 사용 여부 (#150) */
    val appLock: AppLockSettings = AppLockSettings(),
    /**
     * 휴대폰에 화면 잠금(PIN·패턴·비밀번호)이 있다. 없으면 앱 잠금을 켤 수 없다.
     * PIN을 잊었을 때 휴대폰 잠금으로 본인을 확인하기 때문이다. 화면이 보일 때마다 Route가 확인해 알려 준다
     */
    val isDeviceSecure: Boolean = true,
    /** 기기가 지문 같은 강한 생체인식을 지원하고 등록돼 있다. 화면이 보일 때마다 Route가 확인해 알려 준다 */
    val isBiometricAvailable: Boolean = false
) {
    /** 휴대폰 화면 잠금이 없어 앱 잠금을 켤 수 없다. 이미 켜져 있으면 끌 수는 있으므로 막지 않는다 */
    val isAppLockBlocked: Boolean
        get() = !appLock.enabled && !isDeviceSecure

    /** 지문 항목은 잠금이 켜져 있고 기기에서 쓸 수 있을 때만 보인다 */
    val isBiometricOptionVisible: Boolean
        get() = appLock.enabled && isBiometricAvailable

    /** 기본 통화로 고를 수 있는 외화. 저장된 환율 통화에, 목록에 없는 현재 기본 통화를 더한다 */
    val foreignCurrencyOptions: List<String>
        get() = (exchangeRates.map { it.currencyCode } + listOfNotNull(defaultCurrency)).distinct()

    /** 알림을 켜 두었는데 시스템에서 막혀 받을 수 없다 */
    val isNotificationBlocked: Boolean
        get() = !canPostNotifications &&
            (
                notification.reminderEnabled ||
                    notification.budgetAlertEnabled ||
                    notification.statusBarEnabled
                )
}

/** 켜려고 한 알림 종류. 권한을 얻은 뒤 무엇을 켤지 기억하는 데 쓴다 */
enum class NotificationTarget { REMINDER, BUDGET_ALERT, STATUS_BAR }

/** 설정 화면에서 발생하는 사용자 의도 */
sealed interface SettingsIntent {
    /** 기본 통화 선택. null이면 원화 */
    data class DefaultCurrencySelected(val currencyCode: String?) : SettingsIntent

    /** 화면 테마 선택. 저장하면 앱 전체에 바로 적용된다 */
    data class ThemeModeSelected(val mode: ThemeMode) : SettingsIntent

    data object CategoryManageClicked : SettingsIntent

    /** 반복 거래 목록 (#104) */
    data object RecurringClicked : SettingsIntent

    /** 알림의 "카드 결제 알림으로 입력" (#130) */
    data object CardNotificationClicked : SettingsIntent

    data object OssLicensesClicked : SettingsIntent

    /** 도움말의 "빠른 기록 방법" (#247) */
    data object QuickRecordClicked : SettingsIntent

    /** 도움말의 "자주 묻는 질문" (#115) */
    data object FaqClicked : SettingsIntent

    /** 앱 정보의 "사용법 보기" */
    data object ReplayOnboardingClicked : SettingsIntent

    /** 앱 정보의 "문의하기" */
    data object ContactClicked : SettingsIntent

    /** 메일 앱이 없어 문의 메일을 열지 못했다고 Route가 알려 준다 */
    data object ContactEmailUnavailable : SettingsIntent

    /** 앱 정보의 "개인정보처리방침" */
    data object PrivacyPolicyClicked : SettingsIntent

    /** 브라우저가 없어 [page]를 열지 못했다고 Route가 알려 준다 */
    data class BrowserUnavailable(val page: WebPage) : SettingsIntent

    /** 기록 리마인더 켜기/끄기 */
    data class ReminderToggled(val enabled: Boolean) : SettingsIntent

    /** 리마인더 시각 선택. 꺼져 있어도 저장해 두고 켤 때 쓴다 */
    data class ReminderTimeSelected(val time: LocalTime) : SettingsIntent

    /** 예산 알림 켜기/끄기 */
    data class BudgetAlertToggled(val enabled: Boolean) : SettingsIntent

    /** 알림창에 표시 켜기/끄기 (#261) */
    data class StatusBarToggled(val enabled: Boolean) : SettingsIntent

    /** 화면이 다시 보일 때 Route가 확인한 알림 표시 가능 여부 */
    data class NotificationPermissionChecked(val canPost: Boolean) : SettingsIntent

    /**
     * 권한 요청 결과.
     *
     * @param canAskAgain 거부했지만 시스템 권한 창을 다시 띄울 수 있다. false면 "다시 묻지 않기" 상태라
     * 설정 앱에서만 허용할 수 있다
     */
    data class NotificationPermissionResult(
        val target: NotificationTarget,
        val granted: Boolean,
        val canAskAgain: Boolean
    ) : SettingsIntent

    /** 설정 안내 다이얼로그의 "설정 열기" 또는 차단 안내 문구 */
    data object OpenNotificationSettingsClicked : SettingsIntent

    data object PermissionSettingsDialogDismissed : SettingsIntent

    /** 데이터의 "백업 파일 만들기" */
    data object CreateBackupClicked : SettingsIntent

    /** 저장 위치 선택 결과. 선택하지 않고 닫으면 null */
    data class BackupSaveLocationPicked(val uri: String?) : SettingsIntent

    /** 데이터의 "백업에서 복원" */
    data object RestoreBackupClicked : SettingsIntent

    /** 복원할 파일 선택 결과. 선택하지 않고 닫으면 null */
    data class BackupFilePicked(val uri: String?) : SettingsIntent

    /** 복원 확인 대화상자의 "복원" */
    data object RestoreConfirmed : SettingsIntent

    /** 복원 확인 대화상자의 "취소" 또는 바깥 탭 */
    data object RestoreCancelled : SettingsIntent

    /** 보안의 "앱 잠금" 스위치. 켜기·끄기 모두 PIN 입력 화면을 거친다 (#150) */
    data class AppLockToggled(val enabled: Boolean) : SettingsIntent

    /** 보안의 "PIN 변경" */
    data object ChangePinClicked : SettingsIntent

    /** 보안의 "지문으로 잠금 해제" 스위치 */
    data class BiometricToggled(val enabled: Boolean) : SettingsIntent

    /** 화면이 다시 보일 때 Route가 확인한 휴대폰 화면 잠금과 생체인식 사용 가능 여부 */
    data class DeviceSecurityChecked(
        val isDeviceSecure: Boolean,
        val isBiometricAvailable: Boolean
    ) : SettingsIntent

    /** 휴대폰 화면 잠금이 없다는 안내의 "화면 잠금 설정" */
    data object OpenSecuritySettingsClicked : SettingsIntent

    /** PIN 입력 화면에서 켜기·변경·끄기를 마치고 돌아왔다 */
    data class AppLockPinFinished(val result: AppLockPinResult) : SettingsIntent
}

/** 설정 화면의 일회성 이벤트 */
sealed interface SettingsSideEffect {
    data object NavigateToCategoryManage : SettingsSideEffect

    data object NavigateToRecurringList : SettingsSideEffect

    /** 카드 결제 알림으로 입력 설정 화면 (#130) */
    data object NavigateToCardNotification : SettingsSideEffect

    data object NavigateToOssLicenses : SettingsSideEffect

    /** 빠른 기록 방법 안내 화면 (#247) */
    data object NavigateToQuickRecord : SettingsSideEffect

    /** 첫 실행 안내를 다시 연다. 끝나면 설정으로 돌아온다 */
    data object NavigateToOnboarding : SettingsSideEffect

    /** 받는 주소·제목·앱과 기기 정보를 채운 문의 메일 작성 화면을 연다 */
    data object OpenContactEmail : SettingsSideEffect

    /** 메일 앱이 없다. 문의 주소를 알려 주고 복사할 수 있게 한다 */
    data object ShowContactEmailUnavailable : SettingsSideEffect

    /** GitHub Pages에 게시한 [page]를 앱 안의 브라우저 창(Custom Tabs)으로 연다 */
    data class OpenWebPage(val page: WebPage) : SettingsSideEffect

    /** 브라우저가 없다. [page]의 주소를 알려 주고 복사할 수 있게 한다 */
    data class ShowBrowserUnavailable(val page: WebPage) : SettingsSideEffect

    /** 알림을 켜려면 권한이 필요하다. Route가 권한 창을 띄우고 결과를 돌려준다 */
    data class RequestNotificationPermission(val target: NotificationTarget) :
        SettingsSideEffect

    /** 이 앱의 시스템 알림 설정 화면을 연다 */
    data object OpenNotificationSettings : SettingsSideEffect

    data class ShowMessage(@StringRes val messageRes: Int) : SettingsSideEffect

    /** 백업 파일을 저장할 위치를 고르는 시스템 창을 [fileName]을 미리 채워 연다 */
    data class PickBackupSaveLocation(val fileName: String) : SettingsSideEffect

    /** 복원할 백업 파일을 고르는 시스템 창을 연다 */
    data object PickBackupFile : SettingsSideEffect

    /** 복원을 마쳤다. 복원한 내역 수를 알린다 */
    data class ShowRestored(val transactionCount: Int) : SettingsSideEffect

    /** 앱 잠금 PIN 입력 화면을 [mode] 용도로 연다 (#150) */
    data class NavigateToAppLockPin(val mode: AppLockPinMode) : SettingsSideEffect

    /** 휴대폰의 보안(화면 잠금) 설정 화면을 연다 */
    data object OpenSecuritySettings : SettingsSideEffect
}

/** 설정에서 여는 GitHub Pages 문서. 주소는 Route가 strings.xml에서 고른다 */
enum class WebPage {
    /** 자주 묻는 질문 (#115) */
    FAQ,
    PRIVACY_POLICY
}
