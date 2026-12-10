package com.namhs.cashnote.presentation.transaction

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.ExchangeRate
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.buttonLabelRes
import com.namhs.cashnote.presentation.component.labelRes
import com.namhs.cashnote.presentation.component.withNoBreakSpaces
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.launch

/** ViewModel과 [TransactionEditScreen]을 연결한다 */
@Composable
fun TransactionEditRoute(
    onBack: () -> Unit,
    viewModel: TransactionEditViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                TransactionEditSideEffect.NavigateBack -> onBack()

                // 스낵바가 닫힐 때까지 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                is TransactionEditSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }
            }
        }
    }

    TransactionEditScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditScreen(
    state: TransactionEditUiState,
    onIntent: (TransactionEditIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    val titleRes = if (state.isEditMode) {
        R.string.transaction_edit_title_edit
    } else {
        R.string.transaction_edit_title
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(titleRes)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(TransactionEditIntent.BackClicked) }) {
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
        if (state.isLoading) {
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            TransactionEditForm(
                state = state,
                onIntent = onIntent,
                // edge-to-edge라 키보드가 올라와도 창이 줄지 않는다. 스크롤 영역을 키보드 위까지로 줄여
                // 메모처럼 아래쪽 칸도 포커스하면 키보드 위로 올라오게 한다.
                // Scaffold가 이미 준 하단 시스템 바 여백은 consume해 키보드 높이와 겹쳐 더하지 않는다
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .fillMaxSize()
            )
        }
    }
}

@Composable
private fun TransactionEditForm(
    state: TransactionEditUiState,
    onIntent: (TransactionEditIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TypeSelector(
            selected = state.type,
            onSelect = { onIntent(TransactionEditIntent.TypeChanged(it)) }
        )

        PaymentMethodSelector(
            type = state.type,
            selected = state.paymentMethod,
            onSelect = { onIntent(TransactionEditIntent.PaymentMethodSelected(it)) }
        )

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CurrencySelector(
                    selectedCode = state.currencyCode,
                    options = state.foreignCurrencyOptions,
                    exchangeRates = state.exchangeRates,
                    onSelect = { onIntent(TransactionEditIntent.CurrencySelected(it)) },
                    modifier = Modifier.width(CURRENCY_FIELD_WIDTH)
                )
                AmountField(
                    state = state,
                    onAmountChange = { onIntent(TransactionEditIntent.AmountChanged(it)) },
                    modifier = Modifier.weight(1f)
                )
            }
            AmountSupportingText(state = state)
        }

        CategorySelector(
            categories = state.categories,
            selectedId = state.selectedCategoryId,
            isError = state.isCategoryError,
            onSelect = { onIntent(TransactionEditIntent.CategorySelected(it)) }
        )

        DateField(
            date = state.date,
            onDateSelect = { onIntent(TransactionEditIntent.DateSelected(it)) }
        )

        OutlinedTextField(
            value = state.memo,
            onValueChange = { onIntent(TransactionEditIntent.MemoChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.transaction_memo_label)) },
            singleLine = true
        )

        Button(
            onClick = { onIntent(TransactionEditIntent.SaveClicked) },
            enabled = state.isSaveEnabled,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}

/** 원화와 저장된 환율이 있는 외화 중에서 고른다. null은 원화 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CurrencySelector(
    selectedCode: String?,
    options: List<String>,
    exchangeRates: List<ExchangeRate>,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val krwLabel = stringResource(R.string.transaction_currency_krw)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedCode ?: krwLabel,
            onValueChange = {},
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            label = { Text(stringResource(R.string.transaction_currency_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            singleLine = true
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(krwLabel) },
                onClick = {
                    onSelect(null)
                    expanded = false
                }
            )
            options.forEach { code ->
                val name = exchangeRates.find { it.currencyCode == code }?.currencyName
                DropdownMenuItem(
                    text = { Text(if (name == null) code else "$code · $name") },
                    onClick = {
                        onSelect(code)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** 금액 입력. 외화면 소수 입력 키보드를 쓰고 아래에 원화 환산 금액과 적용 환율을 보여 준다 */
@Composable
private fun AmountField(
    state: TransactionEditUiState,
    onAmountChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val code = state.currencyCode
    val errorText = amountErrorText(state)

    OutlinedTextField(
        value = state.amountInput,
        onValueChange = onAmountChange,
        // 안내 문구는 통화 칸까지 걸친 아래 줄(AmountSupportingText)에 두므로, 스크린리더에는 여기서 오류를 알린다
        modifier = modifier.semantics { if (errorText != null) error(errorText) },
        label = { Text(stringResource(R.string.transaction_amount_label)) },
        suffix = { Text(code ?: stringResource(R.string.transaction_amount_suffix)) },
        isError = errorText != null,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (code == null) KeyboardType.Number else KeyboardType.Decimal
        ),
        singleLine = true
    )
}

/** 금액 칸의 오류 문구. 오류가 없으면 null */
@Composable
private fun amountErrorText(state: TransactionEditUiState): String? = when {
    state.isAmountError -> stringResource(R.string.transaction_amount_error)

    state.isRateUnavailableOffline ->
        stringResource(R.string.transaction_rate_unavailable_offline)

    state.isRateUnavailable -> stringResource(R.string.transaction_rate_unavailable)

    else -> null
}

/**
 * 통화·금액 줄 아래 전체 폭에 오류 또는 환산 안내를 보여 준다.
 *
 * 입력창의 supportingText로 두면 금액 칸 폭에 갇혀 큰 글꼴에서 한 단어씩 줄바꿈되므로 따로 둔다.
 */
@Composable
private fun AmountSupportingText(state: TransactionEditUiState, modifier: Modifier = Modifier) {
    val errorText = amountErrorText(state)
    val code = state.currencyCode
    val text = when {
        errorText != null -> errorText

        code != null && state.appliedRate != null -> {
            val conversion = conversionText(
                code = code,
                rate = state.appliedRate,
                rateDate = state.rateDate,
                rateUpdatedAt = state.rateUpdatedAt,
                convertedKrw = state.convertedKrw
            )
            if (state.isUsingCachedRateOffline) {
                "$conversion\n${stringResource(R.string.transaction_rate_offline_cached)}"
            } else {
                conversion
            }
        }

        else -> return
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (errorText != null) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        // 입력창 안내 문구와 같은 들여쓰기
        modifier = modifier.padding(horizontal = 16.dp)
    )
}

/**
 * "≈ 18,131원 · 1 USD = 1,450.5원 · 2026. 11. 13. 기준" 형식의 안내 문구.
 *
 * 다음 줄에는 환율 출처를 붙인다. 첫 줄은 이미 길어 작은 화면에서 어색하게 꺾이므로 둘째 줄에 둔다.
 * 최신 환율이면 "2026. 11. 16. 오후 2:30 갱신 · 출처: 한국수출입은행"처럼 받아 저장한 시각과 함께,
 * 저장 당시 환율이면 "출처: 한국수출입은행"만 둔다.
 */
@Composable
private fun conversionText(
    code: String,
    rate: BigDecimal,
    rateDate: LocalDate?,
    rateUpdatedAt: Instant?,
    convertedKrw: Long?
): String {
    val conversionLine = conversionLine(code, rate, rateDate, convertedKrw)
    val sourceText = stringResource(
        R.string.transaction_rate_source,
        stringResource(R.string.rate_source_name)
    )
    if (rateUpdatedAt == null) return "$conversionLine\n$sourceText"
    val updatedAtText = remember(rateUpdatedAt) {
        rateUpdatedAt.atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT))
            .withNoBreakSpaces()
    }
    val updatedAtLine =
        stringResource(R.string.transaction_rate_updated_at, updatedAtText, sourceText)
    return "$conversionLine\n$updatedAtLine"
}

@Composable
private fun conversionLine(
    code: String,
    rate: BigDecimal,
    rateDate: LocalDate?,
    convertedKrw: Long?
): String {
    val rateText = remember(rate) { rateFormat().format(rate.stripTrailingZeros()) }
    val rateLine = if (rateDate == null) {
        stringResource(R.string.transaction_rate_saved, code, rateText)
    } else {
        // 큰 글꼴에서 날짜 중간("2026. 12." / "4.")에서 줄이 바뀌지 않게 한 덩어리로 만든다
        val dateText = rateDate.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            .withNoBreakSpaces()
        stringResource(R.string.transaction_rate_latest, code, rateText, dateText)
    }
    if (convertedKrw == null) return rateLine
    val krwText = NumberFormat.getNumberInstance(Locale.KOREA).format(convertedKrw)
    return stringResource(R.string.transaction_converted_krw, krwText, rateLine)
}

// 환율은 외화 1단위당 원화라 JPY(9.3512)처럼 소수 넷째 자리까지 보여 준다
private fun rateFormat(): NumberFormat = NumberFormat.getNumberInstance(Locale.KOREA).apply {
    maximumFractionDigits = 4
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeSelector(selected: TransactionType, onSelect: (TransactionType) -> Unit) {
    // 지출을 더 자주 입력하므로 앞에 둔다
    val options = listOf(
        TransactionType.EXPENSE to R.string.transaction_type_expense,
        TransactionType.INCOME to R.string.transaction_type_income
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (type, labelRes) ->
            SegmentedButton(
                selected = type == selected,
                onClick = { onSelect(type) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size)
            ) {
                Text(stringResource(labelRes))
            }
        }
    }
}

/**
 * 카드·계좌이체·현금·기타. 자주 쓰는 순서로 카드를 앞에 둔다.
 * 화면에 보이는 라벨은 없고, 스크린리더는 지출이면 "결제수단", 수입이면 "입금 방법"으로 읽는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentMethodSelector(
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
            SegmentedButton(
                selected = method == selected,
                onClick = { onSelect(method) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = PAYMENT_METHOD_OPTIONS.size
                )
            ) {
                // 버튼 4개가 한 줄에 들어가도록 짧은 이름을 쓰고, 스크린리더는 전체 이름으로 읽는다
                val fullLabel = stringResource(method.labelRes())
                Text(
                    text = stringResource(method.buttonLabelRes()),
                    modifier = Modifier.semantics { contentDescription = fullLabel }
                )
            }
        }
    }
}

private val PAYMENT_METHOD_OPTIONS =
    listOf(PaymentMethod.CARD, PaymentMethod.BANK_TRANSFER, PaymentMethod.CASH, PaymentMethod.OTHER)

@Composable
private fun CategorySelector(
    categories: List<Category>,
    selectedId: Long?,
    isError: Boolean,
    onSelect: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = stringResource(R.string.transaction_category_label),
            style = MaterialTheme.typography.labelLarge
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { category ->
                FilterChip(
                    selected = category.id == selectedId,
                    onClick = { onSelect(category.id) },
                    label = { Text(category.name) }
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
private fun DateField(date: LocalDate, onDateSelect: (LocalDate) -> Unit) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    val formatter = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG) }

    val dateText = date.format(formatter)
    val dateLabel = stringResource(R.string.transaction_date_label)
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
            singleLine = true
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    onClickLabel = stringResource(R.string.transaction_date_select),
                    role = Role.Button
                ) { showDialog = true }
                // "날짜, 2026년 11월 16일, 버튼"처럼 읽힌다
                .semantics { contentDescription = "$dateLabel, $dateText" }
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

private val CURRENCY_FIELD_WIDTH = 128.dp

private val previewCategories = listOf(
    Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373),
    Category(2, "교통", TransactionType.EXPENSE, "transport", 0xFF64B5F6),
    Category(3, "쇼핑", TransactionType.EXPENSE, "shopping", 0xFFBA68C8)
)

@Preview(name = "입력", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun TransactionEditScreenPreview() {
    CashNoteTheme {
        TransactionEditScreen(
            state = TransactionEditUiState(
                amountInput = "12500",
                categories = previewCategories,
                selectedCategoryId = 1,
                date = LocalDate.of(2026, 11, 10),
                memo = "점심"
            ),
            onIntent = {}
        )
    }
}

private val previewUsd = ExchangeRate(
    currencyCode = "USD",
    currencyName = "미국 달러",
    unit = 1,
    baseRate = BigDecimal("1450.5"),
    rateDate = LocalDate.of(2026, 11, 13),
    updatedAt = Instant.parse("2026-11-13T03:00:00Z")
)

@Preview(name = "외화 입력", uiMode = Configuration.UI_MODE_NIGHT_NO)
// 큰 글꼴에서 환산 안내가 전체 폭으로 펼쳐지는지 확인한다
@Preview(name = "외화 입력 · 글꼴 2배", fontScale = 2f)
@Composable
private fun TransactionEditScreenForeignPreview() {
    CashNoteTheme {
        TransactionEditScreen(
            state = TransactionEditUiState(
                amountInput = "12.5",
                currencyCode = "USD",
                exchangeRates = listOf(previewUsd),
                appliedRate = previewUsd.ratePerUnit,
                rateDate = previewUsd.rateDate,
                rateUpdatedAt = previewUsd.updatedAt,
                categories = previewCategories,
                selectedCategoryId = 1,
                date = LocalDate.of(2026, 11, 13),
                memo = "커피"
            ),
            onIntent = {}
        )
    }
}

// 기존 외화 거래 수정: 기준일·갱신 시각 대신 출처만 둘째 줄에 둔다
@Preview(name = "저장 당시 환율", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun TransactionEditScreenSavedRatePreview() {
    CashNoteTheme {
        TransactionEditScreen(
            state = TransactionEditUiState(
                amountInput = "12.5",
                currencyCode = "USD",
                exchangeRates = listOf(previewUsd),
                appliedRate = previewUsd.ratePerUnit,
                categories = previewCategories,
                selectedCategoryId = 1,
                date = LocalDate.of(2026, 11, 13)
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "오프라인 외화 입력", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun TransactionEditScreenOfflinePreview() {
    CashNoteTheme {
        TransactionEditScreen(
            state = TransactionEditUiState(
                amountInput = "12.5",
                currencyCode = "USD",
                exchangeRates = listOf(previewUsd),
                appliedRate = previewUsd.ratePerUnit,
                rateDate = previewUsd.rateDate,
                rateUpdatedAt = previewUsd.updatedAt,
                isOffline = true,
                categories = previewCategories,
                date = LocalDate.of(2026, 11, 13)
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "환율 없음", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TransactionEditScreenRateUnavailablePreview() {
    CashNoteTheme {
        TransactionEditScreen(
            state = TransactionEditUiState(
                amountInput = "20",
                currencyCode = "EUR",
                categories = previewCategories,
                date = LocalDate.of(2026, 11, 13)
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "검증 오류", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun TransactionEditScreenErrorPreview() {
    CashNoteTheme {
        TransactionEditScreen(
            state = TransactionEditUiState(
                categories = previewCategories,
                date = LocalDate.of(2026, 11, 10),
                isAmountError = true,
                isCategoryError = true
            ),
            onIntent = {}
        )
    }
}
