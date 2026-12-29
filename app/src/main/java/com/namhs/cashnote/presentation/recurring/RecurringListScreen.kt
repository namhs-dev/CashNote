package com.namhs.cashnote.presentation.recurring

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.RecurringTransactionWithCategory
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.CategoryIcon
import com.namhs.cashnote.presentation.component.CategoryIconSpacer
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.component.labelRes
import com.namhs.cashnote.presentation.component.withNoLineBreaks
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import kotlinx.coroutines.launch

/** ViewModel과 [RecurringListScreen]을 연결한다 */
@Composable
fun RecurringListRoute(
    onBack: () -> Unit,
    onNavigateToEdit: (Long) -> Unit,
    onNavigateToPendingList: () -> Unit,
    viewModel: RecurringListViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                RecurringListSideEffect.NavigateBack -> onBack()

                is RecurringListSideEffect.NavigateToEdit -> onNavigateToEdit(effect.id)

                RecurringListSideEffect.NavigateToPendingList -> onNavigateToPendingList()

                // 스낵바가 닫힐 때까지 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                is RecurringListSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }
            }
        }
    }

    RecurringListScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringListScreen(
    state: RecurringListUiState,
    onIntent: (RecurringListIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.recurring_title)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(RecurringListIntent.BackClicked) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_navigate_back)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onIntent(RecurringListIntent.AddClicked) },
                containerColor = CashNoteTheme.colors.mainButton,
                contentColor = CashNoteTheme.colors.onMainButton
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.recurring_add)
                )
            }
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

            // 마지막 항목이 FAB에 가려지지 않도록 아래 여백을 둔다
            else -> LazyColumn(
                modifier = contentModifier,
                contentPadding = PaddingValues(bottom = 88.dp)
            ) {
                // 대기는 반복 거래가 있어야 생기므로 빈 목록일 때는 이 줄도 없다
                if (state.pendingCount > 0) {
                    item(key = PENDING_ENTRY_KEY) {
                        PendingEntryRow(
                            count = state.pendingCount,
                            onClick = { onIntent(RecurringListIntent.PendingEntryClicked) }
                        )
                    }
                }
                items(items = state.items, key = { it.recurring.id }) { item ->
                    RecurringRow(
                        item = item,
                        onIntent = onIntent,
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }
}

/** 목록 맨 위 "입력 대기 중인 결제 N건 >" 줄 (#187). 누르면 대기 목록으로 간다 */
@Composable
private fun PendingEntryRow(count: Int, onClick: () -> Unit) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.recurring_pending_entry, count),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f)
            )
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
        HorizontalDivider()
    }
}

/**
 * 반복 거래 한 줄: 이름, "매월 25일 · 카테고리 · 결제수단", 금액, 켜고 끄는 스위치.
 *
 * 줄을 누르면 수정 화면으로 가고, 스위치는 따로 누른다. 꺼진 줄은 글자를 흐리게 한다.
 */
@Composable
private fun RecurringRow(
    item: RecurringTransactionWithCategory,
    onIntent: (RecurringListIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val recurring = item.recurring
    val contentAlpha = if (recurring.enabled) 1f else DISABLED_CONTENT_ALPHA
    val switchDescription = stringResource(R.string.recurring_enabled_switch, recurring.name)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.recurring_edit)) {
                onIntent(RecurringListIntent.ItemClicked(recurring.id))
            }
            .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(
            icon = item.category.icon,
            color = item.category.color,
            modifier = Modifier.alpha(contentAlpha)
        )
        CategoryIconSpacer()
        Column(modifier = Modifier.weight(1f).alpha(contentAlpha)) {
            Text(
                text = recurring.name,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            // 큰 글꼴에서 줄이 바뀌어도 "매월 25일"·카테고리·결제수단이 중간에 끊기지 않고,
            // 다음 줄이 "·"로 시작하지 않도록 "·" 뒤에서만 줄이 바뀌게 한다.
            // 한글은 음절 사이에서도 줄이 바뀌므로("계좌이" / "체") 공백뿐 아니라 글자 사이도 막는다.
            // 큰 글꼴에서 금액이 길면 3줄이 될 수 있어 줄 수를 제한하지 않는다(결제수단이 잘리지 않게)
            Text(
                text = stringResource(
                    R.string.recurring_row_detail,
                    stringResource(R.string.recurring_day_of_month, recurring.dayOfMonth)
                        .withNoLineBreaks(),
                    item.category.name.withNoLineBreaks(),
                    stringResource(recurring.paymentMethod.labelRes()).withNoLineBreaks()
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        if (recurring.amountVaries) {
            VariableAmountText(
                expectedAmount = recurring.amount,
                modifier = Modifier.alpha(contentAlpha)
            )
        } else {
            AmountText(
                amount = recurring.amount,
                type = recurring.type,
                modifier = Modifier.alpha(contentAlpha)
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = recurring.enabled,
            onCheckedChange = { onIntent(RecurringListIntent.EnabledChanged(recurring.id, it)) },
            // 스크린리더가 어떤 반복 거래의 스위치인지 알 수 있게 이름을 붙인다
            modifier = Modifier.semantics { contentDescription = switchDescription }
        )
    }
}

/**
 * 금액 변동 반복 거래의 금액 자리: "금액 변동", 예상 금액이 있으면 그 아래 "예상 52,000원".
 * 결제일마다 금액이 정해지지 않았으므로 수입·지출 색을 쓰지 않는다
 */
@Composable
private fun VariableAmountText(expectedAmount: Long, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Text(
            text = stringResource(R.string.recurring_amount_varies),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (expectedAmount > 0) {
            val formatted = remember(expectedAmount) { formatAmount(expectedAmount) }
            Text(
                text = stringResource(R.string.recurring_expected_amount, formatted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AmountText(amount: Long, type: TransactionType, modifier: Modifier = Modifier) {
    val formatted = remember(amount) { formatAmount(amount) }
    val (formatRes, color) = when (type) {
        TransactionType.INCOME -> R.string.home_amount_income to CashNoteTheme.colors.income
        TransactionType.EXPENSE -> R.string.home_amount_expense to CashNoteTheme.colors.expense
    }
    Text(
        text = stringResource(formatRes, formatted),
        style = MaterialTheme.typography.bodyLarge,
        color = color,
        modifier = modifier
    )
}

@Composable
private fun EmptyContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.recurring_empty_title),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.recurring_empty_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

// 반복 거래 id(Long)와 겹치지 않는 대기 줄의 LazyColumn 키
private const val PENDING_ENTRY_KEY = "pending_entry"

/** 꺼진 반복 거래의 글자·아이콘 투명도. 스위치는 흐리게 하지 않는다 */
private const val DISABLED_CONTENT_ALPHA = 0.6f

private val previewFood = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65)
private val previewHome = Category(4, "주거·통신", TransactionType.EXPENSE, "housing", 0xFF9575CD)
private val previewSalary = Category(8, "급여", TransactionType.INCOME, "salary", 0xFF81C784)

private fun previewRecurring(
    id: Long,
    name: String,
    amount: Long,
    category: Category,
    paymentMethod: PaymentMethod,
    dayOfMonth: Int,
    enabled: Boolean = true
) = RecurringTransactionWithCategory(
    recurring = RecurringTransaction(
        id = id,
        name = name,
        amount = amount,
        type = category.type,
        categoryId = category.id,
        paymentMethod = paymentMethod,
        dayOfMonth = dayOfMonth,
        startDate = LocalDate.of(2026, 12, 1),
        enabled = enabled
    ),
    category = category
)

private val previewItems = listOf(
    previewRecurring(1, "월세", 500_000, previewHome, PaymentMethod.BANK_TRANSFER, 1),
    previewRecurring(4, "가스비", 52_000, previewHome, PaymentMethod.BANK_TRANSFER, 20).let {
        it.copy(recurring = it.recurring.copy(amountVaries = true))
    },
    previewRecurring(2, "급여", 3_000_000, previewSalary, PaymentMethod.BANK_TRANSFER, 25),
    previewRecurring(3, "넷플릭스", 17_000, previewFood, PaymentMethod.CARD, 31, enabled = false)
)

@Preview(name = "목록", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "목록 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecurringListScreenPreview() {
    CashNoteTheme {
        RecurringListScreen(
            state = RecurringListUiState(
                isLoading = false,
                items = previewItems,
                pendingCount = 2
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "빈 목록")
@Composable
private fun RecurringListScreenEmptyPreview() {
    CashNoteTheme {
        RecurringListScreen(state = RecurringListUiState(isLoading = false), onIntent = {})
    }
}
