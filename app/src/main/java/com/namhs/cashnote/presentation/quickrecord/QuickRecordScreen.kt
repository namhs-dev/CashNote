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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.withLineBreaksOnlyAtSpaces
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/** ViewModel과 [QuickRecordScreen]을 연결한다 */
@Composable
fun QuickRecordRoute(
    onBack: () -> Unit,
    onNavigateToCardNotification: () -> Unit,
    viewModel: QuickRecordViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                QuickRecordSideEffect.NavigateBack -> onBack()
                QuickRecordSideEffect.NavigateToCardNotification -> onNavigateToCardNotification()
            }
        }
    }

    QuickRecordScreen(state = state, onIntent = viewModel::onIntent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickRecordScreen(
    state: QuickRecordUiState,
    onIntent: (QuickRecordIntent) -> Unit,
    modifier: Modifier = Modifier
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
        }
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
            QuickRecordItem(
                iconRes = R.drawable.ic_widgets,
                title = stringResource(R.string.quick_record_widget_title),
                description = stringResource(
                    R.string.quick_record_widget_description,
                    stringResource(R.string.widget_expense_name)
                )
            )
            QuickRecordItem(
                iconRes = R.drawable.ic_tile_app,
                // 타일 아이콘은 24dp를 위아래로 꽉 채워 그려져 다른 아이콘보다 커 보이고 위로 솟아 보인다. 조금 줄여 맞춘다
                iconInset = 2.dp,
                title = stringResource(R.string.quick_record_tile_title),
                description = stringResource(
                    R.string.quick_record_tile_description,
                    stringResource(R.string.tile_new_transaction)
                )
            )
            QuickRecordItem(
                iconRes = R.drawable.ic_touch_app,
                title = stringResource(R.string.quick_record_shortcut_title),
                description = stringResource(
                    R.string.quick_record_shortcut_description,
                    stringResource(R.string.shortcut_new_transaction_short)
                )
            )
            // 켜고 끄는 곳은 기존 설정 화면이라, 눌러서 넘어간다는 것을 오른쪽 화살표로 보여 준다
            QuickRecordItem(
                iconRes = R.drawable.ic_notification,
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
 * 왼쪽 아이콘, 제목, 한두 줄 설명으로 된 항목. 아이콘은 꾸밈이라 스크린리더가 읽지 않는다.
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
    iconInset: Dp = 0.dp,
    modifier: Modifier = Modifier,
    trailingContent: (@Composable () -> Unit)? = null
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
        }
        trailingContent?.invoke()
    }
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun QuickRecordScreenPreview() {
    CashNoteTheme {
        QuickRecordScreen(state = QuickRecordUiState, onIntent = {})
    }
}
