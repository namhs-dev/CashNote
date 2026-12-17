package com.namhs.cashnote.presentation.recurring

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.usecase.GetRecurringTransactionsUseCase
import com.namhs.cashnote.domain.usecase.ObservePendingRecurringPaymentCountUseCase
import com.namhs.cashnote.domain.usecase.SetRecurringTransactionEnabledUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@HiltViewModel
class RecurringListViewModel @Inject constructor(
    getRecurringTransactions: GetRecurringTransactionsUseCase,
    private val setRecurringTransactionEnabled: SetRecurringTransactionEnabledUseCase,
    observePendingCount: ObservePendingRecurringPaymentCountUseCase
) : MviViewModel<RecurringListUiState, RecurringListIntent, RecurringListSideEffect>(
    RecurringListUiState()
) {

    init {
        getRecurringTransactions()
            .onEach { items -> setState { copy(isLoading = false, items = items) } }
            .launchIn(viewModelScope)
        // 홈 카드를 닫았어도 여기서 대기 목록으로 갈 수 있게 한다 (#187)
        observePendingCount()
            .onEach { count -> setState { copy(pendingCount = count) } }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: RecurringListIntent) {
        when (intent) {
            RecurringListIntent.BackClicked -> postSideEffect(RecurringListSideEffect.NavigateBack)

            RecurringListIntent.AddClicked ->
                postSideEffect(RecurringListSideEffect.NavigateToEdit(id = 0))

            is RecurringListIntent.ItemClicked ->
                postSideEffect(RecurringListSideEffect.NavigateToEdit(intent.id))

            is RecurringListIntent.EnabledChanged -> setEnabled(intent.id, intent.enabled)

            RecurringListIntent.PendingEntryClicked ->
                postSideEffect(RecurringListSideEffect.NavigateToPendingList)
        }
    }

    /** 스위치는 Room 목록이 바뀌면 따라 바뀌므로, 실패했을 때만 알린다 */
    private fun setEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch {
            try {
                setRecurringTransactionEnabled(id, enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(
                    RecurringListSideEffect.ShowMessage(R.string.recurring_toggle_failed)
                )
            }
        }
    }
}
