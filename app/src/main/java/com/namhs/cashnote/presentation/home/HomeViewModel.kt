package com.namhs.cashnote.presentation.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.domain.usecase.AddInstallmentUseCase
import com.namhs.cashnote.domain.usecase.AddTransactionUseCase
import com.namhs.cashnote.domain.usecase.DeleteInstallmentUseCase
import com.namhs.cashnote.domain.usecase.DeleteTransactionUseCase
import com.namhs.cashnote.domain.usecase.DismissCancelNoticeUseCase
import com.namhs.cashnote.domain.usecase.DismissCardPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.DismissPendingPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.GetBudgetStatusUseCase
import com.namhs.cashnote.domain.usecase.GetInstallmentUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlySummaryUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlyTransactionsUseCase
import com.namhs.cashnote.domain.usecase.ObserveCardPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.ObserveLatestCancelNoticeUseCase
import com.namhs.cashnote.domain.usecase.ObservePendingPaymentCardUseCase
import com.namhs.cashnote.domain.usecase.SetMonthlyBudgetUseCase
import com.namhs.cashnote.domain.usecase.ShareMonthlyCsvUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import com.namhs.cashnote.presentation.transaction.SavedRecord
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val getMonthlyTransactions: GetMonthlyTransactionsUseCase,
    private val getMonthlySummary: GetMonthlySummaryUseCase,
    private val deleteTransaction: DeleteTransactionUseCase,
    private val addTransaction: AddTransactionUseCase,
    private val getInstallment: GetInstallmentUseCase,
    private val deleteInstallment: DeleteInstallmentUseCase,
    private val addInstallment: AddInstallmentUseCase,
    private val getBudgetStatus: GetBudgetStatusUseCase,
    private val setMonthlyBudget: SetMonthlyBudgetUseCase,
    private val shareMonthlyCsv: ShareMonthlyCsvUseCase,
    observePendingPaymentCard: ObservePendingPaymentCardUseCase,
    private val dismissPendingPaymentCard: DismissPendingPaymentCardUseCase,
    observeCardPaymentCard: ObserveCardPaymentCardUseCase,
    private val dismissCardPaymentCard: DismissCardPaymentCardUseCase,
    observeLatestCancelNotice: ObserveLatestCancelNoticeUseCase,
    private val dismissCancelNotice: DismissCancelNoticeUseCase
) : MviViewModel<HomeUiState, HomeIntent, HomeSideEffect>(
    // 프로세스가 정리됐다가 복원되면 보던 월에서 다시 시작한다
    HomeUiState(
        month = savedStateHandle.get<String>(KEY_MONTH)?.let(YearMonth::parse) ?: YearMonth.now()
    )
) {

    // 실행 취소용으로 마지막에 삭제한 내역을 보관한다. 새로 삭제하면 덮어쓴다
    private var recentlyDeleted: DeletedItem? = null

    // 취소 안내를 눌러 옮겨 간 달의 목록이 불러와지면 스크롤할 날짜 (#130)
    private var pendingScrollDate: LocalDate? = null

    // 저장하고 돌아온 거래. 목록에 들어오면 강조한다 (#332)
    private var pendingHighlight: HomeSideEffect.HighlightSaved? = null

    init {
        observeMonth()
        // 입력 대기는 월과 상관없이 모든 달에서 같은 카드를 보여 준다 (#187)
        observePendingPaymentCard()
            .onEach { card -> setState { copy(pendingCard = card) } }
            .launchIn(viewModelScope)
        // 카드 결제 대기도 월과 상관없이 같은 카드를 보여 준다 (#130)
        observeCardPaymentCard()
            .onEach { card -> setState { copy(cardPaymentCard = card) } }
            .launchIn(viewModelScope)
        observeLatestCancelNotice()
            .onEach { notice -> setState { copy(cancelNotice = notice) } }
            .launchIn(viewModelScope)
    }

    override fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.AddClicked -> postSideEffect(HomeSideEffect.NavigateToEdit(0))

            is HomeIntent.TransactionClicked ->
                postSideEffect(HomeSideEffect.NavigateToEdit(intent.transactionId))

            HomeIntent.PreviousMonthClicked -> moveMonth(-1)

            HomeIntent.NextMonthClicked -> moveMonth(1)

            is HomeIntent.DeleteRequested -> delete(intent.transactionId)

            HomeIntent.InstallmentDeleteConfirmed -> deleteWholeInstallment()

            HomeIntent.InstallmentDeleteDismissed -> setState { copy(installmentToDelete = null) }

            HomeIntent.UndoDeleteClicked -> undoDelete()

            HomeIntent.BudgetClicked -> setState { copy(isBudgetDialogVisible = true) }

            is HomeIntent.BudgetSaved -> saveBudget(intent.input)

            HomeIntent.BudgetDialogDismissed -> setState { copy(isBudgetDialogVisible = false) }

            HomeIntent.ExportClicked -> exportMonth()

            HomeIntent.PendingCardClicked -> postSideEffect(HomeSideEffect.NavigateToPendingList)

            HomeIntent.PendingCardDismissed -> dismissCard { dismissPendingPaymentCard() }

            HomeIntent.CardPaymentCardClicked ->
                postSideEffect(HomeSideEffect.NavigateToCardPaymentList)

            HomeIntent.CardPaymentCardDismissed -> dismissCard { dismissCardPaymentCard() }

            HomeIntent.CancelNoticeClicked -> showCancelNoticeDate()

            HomeIntent.CancelNoticeDismissed -> {
                val id = currentState.cancelNotice?.id ?: return
                dismissCard { dismissCancelNotice(id) }
            }

            is HomeIntent.RecordSaved -> showSaved(intent.saved)
        }
    }

    // 닫은 id가 저장되면 카드 Flow가 숨김으로 바뀐다. 실패해도 카드가 남을 뿐이라 따로 알리지 않는다
    private fun dismissCard(dismiss: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                dismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 카드가 그대로 보이므로 사용자가 다시 닫을 수 있다
            }
        }
    }

    // 표시 중인 월을 CSV로 저장하고 공유 시트를 연다. 거래가 없으면 파일을 만들지 않는다
    private fun exportMonth() {
        if (currentState.isExporting) return
        val month = currentState.month
        setState { copy(isExporting = true) }
        viewModelScope.launch {
            try {
                val uri = shareMonthlyCsv(month)
                if (uri == null) {
                    postSideEffect(HomeSideEffect.ShowMessage(R.string.home_export_empty))
                } else {
                    postSideEffect(HomeSideEffect.ShareFile(uri))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(HomeSideEffect.ShowMessage(R.string.home_export_failed))
            } finally {
                setState { copy(isExporting = false) }
            }
        }
    }

    // 월이 바뀔 때마다 그 달의 거래 목록·합계·예산을 함께 다시 구독한다.
    // 이전 달 구독은 flatMapLatest가 모두 취소하므로 다른 달의 값이 섞이지 않는다.
    // 새 달의 데이터가 올 때까지 기존 화면을 그대로 두어 빈 화면이 깜빡이지 않게 한다
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeMonth() {
        viewModelScope.launch {
            uiState.map { it.month }
                .distinctUntilChanged()
                .flatMapLatest { month ->
                    combine(
                        getMonthlyTransactions(month),
                        getMonthlySummary(month),
                        getBudgetStatus(month),
                        ::Triple
                    ).map { month to it }
                }
                .collect { (month, content) ->
                    val (items, summary, budget) = content
                    setState {
                        copy(
                            isLoading = false,
                            dailyGroups = items.groupByDate(),
                            contentMonth = month,
                            summary = summary,
                            budget = budget
                        )
                    }
                    scrollIfPending(loadedMonth = month)
                    highlightIfPending()
                }
        }
    }

    // 숫자만 남겨 표시 중인 월부터 적용한다. 빈 값은 0원, 즉 이 달부터 예산 없음
    private fun saveBudget(input: String) {
        val amount = input.filter { it.isDigit() }.take(MAX_AMOUNT_DIGITS).toLongOrNull() ?: 0L
        val month = currentState.month
        setState { copy(isBudgetDialogVisible = false) }
        viewModelScope.launch {
            try {
                setMonthlyBudget(month, amount)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(HomeSideEffect.ShowMessage(R.string.home_budget_save_failed))
            }
        }
    }

    private fun moveMonth(offset: Long) {
        // 저장한 거래를 기다리는 사이 직접 달을 옮겼으면 따라가지 않는다
        pendingHighlight = null
        showMonth(currentState.month.plusMonths(offset))
    }

    private fun showMonth(month: YearMonth) {
        savedStateHandle[KEY_MONTH] = month.toString()
        setState { copy(month = month) }
    }

    /**
     * 취소 안내의 날짜가 있는 달로 옮기고, 그 달 목록을 불러온 뒤 그 날짜 묶음까지 스크롤한다 (#130).
     * 이미 그 달을 보고 있으면 바로 스크롤한다. 안내는 사용자가 닫을 때까지 남긴다
     */
    private fun showCancelNoticeDate() {
        val notice = currentState.cancelNotice ?: return
        val date = notice.postedAt.atZone(ZoneId.systemDefault()).toLocalDate()
        pendingScrollDate = date
        if (YearMonth.from(date) == currentState.month) {
            scrollIfPending(loadedMonth = currentState.month)
        } else {
            showMonth(YearMonth.from(date))
        }
    }

    // 옮겨 간 달의 목록이 화면 상태에 들어간 뒤에만 스크롤을 보낸다. 이전 달 목록이 늦게 도착해도 보내지 않는다
    private fun scrollIfPending(loadedMonth: YearMonth) {
        val date = pendingScrollDate ?: return
        if (YearMonth.from(date) != loadedMonth) return
        pendingScrollDate = null
        postSideEffect(HomeSideEffect.ScrollToDate(date))
    }

    /**
     * 저장한 거래가 있는 달로 옮기고, 목록에 들어오면 강조한다 (#332).
     * 할부는 보던 달의 회차를, 없으면 첫 회차를 고른다
     */
    private fun showSaved(saved: SavedRecord) {
        if (!saved.isInstallment) {
            highlightWhenLoaded(saved.id, saved.date)
            return
        }
        viewModelScope.launch {
            try {
                val rounds = getInstallment(saved.id)?.rounds.orEmpty()
                val round = rounds.firstOrNull { YearMonth.from(it.date) == currentState.month }
                    ?: rounds.firstOrNull()
                    ?: return@launch
                highlightWhenLoaded(round.id, round.date)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 저장은 이미 끝났다. 강조하지 못할 뿐이라 따로 알리지 않는다
            }
        }
    }

    private fun highlightWhenLoaded(transactionId: Long, date: LocalDate) {
        pendingHighlight = HomeSideEffect.HighlightSaved(transactionId, date)
        val month = YearMonth.from(date)
        if (month == currentState.month) highlightIfPending() else showMonth(month)
    }

    // 수정하기 전 목록이 남아 있을 수 있어 날짜까지 같은 거래가 들어왔을 때만 보낸다
    private fun highlightIfPending() {
        val pending = pendingHighlight ?: return
        val isLoaded = currentState.dailyGroups.any { group ->
            group.date == pending.date &&
                group.items.any { it.transaction.id == pending.transactionId }
        }
        if (!isLoaded) return
        pendingHighlight = null
        postSideEffect(pending)
    }

    private fun delete(transactionId: Long) {
        val transaction = currentState.dailyGroups
            .flatMap { it.items }
            .firstOrNull { it.transaction.id == transactionId }
            ?.transaction
            ?: return
        val round = transaction.installment
        if (round != null) {
            val firstMonth = YearMonth.from(transaction.date).minusMonths(round.round - 1L)
            setState {
                copy(
                    installmentToDelete = InstallmentToDelete(
                        transaction = transaction,
                        hasPastRounds = firstMonth < YearMonth.now()
                    )
                )
            }
            return
        }
        viewModelScope.launch {
            try {
                deleteTransaction(transaction)
                recentlyDeleted = DeletedItem(transaction)
                postSideEffect(HomeSideEffect.ShowDeleteUndo(R.string.home_deleted_message))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(HomeSideEffect.ShowMessage(R.string.home_delete_failed))
            }
        }
    }

    /**
     * 확인한 할부의 모든 회차를 지운다 (#307). 실행 취소로 그대로 되돌리도록 지우기 전에 전체를 읽어 둔다
     */
    private fun deleteWholeInstallment() {
        val transaction = currentState.installmentToDelete?.transaction ?: return
        val installmentId = transaction.installment?.installmentId ?: return
        setState { copy(installmentToDelete = null) }
        viewModelScope.launch {
            try {
                // 그사이 이미 지워졌으면 목록에서도 사라지므로 할 일이 없다
                val installment = getInstallment(installmentId) ?: return@launch
                deleteInstallment(installmentId)
                recentlyDeleted = DeletedItem(transaction, installment)
                postSideEffect(
                    HomeSideEffect.ShowDeleteUndo(R.string.home_installment_deleted_message)
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(HomeSideEffect.ShowMessage(R.string.home_delete_failed))
            }
        }
    }

    private fun undoDelete() {
        val (transaction, installment) = recentlyDeleted ?: return
        recentlyDeleted = null
        viewModelScope.launch {
            try {
                // 같은 id로 다시 넣어 원래 거래나 할부 전체를 그대로 복구한다
                if (installment == null) {
                    addTransaction(transaction)
                } else {
                    addInstallment(installment)
                }
                postSideEffect(HomeSideEffect.RevealRestored(transaction.id, transaction.date))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(HomeSideEffect.ShowMessage(R.string.transaction_save_failed))
            }
        }
    }

    /** 마지막에 지운 거래. 할부면 [installment]에 모든 회차가 있고 [transaction]은 사용자가 민 회차다 */
    private data class DeletedItem(
        val transaction: Transaction,
        val installment: InstallmentWithRounds? = null
    )

    companion object {
        // 이동 인자가 아니라 이 화면이 직접 저장하는 값. "2026-11" 형식 문자열
        internal const val KEY_MONTH = "selectedMonth"

        // 거래 금액 입력과 같은 999,999,999,999원까지
        private const val MAX_AMOUNT_DIGITS = 12
    }
}

// DB가 이미 날짜 최신순으로 정렬해 주므로, 처음 나온 순서를 유지하는 groupBy로 묶으면 된다
private fun List<TransactionWithCategory>.groupByDate(): List<DailyTransactions> =
    groupBy { it.transaction.date }.map { (date, items) -> DailyTransactions(date, items) }
