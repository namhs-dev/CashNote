package com.namhs.cashnote.presentation.recurring

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.CategorySelector
import com.namhs.cashnote.presentation.component.DateField
import com.namhs.cashnote.presentation.component.FieldShakeState
import com.namhs.cashnote.presentation.component.PaymentMethodSelector
import com.namhs.cashnote.presentation.component.TypeSelector
import com.namhs.cashnote.presentation.component.mainButtonColors
import com.namhs.cashnote.presentation.component.shakeOnError
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import kotlinx.coroutines.launch

/** ViewModel과 [RecurringEditScreen]을 연결한다 */
@Composable
fun RecurringEditRoute(onBack: () -> Unit, viewModel: RecurringEditViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val shakeState = remember { FieldShakeState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                RecurringEditSideEffect.NavigateBack -> onBack()

                // 흔들리는 동안에도 다음 이벤트를 받는다. 다시 누르면 처음부터 다시 흔든다
                RecurringEditSideEffect.InputRejected -> launch { shakeState.shake() }

                // 스낵바가 닫힐 때까지 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                is RecurringEditSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }
            }
        }
    }

    RecurringEditScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState,
        shakeState = shakeState
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringEditScreen(
    state: RecurringEditUiState,
    onIntent: (RecurringEditIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    shakeState: FieldShakeState = remember { FieldShakeState() }
) {
    val titleRes = if (state.isEditMode) R.string.recurring_edit_title else R.string.recurring_add

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(titleRes)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(RecurringEditIntent.BackClicked) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_navigate_back)
                        )
                    }
                },
                actions = {
                    // 삭제는 이미 저장된 반복 거래를 고칠 때만 있다
                    if (state.isEditMode && !state.isLoading) {
                        IconButton(
                            onClick = { onIntent(RecurringEditIntent.DeleteClicked) },
                            enabled = state.isSaveEnabled
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_delete),
                                contentDescription = stringResource(R.string.action_delete)
                            )
                        }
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
            RecurringEditForm(
                state = state,
                onIntent = onIntent,
                shakeState = shakeState,
                // 거래 입력 화면과 같이, 키보드가 올라오면 스크롤 영역을 키보드 위까지로 줄인다
                modifier = Modifier
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .fillMaxSize()
            )
        }
    }

    if (state.isConfirmingDelete) {
        DeleteConfirmDialog(
            name = state.name,
            pendingPaymentCount = state.pendingPaymentCount,
            isDeleting = state.isSaving,
            onIntent = onIntent
        )
    }
}

@Composable
private fun RecurringEditForm(
    state: RecurringEditUiState,
    onIntent: (RecurringEditIntent) -> Unit,
    shakeState: FieldShakeState,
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
            onSelect = { onIntent(RecurringEditIntent.TypeChanged(it)) }
        )

        PaymentMethodSelector(
            type = state.type,
            selected = state.paymentMethod,
            onSelect = { onIntent(RecurringEditIntent.PaymentMethodSelected(it)) }
        )

        AmountVariesSwitch(
            checked = state.amountVaries,
            onCheckedChange = { onIntent(RecurringEditIntent.AmountVariesChanged(it)) }
        )

        OutlinedTextField(
            value = state.amountInput,
            onValueChange = { onIntent(RecurringEditIntent.AmountChanged(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .shakeOnError(shakeState, state.isAmountError),
            label = {
                Text(
                    stringResource(
                        if (state.amountVaries) {
                            R.string.recurring_expected_amount_label
                        } else {
                            R.string.transaction_amount_label
                        }
                    )
                )
            },
            suffix = { Text(stringResource(R.string.transaction_amount_suffix)) },
            isError = state.isAmountError,
            // 스위치를 켜고 끌 때 같은 자리의 설명이 바뀌어 자동 기록과 알림의 차이를 보여 준다
            supportingText = {
                Text(
                    stringResource(
                        when {
                            state.isAmountError -> R.string.transaction_amount_error
                            state.amountVaries -> R.string.recurring_amount_varies_hint
                            else -> R.string.recurring_amount_fixed_hint
                        }
                    )
                )
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true
        )

        CategorySelector(
            categories = state.categories,
            selectedId = state.selectedCategoryId,
            isError = state.isCategoryError,
            onSelect = { onIntent(RecurringEditIntent.CategorySelected(it)) },
            modifier = Modifier.shakeOnError(shakeState, state.isCategoryError)
        )

        OutlinedTextField(
            value = state.name,
            onValueChange = { onIntent(RecurringEditIntent.NameChanged(it)) },
            modifier = Modifier
                .fillMaxWidth()
                .shakeOnError(shakeState, state.isNameError),
            label = { Text(stringResource(R.string.recurring_name_label)) },
            placeholder = { Text(stringResource(R.string.recurring_name_placeholder)) },
            isError = state.isNameError,
            supportingText = {
                Text(
                    stringResource(
                        if (state.isNameError) {
                            R.string.recurring_name_error
                        } else {
                            R.string.recurring_name_hint
                        }
                    )
                )
            },
            singleLine = true
        )

        DayOfMonthSelector(
            dayOfMonth = state.dayOfMonth,
            showsMonthEndHint = state.showsMonthEndHint,
            onSelect = { onIntent(RecurringEditIntent.DayOfMonthSelected(it)) }
        )

        DateField(
            date = state.startDate,
            onDateSelect = { onIntent(RecurringEditIntent.StartDateSelected(it)) },
            dateLabel = stringResource(R.string.recurring_start_date_label),
            supportingText = stringResource(
                if (state.amountVaries) {
                    R.string.recurring_start_date_hint_varies
                } else {
                    R.string.recurring_start_date_hint
                }
            )
        )

        Button(
            onClick = { onIntent(RecurringEditIntent.SaveClicked) },
            enabled = state.isSaveEnabled,
            modifier = Modifier
                .fillMaxWidth()
                // 화면의 주 버튼이라 위의 입력 칸(56dp)과 같은 높이로 키운다 (#223)
                .heightIn(min = 56.dp),
            colors = mainButtonColors()
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}

/**
 * "금액이 매번 달라요" 스위치 줄. 줄 전체를 눌러도 바뀌고, 스크린리더는 문구와 켜짐 상태를 함께 읽는다
 */
@Composable
private fun AmountVariesSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.recurring_amount_varies_label),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(16.dp))
        // 줄이 눌림을 받으므로 스위치 자체는 누를 수 없게 둔다
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** 결제일 1~31일 중 하나를 고른다. 29일 이후면 그 날짜가 없는 달의 처리를 알린다 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayOfMonthSelector(
    dayOfMonth: Int,
    showsMonthEndHint: Boolean,
    onSelect: (Int) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = stringResource(R.string.recurring_day_of_month, dayOfMonth),
            onValueChange = {},
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            readOnly = true,
            label = { Text(stringResource(R.string.recurring_day_label)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            supportingText = if (showsMonthEndHint) {
                { Text(stringResource(R.string.recurring_month_end_hint)) }
            } else {
                null
            },
            singleLine = true
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            (1..31).forEach { day ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.recurring_day_of_month, day)) },
                    onClick = {
                        onSelect(day)
                        expanded = false
                    }
                )
            }
        }
    }
}

/** 삭제 확인. 삭제 중에는 버튼과 바깥 탭 닫기를 막는다 */
@Composable
private fun DeleteConfirmDialog(
    name: String,
    pendingPaymentCount: Int,
    isDeleting: Boolean,
    onIntent: (RecurringEditIntent) -> Unit
) {
    AlertDialog(
        onDismissRequest = { onIntent(RecurringEditIntent.DeleteCancelled) },
        title = { Text(stringResource(R.string.recurring_delete_confirm_title, name)) },
        text = {
            // 입력 대기가 있을 때만 함께 지워진다는 줄을 덧붙인다 (#187)
            val message = stringResource(R.string.recurring_delete_confirm_message)
            Text(
                if (pendingPaymentCount > 0) {
                    message + "\n" + stringResource(
                        R.string.recurring_delete_confirm_pending,
                        pendingPaymentCount
                    )
                } else {
                    message
                }
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onIntent(RecurringEditIntent.DeleteConfirmed) },
                enabled = !isDeleting
            ) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = if (isDeleting) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onIntent(RecurringEditIntent.DeleteCancelled) },
                enabled = !isDeleting
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

/** Material 비활성 글자 투명도 */
private const val DISABLED_ALPHA = 0.38f

private val previewCategories = listOf(
    Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373),
    Category(4, "주거·통신", TransactionType.EXPENSE, "home", 0xFF9575CD)
)

@Preview(name = "추가", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "추가 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecurringEditScreenPreview() {
    CashNoteTheme {
        RecurringEditScreen(
            state = RecurringEditUiState(
                categories = previewCategories,
                dayOfMonth = 31,
                startDate = LocalDate.of(2026, 12, 11)
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "금액 변동", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "금액 변동 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RecurringEditScreenAmountVariesPreview() {
    CashNoteTheme {
        RecurringEditScreen(
            state = RecurringEditUiState(
                categories = previewCategories,
                amountVaries = true,
                selectedCategoryId = 4,
                name = "가스비",
                dayOfMonth = 20,
                startDate = LocalDate.of(2026, 12, 11)
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "수정 오류")
@Composable
private fun RecurringEditScreenErrorPreview() {
    CashNoteTheme {
        RecurringEditScreen(
            state = RecurringEditUiState(
                isEditMode = true,
                categories = previewCategories,
                dayOfMonth = 25,
                startDate = LocalDate.of(2026, 12, 11),
                isAmountError = true,
                isCategoryError = true,
                isNameError = true
            ),
            onIntent = {}
        )
    }
}
