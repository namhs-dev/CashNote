package com.namhs.cashnote.presentation.pending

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
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.PendingRecurringPayment
import com.namhs.cashnote.domain.model.PendingRecurringPaymentWithCategory
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.CategoryIcon
import com.namhs.cashnote.presentation.component.CategoryIconSpacer
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/** ViewModel과 [PendingPaymentListScreen]을 연결한다 */
@Composable
fun PendingPaymentListRoute(
    onBack: () -> Unit,
    onNavigateToRecord: (recurringId: Long, dueDate: LocalDate) -> Unit,
    viewModel: PendingPaymentListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                PendingPaymentListSideEffect.NavigateBack -> onBack()

                is PendingPaymentListSideEffect.NavigateToRecord ->
                    onNavigateToRecord(effect.recurringId, effect.dueDate)

                // 스낵바가 닫힐 때까지 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                is PendingPaymentListSideEffect.ShowSkipUndo -> launch {
                    // 연속으로 건너뛰면 이전 스낵바를 닫는다. 실행 취소는 마지막 것에만 적용된다
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(
                            R.string.pending_skipped_message,
                            effect.name
                        ),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onIntent(PendingPaymentListIntent.UndoSkipClicked)
                    }
                }

                is PendingPaymentListSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }
            }
        }
    }

    PendingPaymentListScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PendingPaymentListScreen(
    state: PendingPaymentListUiState,
    onIntent: (PendingPaymentListIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.pending_title)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(PendingPaymentListIntent.BackClicked) }) {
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
                items(
                    items = state.items,
                    key = { "${it.payment.recurring.id}:${it.payment.dueDate}" }
                ) { item ->
                    PendingRow(
                        item = item,
                        onIntent = onIntent,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

/**
 * 입력 대기 결제 한 줄: 이름, "12월 20일 결제 · 예상 52,000원", 건너뛰기 버튼.
 * 줄을 누르면 금액을 입력하는 화면으로 간다.
 */
@Composable
private fun PendingRow(
    item: PendingRecurringPaymentWithCategory,
    onIntent: (PendingPaymentListIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val recurring = item.payment.recurring
    val dueDate = item.payment.dueDate
    val datePattern = stringResource(R.string.pending_due_date_pattern)
    val formattedDate = remember(dueDate, datePattern) {
        dueDate.format(DateTimeFormatter.ofPattern(datePattern))
    }
    val detail = if (recurring.amount > 0) {
        val expected = remember(recurring.amount) { formatAmount(recurring.amount) }
        stringResource(R.string.pending_row_detail_expected, formattedDate, expected)
    } else {
        stringResource(R.string.pending_row_detail, formattedDate)
    }
    val skipDescription =
        stringResource(R.string.pending_skip_description, recurring.name, formattedDate)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.pending_record)) {
                onIntent(PendingPaymentListIntent.ItemClicked(recurring.id, dueDate))
            }
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(icon = item.category.icon, color = item.category.color)
        CategoryIconSpacer()
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = recurring.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = { onIntent(PendingPaymentListIntent.SkipClicked(recurring.id, dueDate)) },
            // 스크린리더가 어떤 결제를 건너뛰는지 알 수 있게 이름과 날짜를 붙인다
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
            text = stringResource(R.string.pending_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.pending_empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

private val previewHome = Category(4, "주거·통신", TransactionType.EXPENSE, "housing", 0xFF9575CD)

private fun previewPending(id: Long, name: String, expected: Long, dueDate: LocalDate) =
    PendingRecurringPaymentWithCategory(
        payment = PendingRecurringPayment(
            recurring = RecurringTransaction(
                id = id,
                name = name,
                amount = expected,
                type = TransactionType.EXPENSE,
                categoryId = previewHome.id,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                dayOfMonth = dueDate.dayOfMonth,
                startDate = LocalDate.of(2026, 10, 1),
                amountVaries = true
            ),
            dueDate = dueDate
        ),
        category = previewHome
    )

@Preview(name = "목록", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "목록 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PendingPaymentListScreenPreview() {
    CashNoteTheme {
        PendingPaymentListScreen(
            state = PendingPaymentListUiState(
                isLoading = false,
                items = listOf(
                    previewPending(4, "가스비", 52_000, LocalDate.of(2026, 11, 20)),
                    previewPending(5, "전기세", 0, LocalDate.of(2026, 12, 10)),
                    previewPending(4, "가스비", 52_000, LocalDate.of(2026, 12, 20))
                )
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "빈 목록")
@Composable
private fun PendingPaymentListScreenEmptyPreview() {
    CashNoteTheme {
        PendingPaymentListScreen(state = PendingPaymentListUiState(isLoading = false), onIntent = {
        })
    }
}
