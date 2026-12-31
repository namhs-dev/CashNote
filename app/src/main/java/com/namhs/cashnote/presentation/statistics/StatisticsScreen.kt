package com.namhs.cashnote.presentation.statistics

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.CategoryExpense
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.CategoryIcon
import com.namhs.cashnote.presentation.component.CategoryIconSpacer
import com.namhs.cashnote.presentation.component.EmptyGuide
import com.namhs.cashnote.presentation.component.RollingAmountText
import com.namhs.cashnote.presentation.component.fittingStyle
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.component.usesTwoPane
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import java.time.YearMonth

/** ViewModel과 [StatisticsScreen]을 연결한다. 아직 일회성 이벤트가 없어 SideEffect는 수집하지 않는다 */
@Composable
fun StatisticsRoute(viewModel: StatisticsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    StatisticsScreen(state = state, onIntent = viewModel::onIntent)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    state: StatisticsUiState,
    onIntent: (StatisticsIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            // 화살표와 기간 글자 묶음을 화면 가운데에 둔다
            CenterAlignedTopAppBar(title = { PeriodSelector(state = state, onIntent = onIntent) })
        },
        // 아래쪽 시스템 바 여백은 하단 탭 바가 이미 처리하므로 좌우(가로 화면의 옆쪽 내비게이션 바)만 둔다.
        // 모두 지우면 가로 화면에서 내용이 옆쪽 내비게이션 바 밑으로 들어간다 (#294)
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // 휴대폰 가로 화면은 낮아서 도넛만으로 높이가 찬다. 도넛과 목록을 좌우로 나눈다 (#365)
            if (usesTwoPane(maxWidth, maxHeight)) {
                TwoPaneContent(state = state, onIntent = onIntent)
            } else {
                Column(Modifier.fillMaxSize()) {
                    PeriodUnitSelector(state = state, onIntent = onIntent)
                    if (state.hasExpenses) {
                        ExpenseContent(state, Modifier.fillMaxSize())
                    } else {
                        NoExpenseContent(state, Modifier.fillMaxSize())
                    }
                }
            }
        }
    }

    state.rangePicker?.let { selection ->
        DateRangePickerDialog(selection = selection, today = state.today, onIntent = onIntent)
    }
}

// 불러오는 중이거나 지출이 없으면 도넛과 목록이 없다
private val StatisticsUiState.hasExpenses: Boolean
    get() = !isLoading && !isEmpty

@Composable
private fun PeriodUnitSelector(state: StatisticsUiState, onIntent: (StatisticsIntent) -> Unit) {
    UnitSelector(
        selected = state.unit,
        onSelect = { onIntent(StatisticsIntent.UnitSelected(it)) },
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

// 불러오는 중 표시 또는 지출이 없다는 안내
@Composable
private fun NoExpenseContent(state: StatisticsUiState, modifier: Modifier = Modifier) {
    if (state.isLoading) {
        Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    } else {
        EmptyGuide(
            iconRes = R.drawable.ic_bar_chart,
            title = stringResource(R.string.statistics_empty),
            description = null,
            modifier = modifier
        )
    }
}

/**
 * 가로 화면: 왼쪽에 도넛, 오른쪽에 기간 단위와 목록 (#365).
 * 기간 단위를 위에 두면 도넛 자리가 너무 낮아져 오른쪽에 둔다
 */
@Composable
private fun TwoPaneContent(state: StatisticsUiState, onIntent: (StatisticsIntent) -> Unit) {
    Row(Modifier.fillMaxSize()) {
        val paneModifier = Modifier
            .weight(1f)
            .fillMaxHeight()
        if (state.hasExpenses) {
            val slices = state.donutSlices()
            val fillProgress = rememberFillProgress(slices)
            Box(paneModifier.padding(16.dp), contentAlignment = Alignment.Center) {
                ExpenseDonut(
                    slices = slices,
                    total = state.totalExpense,
                    fillProgress = fillProgress,
                    strokeWidth = 24.dp
                )
            }
            Column(paneModifier) {
                PeriodUnitSelector(state = state, onIntent = onIntent)
                LazyColumn(contentPadding = PaddingValues(bottom = LIST_END_PADDING)) {
                    legendRows(state.expenses, fillProgress)
                }
            }
        } else {
            NoExpenseContent(state, paneModifier)
            Column(paneModifier) {
                PeriodUnitSelector(state = state, onIntent = onIntent)
            }
        }
    }
}

// 위에 도넛 차트, 아래에 카테고리별 범례
@Composable
private fun ExpenseContent(state: StatisticsUiState, modifier: Modifier = Modifier) {
    val slices = state.donutSlices()
    // 도넛과 목록의 막대가 함께 차오르게 값 하나를 나눠 쓴다. 목록 밖에 두어 스크롤해도 다시 차오르지 않는다
    val fillProgress = rememberFillProgress(slices)
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(bottom = LIST_END_PADDING)) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                ExpenseDonut(
                    slices = slices,
                    total = state.totalExpense,
                    fillProgress = fillProgress,
                    modifier = Modifier.fillMaxWidth(0.6f)
                )
            }
        }
        legendRows(state.expenses, fillProgress)
    }
}

// 끝까지 내렸을 때 마지막 막대가 하단 탭 바에 붙지 않게 한다
private val LIST_END_PADDING = 16.dp

private fun StatisticsUiState.donutSlices(): List<DonutSlice> =
    expenses.map { DonutSlice(Color(it.category.color), it.ratio) }

private fun LazyListScope.legendRows(expenses: List<CategoryExpense>, fillProgress: State<Float>) {
    items(expenses, key = { it.category.id }) { expense ->
        LegendRow(expense, fillProgress, modifier = Modifier.animateItem())
    }
}

@Composable
private fun ExpenseDonut(
    slices: List<DonutSlice>,
    total: Long,
    fillProgress: State<Float>,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 32.dp
) {
    DonutChart(
        slices = slices,
        contentDescription = stringResource(R.string.statistics_chart_description),
        modifier = modifier,
        strokeWidth = strokeWidth,
        progress = fillProgress
    ) {
        TotalExpense(total)
    }
}

// 고리 안쪽은 좁아서 글꼴 2배에서는 다른 금액보다 더 줄여야 들어간다(sp)
private const val MIN_TOTAL_FONT_SIZE = 7

// 도넛 가운데: 총 지출. 금액이 고리 안쪽에 들어가지 않으면 글자를 줄인다 (#365)
@Composable
private fun TotalExpense(total: Long) {
    val formatted = remember(total) { formatAmount(total) }
    Column(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.statistics_total_expense),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        BoxWithConstraints {
            val text = stringResource(R.string.home_amount, formatted)
            RollingAmountText(
                text = text,
                amount = total,
                style = fittingStyle(
                    text = text,
                    style = MaterialTheme.typography.titleMedium,
                    maxWidth = constraints.maxWidth,
                    minFontSize = MIN_TOTAL_FONT_SIZE
                )
            )
        }
    }
}

// (아이콘) 식비  75%  30,000원, 그 아래 비율 막대. 스크린리더가 한 줄을 한 번에 읽도록 묶는다
@Composable
private fun LegendRow(
    expense: CategoryExpense,
    fillProgress: State<Float>,
    modifier: Modifier = Modifier
) {
    val formatted = remember(expense.amount) { formatAmount(expense.amount) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(icon = expense.category.icon, color = expense.category.color)
        CategoryIconSpacer()
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = expense.category.name,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.statistics_percent, expense.percent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(16.dp))
                Text(
                    text = stringResource(R.string.home_amount, formatted),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
            ExpenseRatioBar(
                ratio = expense.ratio,
                color = Color(expense.category.color),
                progress = fillProgress,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            )
        }
    }
}

private fun previewExpense(
    id: Long,
    name: String,
    icon: String,
    color: Long,
    amount: Long,
    ratio: Float,
    percent: Int
) = CategoryExpense(
    category = Category(id, name, TransactionType.EXPENSE, icon, color),
    amount = amount,
    ratio = ratio,
    percent = percent
)

@Preview(name = "차트와 범례", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun StatisticsScreenPreview() {
    CashNoteTheme {
        StatisticsScreen(
            state = StatisticsUiState(
                period = StatisticsPeriod.Month(YearMonth.of(2026, 11)),
                today = LocalDate.of(2026, 12, 11),
                isLoading = false,
                expenses = listOf(
                    previewExpense(1, "식비", "food", 0xFFE57373, 300_000, 0.5f, 50),
                    previewExpense(2, "교통", "transport", 0xFF64B5F6, 180_000, 0.3f, 30),
                    previewExpense(3, "쇼핑", "shopping", 0xFF81C784, 90_000, 0.15f, 15),
                    previewExpense(4, "문화", "leisure", 0xFFFFB74D, 30_000, 0.05f, 5)
                )
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "빈 상태", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun StatisticsScreenEmptyPreview() {
    CashNoteTheme {
        StatisticsScreen(
            state = StatisticsUiState(
                period = StatisticsPeriod.Month(YearMonth.of(2026, 11)),
                today = LocalDate.of(2026, 12, 11),
                isLoading = false
            ),
            onIntent = {}
        )
    }
}
