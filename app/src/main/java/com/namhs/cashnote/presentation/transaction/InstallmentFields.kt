package com.namhs.cashnote.presentation.transaction

import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.InstallmentCalculator
import com.namhs.cashnote.presentation.component.ChoiceSegment
import com.namhs.cashnote.presentation.component.FieldShakeState
import com.namhs.cashnote.presentation.component.InfoTooltipButton
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.component.shakeOnError
import com.namhs.cashnote.presentation.component.withLineBreaksOnlyAtSpaces
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * 금액 칸 아래의 할부 입력: 일시불·할부, 개월 수, 무이자·유이자, 이자율, 회차별 금액 (#307).
 *
 * 고른 것에 따라 나타나는 칸은 펼쳐지고 접힌다 (#361). 접힌 칸이 빈 간격을 남기지 않도록
 * 칸 사이 간격은 칸마다 위쪽에 둔다. 입력하는 중에 바뀌는 계산 결과는 움직임 없이 바로 보여 준다
 */
@Composable
internal fun InstallmentFields(
    state: TransactionEditUiState,
    onIntent: (TransactionEditIntent) -> Unit,
    modifier: Modifier = Modifier,
    shakeState: FieldShakeState = remember { FieldShakeState() }
) {
    val input = state.installment
    Column(modifier = modifier) {
        TwoChoiceRow(
            labelRes = R.string.installment_payment_type_label,
            firstRes = R.string.installment_lump_sum,
            secondRes = R.string.installment_installment,
            isSecondSelected = input.isSelected,
            onSelect = { onIntent(TransactionEditIntent.InstallmentSelected(it)) }
        )
        ExpandingSection(visible = input.isSelected) {
            InstallmentTextField(
                value = input.monthsInput,
                onValueChange = { onIntent(TransactionEditIntent.InstallmentMonthsChanged(it)) },
                labelRes = R.string.installment_months_label,
                placeholderRes = R.string.installment_months_placeholder,
                suffixRes = R.string.installment_months_suffix,
                errorRes = R.string.installment_months_error.takeIf { input.showsMonthsError },
                keyboardType = KeyboardType.Number,
                modifier = Modifier
                    .padding(top = FIELD_SPACING)
                    .shakeOnError(shakeState, input.isMonthsError)
            )
            TwoChoiceRow(
                labelRes = R.string.installment_interest_type_label,
                firstRes = R.string.installment_interest_free,
                secondRes = R.string.installment_with_interest,
                isSecondSelected = input.hasInterest,
                onSelect = { onIntent(TransactionEditIntent.InstallmentInterestSelected(it)) },
                modifier = Modifier.padding(top = FIELD_SPACING)
            )
            ExpandingSection(visible = input.hasInterest) {
                InterestFields(
                    state = state,
                    onIntent = onIntent,
                    shakeState = shakeState,
                    modifier = Modifier.padding(top = FIELD_SPACING)
                )
            }
            ExpandingSection(visible = !input.hasInterest) {
                state.interestFreeAmounts?.let {
                    InterestFreeSummary(
                        amounts = it,
                        modifier = Modifier.padding(top = FIELD_SPACING)
                    )
                }
            }
        }
    }
}

/** 유이자일 때의 이자율과 회차별 금액 */
@Composable
private fun InterestFields(
    state: TransactionEditUiState,
    onIntent: (TransactionEditIntent) -> Unit,
    shakeState: FieldShakeState,
    modifier: Modifier = Modifier
) {
    val input = state.installment
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(FIELD_SPACING)) {
        InstallmentTextField(
            value = input.interestRateInput,
            onValueChange = { onIntent(TransactionEditIntent.InstallmentRateChanged(it)) },
            labelRes = R.string.installment_rate_label,
            placeholderRes = R.string.installment_rate_placeholder,
            suffixRes = R.string.installment_rate_suffix,
            errorRes = R.string.installment_rate_error.takeIf { input.showsInterestRateError },
            keyboardType = KeyboardType.Decimal,
            modifier = Modifier.shakeOnError(shakeState, input.isInterestRateError)
        )
        // 접히는 동안에도 내용이 먼저 사라지지 않게, 할부를 골랐는지는 보지 않고 금액이 있는지만 본다
        if (input.roundAmountInputs.isNotEmpty()) {
            InstallmentTotalBox(
                total = input.roundAmountsTotal,
                principal = state.amountInput.toLongOrNull()
            )
            RoundAmounts(state = state, onIntent = onIntent, shakeState = shakeState)
        }
    }
}

/** 고른 것에 따라 펼쳐지고 접히는 칸 묶음. 처음 그릴 때는 움직임 없이 바로 보이거나 숨는다 (#361) */
@Composable
internal fun ExpandingSection(
    visible: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = expandVertically(tween(EXPAND_MILLIS), expandFrom = Alignment.Top) +
            fadeIn(tween(EXPAND_MILLIS)),
        exit = shrinkVertically(tween(EXPAND_MILLIS), shrinkTowards = Alignment.Top) +
            fadeOut(tween(EXPAND_MILLIS))
    ) {
        Column(content = content)
    }
}

/** 둘 중 하나를 고르는 버튼. 스크린리더는 묶음 이름([labelRes])과 버튼마다 선택 상태를 읽는다 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TwoChoiceRow(
    @StringRes labelRes: Int,
    @StringRes firstRes: Int,
    @StringRes secondRes: Int,
    isSecondSelected: Boolean,
    onSelect: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val label = stringResource(labelRes)
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = label }
    ) {
        listOf(false to firstRes, true to secondRes).forEachIndexed { index, (value, textRes) ->
            ChoiceSegment(
                text = stringResource(textRes),
                selected = value == isSecondSelected,
                onClick = { onSelect(value) },
                index = index,
                count = 2
            )
        }
    }
}

@Composable
private fun InstallmentTextField(
    value: String,
    onValueChange: (String) -> Unit,
    @StringRes labelRes: Int,
    @StringRes placeholderRes: Int,
    @StringRes suffixRes: Int,
    @StringRes errorRes: Int?,
    keyboardType: KeyboardType,
    modifier: Modifier = Modifier
) {
    val errorText = errorRes?.let { stringResource(it) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .fillMaxWidth()
            .semantics { if (errorText != null) error(errorText) },
        label = { Text(stringResource(labelRes)) },
        placeholder = { Text(stringResource(placeholderRes)) },
        suffix = { Text(stringResource(suffixRes)) },
        supportingText = errorText?.let { { Text(it) } },
        isError = errorText != null,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true
    )
}

/** 무이자는 고칠 금액이 없어 "1회 333,334원, 2회부터 333,333원씩" 한 줄로 보여 준다 */
@Composable
private fun InterestFreeSummary(amounts: List<Long>, modifier: Modifier = Modifier) {
    val first = amounts.first()
    val rest = amounts.last()
    SummaryBox(modifier = modifier) {
        Text(
            text = if (first == rest) {
                stringResource(R.string.installment_interest_free_summary_even, formatAmount(rest))
            } else {
                stringResource(
                    R.string.installment_interest_free_summary,
                    formatAmount(first),
                    formatAmount(rest)
                )
            },
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** 계산 결과를 입력 칸과 구분해 보여 주는 옅은 배경 상자. 무이자·유이자가 함께 쓴다 (#315) */
@Composable
private fun SummaryBox(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content
        )
    }
}

/** 유이자 회차별 금액. 회차가 많으면 앞의 몇 회만 보여 주고 "모두 보기"로 펼친다 */
@Composable
private fun RoundAmounts(
    state: TransactionEditUiState,
    onIntent: (TransactionEditIntent) -> Unit,
    shakeState: FieldShakeState
) {
    val input = state.installment
    val amounts = input.roundAmountInputs
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    // 접힌 회차에 오류가 있으면 보이도록 모두 펼친다
    val showsAll = isExpanded || amounts.size <= MAX_ROUNDS_WITHOUT_COLLAPSE ||
        input.roundAmountErrors.any { it >= COLLAPSED_ROUNDS }
    val currentYear = remember { LocalDate.now().year }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.installment_rounds_title),
                style = MaterialTheme.typography.labelLarge
            )
            InfoTooltipButton(
                text = stringResource(R.string.installment_rounds_info),
                contentDescription = stringResource(R.string.installment_rounds_info_description)
            )
        }
        amounts.take(if (showsAll) amounts.size else COLLAPSED_ROUNDS).forEachIndexed { index, it ->
            RoundAmountRow(
                round = index + 1,
                date = InstallmentCalculator.roundDate(state.date, index + 1),
                currentYear = currentYear,
                amountInput = it,
                isError = index in input.roundAmountErrors,
                shakeState = shakeState,
                onAmountChange = { amount ->
                    onIntent(TransactionEditIntent.InstallmentRoundAmountChanged(index, amount))
                }
            )
        }
        if (!showsAll) {
            TextButton(
                onClick = { isExpanded = true },
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(stringResource(R.string.installment_show_all_rounds))
            }
        }
    }
}

@Composable
private fun RoundAmountRow(
    round: Int,
    date: LocalDate,
    currentYear: Int,
    amountInput: String,
    isError: Boolean,
    shakeState: FieldShakeState,
    onAmountChange: (String) -> Unit
) {
    // 12개월이 넘으면 같은 날짜가 반복되므로 올해가 아니면 연도를 붙인다
    val pattern = stringResource(
        if (date.year == currentYear) {
            R.string.installment_round_date_pattern
        } else {
            R.string.installment_round_date_pattern_with_year
        }
    )
    val dateText = date.format(DateTimeFormatter.ofPattern(pattern))
    val amount = amountInput.toLongOrNull()
    val description = if (amount == null) {
        stringResource(R.string.installment_round_description_empty, round, dateText)
    } else {
        stringResource(
            R.string.installment_round_description,
            round,
            dateText,
            formatAmount(amount)
        )
    }
    val label = stringResource(R.string.installment_round_label, round, dateText)
    val errorText = if (isError) stringResource(R.string.transaction_amount_error) else null

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            // 큰 글꼴에서 "2027년 1" / "월 25일"로 끊기지 않게 한다
            text = remember(label) { label.withLineBreaksOnlyAtSpaces() },
            style = MaterialTheme.typography.bodyMedium,
            // 스크린리더에는 입력창 하나가 "1회차, 12월 25일, 345,834원"으로 함께 읽는다
            modifier = Modifier
                .weight(1f)
                .clearAndSetSemantics {}
        )
        OutlinedTextField(
            value = amountInput,
            onValueChange = onAmountChange,
            modifier = Modifier
                .weight(1f)
                .shakeOnError(shakeState, isError)
                .semantics {
                    contentDescription = description
                    if (errorText != null) error(errorText)
                },
            suffix = {
                Text(
                    text = stringResource(R.string.transaction_amount_suffix),
                    modifier = Modifier.clearAndSetSemantics {}
                )
            },
            supportingText = errorText?.let { { Text(it) } },
            isError = isError,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )
    }
}

/**
 * 회차 금액의 합계와 이자. 총 금액 칸은 원금이라 합계와 다르므로 따로 보여 준다 (#315).
 *
 * 아래 회차 금액을 고치는 동안 입력 칸이 위아래로 움직이지 않도록, 계산할 수 없어도 줄은 남기고 "-"로 둔다
 */
@Composable
private fun InstallmentTotalBox(total: Long?, principal: Long?) {
    // 회차 금액을 원금보다 적게 고쳤으면 이자를 말할 수 없다
    val interest = if (total == null || principal == null) {
        null
    } else {
        (total - principal).takeIf { it >= 0 }
    }
    SummaryBox {
        TotalBoxRow(
            labelRes = R.string.installment_total_payment_label,
            amount = total,
            style = MaterialTheme.typography.titleMedium
        )
        TotalBoxRow(
            labelRes = R.string.installment_interest_label,
            amount = interest,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 왼쪽 이름, 오른쪽 금액. 큰 글꼴에서 한 줄에 안 들어가면 금액을 다음 줄로 내린다 */
@Composable
private fun TotalBoxRow(
    @StringRes labelRes: Int,
    amount: Long?,
    style: TextStyle,
    color: Color = Color.Unspecified
) {
    val unavailable = stringResource(R.string.installment_amount_unavailable_description)
    FlowRow(
        // 스크린리더가 "총 납부 금액, 1,024,999원"처럼 한 번에 읽도록 묶는다
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = stringResource(labelRes), style = style, color = color)
        if (amount == null) {
            Text(
                text = stringResource(R.string.installment_amount_unavailable),
                style = style,
                color = color,
                modifier = Modifier.clearAndSetSemantics { text = AnnotatedString(unavailable) }
            )
        } else {
            Text(
                text = stringResource(R.string.home_amount, formatAmount(amount)),
                style = style,
                color = color
            )
        }
    }
}

/** 이 개월 수까지는 접지 않고 모두 보여 준다 */
private const val MAX_ROUNDS_WITHOUT_COLLAPSE = 6

/** 접었을 때 보여 주는 회차 수 */
private const val COLLAPSED_ROUNDS = 3

private const val EXPAND_MILLIS = 250

// 입력 화면의 칸 사이 간격과 같다
internal val FIELD_SPACING = 16.dp

@Preview(name = "할부 유이자", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "할부 유이자 · 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "할부 유이자 · 글꼴 2배", fontScale = 2f)
@Composable
private fun InstallmentFieldsPreview() {
    CashNoteTheme {
        InstallmentFields(
            state = TransactionEditUiState(
                amountInput = "1000000",
                date = LocalDate.of(2026, 12, 25),
                installment = InstallmentInput(
                    isSelected = true,
                    monthsInput = "3",
                    hasInterest = true,
                    interestRateInput = "15",
                    roundAmountInputs = listOf("345834", "341666", "337499")
                )
            ),
            onIntent = {}
        )
    }
}
