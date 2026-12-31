package com.namhs.cashnote.presentation.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// 거래 입력 화면과 반복 거래 입력 화면(#104)이 함께 쓰는 입력 부품

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TypeSelector(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
    // 지출을 더 자주 입력하므로 앞에 둔다
    val options = listOf(
        TransactionType.EXPENSE to R.string.transaction_type_expense,
        TransactionType.INCOME to R.string.transaction_type_income
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (type, labelRes) ->
            ChoiceSegment(
                text = stringResource(labelRes),
                selected = type == selected,
                onClick = { onSelect(type) },
                index = index,
                count = options.size
            )
        }
    }
}

/**
 * 카드·계좌이체·현금·기타. 자주 쓰는 순서로 카드를 앞에 둔다.
 * 화면에 보이는 라벨은 없고, 스크린리더는 지출이면 "결제수단", 수입이면 "입금 방법"으로 읽는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PaymentMethodSelector(
    type: TransactionType,
    selected: PaymentMethod,
    onSelect: (PaymentMethod) -> Unit
) {
    val label = stringResource(
        when (type) {
            TransactionType.EXPENSE -> R.string.transaction_payment_method_label
            TransactionType.INCOME -> R.string.transaction_payment_method_label_income
        }
    )
    SingleChoiceSegmentedButtonRow(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = label }
    ) {
        PAYMENT_METHOD_OPTIONS.forEachIndexed { index, method ->
            // 버튼 4개가 한 줄에 들어가도록 짧은 이름을 쓰고, 스크린리더는 전체 이름으로 읽는다
            val fullLabel = stringResource(method.labelRes())
            ChoiceSegment(
                text = stringResource(method.buttonLabelRes()),
                selected = method == selected,
                onClick = { onSelect(method) },
                index = index,
                count = PAYMENT_METHOD_OPTIONS.size,
                contentDescription = fullLabel
            )
        }
    }
}

private val PAYMENT_METHOD_OPTIONS =
    listOf(PaymentMethod.CARD, PaymentMethod.BANK_TRANSFER, PaymentMethod.CASH, PaymentMethod.OTHER)

@Composable
internal fun CategorySelector(
    categories: List<Category>,
    selectedId: Long?,
    isError: Boolean,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.transaction_category_label),
            style = MaterialTheme.typography.labelLarge
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { category ->
                FilterChip(
                    selected = category.id == selectedId,
                    onClick = { onSelect(category.id) },
                    label = { Text(category.name) },
                    leadingIcon = {
                        CategoryGlyph(
                            icon = category.icon,
                            color = category.color,
                            selected = category.id == selectedId,
                            modifier = Modifier.size(FilterChipDefaults.IconSize)
                        )
                    },
                    // 굵게 하면 칩 폭이 바뀌어 고를 때마다 옆 칩이 밀리므로 색만 맞춘다 (#342)
                    colors = FilterChipDefaults.filterChipColors(
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }
        if (isError) {
            Text(
                text = stringResource(R.string.transaction_category_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateField(
    date: LocalDate,
    onDateSelect: (LocalDate) -> Unit,
    dateLabel: String = stringResource(R.string.transaction_date_label),
    supportingText: String? = null
) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG) }

    val dateText = date.format(formatter)
    // 읽기 전용 입력창은 클릭을 받지 않으므로 위에 투명한 클릭 영역을 덮는다
    Box {
        OutlinedTextField(
            value = dateText,
            onValueChange = {},
            // 스크린리더에는 아래 클릭 영역 하나로만 읽히게 입력창의 의미는 지운다
            modifier = Modifier
                .fillMaxWidth()
                .clearAndSetSemantics {},
            readOnly = true,
            label = { Text(dateLabel) },
            supportingText = supportingText?.let { { Text(it) } },
            singleLine = true
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    onClickLabel = stringResource(R.string.transaction_date_select),
                    role = Role.Button
                ) { showDialog = true }
                // "날짜, 2026년 11월 16일, 버튼"처럼 읽힌다. 입력창의 의미를 지웠으므로 설명도 여기서 함께 읽힌다
                .semantics {
                    contentDescription = listOfNotNull(dateLabel, dateText, supportingText)
                        .joinToString(", ")
                }
        )
    }

    if (showDialog) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = date.toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = pickerState.selectedDateMillis
                        if (millis != null) onDateSelect(utcMillisToLocalDate(millis))
                        showDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

// DatePicker는 UTC 자정 기준 밀리초를 쓴다
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun utcMillisToLocalDate(millis: Long): LocalDate =
    Instant.ofEpochMilli(millis).atOffset(ZoneOffset.UTC).toLocalDate()
