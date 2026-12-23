package com.namhs.cashnote.presentation.settings

import app.cash.turbine.test
import com.namhs.cashnote.BuildConfig
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.BackupFile
import com.namhs.cashnote.domain.model.BackupSummary
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.model.InspectBackupResult
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ReadBackupFileResult
import com.namhs.cashnote.domain.model.RestoreBackupResult
import com.namhs.cashnote.domain.model.ThemeMode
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
import com.namhs.cashnote.testing.FakeAppLockRepository
import com.namhs.cashnote.testing.FakeBackupFileRepository
import com.namhs.cashnote.testing.FakeBackupRepository
import com.namhs.cashnote.testing.FakeExchangeRateRepository
import com.namhs.cashnote.testing.FakeReminderScheduler
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.io.IOException
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val friday = LocalDate.of(2026, 11, 13)
    private val updatedAt = Instant.parse("2026-11-13T03:00:00Z")
    private val usd = ExchangeRate("USD", "미국 달러", 1, BigDecimal("1450.5"), friday, updatedAt)
    private val jpy = ExchangeRate("JPY", "일본 옌", 100, BigDecimal("935.12"), friday, updatedAt)

    private val settingsRepository = FakeSettingsRepository()
    private val exchangeRateRepository = FakeExchangeRateRepository()
    private val reminderScheduler = FakeReminderScheduler()
    private val backupRepository = FakeBackupRepository()
    private val backupFiles = FakeBackupFileRepository()
    private val appLockRepository = FakeAppLockRepository()

    @Test
    fun init_defaultCurrencyIsKrw() {
        assertNull(viewModel().uiState.value.defaultCurrency)
    }

    @Test
    fun init_loadsSavedDefaultCurrencyAndOptions() {
        settingsRepository.defaultCurrency.value = "USD"
        exchangeRateRepository.rates.value = listOf(jpy, usd)

        val state = viewModel().uiState.value

        assertEquals("USD", state.defaultCurrency)
        assertEquals(listOf("JPY", "USD"), state.foreignCurrencyOptions)
    }

    @Test
    fun foreignCurrencyOptions_keepsSavedCurrencyMissingFromRates() {
        // 환율을 아직 못 받았어도 저장된 기본 통화는 선택지에 남긴다
        settingsRepository.defaultCurrency.value = "EUR"
        exchangeRateRepository.rates.value = listOf(usd)

        assertEquals(listOf("USD", "EUR"), viewModel().uiState.value.foreignCurrencyOptions)
    }

    @Test
    fun defaultCurrencySelected_savesAndUpdatesState() {
        exchangeRateRepository.rates.value = listOf(usd)
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.DefaultCurrencySelected("USD"))

        assertEquals("USD", settingsRepository.defaultCurrency.value)
        assertEquals("USD", viewModel.uiState.value.defaultCurrency)
    }

    @Test
    fun defaultCurrencySelected_krw_clearsDefault() {
        settingsRepository.defaultCurrency.value = "USD"
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.DefaultCurrencySelected(null))

        assertNull(settingsRepository.defaultCurrency.value)
        assertNull(viewModel.uiState.value.defaultCurrency)
    }

    // 화면 테마

    @Test
    fun init_themeModeIsSystem() {
        assertEquals(ThemeMode.SYSTEM, viewModel().uiState.value.themeMode)
    }

    @Test
    fun init_loadsSavedThemeMode() {
        settingsRepository.themeMode.value = ThemeMode.DARK

        assertEquals(ThemeMode.DARK, viewModel().uiState.value.themeMode)
    }

    @Test
    fun themeModeSelected_savesAndUpdatesState() {
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.ThemeModeSelected(ThemeMode.LIGHT))

        assertEquals(ThemeMode.LIGHT, settingsRepository.themeMode.value)
        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
    }

    @Test
    fun categoryManageClicked_navigatesToCategoryManage() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.CategoryManageClicked)

            assertEquals(SettingsSideEffect.NavigateToCategoryManage, awaitItem())
        }
    }

    @Test
    fun recurringClicked_navigatesToRecurringList() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.RecurringClicked)

            assertEquals(SettingsSideEffect.NavigateToRecurringList, awaitItem())
        }
    }

    @Test
    fun cardNotificationClicked_navigatesToCardNotificationSettings() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.CardNotificationClicked)

            assertEquals(SettingsSideEffect.NavigateToCardNotification, awaitItem())
        }
    }

    @Test
    fun quickRecordClicked_navigatesToQuickRecord() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.QuickRecordClicked)

            assertEquals(SettingsSideEffect.NavigateToQuickRecord, awaitItem())
        }
    }

    @Test
    fun init_appVersionIsBuildVersionName() {
        val version = viewModel().uiState.value.appVersion

        assertEquals(BuildConfig.VERSION_NAME, version)
        assertTrue(version.isNotBlank())
    }

    @Test
    fun contactClicked_opensContactEmail() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.ContactClicked)

            assertEquals(SettingsSideEffect.OpenContactEmail, awaitItem())
        }
    }

    @Test
    fun contactEmailUnavailable_showsAddress() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.ContactEmailUnavailable)

            assertEquals(SettingsSideEffect.ShowContactEmailUnavailable, awaitItem())
        }
    }

    @Test
    fun privacyPolicyClicked_opensPrivacyPolicy() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.PrivacyPolicyClicked)

            assertEquals(SettingsSideEffect.OpenWebPage(WebPage.PRIVACY_POLICY), awaitItem())
        }
    }

    @Test
    fun faqClicked_opensFaq() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.FaqClicked)

            assertEquals(SettingsSideEffect.OpenWebPage(WebPage.FAQ), awaitItem())
        }
    }

    @Test
    fun browserUnavailable_showsUrlOfThatPage() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.BrowserUnavailable(WebPage.FAQ))
            assertEquals(SettingsSideEffect.ShowBrowserUnavailable(WebPage.FAQ), awaitItem())

            viewModel.onIntent(SettingsIntent.BrowserUnavailable(WebPage.PRIVACY_POLICY))
            assertEquals(
                SettingsSideEffect.ShowBrowserUnavailable(WebPage.PRIVACY_POLICY),
                awaitItem()
            )
        }
    }

    @Test
    fun ossLicensesClicked_navigatesToOssLicenses() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.OssLicensesClicked)

            assertEquals(SettingsSideEffect.NavigateToOssLicenses, awaitItem())
        }
    }

    @Test
    fun replayOnboardingClicked_navigatesToOnboarding() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.ReplayOnboardingClicked)

            assertEquals(SettingsSideEffect.NavigateToOnboarding, awaitItem())
        }
    }

    // 알림

    @Test
    fun init_notificationDefaults() {
        assertEquals(NotificationSettings(), viewModel().uiState.value.notification)
    }

    @Test
    fun init_marksNotificationLoaded_afterFirstValue() {
        // 처음 값을 받기 전에는 false라 알림 시간 행이 들어올 때 펼쳐지지 않는다 (#241)
        assertFalse(SettingsUiState().isNotificationLoaded)

        assertTrue(viewModel().uiState.value.isNotificationLoaded)
    }

    @Test
    fun reminderToggledOn_savesAndSchedulesAtSavedTime() {
        settingsRepository.notificationSettings.value =
            NotificationSettings(reminderTime = LocalTime.of(8, 0))
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.ReminderToggled(true))

        assertTrue(viewModel.uiState.value.notification.reminderEnabled)
        assertEquals(LocalTime.of(8, 0), reminderScheduler.scheduledTime)
    }

    @Test
    fun reminderToggledOff_cancelsSchedule() {
        val viewModel = viewModel()
        viewModel.onIntent(SettingsIntent.ReminderToggled(true))

        viewModel.onIntent(SettingsIntent.ReminderToggled(false))

        assertFalse(viewModel.uiState.value.notification.reminderEnabled)
        assertNull(reminderScheduler.scheduledTime)
    }

    @Test
    fun reminderTimeSelected_whileOn_reschedules() {
        val viewModel = viewModel()
        viewModel.onIntent(SettingsIntent.ReminderToggled(true))

        viewModel.onIntent(SettingsIntent.ReminderTimeSelected(LocalTime.of(22, 30)))

        assertEquals(LocalTime.of(22, 30), viewModel.uiState.value.notification.reminderTime)
        assertEquals(LocalTime.of(22, 30), reminderScheduler.scheduledTime)
    }

    @Test
    fun reminderTimeSelected_whileOff_savesWithoutScheduling() {
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.ReminderTimeSelected(LocalTime.of(7, 15)))

        val notification = viewModel.uiState.value.notification
        assertFalse(notification.reminderEnabled)
        assertEquals(LocalTime.of(7, 15), notification.reminderTime)
        assertNull(reminderScheduler.scheduledTime)
    }

    @Test
    fun budgetAlertToggled_savesWithoutTouchingReminder() {
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.BudgetAlertToggled(true))

        assertTrue(viewModel.uiState.value.notification.budgetAlertEnabled)
        assertFalse(viewModel.uiState.value.notification.reminderEnabled)
        assertTrue(reminderScheduler.calls.isEmpty())
    }

    // 알림 권한

    /** 알림을 표시할 수 없는 상태(권한 없음)로 시작한다 */
    private fun blockedViewModel() = viewModel().apply {
        onIntent(SettingsIntent.NotificationPermissionChecked(canPost = false))
    }

    @Test
    fun toggleOn_withoutPermission_requestsPermissionWithoutSaving() = runTest {
        val viewModel = blockedViewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.ReminderToggled(true))

            assertEquals(
                SettingsSideEffect.RequestNotificationPermission(NotificationTarget.REMINDER),
                awaitItem()
            )
        }
        assertFalse(settingsRepository.notificationSettings.value.reminderEnabled)
        assertNull(reminderScheduler.scheduledTime)
    }

    @Test
    fun toggleOff_withoutPermission_turnsOffDirectly() = runTest {
        settingsRepository.notificationSettings.value =
            NotificationSettings(budgetAlertEnabled = true)
        val viewModel = blockedViewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.BudgetAlertToggled(false))

            expectNoEvents()
        }
        assertFalse(settingsRepository.notificationSettings.value.budgetAlertEnabled)
    }

    @Test
    fun permissionGranted_turnsOnRequestedTarget() {
        val viewModel = blockedViewModel()

        viewModel.onIntent(
            SettingsIntent.NotificationPermissionResult(
                NotificationTarget.BUDGET_ALERT,
                granted = true,
                canAskAgain = true
            )
        )

        val state = viewModel.uiState.value
        assertTrue(state.canPostNotifications)
        assertTrue(state.notification.budgetAlertEnabled)
        assertFalse(state.notification.reminderEnabled)
    }

    @Test
    fun permissionDenied_canAskAgain_staysOffAndShowsMessage() = runTest {
        val viewModel = blockedViewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(
                SettingsIntent.NotificationPermissionResult(
                    NotificationTarget.REMINDER,
                    granted = false,
                    canAskAgain = true
                )
            )

            assertEquals(
                SettingsSideEffect.ShowMessage(R.string.settings_notification_permission_denied),
                awaitItem()
            )
        }
        assertFalse(viewModel.uiState.value.notification.reminderEnabled)
        assertFalse(viewModel.uiState.value.isPermissionSettingsDialogVisible)
    }

    @Test
    fun permissionDeniedPermanently_showsSettingsDialog() {
        val viewModel = blockedViewModel()

        viewModel.onIntent(
            SettingsIntent.NotificationPermissionResult(
                NotificationTarget.REMINDER,
                granted = false,
                canAskAgain = false
            )
        )

        assertTrue(viewModel.uiState.value.isPermissionSettingsDialogVisible)
        assertFalse(viewModel.uiState.value.notification.reminderEnabled)
    }

    @Test
    fun openSettings_thenAllowedInSettings_turnsOnPendingTarget() = runTest {
        val viewModel = blockedViewModel()
        viewModel.onIntent(
            SettingsIntent.NotificationPermissionResult(
                NotificationTarget.REMINDER,
                granted = false,
                canAskAgain = false
            )
        )

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.OpenNotificationSettingsClicked)

            assertEquals(SettingsSideEffect.OpenNotificationSettings, awaitItem())
        }
        assertFalse(viewModel.uiState.value.isPermissionSettingsDialogVisible)

        // 설정 앱에서 허용하고 돌아왔다
        viewModel.onIntent(SettingsIntent.NotificationPermissionChecked(canPost = true))

        assertTrue(viewModel.uiState.value.notification.reminderEnabled)
        assertEquals(LocalTime.of(21, 0), reminderScheduler.scheduledTime)
    }

    @Test
    fun settingsDialogDismissed_forgetsPendingTarget() {
        val viewModel = blockedViewModel()
        viewModel.onIntent(
            SettingsIntent.NotificationPermissionResult(
                NotificationTarget.REMINDER,
                granted = false,
                canAskAgain = false
            )
        )

        viewModel.onIntent(SettingsIntent.PermissionSettingsDialogDismissed)
        // 나중에 다른 이유로 권한이 생겨도 사용자가 취소한 알림을 켜지 않는다
        viewModel.onIntent(SettingsIntent.NotificationPermissionChecked(canPost = true))

        assertFalse(viewModel.uiState.value.isPermissionSettingsDialogVisible)
        assertFalse(viewModel.uiState.value.notification.reminderEnabled)
    }

    @Test
    fun notificationBlocked_onlyWhenSomethingIsOn() {
        val viewModel = blockedViewModel()
        assertFalse(viewModel.uiState.value.isNotificationBlocked)

        settingsRepository.notificationSettings.value =
            NotificationSettings(reminderEnabled = true)

        assertTrue(viewModel.uiState.value.isNotificationBlocked)
    }

    // 알림창에 표시 (#261)

    @Test
    fun statusBarToggled_savesWithoutTouchingOtherNotifications() {
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.StatusBarToggled(true))

        val notification = viewModel.uiState.value.notification
        assertTrue(notification.statusBarEnabled)
        assertFalse(notification.reminderEnabled)
        assertFalse(notification.budgetAlertEnabled)
        assertTrue(reminderScheduler.calls.isEmpty())

        viewModel.onIntent(SettingsIntent.StatusBarToggled(false))

        assertFalse(settingsRepository.notificationSettings.value.statusBarEnabled)
    }

    @Test
    fun statusBarToggledOn_withoutPermission_requestsPermissionWithoutSaving() = runTest {
        val viewModel = blockedViewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.StatusBarToggled(true))

            assertEquals(
                SettingsSideEffect.RequestNotificationPermission(NotificationTarget.STATUS_BAR),
                awaitItem()
            )
        }
        assertFalse(settingsRepository.notificationSettings.value.statusBarEnabled)
    }

    @Test
    fun statusBarPermissionGranted_turnsOnStatusBarOnly() {
        val viewModel = blockedViewModel()

        viewModel.onIntent(
            SettingsIntent.NotificationPermissionResult(
                NotificationTarget.STATUS_BAR,
                granted = true,
                canAskAgain = true
            )
        )

        val state = viewModel.uiState.value
        assertTrue(state.canPostNotifications)
        assertTrue(state.notification.statusBarEnabled)
        assertFalse(state.notification.reminderEnabled)
        assertFalse(state.notification.budgetAlertEnabled)
    }

    @Test
    fun statusBarPermissionDenied_canAskAgain_staysOffAndShowsMessage() = runTest {
        val viewModel = blockedViewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(
                SettingsIntent.NotificationPermissionResult(
                    NotificationTarget.STATUS_BAR,
                    granted = false,
                    canAskAgain = true
                )
            )

            assertEquals(
                SettingsSideEffect.ShowMessage(R.string.settings_notification_permission_denied),
                awaitItem()
            )
        }
        assertFalse(viewModel.uiState.value.notification.statusBarEnabled)
    }

    @Test
    fun statusBarPermissionDeniedPermanently_turnsOnAfterAllowedInSettings() = runTest {
        val viewModel = blockedViewModel()
        viewModel.onIntent(
            SettingsIntent.NotificationPermissionResult(
                NotificationTarget.STATUS_BAR,
                granted = false,
                canAskAgain = false
            )
        )
        assertTrue(viewModel.uiState.value.isPermissionSettingsDialogVisible)
        assertFalse(viewModel.uiState.value.notification.statusBarEnabled)

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.OpenNotificationSettingsClicked)

            assertEquals(SettingsSideEffect.OpenNotificationSettings, awaitItem())
        }
        // 설정 앱에서 허용하고 돌아왔다
        viewModel.onIntent(SettingsIntent.NotificationPermissionChecked(canPost = true))

        assertTrue(viewModel.uiState.value.notification.statusBarEnabled)
    }

    @Test
    fun notificationBlocked_whenOnlyStatusBarIsOn() {
        val viewModel = blockedViewModel()

        settingsRepository.notificationSettings.value =
            NotificationSettings(statusBarEnabled = true)

        assertTrue(viewModel.uiState.value.isNotificationBlocked)
    }

    private fun viewModel() = SettingsViewModel(
        getDefaultCurrency = GetDefaultCurrencyUseCase(settingsRepository),
        setDefaultCurrency = SetDefaultCurrencyUseCase(settingsRepository),
        getThemeMode = GetThemeModeUseCase(settingsRepository),
        setThemeMode = SetThemeModeUseCase(settingsRepository),
        getExchangeRates = GetExchangeRatesUseCase(exchangeRateRepository),
        getNotificationSettings = GetNotificationSettingsUseCase(settingsRepository),
        setReminder = SetReminderUseCase(settingsRepository, reminderScheduler),
        setBudgetAlertEnabled = SetBudgetAlertEnabledUseCase(settingsRepository),
        setStatusBarEnabled = SetStatusBarEnabledUseCase(settingsRepository),
        createBackup = CreateBackupUseCase(backupRepository),
        saveBackupFile = SaveBackupFileUseCase(backupFiles),
        readBackupFile = ReadBackupFileUseCase(backupFiles),
        inspectBackup = InspectBackupUseCase(backupRepository),
        restoreBackup = RestoreBackupUseCase(
            backupRepository,
            settingsRepository,
            reminderScheduler
        ),
        observeAppLockSettings = ObserveAppLockSettingsUseCase(appLockRepository),
        setAppLockBiometricEnabled = SetAppLockBiometricEnabledUseCase(appLockRepository)
    )

    // 백업 파일 만들기

    private val backupFile = BackupFile("pocketjangbu-backup-2026-12-11.json", "{\"app\":1}")
    private val driveUri = "content://com.google.android.apps.docs.storage/document/1"

    @Test
    fun createBackup_asksLocationThenSaves() = runTest {
        backupRepository.backupFile = backupFile
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.CreateBackupClicked)
            assertEquals(
                SettingsSideEffect.PickBackupSaveLocation(backupFile.fileName),
                awaitItem()
            )

            viewModel.onIntent(SettingsIntent.BackupSaveLocationPicked(driveUri))
            assertEquals(SettingsSideEffect.ShowMessage(R.string.backup_saved), awaitItem())
        }
        assertEquals(mapOf(driveUri to backupFile.content), backupFiles.files)
        assertEquals(1, backupRepository.createCount)
        assertFalse(viewModel.uiState.value.isBackupWorking)
    }

    @Test
    fun createBackup_locationCancelled_doesNothing() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.CreateBackupClicked)
            awaitItem()

            viewModel.onIntent(SettingsIntent.BackupSaveLocationPicked(null))
            expectNoEvents()
        }
        assertTrue(backupFiles.files.isEmpty())
    }

    @Test
    fun createBackup_writeFailure_showsMessage() = runTest {
        backupFiles.writeFailure = IOException("disk")
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.CreateBackupClicked)
            awaitItem()

            viewModel.onIntent(SettingsIntent.BackupSaveLocationPicked(driveUri))
            assertEquals(SettingsSideEffect.ShowMessage(R.string.backup_save_failed), awaitItem())
        }
        assertFalse(viewModel.uiState.value.isBackupWorking)
    }

    @Test
    fun saveLocationPicked_afterProcessRecreated_createsBackupAgain() = runTest {
        // 위치를 고르는 동안 프로세스가 종료돼 새 ViewModel이 결과를 받았다
        backupRepository.backupFile = backupFile
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.BackupSaveLocationPicked(driveUri))
            assertEquals(SettingsSideEffect.ShowMessage(R.string.backup_saved), awaitItem())
        }
        assertEquals(mapOf(driveUri to backupFile.content), backupFiles.files)
    }

    // 백업에서 복원

    private val summary = BackupSummary(Instant.parse("2026-12-10T12:00:00Z"), 120, 11)

    /** 검증을 통과하는 백업 파일을 고른 상태까지 진행한다 */
    private fun viewModelWithPickedBackup(): SettingsViewModel {
        backupFiles.files[driveUri] = "backup-content"
        backupRepository.inspectResult = InspectBackupResult.Valid(summary)
        return viewModel().apply { onIntent(SettingsIntent.BackupFilePicked(driveUri)) }
    }

    @Test
    fun restoreClicked_opensFilePicker() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.RestoreBackupClicked)
            assertEquals(SettingsSideEffect.PickBackupFile, awaitItem())

            // 파일을 고르지 않고 닫으면 아무 일도 없다
            viewModel.onIntent(SettingsIntent.BackupFilePicked(null))
            expectNoEvents()
        }
        assertTrue(backupFiles.readUris.isEmpty())
    }

    @Test
    fun pickedFile_cannotRead_showsNotBackupFile() = runTest {
        listOf(ReadBackupFileResult.TooLarge, ReadBackupFileResult.Unreadable).forEach { read ->
            backupFiles.readResult = read
            val viewModel = viewModel()

            viewModel.sideEffect.test {
                viewModel.onIntent(SettingsIntent.BackupFilePicked(driveUri))
                assertEquals(
                    SettingsSideEffect.ShowMessage(R.string.backup_not_backup_file),
                    awaitItem()
                )
            }
            assertNull(viewModel.uiState.value.restoreConfirm)
        }
        assertTrue(backupRepository.inspectedContents.isEmpty())
    }

    @Test
    fun pickedFile_invalid_showsReasonWithoutConfirm() = runTest {
        backupFiles.files[driveUri] = "backup-content"
        mapOf(
            InspectBackupResult.NotBackupFile to R.string.backup_not_backup_file,
            InspectBackupResult.NewerFormat to R.string.backup_newer_format,
            InspectBackupResult.InvalidData to R.string.backup_invalid
        ).forEach { (inspected, message) ->
            backupRepository.inspectResult = inspected
            val viewModel = viewModel()

            viewModel.sideEffect.test {
                viewModel.onIntent(SettingsIntent.BackupFilePicked(driveUri))
                assertEquals(SettingsSideEffect.ShowMessage(message), awaitItem())
            }
            assertNull(viewModel.uiState.value.restoreConfirm)
        }
        assertTrue(backupRepository.restoredContents.isEmpty())
    }

    @Test
    fun pickedFile_valid_showsConfirm() {
        val viewModel = viewModelWithPickedBackup()

        assertEquals(summary, viewModel.uiState.value.restoreConfirm)
        assertFalse(viewModel.uiState.value.isBackupWorking)
        assertTrue(backupRepository.restoredContents.isEmpty())
    }

    @Test
    fun restoreConfirmed_restoresReadContentWithoutReadingAgain() = runTest {
        backupRepository.restoreResult = RestoreBackupResult.Restored(120, 11)
        val viewModel = viewModelWithPickedBackup()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.RestoreConfirmed)
            assertEquals(SettingsSideEffect.ShowRestored(120), awaitItem())
        }
        assertEquals(listOf("backup-content"), backupRepository.restoredContents)
        // 확인 때 파일을 다시 읽지 않는다
        assertEquals(listOf(driveUri), backupFiles.readUris)
        assertNull(viewModel.uiState.value.restoreConfirm)
        assertFalse(viewModel.uiState.value.isBackupWorking)
    }

    @Test
    fun restoreConfirmed_failure_showsMessage() = runTest {
        backupRepository.restoreResult = RestoreBackupResult.Failed
        val viewModel = viewModelWithPickedBackup()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.RestoreConfirmed)
            assertEquals(
                SettingsSideEffect.ShowMessage(R.string.backup_restore_failed),
                awaitItem()
            )
        }
        assertNull(viewModel.uiState.value.restoreConfirm)
    }

    @Test
    fun restoreCancelled_closesWithoutRestoring() {
        val viewModel = viewModelWithPickedBackup()

        viewModel.onIntent(SettingsIntent.RestoreCancelled)
        viewModel.onIntent(SettingsIntent.RestoreConfirmed)

        assertNull(viewModel.uiState.value.restoreConfirm)
        assertTrue(backupRepository.restoredContents.isEmpty())
    }

    @Test
    fun whileRestoring_secondConfirmAndCancelAreIgnored() = runTest {
        val gate = CompletableDeferred<Unit>()
        backupRepository.restoreGate = gate
        val viewModel = viewModelWithPickedBackup()

        viewModel.onIntent(SettingsIntent.RestoreConfirmed)
        // 복원 중: 대화상자는 그대로 두고 버튼은 막혀 있다
        assertTrue(viewModel.uiState.value.isBackupWorking)
        viewModel.onIntent(SettingsIntent.RestoreConfirmed)
        viewModel.onIntent(SettingsIntent.RestoreCancelled)
        viewModel.onIntent(SettingsIntent.CreateBackupClicked)
        assertEquals(summary, viewModel.uiState.value.restoreConfirm)

        gate.complete(Unit)

        assertEquals(listOf("backup-content"), backupRepository.restoredContents)
        assertEquals(0, backupRepository.createCount)
        assertNull(viewModel.uiState.value.restoreConfirm)
        assertFalse(viewModel.uiState.value.isBackupWorking)
    }

    @Test
    fun restored_withReminderOn_reschedules() = runTest {
        // 복원이 기록 알림을 켠 설정을 썼다
        settingsRepository.notificationSettings.value =
            NotificationSettings(reminderEnabled = true, reminderTime = LocalTime.of(22, 0))
        val viewModel = viewModelWithPickedBackup()

        viewModel.onIntent(SettingsIntent.RestoreConfirmed)

        assertEquals(LocalTime.of(22, 0), reminderScheduler.scheduledTime)
    }

    // 앱 잠금 (#150)

    @Test
    fun appLock_reflectsSavedSettings() = runTest {
        val viewModel = viewModel()
        assertEquals(AppLockSettings(), viewModel.uiState.value.appLock)

        appLockRepository.setPin("1234")
        appLockRepository.setBiometricEnabled(true)

        assertEquals(
            AppLockSettings(enabled = true, biometricEnabled = true),
            viewModel.uiState.value.appLock
        )
    }

    @Test
    fun appLockOn_opensPinSetup() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.AppLockToggled(true))

            assertEquals(
                SettingsSideEffect.NavigateToAppLockPin(AppLockPinMode.ENABLE),
                awaitItem()
            )
        }
    }

    @Test
    fun appLockOn_withoutDeviceLock_isBlocked() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(
            SettingsIntent.DeviceSecurityChecked(false, isBiometricAvailable = false)
        )
        assertTrue(viewModel.uiState.value.isAppLockBlocked)

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.AppLockToggled(true))

            expectNoEvents()
        }
    }

    @Test
    fun appLockOff_opensPinCheckEvenWithoutDeviceLock() = runTest {
        // 잠금을 켠 뒤 휴대폰 화면 잠금을 없앴어도 앱 잠금은 끌 수 있다
        appLockRepository.setPin("1234")
        val viewModel = viewModel()
        viewModel.onIntent(
            SettingsIntent.DeviceSecurityChecked(false, isBiometricAvailable = false)
        )
        assertFalse(viewModel.uiState.value.isAppLockBlocked)

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.AppLockToggled(false))

            assertEquals(
                SettingsSideEffect.NavigateToAppLockPin(AppLockPinMode.DISABLE),
                awaitItem()
            )
        }
    }

    @Test
    fun changePin_opensPinChange() = runTest {
        appLockRepository.setPin("1234")
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.ChangePinClicked)

            assertEquals(
                SettingsSideEffect.NavigateToAppLockPin(AppLockPinMode.CHANGE),
                awaitItem()
            )
        }
    }

    @Test
    fun biometricToggled_saves() = runTest {
        appLockRepository.setPin("1234")
        val viewModel = viewModel()

        viewModel.onIntent(SettingsIntent.BiometricToggled(true))
        assertTrue(appLockRepository.settings.value.biometricEnabled)

        viewModel.onIntent(SettingsIntent.BiometricToggled(false))
        assertFalse(viewModel.uiState.value.appLock.biometricEnabled)
    }

    @Test
    fun biometricOption_visibleOnlyWhenLockOnAndAvailable() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(SettingsIntent.DeviceSecurityChecked(true, isBiometricAvailable = true))
        assertFalse(viewModel.uiState.value.isBiometricOptionVisible)

        appLockRepository.setPin("1234")
        assertTrue(viewModel.uiState.value.isBiometricOptionVisible)

        // 지문을 모두 지우고 돌아왔다
        viewModel.onIntent(SettingsIntent.DeviceSecurityChecked(true, isBiometricAvailable = false))
        assertFalse(viewModel.uiState.value.isBiometricOptionVisible)
    }

    @Test
    fun openSecuritySettings() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.OpenSecuritySettingsClicked)

            assertEquals(SettingsSideEffect.OpenSecuritySettings, awaitItem())
        }
    }

    @Test
    fun pinFinished_showsResultMessage() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(SettingsIntent.AppLockPinFinished(AppLockPinResult.ENABLED))
            assertEquals(
                SettingsSideEffect.ShowMessage(R.string.app_lock_enabled_message),
                awaitItem()
            )
            viewModel.onIntent(SettingsIntent.AppLockPinFinished(AppLockPinResult.CHANGED))
            assertEquals(
                SettingsSideEffect.ShowMessage(R.string.app_lock_changed_message),
                awaitItem()
            )
            viewModel.onIntent(SettingsIntent.AppLockPinFinished(AppLockPinResult.DISABLED))
            assertEquals(
                SettingsSideEffect.ShowMessage(R.string.app_lock_disabled_message),
                awaitItem()
            )
        }
    }
}
