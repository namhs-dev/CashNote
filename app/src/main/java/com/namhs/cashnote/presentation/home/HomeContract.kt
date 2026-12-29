package com.namhs.cashnote.presentation.home

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.MonthlySummary
import com.namhs.cashnote.domain.model.PendingPaymentCard
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.presentation.transaction.SavedRecord
import java.time.LocalDate
import java.time.YearMonth

/** 홈 화면 상태 */
data class HomeUiState(
    /** 표시 중인 월. 이전 달·다음 달 버튼으로 바꾼다 */
    val month: YearMonth,
    val isLoading: Boolean = true,
    /** 날짜별로 묶은 거래. 날짜 최신순 */
    val dailyGroups: List<DailyTransactions> = emptyList(),
    /**
     * [dailyGroups]가 어느 달의 내역인지. 달을 옮기면 [month]가 먼저 바뀌고, 이 값은 그 달 내역이
     * 도착할 때 함께 바뀐다 (#331)
     */
    val contentMonth: YearMonth = month,
    /** 표시 중인 월의 수입·지출 합계 */
    val summary: MonthlySummary = MonthlySummary(),
    /** 표시 중인 월의 예산 대비 지출. 예산이 없으면 null */
    val budget: BudgetStatus? = null,
    /** 예산 입력 다이얼로그 표시 여부 */
    val isBudgetDialogVisible: Boolean = false,
    /** CSV를 만드는 중. 이때는 내보내기 버튼을 막는다 */
    val isExporting: Boolean = false,
    /** 위쪽의 "금액 입력이 필요한 결제 N건" 카드 (#187). 표시 중인 월과 상관없다 */
    val pendingCard: PendingPaymentCard = PendingPaymentCard(),
    /** 위쪽의 "카드 결제 N건 기록 대기" 카드 (#130). 표시 중인 월과 상관없다 */
    val cardPaymentCard: PendingPaymentCard = PendingPaymentCard(),
    /** 맨 위의 카드 결제 취소 안내 한 줄 (#130). 가장 최근 1건이고, 없으면 null */
    val cancelNotice: CardCancelNotice? = null,
    /** 삭제 확인 창에 띄운 할부. 창이 없으면 null (#307) */
    val installmentToDelete: InstallmentToDelete? = null
) {
    /** 불러오기가 끝났는데 거래가 하나도 없다 */
    val isEmpty: Boolean
        get() = !isLoading && dailyGroups.isEmpty()
}

/**
 * 삭제 확인을 기다리는 할부 (#307)
 *
 * @property transaction 사용자가 민 회차
 * @property hasPastRounds 이번 달보다 앞선 달의 회차도 함께 지워지는지
 */
data class InstallmentToDelete(val transaction: Transaction, val hasPastRounds: Boolean)

/** 같은 날짜의 거래 묶음 */
data class DailyTransactions(val date: LocalDate, val items: List<TransactionWithCategory>)

/**
 * 날짜순(최신이 위) 목록에서 [date] 묶음의 머리글 위치. 묶음마다 머리글 1줄과 거래 줄들이 있다 (#130).
 * 그날 내역이 없으면 바로 앞(더 이른) 날짜 묶음, 그것도 없으면 맨 위(0)로 둔다
 */
internal fun List<DailyTransactions>.headerIndexOf(date: LocalDate): Int {
    var index = 0
    for (group in this) {
        if (group.date <= date) return index
        index += 1 + group.items.size
    }
    return 0
}

/** 목록에서 [transactionId] 거래 줄의 위치. 묶음마다 머리글 1줄이 앞에 있다. 없으면 -1 (#245) */
internal fun List<DailyTransactions>.itemIndexOf(transactionId: Long): Int {
    var index = 0
    for (group in this) {
        val position = group.items.indexOfFirst { it.transaction.id == transactionId }
        if (position >= 0) return index + 1 + position
        index += 1 + group.items.size
    }
    return -1
}

/** 목록 전체 줄 수(머리글 + 거래 줄) */
internal fun List<DailyTransactions>.rowCount(): Int = sumOf { 1 + it.items.size }

/** 홈 화면에서 발생하는 사용자 의도 */
sealed interface HomeIntent {
    data object AddClicked : HomeIntent

    data class TransactionClicked(val transactionId: Long) : HomeIntent

    /** 상단 바의 이전 달 버튼 */
    data object PreviousMonthClicked : HomeIntent

    /** 상단 바의 다음 달 버튼 */
    data object NextMonthClicked : HomeIntent

    /** 항목을 밀어 삭제. 할부 회차면 먼저 확인 창을 띄운다 */
    data class DeleteRequested(val transactionId: Long) : HomeIntent

    /** 할부 삭제 확인. 모든 회차를 지운다 (#307) */
    data object InstallmentDeleteConfirmed : HomeIntent

    /** 할부 삭제 취소 */
    data object InstallmentDeleteDismissed : HomeIntent

    /** 스낵바의 실행 취소. 마지막으로 삭제한 거래나 할부 전체를 되돌린다 */
    data object UndoDeleteClicked : HomeIntent

    /** 요약 카드의 예산 영역. 예산 입력 다이얼로그를 연다 */
    data object BudgetClicked : HomeIntent

    /** 예산 입력 확인. 표시 중인 월부터 적용하며, 빈 값·0이면 예산을 없앤다 */
    data class BudgetSaved(val input: String) : HomeIntent

    /** 예산 입력 취소 */
    data object BudgetDialogDismissed : HomeIntent

    /** 상단 바의 내보내기 버튼. 표시 중인 월을 CSV로 공유한다 */
    data object ExportClicked : HomeIntent

    /** 입력 대기 카드를 눌러 대기 목록으로 간다 (#187) */
    data object PendingCardClicked : HomeIntent

    /** 입력 대기 카드의 닫기. 새 대기가 생길 때까지 숨긴다 (#187) */
    data object PendingCardDismissed : HomeIntent

    /** 카드 결제 대기 카드를 눌러 카드 결제 대기 목록으로 간다 (#130) */
    data object CardPaymentCardClicked : HomeIntent

    /** 카드 결제 대기 카드의 닫기. 새 대기가 생길 때까지 숨긴다 (#130) */
    data object CardPaymentCardDismissed : HomeIntent

    /** 취소 안내를 눌러 그 날짜의 내역으로 간다 (#130) */
    data object CancelNoticeClicked : HomeIntent

    /** 취소 안내의 닫기. 그 안내를 지우고 다음 안내가 있으면 보여 준다 (#130) */
    data object CancelNoticeDismissed : HomeIntent

    /** 입력 화면에서 [saved]를 저장하고 돌아왔다 (#332) */
    data class RecordSaved(val saved: SavedRecord) : HomeIntent
}

/** 홈 화면의 일회성 이벤트 */
sealed interface HomeSideEffect {
    /** 입력·수정 화면으로 이동한다. 0이면 새 거래 */
    data class NavigateToEdit(val transactionId: Long) : HomeSideEffect

    /** 금액 입력 대기 목록으로 이동한다 (#187) */
    data object NavigateToPendingList : HomeSideEffect

    /** 카드 결제 기록 대기 목록으로 이동한다 (#130) */
    data object NavigateToCardPaymentList : HomeSideEffect

    /** 그 달 목록을 불러온 뒤 [date]의 날짜 묶음까지 스크롤한다 (#130) */
    data class ScrollToDate(val date: LocalDate) : HomeSideEffect

    /** 삭제 완료. 실행 취소 스낵바를 띄운다 */
    data class ShowDeleteUndo(@StringRes val messageRes: Int) : HomeSideEffect

    /**
     * 실행 취소로 되살린 거래가 화면 위에 가려져 있으면 그 날짜 묶음까지 스크롤한다 (#245).
     * 그날의 마지막 거래를 지우면 머리글도 사라져, 되살린 묶음이 목록이 지키는 맨 위 항목보다 위에 생긴다
     */
    data class RevealRestored(val transactionId: Long, val date: LocalDate) : HomeSideEffect

    /** 방금 저장한 거래가 목록에 들어왔다. 화면 안으로 옮기고 잠깐 강조한다 (#332) */
    data class HighlightSaved(val transactionId: Long, val date: LocalDate) : HomeSideEffect

    /** 삭제·복구 실패 등 사용자에게 알릴 메시지 */
    data class ShowMessage(@StringRes val messageRes: Int) : HomeSideEffect

    /** 저장한 CSV 파일(content:// 주소)을 공유 시트로 연다 */
    data class ShareFile(val uri: String) : HomeSideEffect
}
