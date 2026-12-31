package com.namhs.cashnote.presentation.recurring

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.usecase.AddRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.CountRecurringPendingPaymentsUseCase
import com.namhs.cashnote.domain.usecase.DeleteRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.GetCategoriesUseCase
import com.namhs.cashnote.domain.usecase.GetRecurringTransactionUseCase
import com.namhs.cashnote.domain.usecase.UpdateRecurringTransactionUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import com.namhs.cashnote.presentation.transaction.TransactionEditViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel
class RecurringEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    clock: Clock,
    private val getRecurringTransaction: GetRecurringTransactionUseCase,
    private val getCategories: GetCategoriesUseCase,
    private val addRecurringTransaction: AddRecurringTransactionUseCase,
    private val updateRecurringTransaction: UpdateRecurringTransactionUseCase,
    private val deleteRecurringTransaction: DeleteRecurringTransactionUseCase,
    private val countPendingPayments: CountRecurringPendingPaymentsUseCase
) : MviViewModel<RecurringEditUiState, RecurringEditIntent, RecurringEditSideEffect>(
    LocalDate.now(clock).let { today ->
        RecurringEditUiState(dayOfMonth = today.dayOfMonth, startDate = today)
    }
) {
    // toRoute()는 내부에서 Android Bundle을 써서 JVM 단위 테스트에서 동작하지 않으므로 키로 직접 읽는다
    private val recurringId: Long = savedStateHandle.get<Long>(ARG_RECURRING_ID) ?: 0L

    // 수정 모드에서 불러온 원본. 저장 시 id와 켜짐 여부·마지막 기록일을 유지하는 데 쓴다
    private var original: RecurringTransaction? = null

    init {
        observeCategories()
        if (recurringId != 0L) load(recurringId)
    }

    override fun onIntent(intent: RecurringEditIntent) {
        when (intent) {
            is RecurringEditIntent.TypeChanged -> {
                if (intent.type == currentState.type) return
                // 카테고리는 유형별로 다르므로 선택을 초기화한다
                setState {
                    copy(type = intent.type, selectedCategoryId = null, isCategoryError = false)
                }
            }

            is RecurringEditIntent.PaymentMethodSelected ->
                setState { copy(paymentMethod = intent.paymentMethod) }

            // 금액 변동이면 금액을 비워도 되므로, 바꿀 때 남아 있던 금액 오류를 지운다
            is RecurringEditIntent.AmountVariesChanged ->
                setState { copy(amountVaries = intent.amountVaries, isAmountError = false) }

            is RecurringEditIntent.AmountChanged -> {
                val amount =
                    TransactionEditViewModel.sanitizeAmount(intent.input, isForeign = false)
                setState { copy(amountInput = amount, isAmountError = false) }
            }

            is RecurringEditIntent.CategorySelected ->
                setState { copy(selectedCategoryId = intent.categoryId, isCategoryError = false) }

            is RecurringEditIntent.NameChanged ->
                setState { copy(name = intent.name, isNameError = false) }

            is RecurringEditIntent.DayOfMonthSelected ->
                setState { copy(dayOfMonth = intent.dayOfMonth.coerceIn(1, 31)) }

            is RecurringEditIntent.StartDateSelected ->
                setState { copy(startDate = intent.date) }

            RecurringEditIntent.SaveClicked -> save()

            RecurringEditIntent.BackClicked -> postSideEffect(RecurringEditSideEffect.NavigateBack)

            RecurringEditIntent.DeleteClicked -> confirmDelete()

            RecurringEditIntent.DeleteConfirmed -> delete()

            RecurringEditIntent.DeleteCancelled -> {
                // 삭제 중에는 닫지 않는다. 끝나면 화면을 떠나거나 알아서 닫힌다
                if (currentState.isSaving) return
                setState { copy(isConfirmingDelete = false) }
            }
        }
    }

    // 유형이 바뀔 때마다 해당 유형의 카테고리를 다시 구독한다
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeCategories() {
        viewModelScope.launch {
            uiState.map { it.type }
                .distinctUntilChanged()
                .flatMapLatest { type -> getCategories(type) }
                .collect { categories -> setState { copy(categories = categories) } }
        }
    }

    private fun load(id: Long) {
        setState { copy(isEditMode = true, isLoading = true) }
        viewModelScope.launch {
            val recurring = getRecurringTransaction(id)
            if (recurring == null) {
                postSideEffect(RecurringEditSideEffect.ShowMessage(R.string.recurring_not_found))
                postSideEffect(RecurringEditSideEffect.NavigateBack)
                return@launch
            }
            original = recurring
            setState {
                copy(
                    isLoading = false,
                    type = recurring.type,
                    paymentMethod = recurring.paymentMethod,
                    amountVaries = recurring.amountVaries,
                    // 금액 변동에서 0은 예상 금액을 비워 둔 것이라 빈 칸으로 보여 준다
                    amountInput = if (recurring.amountVaries && recurring.amount == 0L) {
                        ""
                    } else {
                        recurring.amount.toString()
                    },
                    selectedCategoryId = recurring.categoryId,
                    name = recurring.name,
                    dayOfMonth = recurring.dayOfMonth,
                    startDate = recurring.startDate
                )
            }
        }
    }

    private fun save() {
        val state = currentState
        if (!state.isSaveEnabled) return

        val entered = state.amountInput.toLongOrNull()?.takeIf { it > 0 }
        // 금액 고정은 0보다 커야 한다. 금액 변동의 예상 금액은 비워도 되고, 비우거나 0이면 0으로 저장한다
        val amount = if (state.amountVaries) entered ?: 0L else entered
        val categoryId = state.selectedCategoryId
        val name = state.name.trim()
        if (amount == null || categoryId == null || name.isEmpty()) {
            setState {
                copy(
                    isAmountError = amount == null,
                    isCategoryError = categoryId == null,
                    isNameError = name.isEmpty()
                )
            }
            postSideEffect(RecurringEditSideEffect.InputRejected)
            return
        }

        setState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                val base = original
                val edited = RecurringTransaction(
                    id = base?.id ?: 0,
                    name = name,
                    amount = amount,
                    type = state.type,
                    categoryId = categoryId,
                    paymentMethod = state.paymentMethod,
                    dayOfMonth = state.dayOfMonth,
                    startDate = state.startDate,
                    // 켜짐 여부와 마지막 기록일은 수정으로 바뀌지 않는다
                    enabled = base?.enabled ?: true,
                    lastRecordedDate = base?.lastRecordedDate,
                    amountVaries = state.amountVaries
                )
                if (base == null) {
                    addRecurringTransaction(edited)
                } else {
                    updateRecurringTransaction(edited)
                }
                postSideEffect(RecurringEditSideEffect.NavigateBack)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isSaving = false) }
                postSideEffect(RecurringEditSideEffect.ShowMessage(R.string.recurring_save_failed))
            }
        }
    }

    // 함께 지워질 입력 대기 수를 센 뒤 확인 창을 띄운다 (#187). 세지 못하면 0건으로 보고 기본 문구만 보인다
    private fun confirmDelete() {
        val recurring = original ?: return
        if (!currentState.isSaveEnabled || currentState.isConfirmingDelete) return
        viewModelScope.launch {
            val count = try {
                countPendingPayments(recurring.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                0
            }
            setState { copy(isConfirmingDelete = true, pendingPaymentCount = count) }
        }
    }

    private fun delete() {
        val recurring = original ?: return
        // 확인 창이 떠 있을 때만, 이미 삭제 중이 아닐 때만 지운다
        if (!currentState.isConfirmingDelete || currentState.isSaving) return
        setState { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                deleteRecurringTransaction(recurring)
                postSideEffect(RecurringEditSideEffect.NavigateBack)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isSaving = false, isConfirmingDelete = false) }
                postSideEffect(
                    RecurringEditSideEffect.ShowMessage(R.string.recurring_delete_failed)
                )
            }
        }
    }

    companion object {
        /** 이동 인자 키. CashNoteDestination.RecurringEdit의 프로퍼티 이름과 같아야 한다 */
        internal const val ARG_RECURRING_ID = "recurringId"
    }
}
