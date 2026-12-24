package com.namhs.cashnote.presentation.quickrecord

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.AccessibilityManager
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.withLineBreaksOnlyAtSpaces
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.presentation.tile.AddTransactionTileRequest
import com.namhs.cashnote.presentation.widget.ExpenseWidgetPinning
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 다시 시도하거나 직접 추가하라는 두세 줄짜리 오류 안내를 보여 주는 시간.
 * 기본 짧게(약 4초)는 다 읽기 빠듯하고 길게(약 10초)는 사라지지 않는다고 느낄 수 있어 그 사이로 둔다
 */
private const val LONG_MESSAGE_MILLIS = 7_000L

/** ViewModel과 [QuickRecordScreen]을 연결한다 */
@Composable
fun QuickRecordRoute(
    onBack: () -> Unit,
    onNavigateToCardNotification: () -> Unit,
    viewModel: QuickRecordViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val resources = LocalResources.current
    val accessibilityManager = LocalAccessibilityManager.current

    // 홈 앱을 바꾸고 돌아올 수 있으므로 화면이 보일 때마다 다시 확인한다
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.onIntent(
            QuickRecordIntent.CapabilitiesChecked(
                isWidgetPinSupported = ExpenseWidgetPinning.isSupported(context),
                isTileRequestSupported = AddTransactionTileRequest.isSupported()
            )
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                QuickRecordSideEffect.NavigateBack -> onBack()

                QuickRecordSideEffect.NavigateToCardNotification -> onNavigateToCardNotification()

                QuickRecordSideEffect.RequestPinWidget -> viewModel.onIntent(
                    QuickRecordIntent.WidgetRequested(ExpenseWidgetPinning.request(context))
                )

                QuickRecordSideEffect.RequestAddTile ->
                    if (AddTransactionTileRequest.isSupported()) {
                        AddTransactionTileRequest.request(context) {
                            viewModel.onIntent(QuickRecordIntent.TileRequestFinished(it))
                        }
                    }

                QuickRecordSideEffect.ShowTileAlreadyAdded -> launch {
                    snackbarHostState.showSnackbar(
                        resources.getString(
                            R.string.quick_record_tile_already_added,
                            resources.getString(R.string.tile_new_transaction)
                        )
                    )
                }

                QuickRecordSideEffect.ShowTileFailed -> launch {
                    snackbarHostState.showLongMessage(
                        resources.getString(R.string.quick_record_tile_failed),
                        accessibilityManager
                    )
                }

                QuickRecordSideEffect.ShowWidgetFailed -> launch {
                    snackbarHostState.showLongMessage(
                        resources.getString(R.string.quick_record_widget_failed),
                        accessibilityManager
                    )
                }
            }
        }
    }

    QuickRecordScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

/**
 * [LONG_MESSAGE_MILLIS] 동안 보여 주고 닫는다. 스낵바는 짧게·길게·계속만 고를 수 있어 계속으로 띄운 뒤 직접 닫는다.
 * 기본 스낵바처럼 접근성 기능을 쓰는 사람에게는 시스템이 권하는 만큼 더 오래 보여 준다
 */
private suspend fun SnackbarHostState.showLongMessage(
    message: String,
    accessibilityManager: AccessibilityManager?
) {
    val millis = accessibilityManager?.calculateRecommendedTimeoutMillis(
        originalTimeoutMillis = LONG_MESSAGE_MILLIS,
        containsIcons = false,
        containsText = true,
        containsControls = false
    ) ?: LONG_MESSAGE_MILLIS
    withTimeoutOrNull(millis) { showSnackbar(message, duration = SnackbarDuration.Indefinite) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickRecordScreen(
    state: QuickRecordUiState,
    onIntent: (QuickRecordIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_quick_record)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(QuickRecordIntent.BackClicked) }) {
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
            Text(
                text = stringResource(R.string.quick_record_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            // 제목은 기능의 종류로 두고, 위젯 목록·타일 편집에서 찾아야 하는 실제 이름은 설명에 넣는다.
            // 왼쪽 아이콘으로 어떤 기능인지 한눈에 구분하게 한다. 타일은 빠른 설정 편집에서 찾아야 하는
            // 실제 타일 아이콘을 보여 준다
            AddableQuickRecordItem(
                iconRes = R.drawable.ic_widgets,
                title = stringResource(R.string.quick_record_widget_title),
                description = stringResource(
                    R.string.quick_record_widget_description,
                    stringResource(R.string.widget_expense_name)
                ),
                isSupported = state.isWidgetPinSupported,
                actionLabel = stringResource(R.string.quick_record_add_widget),
                manualGuide = stringResource(R.string.quick_record_widget_manual),
                onClick = { onIntent(QuickRecordIntent.AddWidgetClicked) }
            )
            AddableQuickRecordItem(
                iconRes = R.drawable.ic_tile_app,
                // 타일 아이콘은 24dp를 위아래로 꽉 채워 그려져 다른 아이콘보다 커 보이고 위로 솟아 보인다. 조금 줄여 맞춘다
                iconInset = 2.dp,
                title = stringResource(R.string.quick_record_tile_title),
                description = stringResource(
                    R.string.quick_record_tile_description,
                    stringResource(R.string.tile_new_transaction)
                ),
                isSupported = state.isTileRequestSupported,
                actionLabel = stringResource(R.string.quick_record_add_tile),
                manualGuide = stringResource(R.string.quick_record_tile_manual),
                onClick = { onIntent(QuickRecordIntent.AddTileClicked) }
            )
            // 앱 아이콘을 길게 누르는 메뉴를 알리는 항목이라, 홈 화면에 따로 꺼내 두는 버튼은 두지 않는다.
            // 홈 화면에서 한 번에 기록하는 일은 위젯의 추가 버튼이 이미 한다
            QuickRecordItem(
                iconRes = R.drawable.ic_touch_app,
                title = stringResource(R.string.quick_record_shortcut_title),
                description = stringResource(
                    R.string.quick_record_shortcut_description,
                    stringResource(R.string.shortcut_new_transaction_short)
                )
            )
            // 켜고 끄는 곳은 권한 요청 흐름이 있는 설정 화면 하나로 두고, 여기서는 켜는 곳만 안내한다 (#267)
            val statusBarGuide = stringResource(R.string.quick_record_status_bar_guide)
            val wrappedStatusBarGuide = remember(statusBarGuide) {
                statusBarGuide.withLineBreaksOnlyAtSpaces()
            }
            QuickRecordItem(
                // 실제 알림과 같은 ₩ 아이콘이라 안내가 알림으로 바로 이어진다 (#277)
                iconRes = R.drawable.ic_notification,
                title = stringResource(R.string.quick_record_status_bar_title),
                description = stringResource(
                    R.string.quick_record_status_bar_description,
                    stringResource(R.string.notification_action_record)
                ),
                action = {
                    Text(
                        text = wrappedStatusBarGuide,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clearAndSetSemantics { text = AnnotatedString(statusBarGuide) }
                    )
                }
            )
            // 켜고 끄는 곳은 기존 설정 화면이라, 눌러서 넘어간다는 것을 오른쪽 화살표로 보여 준다
            QuickRecordItem(
                iconRes = R.drawable.ic_notifications,
                title = stringResource(R.string.card_notification_title),
                description = stringResource(R.string.quick_record_card_description),
                trailingContent = {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                modifier = Modifier.clickable {
                    onIntent(QuickRecordIntent.CardNotificationClicked)
                }
            )
        }
    }
}

/**
 * 바로 추가할 수 있는 항목. 지원하는 기기에서는 카드 결제 알림 항목처럼 항목 전체를 누르게 하고,
 * 오른쪽 끝의 + 로 누르면 추가된다는 것을 보여 준다. 스크린리더는 [actionLabel]을 동작 이름으로 읽는다.
 * 지원하지 않으면 누를 수 없게 두고 설명 아래에 직접 추가하는 방법을 보여 준다.
 * 지원 여부를 확인하기 전(null)에는 둘 다 그리지 않는다
 */
@Composable
private fun AddableQuickRecordItem(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    isSupported: Boolean?,
    actionLabel: String,
    manualGuide: String,
    onClick: () -> Unit,
    iconInset: Dp = 0.dp
) {
    QuickRecordItem(
        iconRes = iconRes,
        title = title,
        description = description,
        iconInset = iconInset,
        modifier = if (isSupported == true) {
            Modifier.clickable(onClickLabel = actionLabel, onClick = onClick)
        } else {
            Modifier
        },
        trailingContent = if (isSupported == true) {
            {
                // + 는 24dp 안에서 14dp를 차지해 카드 결제 알림의 > 보다 커 보인다. 줄여서 높이를 > 와 맞춘다
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(24.dp)
                        .padding(2.dp)
                )
            }
        } else {
            null
        },
        action = if (isSupported == false) {
            {
                Text(
                    text = remember(manualGuide) { manualGuide.withLineBreaksOnlyAtSpaces() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clearAndSetSemantics { text = AnnotatedString(manualGuide) }
                )
            }
        } else {
            null
        }
    )
}

/**
 * 왼쪽 아이콘, 제목, 한두 줄 설명으로 된 항목. 아이콘은 꾸밈이라 스크린리더가 읽지 않는다.
 * [action]은 설명 아래에 두는 안내다.
 *
 * ListItem은 설명이 한 줄이면 아이콘을 세로 가운데에, 두 줄이면 위쪽에 둔다. 기기 너비에 따라 설명 줄 수가
 * 항목마다 달라져 한 화면 안에서 아이콘 높이가 들쭉날쭉했다. 그래서 같은 여백·글자 모양으로 직접 그리고,
 * 아이콘과 오른쪽 화살표는 Material3의 세 줄 항목처럼 늘 제목 줄에 맞춘다
 */
@Composable
private fun QuickRecordItem(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    iconInset: Dp = 0.dp,
    trailingContent: (@Composable () -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .size(24.dp)
                .padding(iconInset)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            // 두 줄로 넘어갈 때 단어 중간에서 끊기지 않게 띄어쓰기에서만 줄을 바꾸고, 스크린리더에는 원래 문장을 준다
            Text(
                text = remember(description) { description.withLineBreaksOnlyAtSpaces() },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(description) }
            )
            action?.invoke()
        }
        trailingContent?.invoke()
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun QuickRecordScreenPreview() {
    CashNoteTheme {
        QuickRecordScreen(
            state = QuickRecordUiState(
                isWidgetPinSupported = true,
                isTileRequestSupported = true
            ),
            onIntent = {}
        )
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun QuickRecordScreenManualPreview() {
    CashNoteTheme {
        QuickRecordScreen(
            state = QuickRecordUiState(
                isWidgetPinSupported = false,
                isTileRequestSupported = false
            ),
            onIntent = {}
        )
    }
}
