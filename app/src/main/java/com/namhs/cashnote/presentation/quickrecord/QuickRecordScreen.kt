package com.namhs.cashnote.presentation.quickrecord

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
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
            // 제목은 기능의 종류로 두고, 위젯 목록·타일 편집에서 찾아야 하는 실제 이름은 설명에 넣는다
            QuickRecordItem(
                title = stringResource(R.string.quick_record_widget_title),
                description = stringResource(
                    R.string.quick_record_widget_description,
                    stringResource(R.string.widget_expense_name)
                )
            )
            QuickRecordItem(
                title = stringResource(R.string.quick_record_tile_title),
                description = stringResource(
                    R.string.quick_record_tile_description,
                    stringResource(R.string.tile_new_transaction)
                )
            )
            QuickRecordItem(
                title = stringResource(R.string.quick_record_shortcut_title),
                description = stringResource(
                    R.string.quick_record_shortcut_description,
                    stringResource(R.string.shortcut_new_transaction_short)
                )
            )
            // 켜고 끄는 곳은 기존 설정 화면이라, 눌러서 넘어간다는 것을 오른쪽 화살표로 보여 준다
            ListItem(
                headlineContent = { Text(stringResource(R.string.card_notification_title)) },
                supportingContent = {
                    Text(stringResource(R.string.quick_record_card_description))
                },
                trailingContent = {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = null
                    )
                },
                modifier = Modifier.clickable {
                    onIntent(QuickRecordIntent.CardNotificationClicked)
                }
            )
        }
    }
}

/** 누를 수 없는 설명 항목. 제목과 한두 줄 설명 */
@Composable
private fun QuickRecordItem(title: String, description: String) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) }
    )
}

@Preview(showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun QuickRecordScreenPreview() {
    CashNoteTheme {
        QuickRecordScreen(state = QuickRecordUiState, onIntent = {})
    }
}
