package com.namhs.cashnote.presentation.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerColors
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.BuildConfig
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.BackupSummary
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.presentation.applock.AppLockPinMode
import com.namhs.cashnote.presentation.applock.AppLockPinResult
import com.namhs.cashnote.presentation.applock.isBiometricAvailable
import com.namhs.cashnote.presentation.applock.isDeviceSecure
import com.namhs.cashnote.presentation.applock.openSecuritySettings
import com.namhs.cashnote.presentation.component.InfoTooltipButton
import com.namhs.cashnote.presentation.component.rememberWebPageOpener
import com.namhs.cashnote.presentation.component.withLineBreaksOnlyAtSpaces
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(
    onNavigateToCategoryManage: () -> Unit,
    onNavigateToRecurringList: () -> Unit,
    onNavigateToOssLicenses: () -> Unit,
    onNavigateToCardNotification: () -> Unit,
    onNavigateToQuickRecord: () -> Unit,
    onNavigateToOnboarding: () -> Unit,
    onNavigateToAppLockPin: (AppLockPinMode) -> Unit,
    // PIN 입력 화면에서 돌아올 때 받은 결과. 스낵바로 알린 뒤 onAppLockPinResultShown으로 지운다
    appLockPinResult: AppLockPinResult?,
    onAppLockPinResultShown: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    // 자주 묻는 질문·개인정보처리방침을 앱 테마 색의 Custom Tabs로 연다.
    // 앱 테마를 바꾸면 다른 함수가 되는데 아래 LaunchedEffect(viewModel)는 다시 시작하지 않으므로,
    // 처음 값에 묶이지 않게 최신 함수를 읽는다
    val openWebPage by rememberUpdatedState(rememberWebPageOpener())
    val activity = LocalActivity.current

    // 권한 창이 떠 있는 동안 화면이 다시 만들어져도 무엇을 켜려 했는지 잃지 않게 저장한다
    var permissionTarget by rememberSaveable { mutableStateOf<NotificationTarget?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = permissionTarget ?: return@rememberLauncherForActivityResult
        permissionTarget = null
        // 거부 직후 rationale이 false면 "다시 묻지 않기" 상태라 시스템 창을 더 띄울 수 없다
        val canAskAgain = activity != null &&
            ActivityCompat.shouldShowRequestPermissionRationale(activity, POST_NOTIFICATIONS)
        viewModel.onIntent(
            SettingsIntent.NotificationPermissionResult(target, granted, canAskAgain)
        )
    }

    // 백업 파일 저장 위치와 복원할 파일을 시스템 파일 선택창(기기, 구글 드라이브 등)으로 고른다 (#124)
    val saveLocationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)
    ) { uri -> viewModel.onIntent(SettingsIntent.BackupSaveLocationPicked(uri?.toString())) }
    val backupFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> viewModel.onIntent(SettingsIntent.BackupFilePicked(uri?.toString())) }

    // 설정 앱에서 알림을 바꾸고 돌아올 수 있으므로 화면이 보일 때마다 다시 확인한다
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.onIntent(
            SettingsIntent.NotificationPermissionChecked(canPostNotifications(context))
        )
        // 휴대폰 화면 잠금과 지문 등록도 보안 설정에서 바꾸고 돌아올 수 있다 (#150)
        viewModel.onIntent(
            SettingsIntent.DeviceSecurityChecked(
                isDeviceSecure = isDeviceSecure(context),
                isBiometricAvailable = isBiometricAvailable(context)
            )
        )
    }

    LaunchedEffect(appLockPinResult) {
        appLockPinResult ?: return@LaunchedEffect
        viewModel.onIntent(SettingsIntent.AppLockPinFinished(appLockPinResult))
        onAppLockPinResultShown()
    }

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                SettingsSideEffect.NavigateToCategoryManage -> onNavigateToCategoryManage()

                SettingsSideEffect.NavigateToRecurringList -> onNavigateToRecurringList()

                SettingsSideEffect.NavigateToOssLicenses -> onNavigateToOssLicenses()

                SettingsSideEffect.NavigateToCardNotification -> onNavigateToCardNotification()

                SettingsSideEffect.NavigateToQuickRecord -> onNavigateToQuickRecord()

                SettingsSideEffect.NavigateToOnboarding -> onNavigateToOnboarding()

                is SettingsSideEffect.RequestNotificationPermission -> when {
                    // 그새 허용됐으면 바로 켠다
                    canPostNotifications(context) -> viewModel.onIntent(
                        SettingsIntent.NotificationPermissionResult(effect.target, true, true)
                    )

                    needsRuntimePermission(context) -> {
                        permissionTarget = effect.target
                        permissionLauncher.launch(POST_NOTIFICATIONS)
                    }

                    // 권한은 있는데 앱 알림이 꺼져 있다(또는 Android 12 이하). 설정 앱에서만 켤 수 있다
                    else -> viewModel.onIntent(
                        SettingsIntent.NotificationPermissionResult(effect.target, false, false)
                    )
                }

                SettingsSideEffect.OpenNotificationSettings -> openNotificationSettings(context)

                SettingsSideEffect.OpenContactEmail -> if (!openContactEmail(context)) {
                    viewModel.onIntent(SettingsIntent.ContactEmailUnavailable)
                }

                // 주소를 직접 보여 주고, 다른 앱에 붙여 넣을 수 있게 복사 버튼을 단다
                SettingsSideEffect.ShowContactEmailUnavailable -> launch {
                    val address = resources.getString(R.string.support_email)
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.contact_email_unavailable, address),
                        actionLabel = resources.getString(R.string.action_copy),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        copyToClipboard(
                            context,
                            resources.getString(R.string.settings_contact),
                            address
                        )
                    }
                }

                is SettingsSideEffect.OpenWebPage ->
                    if (!openWebPage(resources.getString(effect.page.urlRes))) {
                        viewModel.onIntent(SettingsIntent.BrowserUnavailable(effect.page))
                    }

                // 문의 메일과 같이 주소를 보여 주고 복사할 수 있게 한다
                is SettingsSideEffect.ShowBrowserUnavailable -> launch {
                    val url = resources.getString(effect.page.urlRes)
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(R.string.browser_unavailable, url),
                        actionLabel = resources.getString(R.string.action_copy),
                        duration = SnackbarDuration.Long
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        copyToClipboard(context, resources.getString(effect.page.titleRes), url)
                    }
                }

                is SettingsSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }

                is SettingsSideEffect.PickBackupSaveLocation ->
                    if (!launchSafely { saveLocationLauncher.launch(effect.fileName) }) {
                        launch {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.backup_save_failed)
                            )
                        }
                    }

                // 구글 드라이브 등은 JSON을 다른 형식으로 알리기도 해서 형식을 거르지 않는다.
                // 잘못 고른 파일은 검증에서 걸러 안내한다
                SettingsSideEffect.PickBackupFile ->
                    if (!launchSafely { backupFileLauncher.launch(arrayOf("*/*")) }) {
                        launch {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.backup_restore_failed)
                            )
                        }
                    }

                is SettingsSideEffect.NavigateToAppLockPin -> onNavigateToAppLockPin(effect.mode)

                SettingsSideEffect.OpenSecuritySettings -> openSecuritySettings(context)

                is SettingsSideEffect.ShowRestored -> launch {
                    snackbarHostState.showSnackbar(
                        resources.getString(R.string.backup_restored, effect.transactionCount)
                    )
                }
            }
        }
    }

    SettingsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

/** Android 13+ 권한이 있고 사용자가 앱 알림을 꺼 두지 않았다 */
private fun canPostNotifications(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled()

/** Android 13+에서 아직 알림 권한을 받지 않았다 */
private fun needsRuntimePermission(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(context, POST_NOTIFICATIONS) !=
        PackageManager.PERMISSION_GRANTED

/** 이 앱의 시스템 알림 설정 화면 */
private fun openNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    context.startActivity(intent)
}

/**
 * 문의 메일 작성 화면을 연다. 받는 주소·제목과, 문제를 재현하는 데 필요한 앱·기기 정보를 미리 채운다.
 *
 * 설치된 메일 앱이 없으면 false. Android 11+에서는 `resolveActivity`가 `<queries>` 선언 없이는 늘 null이라,
 * 먼저 확인하지 않고 실행해 본 뒤 예외로 판단한다.
 */
private fun openContactEmail(context: Context): Boolean {
    val address = context.getString(R.string.support_email)
    val body = context.getString(
        R.string.contact_email_body,
        BuildConfig.VERSION_NAME,
        BuildConfig.VERSION_CODE,
        "${Build.MANUFACTURER} ${Build.MODEL}",
        Build.VERSION.RELEASE,
        Build.VERSION.SDK_INT
    )
    val subject = context.getString(R.string.contact_email_subject)
    // Gmail은 ACTION_SENDTO의 제목·본문 extra를 무시하고 mailto URI의 query만 읽는다.
    // 다른 메일 앱은 extra를 읽기도 해서 둘 다 넣는다. 주소의 "+"는 공백으로 해석되지 않게 인코딩한다
    val uri = "mailto:${Uri.encode(address)}" +
        "?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}"
    val intent = Intent(Intent.ACTION_SENDTO, uri.toUri())
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
        .putExtra(Intent.EXTRA_SUBJECT, subject)
        .putExtra(Intent.EXTRA_TEXT, body)
    return try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}

/** GitHub Pages 문서의 주소 */
private val WebPage.urlRes: Int
    get() = when (this) {
        WebPage.FAQ -> R.string.faq_url
        WebPage.PRIVACY_POLICY -> R.string.privacy_policy_url
    }

/** 주소를 복사할 때 클립보드에 붙는 이름. 설정 목록의 항목 이름과 같다 */
private val WebPage.titleRes: Int
    get() = when (this) {
        WebPage.FAQ -> R.string.settings_faq
        WebPage.PRIVACY_POLICY -> R.string.settings_privacy_policy
    }

/** Android 13+는 복사하면 시스템이 알림을 띄워 주므로 따로 안내하지 않는다 */
private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

/** 시스템 파일 선택창을 연다. 열 수 있는 앱이 없으면(일부 기기에서 문서 UI를 끈 경우) false */
private inline fun launchSafely(launch: () -> Unit): Boolean = try {
    launch()
    true
} catch (e: ActivityNotFoundException) {
    false
}

private const val POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"

/** 백업 파일 형식. 저장 위치 선택창이 파일 이름 확장자를 .json으로 맞춘다 */
private const val BACKUP_MIME_TYPE = "application/json"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    // 다이얼로그 표시 여부는 화면 안에서만 쓰는 UI 상태라 ViewModel에 두지 않는다
    var showCurrencyDialog by rememberSaveable { mutableStateOf(false) }
    var showThemeDialog by rememberSaveable { mutableStateOf(false) }
    var showTimeDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.settings_title)) })
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        // 아래쪽 시스템 바 여백은 하단 탭 바가 이미 처리하므로 좌우(가로 화면의 옆쪽 내비게이션 바)만 둔다.
        // 아래쪽까지 넣으면 탭 바 위에 내비게이션 바 높이만큼 빈 띠가 생겨 항목이 그 위에서 잘린다 (#293)
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        // 설정 묶음(일반·알림·데이터·보안·도움말·앱 정보)을 위에서부터 쌓는다. 묶음 사이에만 구분선을 둔다
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            SettingsSection(
                title = stringResource(R.string.settings_section_general),
                showDivider = false
            ) {
                GeneralItems(
                    state = state,
                    onIntent = onIntent,
                    onCurrencyClick = { showCurrencyDialog = true },
                    onThemeClick = { showThemeDialog = true }
                )
            }
            NotificationSection(
                settings = state.notification,
                isLoaded = state.isNotificationLoaded,
                isBlocked = state.isNotificationBlocked,
                onIntent = onIntent,
                onTimeClick = { showTimeDialog = true }
            )
            SettingsSection(title = stringResource(R.string.settings_section_data)) {
                DataItems(isWorking = state.isBackupWorking, onIntent = onIntent)
            }
            SettingsSection(title = stringResource(R.string.settings_section_security)) {
                SecurityItems(state = state, onIntent = onIntent)
            }
            SettingsSection(title = stringResource(R.string.settings_section_help)) {
                // 위젯·타일·바로가기·카드 결제 알림은 앱 안에서 소개하는 곳이 없어 도움말 맨 위에 둔다 (#247)
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_quick_record)) },
                    modifier = Modifier.clickable { onIntent(SettingsIntent.QuickRecordClicked) }
                )
                // 문의하기 전에 스스로 답을 찾을 수 있게 위쪽에 둔다
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_faq)) },
                    modifier = Modifier.clickable { onIntent(SettingsIntent.FaqClicked) }
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_replay_onboarding)) },
                    modifier = Modifier.clickable {
                        onIntent(SettingsIntent.ReplayOnboardingClicked)
                    }
                )
                // 주소는 메일 작성 화면에 채워지므로 목록에는 보이지 않는다. 메일 앱이 없을 때만 스낵바로 알려 준다
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_contact)) },
                    modifier = Modifier.clickable { onIntent(SettingsIntent.ContactClicked) }
                )
            }
            SettingsSection(title = stringResource(R.string.settings_section_app_info)) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_app_version)) },
                    trailingContent = {
                        Text(text = state.appVersion, style = MaterialTheme.typography.bodyLarge)
                    }
                )
                // 출처를 밝히는 정보 항목이라 누를 수 없다(안내 페이지 주소가 바뀌면 링크가 깨지므로 연결하지 않음)
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_rate_source)) },
                    trailingContent = {
                        Text(
                            text = stringResource(R.string.rate_source_name),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.settings_privacy_policy)) },
                    modifier = Modifier.clickable { onIntent(SettingsIntent.PrivacyPolicyClicked) }
                )
                ListItem(
                    headlineContent = { Text(stringResource(R.string.oss_licenses_title)) },
                    modifier = Modifier.clickable { onIntent(SettingsIntent.OssLicensesClicked) }
                )
            }
            // 다른 묶음 끝은 구분선 위 여백(8dp)이 있어, 마지막 묶음 끝도 같은 간격을 두고 탭 바와 떨어지게 한다 (#293)
            Spacer(Modifier.height(SECTION_END_SPACING))
        }
    }

    if (state.isPermissionSettingsDialogVisible) {
        AlertDialog(
            onDismissRequest = { onIntent(SettingsIntent.PermissionSettingsDialogDismissed) },
            title = { Text(stringResource(R.string.settings_notification_permission_title)) },
            text = { Text(stringResource(R.string.settings_notification_permission_text)) },
            confirmButton = {
                TextButton(onClick = { onIntent(SettingsIntent.OpenNotificationSettingsClicked) }) {
                    Text(stringResource(R.string.settings_notification_open_settings))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { onIntent(SettingsIntent.PermissionSettingsDialogDismissed) }
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    state.restoreConfirm?.let { summary ->
        RestoreConfirmDialog(
            summary = summary,
            isWorking = state.isBackupWorking,
            onIntent = onIntent
        )
    }

    if (showTimeDialog) {
        ReminderTimeDialog(
            initialTime = state.notification.reminderTime,
            onConfirm = { time ->
                onIntent(SettingsIntent.ReminderTimeSelected(time))
                showTimeDialog = false
            },
            onDismiss = { showTimeDialog = false }
        )
    }

    if (showCurrencyDialog) {
        DefaultCurrencyDialog(
            selected = state.defaultCurrency,
            options = state.foreignCurrencyOptions,
            exchangeRates = state.exchangeRates,
            onSelect = { code ->
                onIntent(SettingsIntent.DefaultCurrencySelected(code))
                showCurrencyDialog = false
            },
            onDismiss = { showCurrencyDialog = false }
        )
    }

    if (showThemeDialog) {
        ThemeModeDialog(
            selected = state.themeMode,
            onSelect = { mode ->
                onIntent(SettingsIntent.ThemeModeSelected(mode))
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }
}

/** 일반 묶음: 카테고리 관리, 기본 통화, 화면 테마 */
@Composable
private fun GeneralItems(
    state: SettingsUiState,
    onIntent: (SettingsIntent) -> Unit,
    onCurrencyClick: () -> Unit,
    onThemeClick: () -> Unit
) {
    ListItem(
        // 제목만으로 뜻이 전해지는 항목은 보조 설명을 두지 않는다 (#227)
        headlineContent = { Text(stringResource(R.string.category_manage_title)) },
        modifier = Modifier.clickable { onIntent(SettingsIntent.CategoryManageClicked) }
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.recurring_title)) },
        modifier = Modifier.clickable { onIntent(SettingsIntent.RecurringClicked) }
    )
    ListItem(
        // 무엇에 쓰이는 통화인지는 고를 때 대화상자에서 알려 준다 (#227)
        headlineContent = { Text(stringResource(R.string.settings_default_currency)) },
        trailingContent = {
            Text(
                text = state.defaultCurrency
                    ?: stringResource(R.string.transaction_currency_krw),
                style = MaterialTheme.typography.bodyLarge
            )
        },
        modifier = Modifier.clickable(onClick = onCurrencyClick)
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_theme)) },
        trailingContent = {
            Text(
                text = stringResource(state.themeMode.labelRes),
                style = MaterialTheme.typography.bodyLarge
            )
        },
        modifier = Modifier.clickable(onClick = onThemeClick)
    )
}

/**
 * 데이터 묶음: 백업 파일 만들기, 백업에서 복원 (#124).
 *
 * 만들기·읽기·복원 중에는 두 항목을 누를 수 없게 하고 아래에 진행 막대를 보여 준다.
 */
@Composable
private fun DataItems(isWorking: Boolean, onIntent: (SettingsIntent) -> Unit) {
    // 누를 수 없는 동안은 비활성 항목처럼 흐리게 보인다
    val itemModifier = Modifier.alpha(if (isWorking) DISABLED_ALPHA else 1f)
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_backup_create)) },
        supportingContent = { Text(stringResource(R.string.settings_backup_create_description)) },
        modifier = Modifier
            .clickable(enabled = !isWorking) { onIntent(SettingsIntent.CreateBackupClicked) }
            .then(itemModifier)
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.settings_backup_restore)) },
        supportingContent = { Text(stringResource(R.string.settings_backup_restore_description)) },
        modifier = Modifier
            .clickable(enabled = !isWorking) { onIntent(SettingsIntent.RestoreBackupClicked) }
            .then(itemModifier)
    )
    if (isWorking) {
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        )
    }
}

/**
 * 보안 묶음: 앱 잠금, PIN 변경, 지문으로 잠금 해제 (#150).
 *
 * 휴대폰 화면 잠금이 없으면 PIN을 잊었을 때 본인을 확인할 방법이 없어 켜지 못하게 하고,
 * 휴대폰 보안 설정으로 가는 버튼을 보여 준다. 앱이 휴대폰 잠금을 대신 정할 수는 없다
 */
@Composable
private fun SecurityItems(state: SettingsUiState, onIntent: (SettingsIntent) -> Unit) {
    SwitchItem(
        title = stringResource(R.string.settings_app_lock),
        // 제목으로 뜻이 전해져 설명은 두지 않는다. 휴대폰 잠금이 필요한 이유와 캡처가 막히는 것은 ⓘ로 알린다 (#227).
        // Android 12 이하는 최근 앱 화면을 가리려면 화면 보안을 켜야 해 스크린샷도 막힌다(MainActivity)
        info = {
            InfoTooltipButton(
                text = stringResource(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        R.string.settings_app_lock_info
                    } else {
                        R.string.settings_app_lock_info_blocks_screenshot
                    }
                ),
                contentDescription = stringResource(R.string.settings_app_lock_info_description)
            )
        },
        checked = state.appLock.enabled,
        enabled = !state.isAppLockBlocked,
        onCheckedChange = { onIntent(SettingsIntent.AppLockToggled(it)) }
    )
    if (state.isAppLockBlocked) {
        // 고장이 아니라 켜기 전에 갖출 조건이라 오류 색 대신 회색으로 알린다.
        // 빨간 글씨는 켜 두었는데 동작하지 않는 문제(알림 꺼짐 등)에만 쓴다 (#227)
        Text(
            text = stringResource(R.string.settings_app_lock_needs_device_lock),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        TextButton(
            onClick = { onIntent(SettingsIntent.OpenSecuritySettingsClicked) },
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(stringResource(R.string.settings_open_security_settings))
        }
    }
    if (state.appLock.enabled) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.app_lock_change_title)) },
            modifier = Modifier.clickable { onIntent(SettingsIntent.ChangePinClicked) }
        )
    }
    if (state.isBiometricOptionVisible) {
        SwitchItem(
            title = stringResource(R.string.settings_app_lock_biometric),
            checked = state.appLock.biometricEnabled,
            onCheckedChange = { onIntent(SettingsIntent.BiometricToggled(it)) }
        )
    }
}

/**
 * 백업으로 바꾸기 전에 묻는 대화상자. 카테고리 삭제 확인처럼 위험한 동작 버튼은 오류 색으로 쓴다.
 *
 * 복원 중에는 두 버튼을 막고 바깥을 눌러도 닫히지 않는다(두 번 눌러 복원이 두 번 도는 일 방지).
 */
@Composable
private fun RestoreConfirmDialog(
    summary: BackupSummary,
    isWorking: Boolean,
    onIntent: (SettingsIntent) -> Unit
) {
    val message = summary.createdAt?.let { createdAt ->
        // 백업을 만든 날짜는 이 기기의 시간대와 언어 형식으로 보여 준다
        val date = createdAt.atZone(ZoneId.systemDefault()).toLocalDate()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
        stringResource(R.string.backup_restore_confirm_message, date, summary.transactionCount)
    } ?: stringResource(R.string.backup_restore_confirm_message_no_date, summary.transactionCount)

    AlertDialog(
        onDismissRequest = { if (!isWorking) onIntent(SettingsIntent.RestoreCancelled) },
        title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
        text = {
            Column {
                Text(message)
                if (isWorking) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onIntent(SettingsIntent.RestoreConfirmed) },
                enabled = !isWorking
            ) {
                Text(
                    text = stringResource(R.string.backup_restore_action),
                    // 글자색을 직접 주면 비활성 색이 적용되지 않으므로 같은 오류 색을 흐리게 쓴다
                    color = MaterialTheme.colorScheme.error.copy(
                        alpha = if (isWorking) DISABLED_ALPHA else 1f
                    )
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onIntent(SettingsIntent.RestoreCancelled) },
                enabled = !isWorking
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

/**
 * 설정 묶음 하나: 구분선 → 제목 → 항목.
 *
 * 구분선은 묶음 사이에만 두므로 첫 묶음은 [showDivider]를 false로 준다. 마지막 묶음 아래에는 그리지 않는다.
 * 여백은 앞 묶음 마지막 항목 → 구분선 8dp, 구분선 → 제목 16dp, 제목 → 첫 항목 8dp다
 */
@Composable
private fun SettingsSection(
    title: String,
    showDivider: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    Column {
        if (showDivider) {
            // 색은 직접 정하지 않고 테마 색을 써서 라이트·다크 모두 흐린 선으로 보이게 한다
            HorizontalDivider(
                modifier = Modifier.padding(top = SECTION_END_SPACING),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
        SectionHeader(title)
        content()
    }
}

/** 설정 묶음 제목 */
@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
            // 스크린리더가 묶음 단위로 건너뛸 수 있게 제목으로 표시한다
            .semantics { heading() }
    )
}

/** 기록 리마인더·알림 시간·예산 알림. 행 전체를 눌러도 스위치가 바뀐다 */
@Composable
private fun NotificationSection(
    settings: NotificationSettings,
    isLoaded: Boolean,
    isBlocked: Boolean,
    onIntent: (SettingsIntent) -> Unit,
    onTimeClick: () -> Unit
) {
    SettingsSection(title = stringResource(R.string.settings_section_notification)) {
        NotificationItems(settings, isLoaded, isBlocked, onIntent, onTimeClick)
    }
}

@Composable
private fun NotificationItems(
    settings: NotificationSettings,
    isLoaded: Boolean,
    isBlocked: Boolean,
    onIntent: (SettingsIntent) -> Unit,
    onTimeClick: () -> Unit
) {
    // 켜 두었는데 시스템에서 막혀 있으면 눌러서 설정 앱으로 갈 수 있게 알린다
    if (isBlocked) {
        val blockedText = stringResource(R.string.settings_notification_blocked)
        Text(
            // 단어 중간에서 줄이 바뀌지 않게 띄어쓰기에서만 바꾸고, 스크린리더에는 원래 문장을 준다.
            // 누르기 동작은 남기도록 clickable 안쪽에서 글자 의미만 바꾼다
            text = remember(blockedText) { blockedText.withLineBreaksOnlyAtSpaces() },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) {
                    onIntent(SettingsIntent.OpenNotificationSettingsClicked)
                }
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clearAndSetSemantics { text = AnnotatedString(blockedText) }
        )
    }
    SwitchItem(
        title = stringResource(R.string.settings_reminder),
        description = stringResource(R.string.settings_reminder_description),
        checked = settings.reminderEnabled,
        onCheckedChange = { onIntent(SettingsIntent.ReminderToggled(it)) }
    )
    val timeText = remember(settings.reminderTime) {
        settings.reminderTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    }
    // 리마인더가 꺼져 있으면 시간은 의미가 없으므로 행을 숨기고, 켜면 아래로 펼쳐 보여 준다 (#241).
    // 저장된 값을 읽기 전에는 그리지 않는다. 읽는 순간 켜져 있으면 처음부터 보이는 상태로 시작해
    // 화면에 들어올 때는 움직이지 않고, 직접 켜고 끌 때만 펼쳐지고 접힌다
    if (isLoaded) {
        AnimatedVisibility(
            visible = settings.reminderEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            ListItem(
                headlineContent = { Text(stringResource(R.string.settings_reminder_time)) },
                trailingContent = {
                    Text(text = timeText, style = MaterialTheme.typography.bodyLarge)
                },
                modifier = Modifier.clickable(onClick = onTimeClick)
            )
        }
    }
    SwitchItem(
        title = stringResource(R.string.settings_budget_alert),
        description = stringResource(R.string.settings_budget_alert_description),
        checked = settings.budgetAlertEnabled,
        onCheckedChange = { onIntent(SettingsIntent.BudgetAlertToggled(it)) }
    )
    // 다른 항목과 맞춰 무엇을 보여 주는지는 설명 줄에 두고, ⓘ는 사용법만 알린다 (#261, #276)
    SwitchItem(
        title = stringResource(R.string.settings_status_bar),
        description = stringResource(R.string.settings_status_bar_description),
        info = {
            InfoTooltipButton(
                text = stringResource(R.string.settings_status_bar_info),
                contentDescription = stringResource(R.string.settings_status_bar_info_description)
            )
        },
        checked = settings.statusBarEnabled,
        onCheckedChange = { onIntent(SettingsIntent.StatusBarToggled(it)) }
    )
    ListItem(
        headlineContent = { Text(stringResource(R.string.card_notification_title)) },
        supportingContent = {
            Text(stringResource(R.string.settings_card_notification_description))
        },
        modifier = Modifier.clickable { onIntent(SettingsIntent.CardNotificationClicked) }
    )
}

@Composable
private fun SwitchItem(
    title: String,
    description: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    // 제목 바로 뒤에 붙일 ⓘ 아이콘. 아이콘은 따로 눌리므로 스위치가 바뀌지 않는다
    info: (@Composable () -> Unit)? = null
) {
    // 누를 수 없으면 글자와 스위치를 비활성 항목처럼 흐리게 한다.
    // ⓘ는 행이 왜 꺼져 있는지 알려 주는 곳이라 흐리게 하지 않는다 (#227)
    val contentAlpha = Modifier.alpha(if (enabled) 1f else DISABLED_ALPHA)
    ListItem(
        headlineContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = contentAlpha)
                info?.invoke()
            }
        },
        supportingContent = description?.let { { Text(it, modifier = contentAlpha) } },
        // 행 전체가 클릭을 받으므로 Switch 자체의 클릭은 끈다
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = contentAlpha
            )
        },
        modifier = Modifier.toggleable(
            value = checked,
            enabled = enabled,
            onValueChange = onCheckedChange,
            role = Role.Switch
        )
    )
}

/** 시·분을 고르는 다이얼로그. 12/24시간 표시는 기기 설정을 따른다 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimeDialog(
    initialTime: LocalTime,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = DateFormat.is24HourFormat(context)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_reminder_time)) },
        text = { TimePicker(state = pickerState, colors = reminderTimePickerColors()) },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(LocalTime.of(pickerState.hour, pickerState.minute)) }
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/** 고른 시·분 칸과 오전·오후를 앱의 다른 선택 버튼과 같은 색으로 맞춘다. 기본값은 민트색과 파란색이다 (#355) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun reminderTimePickerColors(): TimePickerColors = TimePickerDefaults.colors(
    timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    timeSelectorSelectedContentColor = MaterialTheme.colorScheme.primary,
    periodSelectorSelectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    periodSelectorSelectedContentColor = MaterialTheme.colorScheme.primary
)

private const val DISABLED_ALPHA = 0.38f

// 묶음 끝 여백. 구분선 위와 마지막 묶음 아래에 같이 써서 묶음 끝 간격을 맞춘다
private val SECTION_END_SPACING = 8.dp

/** 원화와 저장된 환율 통화 중 하나를 고르는 다이얼로그. 고르면 바로 적용하고 닫는다 */
@Composable
private fun DefaultCurrencyDialog(
    selected: String?,
    options: List<String>,
    exchangeRates: List<ExchangeRate>,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val krwLabel = stringResource(R.string.transaction_currency_krw)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_default_currency)) },
        text = {
            Column {
                // 홈 합계나 이미 기록한 내역의 통화가 바뀌는 것으로 오해하지 않게, 고를 때 쓰임을 알린다 (#227)
                Text(
                    text = stringResource(R.string.settings_default_currency_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Column(
                    modifier = Modifier
                        .selectableGroup()
                        .verticalScroll(rememberScrollState())
                ) {
                    RadioOption(label = krwLabel, selected = selected == null) { onSelect(null) }
                    options.forEach { code ->
                        val name = exchangeRates.find { it.currencyCode == code }?.currencyName
                        RadioOption(
                            label = if (name == null) code else "$code · $name",
                            selected = code == selected
                        ) { onSelect(code) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/** 시스템·라이트·다크 중 하나를 고르는 다이얼로그. 고르면 바로 적용하고 닫는다 */
@Composable
private fun ThemeModeDialog(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_theme)) },
        text = {
            Column(modifier = Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    RadioOption(
                        label = stringResource(mode.labelRes),
                        selected = mode == selected
                    ) { onSelect(mode) }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

private val ThemeMode.labelRes: Int
    @StringRes get() = when (this) {
        ThemeMode.SYSTEM -> R.string.settings_theme_system
        ThemeMode.LIGHT -> R.string.settings_theme_light
        ThemeMode.DARK -> R.string.settings_theme_dark
    }

/** 다이얼로그 안의 라디오 선택지 한 줄 */
@Composable
private fun RadioOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 행 전체가 클릭을 받으므로 RadioButton 자체의 클릭은 끈다
        RadioButton(selected = selected, onClick = null)
        Text(text = label, modifier = Modifier.padding(start = 12.dp))
    }
}

private val previewUsd = ExchangeRate(
    currencyCode = "USD",
    currencyName = "미국 달러",
    unit = 1,
    baseRate = BigDecimal("1450.5"),
    rateDate = LocalDate.of(2026, 11, 13),
    updatedAt = Instant.parse("2026-11-13T03:00:00Z")
)

@Preview(name = "설정", uiMode = Configuration.UI_MODE_NIGHT_NO, heightDp = 1400)
@Preview(name = "설정 · 다크", uiMode = Configuration.UI_MODE_NIGHT_YES, heightDp = 1400)
@Preview(name = "설정 · 글꼴 2배", fontScale = 2f)
@Composable
private fun SettingsScreenPreview() {
    CashNoteTheme {
        SettingsScreen(
            state = SettingsUiState(
                defaultCurrency = "USD",
                exchangeRates = listOf(previewUsd),
                notification = NotificationSettings(
                    reminderEnabled = true,
                    reminderTime = LocalTime.of(21, 30)
                ),
                isNotificationLoaded = true,
                appVersion = "1.0"
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "복원 확인 다이얼로그", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "복원 확인 다이얼로그 · 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RestoreConfirmDialogPreview() {
    CashNoteTheme {
        RestoreConfirmDialog(
            summary = BackupSummary(Instant.parse("2026-12-10T12:00:00Z"), 120, 11),
            isWorking = false,
            onIntent = {}
        )
    }
}

@Preview(name = "복원 확인 다이얼로그 · 복원 중", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun RestoreConfirmDialogWorkingPreview() {
    CashNoteTheme {
        RestoreConfirmDialog(
            summary = BackupSummary(null, 120, 11),
            isWorking = true,
            onIntent = {}
        )
    }
}

@Preview(name = "알림 시간 다이얼로그", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ReminderTimeDialogPreview() {
    CashNoteTheme {
        ReminderTimeDialog(initialTime = LocalTime.of(21, 0), onConfirm = {}, onDismiss = {})
    }
}

@Preview(name = "기본 통화 다이얼로그", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DefaultCurrencyDialogPreview() {
    CashNoteTheme {
        DefaultCurrencyDialog(
            selected = "USD",
            options = listOf("JPY", "USD"),
            exchangeRates = listOf(previewUsd),
            onSelect = {},
            onDismiss = {}
        )
    }
}

@Preview(name = "화면 테마 다이얼로그", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ThemeModeDialogPreview() {
    CashNoteTheme {
        ThemeModeDialog(selected = ThemeMode.SYSTEM, onSelect = {}, onDismiss = {})
    }
}
