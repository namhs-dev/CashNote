package com.namhs.cashnote.presentation.pending

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.usecase.GetPendingRecurringPaymentsUseCase
import com.namhs.cashnote.domain.usecase.RestoreRecurringPaymentUseCase
import com.namhs.cashnote.domain.usecase.SkipRecurringPaymentUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@HiltViewModel
class PendingPaymentListViewModel @Inject constructor(
    getPendingPayments: GetPendingRecurringPaymentsUseCase,
    private val skipPayment: SkipRecurringPaymentUseCase,
    private val restorePayment: RestoreRecurringPaymentUseCase
) : MviViewModel<PendingPaymentListUiState, PendingPaymentListIntent, PendingPaymentListSideEffect>(
    PendingPaymentListUiState()
) {

    // 실행 취소용으로 마지막에 건너뛴 결제를 보관한다. 새로 건너뛰면 덮어쓴다
    private var recentlySkipped: RecurringAmountRequest? = null

    init {
        // 저장·건너뛰기로 대기가 빠지면 Room 목록이 바뀌어 화면도 따라 바뀐다
        getPendingPayments()
            .onEach { items -> setState { copy(isLoading = false, items = items) } }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: PendingPaymentListIntent) {
        when (intent) {
            PendingPaymentListIntent.BackClicked ->
                postSideEffect(PendingPaymentListSideEffect.NavigateBack)

            is PendingPaymentListIntent.ItemClicked -> postSideEffect(
                PendingPaymentListSideEffect.NavigateToRecord(intent.recurringId, intent.dueDate)
            )

            is PendingPaymentListIntent.SkipClicked -> skip(intent.recurringId, intent.dueDate)

            PendingPaymentListIntent.UndoSkipClicked -> undoSkip()
        }
    }

    private fun skip(recurringId: Long, dueDate: LocalDate) {
        val name = currentState.items
            .firstOrNull {
                it.payment.recurring.id == recurringId && it.payment.dueDate == dueDate
            }
            ?.payment?.recurring?.name
            ?: return
        viewModelScope.launch {
            try {
                skipPayment(recurringId, dueDate)
                recentlySkipped = RecurringAmountRequest(recurringId, dueDate)
                postSideEffect(PendingPaymentListSideEffect.ShowSkipUndo(name))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(
                    PendingPaymentListSideEffect.ShowMessage(R.string.pending_skip_failed)
                )
            }
        }
    }

    // 그사이 반복 거래가 지워졌으면 되돌릴 것이 없으므로 UseCase가 조용히 넘어간다
    private fun undoSkip() {
        val skipped = recentlySkipped ?: return
        recentlySkipped = null
        viewModelScope.launch {
            try {
                restorePayment(skipped.recurringId, skipped.dueDate)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(
                    PendingPaymentListSideEffect.ShowMessage(R.string.pending_undo_failed)
                )
            }
        }
    }
}
