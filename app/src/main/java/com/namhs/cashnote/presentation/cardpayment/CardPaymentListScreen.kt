package com.namhs.cashnote.presentation.cardpayment

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.component.labelRes
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

/** ViewModel과 [CardPaymentListScreen]을 연결한다 */
@Composable
fun CardPaymentListRoute(
    onBack: () -> Unit,
    onNavigateToRecord: (cardPaymentId: Long) -> Unit,
    viewModel: CardPaymentListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                CardPaymentListSideEffect.NavigateBack -> onBack()

                is CardPaymentListSideEffect.NavigateToRecord -> onNavigateToRecord(effect.id)

                // 스낵바가 닫힐 때까지 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                is CardPaymentListSideEffect.ShowSkipUndo -> launch {
                    // 연속으로 건너뛰면 이전 스낵바를 닫는다. 실행 취소는 마지막 것에만 적용된다
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val payment = effect.payment
                    val company = payment.company?.let {
                        resources.getString(it.labelRes())
                    }.orEmpty()
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(
                            R.string.card_payment_skipped_message,
                            company,
                            formatAmount(payment.amount)
                        ),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onIntent(CardPaymentListIntent.UndoSkipClicked)
                    }
                }

                is CardPaymentListSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }
            }
        }
    }

    CardPaymentListScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardPaymentListScreen(
    state: CardPaymentListUiState,
    onIntent: (CardPaymentListIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.card_payment_list_title)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(CardPaymentListIntent.BackClicked) }) {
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
        val contentModifier = Modifier
            .padding(innerPadding)
            .fillMaxSize()
        when {
            state.isLoading -> Box(contentModifier, contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            state.items.isEmpty() -> EmptyContent(contentModifier)

            else -> LazyColumn(modifier = contentModifier) {
                items(items = state.items, key = { it.id }) { payment ->
                    CardPaymentRow(
                        payment = payment,
                        onIntent = onIntent,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

/**
 * 카드 결제 대기 한 줄: "삼성카드 · 12,000원", 알림 시각, 건너뛰기 버튼.
 * 줄을 누르면 금액·날짜·카드가 채워진 입력 화면으로 간다.
 */
@Composable
private fun CardPaymentRow(
    payment: PendingCardPayment,
    onIntent: (CardPaymentListIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val company = payment.company?.let { stringResource(it.labelRes()) }.orEmpty()
    val amount = remember(payment.amount) { formatAmount(payment.amount) }
    val title = stringResource(R.string.card_payment_row_title, company, amount)
    val postedAt = remember(payment.postedAt) {
        payment.postedAt.atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
    }
    val skipDescription = stringResource(R.string.card_payment_skip_description, company, amount)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.card_payment_record)) {
                onIntent(CardPaymentListIntent.ItemClicked(payment.id))
            }
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = postedAt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = { onIntent(CardPaymentListIntent.SkipClicked(payment.id)) },
            // 스크린리더가 어떤 결제를 건너뛰는지 알 수 있게 카드사와 금액을 붙인다
            modifier = Modifier.semantics { contentDescription = skipDescription }
        ) {
            Text(stringResource(R.string.pending_skip))
        }
    }
}

@Composable
private fun EmptyContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.card_payment_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.card_payment_empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private fun previewPayment(id: Long, company: CardCompany, amount: Long, postedAt: String) =
    PendingCardPayment(
        id = id,
        company = company,
        amount = amount,
        postedAt = Instant.parse(postedAt),
        source = CardNotificationSource.SMS
    )

@Preview(name = "목록", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "목록 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CardPaymentListScreenPreview() {
    CashNoteTheme {
        CardPaymentListScreen(
            state = CardPaymentListUiState(
                isLoading = false,
                items = listOf(
                    previewPayment(1, CardCompany.SAMSUNG, 12_000, "2026-12-15T03:34:00Z"),
                    previewPayment(2, CardCompany.HYUNDAI, 45_000, "2026-12-15T10:05:00Z")
                )
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "빈 목록")
@Composable
private fun CardPaymentListScreenEmptyPreview() {
    CashNoteTheme {
        CardPaymentListScreen(state = CardPaymentListUiState(isLoading = false), onIntent = {})
    }
}
