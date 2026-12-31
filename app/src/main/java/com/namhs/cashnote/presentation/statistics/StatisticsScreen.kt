package com.namhs.cashnote.presentation.statistics

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import com.namhs.cashnote.presentation.component.formatAmount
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
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            UnitSelector(
                selected = state.unit,
                onSelect = { onIntent(StatisticsIntent.UnitSelected(it)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            val contentModifier = Modifier.fillMaxSize()
            when {
                state.isLoading -> Box(contentModifier, contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                state.isEmpty -> EmptyGuide(
                    iconRes = R.drawable.ic_bar_chart,
                    title = stringResource(R.string.statistics_empty),
                    description = null,
                    modifier = contentModifier
                )

                else -> ExpenseContent(state, contentModifier)
            }
        }
    }

    state.rangePicker?.let { selection ->
        DateRangePickerDialog(selection = selection, today = state.today, onIntent = onIntent)
    }
}

// 위에 도넛 차트, 아래에 카테고리별 범례
@Composable
private fun ExpenseContent(state: StatisticsUiState, modifier: Modifier = Modifier) {
    val slices = state.expenses.map { DonutSlice(Color(it.category.color), it.ratio) }
    // 도넛과 목록의 막대가 함께 차오르게 값 하나를 나눠 쓴다. 목록 밖에 두어 스크롤해도 다시 차오르지 않는다
    val fillProgress = rememberFillProgress(slices)
    // 끝까지 내렸을 때 마지막 막대가 하단 탭 바에 붙지 않게 한다
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                DonutChart(
                    slices = slices,
                    contentDescription = stringResource(R.string.statistics_chart_description),
                    modifier = Modifier.fillMaxWidth(0.6f),
                    progress = fillProgress
                ) {
                    TotalExpense(state.totalExpense)
                }
            }
        }
        items(state.expenses, key = { it.category.id }) { expense ->
            LegendRow(expense, fillProgress, modifier = Modifier.animateItem())
        }
    }
}

// 도넛 가운데: 총 지출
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
        RollingAmountText(
            text = stringResource(R.string.home_amount, formatted),
            amount = total,
            style = MaterialTheme.typography.titleMedium
        )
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
