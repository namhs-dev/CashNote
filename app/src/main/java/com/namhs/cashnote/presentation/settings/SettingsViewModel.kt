package com.namhs.cashnote.presentation.settings

import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.BuildConfig
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.model.ReadBackupFileResult
import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.domain.usecase.CreateBackupUseCase
import com.namhs.cashnote.domain.usecase.GetDefaultCurrencyUseCase
import com.namhs.cashnote.domain.usecase.GetExchangeRatesUseCase
import com.namhs.cashnote.domain.usecase.GetNotificationSettingsUseCase
import com.namhs.cashnote.domain.usecase.GetThemeModeUseCase
import com.namhs.cashnote.domain.usecase.InspectBackupUseCase
import com.namhs.cashnote.domain.usecase.ObserveAppLockSettingsUseCase
import com.namhs.cashnote.domain.usecase.ReadBackupFileUseCase
import com.namhs.cashnote.domain.usecase.RestoreBackupUseCase
import com.namhs.cashnote.domain.usecase.SaveBackupFileUseCase
import com.namhs.cashnote.domain.usecase.SetAppLockBiometricEnabledUseCase
import com.namhs.cashnote.domain.usecase.SetBudgetAlertEnabledUseCase
import com.namhs.cashnote.domain.usecase.SetDefaultCurrencyUseCase
import com.namhs.cashnote.domain.usecase.SetReminderUseCase
import com.namhs.cashnote.domain.usecase.SetStatusBarEnabledUseCase
import com.namhs.cashnote.domain.usecase.SetThemeModeUseCase
import com.namhs.cashnote.presentation.applock.AppLockPinMode
import com.namhs.cashnote.presentation.applock.AppLockPinResult
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val getDefaultCurrency: GetDefaultCurrencyUseCase,
    private val setDefaultCurrency: SetDefaultCurrencyUseCase,
    private val getThemeMode: GetThemeModeUseCase,
    private val setThemeMode: SetThemeModeUseCase,
    private val getExchangeRates: GetExchangeRatesUseCase,
    private val getNotificationSettings: GetNotificationSettingsUseCase,
    private val setReminder: SetReminderUseCase,
    private val setBudgetAlertEnabled: SetBudgetAlertEnabledUseCase,
    private val setStatusBarEnabled: SetStatusBarEnabledUseCase,
    private val createBackup: CreateBackupUseCase,
    private val saveBackupFile: SaveBackupFileUseCase,
    private val readBackupFile: ReadBackupFileUseCase,
    private val inspectBackup: InspectBackupUseCase,
    private val restoreBackup: RestoreBackupUseCase,
    private val observeAppLockSettings: ObserveAppLockSettingsUseCase,
    private val setAppLockBiometricEnabled: SetAppLockBiometricEnabledUseCase
) : MviViewModel<SettingsUiState, SettingsIntent, SettingsSideEffect>(
    // 앱 버전은 실행 중에 바뀌지 않으므로 구독하지 않고 처음에 한 번 넣는다
    SettingsUiState(appVersion = BuildConfig.VERSION_NAME)
) {

    // 설정 앱으로 보낸 뒤 허용하고 돌아오면 켜 줄 알림. 다이얼로그를 닫으면 잊는다
    private var pendingTarget: NotificationTarget? = null

    // 저장 위치를 고르는 동안 들고 있는 백업. 누른 순간의 내용으로 저장한다
    private var pendingBackup: BackupFile? = null

    // 검증을 통과해 복원 확인을 기다리는 파일 내용. 확인하면 파일을 다시 읽지 않고 이 내용으로 복원한다
    // (그사이 파일 읽기 권한이 없어질 수 있다)
    private var pendingRestoreContent: String? = null

    init {
        viewModelScope.launch {
            getDefaultCurrency().collect { code -> setState { copy(defaultCurrency = code) } }
        }
        viewModelScope.launch {
            getThemeMode().collect { mode -> setState { copy(themeMode = mode) } }
        }
        viewModelScope.launch {
            getExchangeRates().collect { rates -> setState { copy(exchangeRates = rates) } }
        }
        viewModelScope.launch {
            getNotificationSettings().collect { settings ->
                setState { copy(notification = settings, isNotificationLoaded = true) }
            }
        }
        viewModelScope.launch {
            observeAppLockSettings().collect { settings -> setState { copy(appLock = settings) } }
        }
    }

    override fun onIntent(intent: SettingsIntent) {
        when (intent) {
            // 저장하면 구독 중인 기본 통화가 바뀌어 State에 반영된다
            is SettingsIntent.DefaultCurrencySelected ->
                viewModelScope.launch { setDefaultCurrency(intent.currencyCode) }

            // 테마도 저장하면 구독 중인 값이 바뀌어 State와 앱 전체(MainActivity)에 반영된다
            is SettingsIntent.ThemeModeSelected ->
                viewModelScope.launch { setThemeMode(intent.mode) }

            SettingsIntent.CategoryManageClicked ->
                postSideEffect(SettingsSideEffect.NavigateToCategoryManage)

            SettingsIntent.RecurringClicked ->
                postSideEffect(SettingsSideEffect.NavigateToRecurringList)

            SettingsIntent.CardNotificationClicked ->
                postSideEffect(SettingsSideEffect.NavigateToCardNotification)

            SettingsIntent.OssLicensesClicked ->
                postSideEffect(SettingsSideEffect.NavigateToOssLicenses)

            SettingsIntent.QuickRecordClicked ->
                postSideEffect(SettingsSideEffect.NavigateToQuickRecord)

            SettingsIntent.ReplayOnboardingClicked ->
                postSideEffect(SettingsSideEffect.NavigateToOnboarding)

            SettingsIntent.ContactClicked -> postSideEffect(SettingsSideEffect.OpenContactEmail)

            SettingsIntent.ContactEmailUnavailable ->
                postSideEffect(SettingsSideEffect.ShowContactEmailUnavailable)

            SettingsIntent.FaqClicked ->
                postSideEffect(SettingsSideEffect.OpenWebPage(WebPage.FAQ))

            SettingsIntent.PrivacyPolicyClicked ->
                postSideEffect(SettingsSideEffect.OpenWebPage(WebPage.PRIVACY_POLICY))

            is SettingsIntent.BrowserUnavailable ->
                postSideEffect(SettingsSideEffect.ShowBrowserUnavailable(intent.page))

            // 알림 설정도 저장하면 구독 중인 설정이 바뀌어 State에 반영된다
            is SettingsIntent.ReminderToggled ->
                toggle(NotificationTarget.REMINDER, intent.enabled)

            is SettingsIntent.ReminderTimeSelected -> {
                val enabled = currentState.notification.reminderEnabled
                viewModelScope.launch { setReminder(enabled, intent.time) }
            }

            is SettingsIntent.BudgetAlertToggled ->
                toggle(NotificationTarget.BUDGET_ALERT, intent.enabled)

            is SettingsIntent.StatusBarToggled ->
                toggle(NotificationTarget.STATUS_BAR, intent.enabled)

            is SettingsIntent.NotificationPermissionChecked -> {
                setState { copy(canPostNotifications = intent.canPost) }
                // 설정 앱에서 허용하고 돌아왔으면 켜려던 알림을 마저 켠다
                val target = pendingTarget
                if (intent.canPost && target != null) {
                    pendingTarget = null
                    setEnabled(target, true)
                }
            }

            is SettingsIntent.NotificationPermissionResult -> onPermissionResult(intent)

            SettingsIntent.OpenNotificationSettingsClicked -> {
                setState { copy(isPermissionSettingsDialogVisible = false) }
                postSideEffect(SettingsSideEffect.OpenNotificationSettings)
            }

            SettingsIntent.PermissionSettingsDialogDismissed -> {
                pendingTarget = null
                setState { copy(isPermissionSettingsDialogVisible = false) }
            }

            SettingsIntent.CreateBackupClicked -> prepareBackup()

            is SettingsIntent.BackupSaveLocationPicked -> saveBackup(intent.uri)

            SettingsIntent.RestoreBackupClicked ->
                if (!currentState.isBackupWorking) postSideEffect(SettingsSideEffect.PickBackupFile)

            is SettingsIntent.BackupFilePicked -> inspectPickedFile(intent.uri)

            SettingsIntent.RestoreConfirmed -> restorePendingBackup()

            // 복원 중에는 닫지 않는다. 끝나면 알아서 닫힌다
            SettingsIntent.RestoreCancelled -> if (!currentState.isBackupWorking) {
                pendingRestoreContent = null
                setState { copy(restoreConfirm = null) }
            }

            // 켜기·끄기는 PIN 입력 화면에서 마친다. 스위치는 저장된 값을 따르므로 그사이 바뀌지 않는다
            is SettingsIntent.AppLockToggled -> when {
                intent.enabled == currentState.appLock.enabled -> Unit

                intent.enabled && currentState.isAppLockBlocked -> Unit

                else -> postSideEffect(
                    SettingsSideEffect.NavigateToAppLockPin(
                        if (intent.enabled) AppLockPinMode.ENABLE else AppLockPinMode.DISABLE
                    )
                )
            }

            SettingsIntent.ChangePinClicked -> if (currentState.appLock.enabled) {
                postSideEffect(SettingsSideEffect.NavigateToAppLockPin(AppLockPinMode.CHANGE))
            }

            // 저장하면 구독 중인 잠금 설정이 바뀌어 State에 반영된다
            is SettingsIntent.BiometricToggled ->
                viewModelScope.launch { setAppLockBiometricEnabled(intent.enabled) }

            is SettingsIntent.DeviceSecurityChecked -> setState {
                copy(
                    isDeviceSecure = intent.isDeviceSecure,
                    isBiometricAvailable = intent.isBiometricAvailable
                )
            }

            SettingsIntent.OpenSecuritySettingsClicked ->
                postSideEffect(SettingsSideEffect.OpenSecuritySettings)

            is SettingsIntent.AppLockPinFinished -> postSideEffect(
                SettingsSideEffect.ShowMessage(
                    when (intent.result) {
                        AppLockPinResult.ENABLED -> R.string.app_lock_enabled_message
                        AppLockPinResult.CHANGED -> R.string.app_lock_changed_message
                        AppLockPinResult.DISABLED -> R.string.app_lock_disabled_message
                    }
                )
            )
        }
    }

    /** 처리 중이 아닐 때만 [block]을 실행하고, 그동안 [SettingsUiState.isBackupWorking]을 켠다 */
    private fun runBackupWork(block: suspend () -> Unit) {
        if (currentState.isBackupWorking) return
        setState { copy(isBackupWorking = true) }
        viewModelScope.launch {
            try {
                block()
            } finally {
                setState { copy(isBackupWorking = false) }
            }
        }
    }

    // 누른 순간의 데이터로 백업을 만들고 저장 위치를 묻는다
    private fun prepareBackup() = runBackupWork {
        try {
            val backup = createBackup()
            pendingBackup = backup
            postSideEffect(SettingsSideEffect.PickBackupSaveLocation(backup.fileName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            postSideEffect(SettingsSideEffect.ShowMessage(R.string.backup_save_failed))
        }
    }

    private fun saveBackup(uri: String?) {
        // 위치를 고르지 않고 닫았다
        if (uri == null) {
            pendingBackup = null
            return
        }
        runBackupWork {
            val saved = try {
                // 위치를 고르는 동안 앱 프로세스가 종료됐으면 지금 다시 만든다
                val backup = pendingBackup ?: createBackup()
                saveBackupFile(uri, backup.content)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            pendingBackup = null
            val message = if (saved) R.string.backup_saved else R.string.backup_save_failed
            postSideEffect(SettingsSideEffect.ShowMessage(message))
        }
    }

    // 고른 파일을 읽고 검증만 한다. 통과하면 확인 대화상자를 띄운다
    private fun inspectPickedFile(uri: String?) {
        if (uri == null) return
        runBackupWork {
            val content = when (val read = readBackupFile(uri)) {
                is ReadBackupFileResult.Success -> read.content

                // 너무 큰 파일과 읽지 못한 파일은 지금은 같은 안내를 쓴다. 결과 타입은 나눠 두었다
                ReadBackupFileResult.TooLarge,
                ReadBackupFileResult.Unreadable -> {
                    postSideEffect(SettingsSideEffect.ShowMessage(R.string.backup_not_backup_file))
                    return@runBackupWork
                }
            }
            val inspected = try {
                inspectBackup(content)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                InspectBackupResult.InvalidData
            }
            when (inspected) {
                is InspectBackupResult.Valid -> {
                    pendingRestoreContent = content
                    setState { copy(restoreConfirm = inspected.summary) }
                }

                InspectBackupResult.NotBackupFile ->
                    showBackupMessage(R.string.backup_not_backup_file)

                InspectBackupResult.NewerFormat -> showBackupMessage(R.string.backup_newer_format)

                InspectBackupResult.InvalidData -> showBackupMessage(R.string.backup_invalid)
            }
        }
    }

    private fun restorePendingBackup() {
        val content = pendingRestoreContent
        if (content == null) {
            setState { copy(restoreConfirm = null) }
            return
        }
        runBackupWork {
            val result = try {
                restoreBackup(content)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                RestoreBackupResult.Failed
            }
            pendingRestoreContent = null
            setState { copy(restoreConfirm = null) }
            when (result) {
                is RestoreBackupResult.Restored ->
                    postSideEffect(SettingsSideEffect.ShowRestored(result.transactionCount))

                RestoreBackupResult.NotBackupFile ->
                    showBackupMessage(R.string.backup_not_backup_file)

                RestoreBackupResult.NewerFormat -> showBackupMessage(R.string.backup_newer_format)

                RestoreBackupResult.InvalidData -> showBackupMessage(R.string.backup_invalid)

                RestoreBackupResult.Failed -> showBackupMessage(R.string.backup_restore_failed)
            }
        }
    }

    private fun showBackupMessage(@StringRes messageRes: Int) {
        postSideEffect(SettingsSideEffect.ShowMessage(messageRes))
    }

    // 끄기는 바로 반영한다. 켜기는 알림을 표시할 수 없으면 권한부터 받는다
    private fun toggle(target: NotificationTarget, enabled: Boolean) {
        if (enabled && !currentState.canPostNotifications) {
            postSideEffect(SettingsSideEffect.RequestNotificationPermission(target))
        } else {
            setEnabled(target, enabled)
        }
    }

    private fun onPermissionResult(result: SettingsIntent.NotificationPermissionResult) {
        when {
            result.granted -> {
                setState { copy(canPostNotifications = true) }
                setEnabled(result.target, true)
            }

            // 시스템 창을 다시 띄울 수 있으니 이번에는 꺼 둔 채 알리기만 한다
            result.canAskAgain ->
                postSideEffect(
                    SettingsSideEffect.ShowMessage(R.string.settings_notification_permission_denied)
                )

            // "다시 묻지 않기"라 시스템 창이 뜨지 않는다. 설정 앱에서 허용하도록 안내한다
            else -> {
                pendingTarget = result.target
                setState { copy(isPermissionSettingsDialogVisible = true) }
            }
        }
    }

    private fun setEnabled(target: NotificationTarget, enabled: Boolean) {
        val settings = currentState.notification
        viewModelScope.launch {
            when (target) {
                NotificationTarget.REMINDER -> setReminder(enabled, settings.reminderTime)
                NotificationTarget.BUDGET_ALERT -> setBudgetAlertEnabled(enabled)
                NotificationTarget.STATUS_BAR -> setStatusBarEnabled(enabled)
            }
        }
    }
}
