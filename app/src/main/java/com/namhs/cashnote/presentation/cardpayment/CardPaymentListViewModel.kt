package com.namhs.cashnote.presentation.cardpayment

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.usecase.GetPendingCardPaymentsUseCase
import com.namhs.cashnote.domain.usecase.RestoreCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.SkipCardPaymentUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * 카드 결제 알림으로 감지한 결제의 기록 대기 목록 (#130).
 * 줄을 누르면 채워진 입력 화면으로 가고, 저장하면 대기에서 빠진다. 건너뛰면 실행 취소할 수 있다
 */
@HiltViewModel
class CardPaymentListViewModel @Inject constructor(
    getPendingCardPayments: GetPendingCardPaymentsUseCase,
    private val skipCardPayment: SkipCardPaymentUseCase,
    private val restoreCardPayment: RestoreCardPaymentUseCase
) : MviViewModel<CardPaymentListUiState, CardPaymentListIntent, CardPaymentListSideEffect>(
    CardPaymentListUiState()
) {

    // 실행 취소용으로 마지막에 건너뛴 결제를 보관한다. 새로 건너뛰면 덮어쓴다
    private var recentlySkipped: PendingCardPayment? = null

    init {
        // 저장·건너뛰기로 대기가 빠지면 Room 목록이 바뀌어 화면도 따라 바뀐다
        getPendingCardPayments()
            .onEach { items -> setState { copy(isLoading = false, items = items) } }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: CardPaymentListIntent) {
        when (intent) {
            CardPaymentListIntent.BackClicked ->
                postSideEffect(CardPaymentListSideEffect.NavigateBack)

            is CardPaymentListIntent.ItemClicked ->
                postSideEffect(CardPaymentListSideEffect.NavigateToRecord(intent.id))

            is CardPaymentListIntent.SkipClicked -> skip(intent.id)

            CardPaymentListIntent.UndoSkipClicked -> undoSkip()
        }
    }

    private fun skip(id: Long) {
        val payment = currentState.items.firstOrNull { it.id == id } ?: return
        viewModelScope.launch {
            try {
                skipCardPayment(id)
                recentlySkipped = payment
                postSideEffect(CardPaymentListSideEffect.ShowSkipUndo(payment))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(CardPaymentListSideEffect.ShowMessage(R.string.pending_skip_failed))
            }
        }
    }

    private fun undoSkip() {
        val skipped = recentlySkipped ?: return
        recentlySkipped = null
        viewModelScope.launch {
            try {
                restoreCardPayment(skipped)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(CardPaymentListSideEffect.ShowMessage(R.string.pending_undo_failed))
            }
        }
    }
}
