package com.namhs.cashnote.presentation.cardnotification

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.data.notification.CardNotificationListener
import com.namhs.cashnote.presentation.component.withLineBreaksOnlyAtSpaces
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import kotlinx.coroutines.launch

/** ViewModel과 [CardNotificationSettingsScreen]을 연결한다 */
@Composable
fun CardNotificationSettingsRoute(
    onBack: () -> Unit,
    viewModel: CardNotificationSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current

    // 알림 접근 설정에서 허용하거나 거두고 돌아올 수 있으므로 화면이 보일 때마다 다시 확인한다.
    // 들어오는 화면은 전환 애니메이션이 끝나야 RESUMED가 되므로, 전환이 시작될 때인 ON_START에서 먼저 확인한다.
    // 설정 창이 화면을 다 덮지 않으면(분할 화면 등) 돌아와도 ON_START가 오지 않아 ON_RESUME에서도 확인한다 (#240)
    val checkNotificationAccess = {
        viewModel.onIntent(
            CardNotificationSettingsIntent.NotificationAccessChecked(hasNotificationAccess(context))
        )
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { checkNotificationAccess() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { checkNotificationAccess() }

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                CardNotificationSettingsSideEffect.NavigateBack -> onBack()

                CardNotificationSettingsSideEffect.OpenNotificationAccessSettings ->
                    if (!openNotificationAccessSettings(context)) {
                        launch {
                            snackbarHostState.showSnackbar(
                                resources.getString(R.string.card_notification_settings_unavailable)
                            )
                        }
                    }

                is CardNotificationSettingsSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }
            }
        }
    }

    CardNotificationSettingsScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

/** 시스템 설정에서 이 앱의 알림 접근을 허용했다 */
private fun hasNotificationAccess(context: Context): Boolean =
    context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

/**
 * 알림 접근 설정 화면을 연다. Android 11+는 이 앱의 항목으로 바로 가고, 그 아래나 기기가 막아 두었으면 목록으로 간다.
 * 둘 다 열 수 없으면 false
 */
private fun openNotificationAccessSettings(context: Context): Boolean {
    val intents = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            add(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, CardNotificationListener::class.java).flattenToString()
                )
            )
        }
        add(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
    return intents.any { intent ->
        try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardNotificationSettingsScreen(
    state: CardNotificationSettingsUiState,
    onIntent: (CardNotificationSettingsIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.card_notification_title)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(CardNotificationSettingsIntent.BackClicked) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_navigate_back)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // 행 전체가 클릭을 받으므로 Switch 자체의 클릭은 끈다.
            // 켜짐·꺼짐은 스위치가 보여 주고 스크린리더도 스위치 상태로 읽으므로 보조 문구를 두지 않는다 (#227).
            // 저장된 값을 읽기 전에는 스위치를 그리지 않고 누를 수도 없게 한다 (#240)
            val enabled = state.enabled
            ListItem(
                headlineContent = { Text(stringResource(R.string.card_notification_toggle)) },
                trailingContent = enabled?.let { { Switch(checked = it, onCheckedChange = null) } },
                modifier = Modifier.toggleable(
                    value = enabled == true,
                    enabled = enabled != null,
                    onValueChange = { onIntent(CardNotificationSettingsIntent.Toggled(it)) },
                    role = Role.Switch
                )
            )
            // 켜 두었는데 알림 접근이 없으면 스위치만으로는 알 수 없으니, 눌러서 허용하러 갈 수 있게 알린다.
            // 실제로 동작하지 않는 상태라 오류 색으로 한 번만 알린다
            if (state.needsNotificationAccess) {
                val accessText = stringResource(R.string.card_notification_access_needed)
                Text(
                    // 단어 중간에서 줄이 바뀌지 않게 띄어쓰기에서만 바꾸고, 스크린리더에는 원래 문장을 준다.
                    // 누르기 동작은 남기도록 clickable 안쪽에서 글자 의미만 바꾼다
                    text = remember(accessText) { accessText.withLineBreaksOnlyAtSpaces() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .clickable(role = Role.Button) {
                            onIntent(CardNotificationSettingsIntent.OpenNotificationAccessClicked)
                        }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .clearAndSetSemantics { text = AnnotatedString(accessText) }
                )
            }
            // 제목·스위치보다 한 단계 작은 회색 글씨로 위계를 나눈다 (#227).
            // 세 줄짜리 문장이라 "기" / "록"처럼 단어 중간에서 끊기지 않게 띄어쓰기에서만 줄을 바꾸고,
            // 스크린리더에는 보이지 않는 문자가 없는 원래 문장을 준다
            val description = stringResource(R.string.card_notification_description)
            Text(
                text = remember(description) { description.withLineBreaksOnlyAtSpaces() },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .clearAndSetSemantics { text = AnnotatedString(description) }
            )
            // 앱에서 꺼도 시스템의 알림 접근은 남아 있다. 거두고 싶으면 여기서 설정으로 간다.
            // 권한을 거두려는 사람이 쓰는 곳이라 행동 대신 상태("허용됨")를 보여 주고,
            // 꺼도 권한이 남는다는 점은 숨기지 않고 한 줄로 바로 보여 준다 (#227)
            if (state.hasNotificationAccess == true) {
                ListItem(
                    headlineContent = {
                        Text(stringResource(R.string.card_notification_access_title))
                    },
                    supportingContent = {
                        Text(stringResource(R.string.card_notification_access_stays))
                    },
                    trailingContent = {
                        Text(
                            text = stringResource(R.string.card_notification_access_granted),
                            style = MaterialTheme.typography.bodyLarge
                        )
                    },
                    modifier = Modifier.clickable {
                        onIntent(CardNotificationSettingsIntent.OpenNotificationAccessClicked)
                    }
                )
            }
        }
    }

    if (state.isDisclosureVisible) {
        DisclosureDialog(onIntent)
    }
}

/** 켜기 전에 읽는 알림·저장하는 값·하지 않는 일을 알리고 동의를 받는다(Play 사용자 데이터 정책의 공개와 동의) */
@Composable
private fun DisclosureDialog(onIntent: (CardNotificationSettingsIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(CardNotificationSettingsIntent.DisclosureDismissed) },
        title = { Text(stringResource(R.string.card_notification_disclosure_title)) },
        text = { Text(stringResource(R.string.card_notification_disclosure_text)) },
        confirmButton = {
            TextButton(onClick = { onIntent(CardNotificationSettingsIntent.DisclosureAccepted) }) {
                Text(stringResource(R.string.card_notification_disclosure_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(CardNotificationSettingsIntent.DisclosureDismissed) }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Preview(showBackground = true)
@Composable
private fun CardNotificationSettingsScreenPreview() {
    CashNoteTheme {
        CardNotificationSettingsScreen(
            state = CardNotificationSettingsUiState(enabled = true, hasNotificationAccess = false),
            onIntent = {}
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DisclosureDialogPreview() {
    CashNoteTheme {
        CardNotificationSettingsScreen(
            state = CardNotificationSettingsUiState(isDisclosureVisible = true),
            onIntent = {}
        )
    }
}
