package com.namhs.cashnote.presentation.home

import android.content.Context
import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ShareCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.ForeignAmount
import com.namhs.cashnote.domain.model.MonthlySummary
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.presentation.component.CategoryIcon
import com.namhs.cashnote.presentation.component.CategoryIconSpacer
import com.namhs.cashnote.presentation.component.MonthSelector
import com.namhs.cashnote.presentation.component.RollingAmountText
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.component.formatForeignAmount
import com.namhs.cashnote.presentation.component.labelRes
import com.namhs.cashnote.presentation.component.thresholdActivateHaptic
import com.namhs.cashnote.presentation.component.thresholdDeactivateHaptic
import com.namhs.cashnote.presentation.component.withNoLineBreaks
import com.namhs.cashnote.presentation.navigation.slideIn
import com.namhs.cashnote.presentation.navigation.slideOut
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.presentation.transaction.SavedRecord
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** ViewModel과 [HomeScreen]을 연결한다 */
@Composable
fun HomeRoute(
    onNavigateToEdit: (transactionId: Long) -> Unit,
    onNavigateToPendingList: () -> Unit,
    onNavigateToCardPaymentList: () -> Unit,
    savedRecord: SavedRecord?,
    onSavedRecordHandled: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val context = LocalContext.current
    // 취소 안내를 눌렀을 때 그 날짜 묶음까지 스크롤하려고 목록 위치를 Route가 가진다 (#130)
    val listState = rememberMonthListState(state.contentMonth)
    // 달을 옮기면 목록 위치도 새로 생기므로, 아래에서 스크롤할 때마다 지금 것을 읽는다 (#331)
    val currentList by rememberUpdatedState(MonthList(state.contentMonth, listState))
    val highlight = remember { SavedHighlight() }

    // 받자마자 지워, 화면을 돌리거나 탭을 오가도 다시 강조하지 않는다 (#332)
    LaunchedEffect(savedRecord) {
        if (savedRecord != null) {
            viewModel.onIntent(HomeIntent.RecordSaved(savedRecord))
            onSavedRecordHandled()
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                is HomeSideEffect.NavigateToEdit -> onNavigateToEdit(effect.transactionId)

                HomeSideEffect.NavigateToPendingList -> onNavigateToPendingList()

                HomeSideEffect.NavigateToCardPaymentList -> onNavigateToCardPaymentList()

                // 스낵바가 닫힐 때까지 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                is HomeSideEffect.ShowDeleteUndo -> launch {
                    // 연속 삭제 시 이전 스낵바를 닫는다. 실행 취소는 마지막 삭제에만 적용된다
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = resources.getString(effect.messageRes),
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onIntent(HomeIntent.UndoDeleteClicked)
                    }
                }

                is HomeSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }

                is HomeSideEffect.ShareFile -> shareCsv(context, effect.uri)

                // 그 달 목록이 화면에 그려질 때까지 잠깐 기다린 뒤 옮긴다. 내역이 없어 목록이 없으면 그대로 둔다
                is HomeSideEffect.ScrollToDate -> launch {
                    val index = viewModel.uiState.value.dailyGroups.headerIndexOf(effect.date)
                    awaitMonthList(YearMonth.from(effect.date), index) { currentList }
                        ?.animateScrollToItem(index)
                }

                is HomeSideEffect.HighlightSaved -> launch {
                    val month = YearMonth.from(effect.date)
                    val savedList = awaitMonthList(month, index = 0) { currentList }
                    savedList?.revealSaved(
                        groups = { viewModel.uiState.value.dailyGroups },
                        transactionId = effect.transactionId,
                        date = effect.date
                    )
                    highlight.show(effect.transactionId)
                }

                is HomeSideEffect.RevealRestored -> launch {
                    currentList.listState.revealRestored(
                        groups = { viewModel.uiState.value.dailyGroups },
                        transactionId = effect.transactionId,
                        date = effect.date
                    )
                }
            }
        }
    }

    HomeScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState,
        listState = listState,
        highlight = highlight
    )
}

/**
 * CSV 파일을 공유 시트로 연다.
 * ShareCompat이 받는 앱에 이 파일의 읽기 권한(FLAG_GRANT_READ_URI_PERMISSION)을 함께 넘긴다.
 */
private fun shareCsv(context: Context, uri: String) {
    ShareCompat.IntentBuilder(context)
        .setType(CSV_MIME_TYPE)
        .setStream(uri.toUri())
        .setChooserTitle(R.string.home_export_chooser_title)
        .startChooser()
}

private const val CSV_MIME_TYPE = "text/csv"

/** 한 달치 목록의 스크롤 위치 */
internal data class MonthList(val month: YearMonth, val listState: LazyListState)

/**
 * 달마다 따로 갖는 목록 위치. 달을 옮기는 동안 두 달의 목록이 함께 보이므로 하나를 나눠 쓰지 않는다 (#331).
 * 새 달은 맨 위에서 시작한다
 */
@Composable
internal fun rememberMonthListState(month: YearMonth): LazyListState =
    rememberSaveable(month, saver = LazyListState.Saver) { LazyListState() }

/** [month]의 목록이 [index]번째 줄까지 그려지면 그 위치를 준다. 시간 안에 그려지지 않으면 null */
internal suspend fun awaitMonthList(
    month: YearMonth,
    index: Int,
    current: () -> MonthList
): LazyListState? = withTimeoutOrNull(SCROLL_WAIT_MILLIS) {
    snapshotFlow {
        current().takeIf { it.month == month }
            ?.listState
            ?.takeIf { it.layoutInfo.totalItemsCount > index }
    }.filterNotNull().first()
}

// 달을 옮긴 뒤 목록이 그려지기를 기다리는 최대 시간
private const val SCROLL_WAIT_MILLIS = 1_000L

/**
 * 실행 취소로 되살린 거래가 화면 위쪽에 가려져 있으면 그 날짜 머리글까지 스크롤한다. 이미 보이면 움직이지 않는다 (#245).
 *
 * 목록은 맨 위에 보이는 항목의 key로 위치를 지킨다. 그날의 마지막 거래를 지우면 머리글도 사라져
 * 다음 날짜 머리글이 기준이 되고, 되살린 묶음은 그 위에 생겨 화면 밖으로 밀린다.
 * 조금 스크롤해 맨 위 거래가 위에 붙은 머리글 밑에 걸쳐 있을 때 지운 경우도, 되살린 줄이 그 머리글에 가려진다.
 * 그래서 되살린 줄이 화면에 없거나, 그 줄의 위쪽이 그 날짜 머리글의 아래 끝보다 위에 있으면 가려진 것으로 본다.
 * 머리글이 위에 붙어 있지 않고 바로 위에 놓여 있으면 줄의 위쪽이 머리글 아래 끝과 같아 보이는 것으로 본다.
 * 되살린 거래가 상태와 목록에 다시 그려질 때까지 기다리고, 시간 안에 나타나지 않으면 그대로 둔다
 */
internal suspend fun LazyListState.revealRestored(
    groups: () -> List<DailyTransactions>,
    transactionId: Long,
    date: LocalDate
) {
    val itemIndex = withTimeoutOrNull(SCROLL_WAIT_MILLIS) {
        snapshotFlow {
            // groups는 스냅샷 상태가 아니라 바뀌어도 다시 확인하지 않는다. 목록 배치를 먼저 읽어,
            // 되살린 거래가 아직 없을 때도 목록이 다시 그려지면 다시 확인하게 한다
            val totalItemsCount = layoutInfo.totalItemsCount
            val current = groups()
            val index = current.itemIndexOf(transactionId)
            index.takeIf { it >= 0 && totalItemsCount == current.rowCount() }
        }.filterNotNull().first()
    } ?: return
    val headerIndex = groups().headerIndexOf(date)
    val visibleItems = layoutInfo.visibleItemsInfo
    val row = visibleItems.firstOrNull { it.index == itemIndex }
    val header = visibleItems.firstOrNull { it.index == headerIndex }
    val isHidden = row == null || (header != null && row.offset < header.offset + header.size)
    if (isHidden) animateScrollToItem(headerIndex)
}

/**
 * 방금 저장한 거래가 화면에 다 보이게 한다 (#332).
 * 그날 내역이 많아 날짜 묶음까지 옮겨도 보이지 않거나 아래쪽에 걸쳐 있으면 그 줄까지 더 옮긴다
 */
internal suspend fun LazyListState.revealSaved(
    groups: () -> List<DailyTransactions>,
    transactionId: Long,
    date: LocalDate
) {
    revealRestored(groups, transactionId, date)
    val index = groups().itemIndexOf(transactionId)
    if (index < 0) return
    if (layoutInfo.visibleItemsInfo.none { it.index == index }) animateScrollToItem(index)
    val visibleItems = layoutInfo.visibleItemsInfo
    val row = visibleItems.firstOrNull { it.index == index } ?: return
    // 위에 붙어 있는 날짜 머리글에 가리면 그만큼 내리고, 추가 버튼 자리에 걸치면 올린다
    val header = visibleItems.firstOrNull { it.index == groups().headerIndexOf(date) }
    val top = header?.let { it.offset + it.size } ?: 0
    val bottom = layoutInfo.viewportEndOffset - layoutInfo.afterContentPadding
    if (row.offset < top) {
        animateScrollBy((row.offset - top).toFloat())
    } else if (row.offset + row.size > bottom) {
        animateScrollBy((row.offset + row.size - bottom).toFloat())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberMonthListState(state.contentMonth),
    highlight: SavedHighlight = remember { SavedHighlight() }
) {
    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    MonthSelector(
                        month = state.month,
                        onPrevious = { onIntent(HomeIntent.PreviousMonthClicked) },
                        onNext = { onIntent(HomeIntent.NextMonthClicked) }
                    )
                },
                actions = {
                    IconButton(
                        onClick = { onIntent(HomeIntent.ExportClicked) },
                        enabled = !state.isExporting
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_share),
                            contentDescription = stringResource(R.string.home_export)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            // 처음 쓰는 사람도 뜻을 알게 목록 맨 위에서는 글자와 함께 보이고, 스크롤하면 +만 남긴다 (#225).
            // 달을 옮겨도 listState는 남으므로 빈 달에서는 스크롤 위치와 상관없이 펼친다
            val isAtTop by remember(listState) {
                derivedStateOf { listState.firstVisibleItemIndex == 0 }
            }
            ExtendedFloatingActionButton(
                onClick = { onIntent(HomeIntent.AddClicked) },
                expanded = state.isEmpty || isAtTop,
                containerColor = CashNoteTheme.colors.mainButton,
                contentColor = CashNoteTheme.colors.onMainButton,
                icon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = stringResource(R.string.action_add_transaction)
                    )
                },
                text = {
                    // 아이콘 설명과 같은 말이라 두 번 읽히지 않게 숨긴다. 접혀도 아이콘 설명으로 읽힌다
                    Text(
                        text = stringResource(R.string.action_add_transaction),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                }
            )
        },
        // 아래쪽 시스템 바 여백은 하단 탭 바가 이미 처리하므로 좌우(가로 화면의 옆쪽 내비게이션 바)만 둔다.
        // 모두 지우면 가로 화면에서 내용이 옆쪽 내비게이션 바 밑으로 들어간다 (#294)
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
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
            return@Scaffold
        }
        BoxWithConstraints(
            Modifier
                .padding(innerPadding)
                .fillMaxSize()
        ) {
            // 휴대폰 가로 화면은 낮아서 카드만으로 높이가 찬다. 카드와 목록을 좌우로 나눈다 (#344)
            if (maxWidth >= TWO_PANE_MIN_WIDTH && maxHeight < TWO_PANE_MAX_HEIGHT) {
                Row(Modifier.fillMaxSize()) {
                    HomeCards(
                        state = state,
                        onIntent = onIntent,
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    )
                    HomeContent(
                        state = state,
                        onIntent = onIntent,
                        listState = listState,
                        highlight = highlight,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // 카드는 고정하고 아래 목록만 스크롤한다
                Column(Modifier.fillMaxSize()) {
                    HomeCards(state = state, onIntent = onIntent)
                    HomeContent(
                        state = state,
                        onIntent = onIntent,
                        listState = listState,
                        highlight = highlight,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )
                }
            }
        }
        if (state.isBudgetDialogVisible) {
            BudgetDialog(
                month = state.month,
                currentBudget = state.budget?.budget,
                onSave = { onIntent(HomeIntent.BudgetSaved(it)) },
                onDismiss = { onIntent(HomeIntent.BudgetDialogDismissed) }
            )
        }
        state.installmentToDelete?.let { target ->
            InstallmentDeleteDialog(
                target = target,
                onConfirm = { onIntent(HomeIntent.InstallmentDeleteConfirmed) },
                onDismiss = { onIntent(HomeIntent.InstallmentDeleteDismissed) }
            )
        }
    }
}

// 카드와 목록을 좌우로 나누는 크기. 상단 바와 하단 탭을 뺀 자리로 잰다.
// 휴대폰 가로 화면만 해당하고, 세로 화면과 태블릿은 위아래로 놓는다
private val TWO_PANE_MIN_WIDTH = 600.dp
private val TWO_PANE_MAX_HEIGHT = 480.dp

/** 안내·대기 카드와 요약 카드 */
@Composable
private fun HomeCards(
    state: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier) {
        // 취소 안내는 가장 얇고 사용자가 기록을 고쳐야 할 수 있어 맨 위에 둔다 (#130)
        state.cancelNotice?.let { notice ->
            CancelNoticeLine(
                notice = notice,
                onClick = { onIntent(HomeIntent.CancelNoticeClicked) },
                onDismiss = { onIntent(HomeIntent.CancelNoticeDismissed) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
        // 카드 결제 대기는 새로 생기는 일이 많아 반복 거래 입력 대기보다 위에 둔다 (#130)
        if (state.cardPaymentCard.isVisible) {
            PendingPaymentCard(
                title = stringResource(
                    R.string.card_payment_card_title,
                    state.cardPaymentCard.count
                ),
                description = stringResource(R.string.card_payment_card_description),
                onClick = { onIntent(HomeIntent.CardPaymentCardClicked) },
                onDismiss = { onIntent(HomeIntent.CardPaymentCardDismissed) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
        if (state.pendingCard.isVisible) {
            PendingPaymentCard(
                title = stringResource(R.string.pending_card_title, state.pendingCard.count),
                description = stringResource(R.string.pending_card_description),
                onClick = { onIntent(HomeIntent.PendingCardClicked) },
                onDismiss = { onIntent(HomeIntent.PendingCardDismissed) },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
            )
        }
        SummaryCard(
            summary = state.summary,
            budget = state.budget,
            onBudgetClick = { onIntent(HomeIntent.BudgetClicked) },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    }
}

/**
 * 표시 중인 월의 내역 목록. 내역이 없으면 안내를 보여 준다.
 *
 * 달을 옮기면 다음 달은 왼쪽으로, 이전 달은 오른쪽으로 밀린다 (#331). 이전 달 내역이 새 달 자리에
 * 보이지 않도록 달 이름이 아니라 내역이 도착한 달([HomeUiState.contentMonth])을 기준으로 민다.
 * 기기에서 애니메이션을 끄면 바로 바뀐다
 */
@Composable
private fun HomeContent(
    state: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    listState: LazyListState,
    highlight: SavedHighlight,
    modifier: Modifier = Modifier
) {
    AnimatedContent(
        targetState = MonthContent(state.contentMonth, state.dailyGroups, listState),
        // 가로 화면에서 밀리는 목록이 옆의 카드 위로 나오지 않게 한다
        modifier = modifier.clipToBounds(),
        transitionSpec = {
            val isNext = targetState.month > initialState.month
            ContentTransform(
                targetContentEnter = slideIn(fromStart = !isNext),
                initialContentExit = slideOut(toStart = isNext),
                sizeTransform = null
            )
        },
        contentKey = { it.month },
        label = "homeMonth"
    ) { content ->
        if (content.groups.isEmpty()) {
            EmptyContent(month = content.month, modifier = Modifier.fillMaxSize())
        } else {
            TransactionList(
                groups = content.groups,
                onItemClick = { onIntent(HomeIntent.TransactionClicked(it)) },
                onItemDelete = { onIntent(HomeIntent.DeleteRequested(it)) },
                modifier = Modifier.fillMaxSize(),
                listState = content.listState,
                highlight = highlight
            )
        }
    }
}

// 밀려 나가는 달도 자기 내역과 스크롤 위치를 그대로 갖고 있게 한 묶음
private data class MonthContent(
    val month: YearMonth,
    val groups: List<DailyTransactions>,
    val listState: LazyListState
)

/**
 * 맨 위의 카드 결제 취소 안내 한 줄 (#130): "12월 15일 12,000원 결제 취소 알림이 있었습니다. …".
 * 누르면 그 날짜의 내역으로 가고, X로 닫는다. 대기 카드보다 눈에 덜 띄게 작은 글자와 secondaryContainer를 쓴다
 */
@Composable
private fun CancelNoticeLine(
    notice: CardCancelNotice,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val datePattern = stringResource(R.string.card_cancel_notice_date_pattern)
    val date = remember(notice.postedAt, datePattern) {
        notice.postedAt.atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern(datePattern))
    }
    val amount = remember(notice.amount) { formatAmount(notice.amount) }
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                // 한글은 음절 사이에서도 줄이 바뀌어 "내 / 역"처럼 끊기므로, 낱말마다 한 덩어리로 묶고 공백에서만 바꾼다
                text = stringResource(R.string.card_cancel_notice_text, date, amount)
                    .split(' ')
                    .joinToString(" ") { it.withNoLineBreaks() },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.card_cancel_notice_dismiss)
                )
            }
        }
    }
}

/**
 * 홈 위쪽의 대기 카드. "금액 입력이 필요한 결제 N건"(#187)과 "카드 결제 N건 기록 대기"(#130)가 함께 쓴다.
 * 누르면 대기 목록으로 가고, X로 닫는다.
 * 초록 요약 카드, 결제 취소 안내 줄(secondaryContainer)과 구분되도록 바탕은 중립색으로 두고
 * 제목만 초록으로 강조한다 (#347)
 */
@Composable
private fun PendingPaymentCard(
    title: String,
    description: String,
    onClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = title,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.pending_card_dismiss)
                )
            }
        }
    }
}

// 표시 중인 월의 수입·지출·합계와 예산
@Composable
private fun SummaryCard(
    summary: MonthlySummary,
    budget: BudgetStatus?,
    onBudgetClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CashNoteTheme.colors.summaryCard
    val brush = remember(colors) {
        Brush.linearGradient(listOf(colors.containerStart, colors.containerEnd))
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardDefaults.shape,
        color = Color.Transparent,
        contentColor = colors.content
    ) {
        Column(
            modifier = Modifier
                .background(brush)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 라벨로 구분되므로 지출·수입에 부호를 붙이지 않는다. 합계는 적자일 때 -가 붙는다
            SummaryRow(
                label = stringResource(R.string.home_summary_expense),
                amount = summary.expense,
                amountStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold
                )
            )
            SummaryRow(
                label = stringResource(R.string.home_summary_income),
                amount = summary.income,
                amountColor = colors.accent
            )
            SummaryRow(
                label = stringResource(R.string.home_summary_balance),
                amount = summary.balance
            )
            HorizontalDivider(color = colors.content.copy(alpha = 0.25f))
            BudgetSection(budget = budget, onClick = onBudgetClick)
        }
    }
}

// 왼쪽 라벨, 오른쪽 금액. 스크린리더가 "수입, +3,000,000원"처럼 한 번에 읽도록 묶는다
@Composable
private fun SummaryRow(
    label: String,
    amount: Long,
    amountStyle: TextStyle = MaterialTheme.typography.bodyLarge.copy(
        fontWeight = FontWeight.Medium
    ),
    amountColor: Color = Color.Unspecified
) {
    val formatted = remember(amount) { formatAmount(amount) }
    val text = stringResource(R.string.home_amount, formatted)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge)
        BoxWithConstraints(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterEnd
        ) {
            RollingAmountText(
                text = text,
                amount = amount,
                style = fittingStyle(text, amountStyle, constraints.maxWidth),
                color = amountColor
            )
        }
    }
}

/**
 * [text]가 [maxWidth](px) 안에 한 줄로 들어가도록 글자를 줄인 스타일. 들어가면 [style] 그대로다.
 * 금액이 길거나 글꼴이 클 때 숫자가 잘리지 않게 한다. RollingAmountText처럼 글자별 폭을 더해 잰다
 */
@Composable
private fun fittingStyle(text: String, style: TextStyle, maxWidth: Int): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, maxWidth, measurer, density) {
        generateSequence(style) { it.copy(fontSize = (it.fontSize.value - 1).sp) }
            .takeWhile { it.fontSize.value >= MIN_AMOUNT_FONT_SIZE }
            .firstOrNull { candidate ->
                val widths = text.toSet().associateWith {
                    measurer.measure(it.toString(), candidate, density = density).size.width
                }
                text.sumOf(widths::getValue) <= maxWidth
            }
            ?: style.copy(fontSize = MIN_AMOUNT_FONT_SIZE.sp)
    }
}

// 요약 카드 금액을 줄일 수 있는 가장 작은 크기(sp)
private const val MIN_AMOUNT_FONT_SIZE = 10

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransactionList(
    groups: List<DailyTransactions>,
    onItemClick: (Long) -> Unit,
    onItemDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    highlight: SavedHighlight = remember { SavedHighlight() }
) {
    val headerPattern = stringResource(R.string.home_date_header_pattern)
    val headerFormatter = remember(headerPattern) { DateTimeFormatter.ofPattern(headerPattern) }

    // 마지막 항목이 FAB에 가려지지 않도록 아래 여백을 둔다
    LazyColumn(
        modifier = modifier,
        state = listState,
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        groups.forEach { group ->
            stickyHeader(key = group.date) {
                Text(
                    text = group.date.format(headerFormatter),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        // 스크린리더가 날짜 단위로 건너뛸 수 있게 제목으로 표시한다
                        .semantics { heading() }
                )
            }
            items(items = group.items, key = { it.transaction.id }) { item ->
                val onDelete = { onItemDelete(item.transaction.id) }
                SwipeToDeleteBox(
                    onDelete = onDelete,
                    needsConfirm = item.transaction.installment != null,
                    modifier = Modifier.animateItem()
                ) {
                    TransactionRow(
                        item = item,
                        highlight = highlight,
                        onClick = { onItemClick(item.transaction.id) },
                        onDelete = onDelete
                    )
                }
            }
        }
    }
}

/** 할부의 모든 회차를 지우는지 확인하는 창. 다른 달의 회차도 지워지지만 목록에는 보이지 않아 먼저 알린다 (#307) */
@Composable
private fun InstallmentDeleteDialog(
    target: InstallmentToDelete,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.home_installment_delete_confirm_title)) },
        text = {
            Text(
                stringResource(
                    if (target.hasPastRounds) {
                        R.string.home_installment_delete_confirm_message_with_past
                    } else {
                        R.string.home_installment_delete_confirm_message
                    },
                    target.transaction.installment?.months ?: 0
                )
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

/**
 * 오른쪽에서 왼쪽으로 끝까지 밀면 [onDelete]를 호출한다.
 * [needsConfirm]이면 확인 창에서 취소할 수 있으므로 밀린 줄을 바로 제자리로 돌린다 (#307)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDeleteBox(
    onDelete: () -> Unit,
    needsConfirm: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    // 밀린 상태가 저장되면 실행 취소로 돌아온 행이 밀린 채 복원되어 다시 삭제되므로,
    // rememberSaveable을 쓰는 rememberSwipeToDismissBoxState 대신 remember를 쓴다 (#229)
    val positionalThreshold = SwipeToDismissBoxDefaults.positionalThreshold
    val state = remember {
        SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, positionalThreshold)
    }
    // 미는 중에 삭제가 확정되는 지점을 넘을 때와 다시 돌아올 때 짧게 울려,
    // 지금 놓으면 삭제되는지 손으로 알게 한다 (#280). 시스템 "터치 시 진동"이 꺼져 있으면 울리지 않는다
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var isReturning by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        snapshotFlow { state.targetValue }
            .drop(1)
            .collect { target ->
                // 확인 창을 띄우며 스스로 돌아갈 때는 손으로 되돌린 것이 아니므로 울리지 않는다
                if (isReturning) return@collect
                view.performHapticFeedback(
                    if (target == SwipeToDismissBoxValue.EndToStart) {
                        thresholdActivateHaptic()
                    } else {
                        thresholdDeactivateHaptic()
                    }
                )
            }
    }
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        },
        enableDismissFromStartToEnd = false,
        onDismiss = {
            onDelete()
            if (needsConfirm) {
                scope.launch {
                    isReturning = true
                    try {
                        state.reset()
                    } finally {
                        isReturning = false
                    }
                }
            }
        }
    ) {
        content()
    }
}

@Composable
private fun TransactionRow(
    item: TransactionWithCategory,
    highlight: SavedHighlight,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val transaction = item.transaction
    val deleteLabel = stringResource(R.string.action_delete)
    val highlightColor = MaterialTheme.colorScheme.secondaryContainer
    Row(
        // 밀 때 뒤의 삭제 배경이 비치지 않도록 앞면에 배경을 깐다
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .then(with(highlight) { Modifier.savedHighlight(transaction.id, highlightColor) })
            .clickable(
                onClickLabel = stringResource(R.string.home_edit_transaction),
                onClick = onClick
            )
            // 밀어서 삭제는 스크린리더로 할 수 없으므로 "작업" 메뉴에 삭제를 둔다
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction(deleteLabel) {
                        onDelete()
                        true
                    }
                )
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIcon(icon = item.category.icon, color = item.category.color)
        CategoryIconSpacer()
        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.category.name, style = MaterialTheme.typography.bodyLarge)
            // 결제수단은 늘 보이고, 메모가 있으면 뒤에 붙인다. 길면 메모 쪽이 잘린다
            val paymentLabel = stringResource(transaction.paymentMethod.labelRes())
            val installment = transaction.installment
            val roundLabel = installment?.let {
                stringResource(R.string.home_installment_round, it.round, it.months)
            }
            val roundDescription = installment?.let {
                stringResource(R.string.home_installment_round_description, it.round, it.months)
            }
            Text(
                text = detailText(paymentLabel, roundLabel?.withNoLineBreaks(), transaction.memo),
                modifier = if (roundDescription == null) {
                    Modifier
                } else {
                    val description = detailText(paymentLabel, roundDescription, transaction.memo)
                    Modifier.semantics { contentDescription = description }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                // 큰 글꼴에서는 한 줄에 회차까지 들어가지 않으므로 할부만 두 줄까지 쓴다 (#307)
                maxLines = if (installment != null && LocalDensity.current.fontScale > 1f) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(16.dp))
        AmountColumn(transaction)
    }
}

/** "카드 · 할부 2/3회 · 노트북"처럼 있는 것만 가운뎃점으로 잇는다 */
@Composable
private fun detailText(payment: String, round: String?, memo: String): String =
    listOfNotNull(round, memo.ifEmpty { null }).fold(payment) { text, part ->
        stringResource(R.string.home_payment_method_with_memo, text, part)
    }

/** 원화 금액, 외화 거래면 그 아래에 외화 원금액("USD 12.50"). 오른쪽 정렬 */
@Composable
private fun AmountColumn(transaction: Transaction) {
    Column(horizontalAlignment = Alignment.End) {
        AmountText(amount = transaction.amount, type = transaction.type)
        transaction.foreign?.let { foreign ->
            val foreignText = remember(foreign) {
                formatForeignAmount(foreign.currencyCode, foreign.amount)
            }
            Text(
                text = foreignText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AmountText(amount: Long, type: TransactionType) {
    val formatted = remember(amount) { formatAmount(amount) }
    val (formatRes, color) = amountFormatAndColor(type)
    Text(
        text = stringResource(formatRes, formatted),
        style = MaterialTheme.typography.bodyLarge,
        color = color
    )
}

// 수입·지출 금액의 문구(+/-)와 색
@Composable
private fun amountFormatAndColor(type: TransactionType): Pair<Int, Color> = when (type) {
    TransactionType.INCOME -> R.string.home_amount_income to CashNoteTheme.colors.income
    TransactionType.EXPENSE -> R.string.home_amount_expense to CashNoteTheme.colors.expense
}

/**
 * 내역이 없는 달의 안내 (#330). 아래에 떠 있는 내역 추가 버튼과 겹치지 않게 그만큼 자리를 비운다.
 * 가로 화면이나 큰 글씨처럼 자리가 좁으면 그림을 빼고, 글자도 넘치면 스크롤한다
 */
@Composable
private fun EmptyContent(month: YearMonth, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val textHeight = with(LocalDensity.current) { EMPTY_TEXT_HEIGHT.toDp() }
        val hasRoomForIllustration =
            maxHeight >= EMPTY_ILLUSTRATION_HEIGHT + textHeight + ADD_BUTTON_SPACE
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(start = 16.dp, end = 16.dp, bottom = ADD_BUTTON_SPACE),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hasRoomForIllustration) {
                EmptyIllustration()
                Spacer(Modifier.height(20.dp))
            }
            Text(
                text = stringResource(R.string.home_empty_title, month.monthValue),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = emptyDescription(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** 안내 문구. 눌러야 할 버튼 이름만 강조한다 */
@Composable
private fun emptyDescription(): AnnotatedString {
    val buttonName = stringResource(R.string.action_add_transaction)
    val description = stringResource(R.string.home_empty_description, buttonName)
    val start = description.indexOf(buttonName)
    val emphasis = SpanStyle(
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
    return buildAnnotatedString {
        append(description)
        addStyle(emphasis, start, start + buttonName.length)
    }
}

/** 영수증에 + 배지가 붙은 그림. 꾸밈이라 스크린리더가 읽지 않는다 */
@Composable
private fun EmptyIllustration() {
    Box(Modifier.testTag(EMPTY_ILLUSTRATION_TAG)) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_receipt_long),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        // 화면 배경색 테두리로 큰 원과 떨어져 보이게 한다
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(38.dp)
                .background(MaterialTheme.colorScheme.background, CircleShape)
                .padding(3.dp)
                .background(CashNoteTheme.colors.mainButton, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = CashNoteTheme.colors.onMainButton
            )
        }
    }
}

internal const val EMPTY_ILLUSTRATION_TAG = "homeEmptyIllustration"

// 그림 112dp + 아래 간격 20dp + 제목과 설명 사이 8dp
private val EMPTY_ILLUSTRATION_HEIGHT = 140.dp

// 제목 한 줄과 설명 두 줄의 줄 높이
private val EMPTY_TEXT_HEIGHT = 64.sp

// 내역 추가 버튼 56dp + 위아래 여백 16dp
private val ADD_BUTTON_SPACE = 88.dp

private val previewFood = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
private val previewSalary = Category(2, "급여", TransactionType.INCOME, "salary", 0xFF64B5F6)

// 12.50달러 × 1,450.5 = 18,131원, 1,000엔 × 9.3512 = 9,351원
private val previewUsd = ForeignAmount("USD", BigDecimal("12.50"), BigDecimal("1450.5"))
private val previewJpy = ForeignAmount("JPY", BigDecimal("1000"), BigDecimal("9.3512"))

private fun previewItem(
    id: Long,
    amount: Long,
    category: Category,
    memo: String,
    day: Int,
    paymentMethod: PaymentMethod = PaymentMethod.CARD,
    foreign: ForeignAmount? = null
) = TransactionWithCategory(
    transaction = Transaction(
        id = id,
        amount = amount,
        type = category.type,
        categoryId = category.id,
        memo = memo,
        date = LocalDate.of(2026, 11, day),
        createdAt = Instant.EPOCH,
        foreign = foreign,
        paymentMethod = paymentMethod
    ),
    category = category
)

@Preview(name = "목록", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "목록 · 글꼴 2배", fontScale = 2f)
@Composable
private fun HomeScreenPreview() {
    CashNoteTheme {
        HomeScreen(
            state = HomeUiState(
                month = YearMonth.of(2026, 11),
                isLoading = false,
                dailyGroups = listOf(
                    DailyTransactions(
                        LocalDate.of(2026, 11, 10),
                        listOf(
                            previewItem(1, 12_500, previewFood, "점심", 10),
                            previewItem(2, 3_000_000, previewSalary, "", 10, PaymentMethod.OTHER)
                        )
                    ),
                    DailyTransactions(
                        LocalDate.of(2026, 11, 9),
                        listOf(
                            previewItem(3, 8_000, previewFood, "", 9, PaymentMethod.CASH),
                            // 외화 거래는 원화 금액 아래에 원금액이 붙는다
                            previewItem(4, 18_131, previewFood, "커피", 9, foreign = previewUsd),
                            previewItem(5, 9_351, previewFood, "라멘", 9, foreign = previewJpy)
                        )
                    )
                ),
                summary = MonthlySummary(income = 3_000_000, expense = 47_982),
                // 192% 사용: 초과 단계
                budget = BudgetStatus(budget = 25_000, spent = 47_982)
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "예산 초과", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenBudgetExceededPreview() {
    CashNoteTheme {
        HomeScreen(
            state = HomeUiState(
                month = YearMonth.of(2026, 11),
                isLoading = false,
                dailyGroups = listOf(
                    DailyTransactions(
                        LocalDate.of(2026, 11, 10),
                        listOf(previewItem(1, 620_000, previewFood, "회식", 10))
                    )
                ),
                summary = MonthlySummary(expense = 620_000),
                budget = BudgetStatus(budget = 500_000, spent = 620_000)
            ),
            onIntent = {}
        )
    }
}

@Preview(name = "빈 상태", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HomeScreenEmptyPreview() {
    CashNoteTheme {
        HomeScreen(
            state = HomeUiState(month = YearMonth.of(2026, 11), isLoading = false),
            onIntent = {}
        )
    }
}
