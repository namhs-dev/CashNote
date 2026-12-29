package com.namhs.cashnote.presentation.category

import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.CategoryIcon
import com.namhs.cashnote.presentation.component.gestureEndHaptic
import com.namhs.cashnote.presentation.component.segmentFrequentTickHaptic
import com.namhs.cashnote.presentation.component.thresholdActivateHaptic
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun CategoryManageRoute(onBack: () -> Unit, viewModel: CategoryManageViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val resources = LocalResources.current

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                CategoryManageSideEffect.NavigateBack -> onBack()

                // 스낵바가 닫힐 때까지 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                is CategoryManageSideEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(resources.getString(effect.messageRes))
                }

                is CategoryManageSideEffect.ShowCategoryInUse -> launch {
                    snackbarHostState.showSnackbar(
                        resources.getString(
                            R.string.category_delete_in_use,
                            effect.transactionCount
                        )
                    )
                }

                is CategoryManageSideEffect.ShowCategoryUsedByRecurring -> launch {
                    snackbarHostState.showSnackbar(
                        resources.getString(
                            R.string.category_delete_in_use_recurring,
                            effect.recurringCount
                        )
                    )
                }
            }
        }
    }

    CategoryManageScreen(
        state = state,
        onIntent = viewModel::onIntent,
        snackbarHostState = snackbarHostState
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryManageScreen(
    state: CategoryManageUiState,
    onIntent: (CategoryManageIntent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() }
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.category_manage_title)) },
                navigationIcon = {
                    IconButton(onClick = { onIntent(CategoryManageIntent.BackClicked) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.action_navigate_back)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { onIntent(CategoryManageIntent.AddClicked) },
                containerColor = CashNoteTheme.colors.mainButton,
                contentColor = CashNoteTheme.colors.onMainButton
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.category_add)
                )
            }
        },
        // 편집 시트가 열려 있으면 화면 아래가 가려지므로 시트 안에서 띄운다
        snackbarHost = { if (state.editor == null) SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            TypeTabs(
                selected = state.type,
                onSelect = { onIntent(CategoryManageIntent.TypeChanged(it)) },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            ReorderableCategoryList(
                categories = state.categories,
                onIntent = onIntent,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    CategoryEditorSheet(
        editor = state.editor,
        onIntent = onIntent,
        snackbarHostState = snackbarHostState
    )
    state.editor?.takeIf { it.isConfirmingDelete }?.let { editor ->
        // 입력 중에 바꾼 이름이 아니라 저장된 이름으로 묻는다
        val savedName = state.categories.firstOrNull { it.id == editor.categoryId }?.name
        DeleteConfirmDialog(name = savedName ?: editor.name, onIntent = onIntent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TypeTabs(
    selected: TransactionType,
    onSelect: (TransactionType) -> Unit,
    modifier: Modifier = Modifier
) {
    // 거래 입력 화면과 같은 순서로 지출을 앞에 둔다
    val options = listOf(
        TransactionType.EXPENSE to R.string.transaction_type_expense,
        TransactionType.INCOME to R.string.transaction_type_income
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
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
 * 손잡이(≡)로 끌어 순서를 바꾸는 카테고리 목록. 지금 탭(유형)의 목록만 보여 주므로 유형 안에서만 움직인다.
 *
 * 라이브러리는 onMove가 끝나기 전에 목록이 바뀌어 있어야 끄는 행이 깜빡이지 않는다.
 * 그래서 끄는 동안의 순서는 화면이 들고 있다가, 놓으면 [CategoryManageIntent.OrderChanged]로 한 번 보낸다.
 * State의 목록이 바뀌면(저장 결과, DB 변경) 다시 그 목록을 따른다.
 */
@Composable
private fun ReorderableCategoryList(
    categories: List<Category>,
    onIntent: (CategoryManageIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    var items by remember(categories) { mutableStateOf(categories) }
    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        items = items.toMutableList().apply { add(to.index, removeAt(from.index)) }
        view.performHapticFeedback(segmentFrequentTickHaptic())
    }
    // 한 번 끈 손잡이는 처음 받은 onDragStopped를 계속 쓴다. 순서가 저장되어 목록이 새로 와도
    // 지금 순서를 보내도록 최신 함수를 읽는다
    val sendOrder by rememberUpdatedState {
        onIntent(CategoryManageIntent.OrderChanged(items.map { it.id }))
    }

    // 마지막 행의 손잡이가 추가 버튼(FAB 56dp + 위아래 여백 16dp)에 가리지 않도록 아래에 여백을 둔다
    LazyColumn(
        modifier = modifier,
        state = lazyListState,
        contentPadding = PaddingValues(bottom = 88.dp)
    ) {
        itemsIndexed(items, key = { _, category -> category.id }) { index, category ->
            ReorderableItem(reorderState, key = category.id) { isDragging ->
                val elevation by animateDpAsState(if (isDragging) 4.dp else 0.dp)
                Surface(shadowElevation = elevation) {
                    CategoryRow(
                        category = category,
                        onClick = { onIntent(CategoryManageIntent.CategoryClicked(category)) },
                        onMoveUp = if (index > 0) {
                            { onIntent(CategoryManageIntent.MoveUp(category)) }
                        } else {
                            null
                        },
                        onMoveDown = if (index < items.lastIndex) {
                            { onIntent(CategoryManageIntent.MoveDown(category)) }
                        } else {
                            null
                        },
                        dragHandle = {
                            DragHandle(
                                modifier = Modifier.draggableHandle(
                                    onDragStarted = {
                                        view.performHapticFeedback(thresholdActivateHaptic())
                                    },
                                    onDragStopped = {
                                        view.performHapticFeedback(gestureEndHaptic())
                                        sendOrder()
                                    }
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * 카테고리 한 줄. 누르면 수정하고, 오른쪽 손잡이로 끌어 순서를 바꾼다.
 *
 * TalkBack에서는 손잡이를 건너뛰고, 행의 동작 메뉴에 "위로 이동 / 아래로 이동"을 둔다.
 * 맨 위·맨 아래처럼 갈 수 없는 방향은 [onMoveUp]·[onMoveDown]을 null로 넘겨 메뉴에서 뺀다.
 */
@Composable
private fun CategoryRow(
    category: Category,
    onClick: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    dragHandle: @Composable () -> Unit
) {
    val moveUpLabel = stringResource(R.string.category_move_up)
    val moveDownLabel = stringResource(R.string.category_move_down)
    ListItem(
        headlineContent = { Text(category.name) },
        leadingContent = { CategoryIcon(icon = category.icon, color = category.color) },
        trailingContent = dragHandle,
        modifier = Modifier
            .clickable(onClick = onClick)
            .semantics {
                customActions = listOfNotNull(
                    onMoveUp?.let { move ->
                        CustomAccessibilityAction(moveUpLabel) {
                            move()
                            true
                        }
                    },
                    onMoveDown?.let { move ->
                        CustomAccessibilityAction(moveDownLabel) {
                            move()
                            true
                        }
                    }
                )
            }
    )
}

/**
 * 끌기 손잡이(≡). 끌기 동작은 [modifier]로 받는다.
 * TalkBack은 손잡이에 머물지 않고, 행의 "위로 이동 / 아래로 이동" 동작을 쓴다.
 */
@Composable
private fun DragHandle(modifier: Modifier = Modifier) {
    // 터치 영역은 권장 최소 크기 48dp, 아이콘은 24dp
    Box(
        modifier = modifier
            .size(48.dp)
            // 손잡이를 탭만 하면 아무 일도 없게 한다. 그러지 않으면 탭이 행으로 넘어가 수정 시트가 열린다.
            // 끌기는 바깥의 draggableHandle이 먼저 받으므로 영향이 없다
            .pointerInput(Unit) { detectTapGestures {} }
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_drag_handle),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DeleteConfirmDialog(name: String, onIntent: (CategoryManageIntent) -> Unit) {
    AlertDialog(
        onDismissRequest = { onIntent(CategoryManageIntent.DeleteCancelled) },
        title = { Text(stringResource(R.string.category_delete_confirm_title, name)) },
        text = { Text(stringResource(R.string.category_delete_confirm_message)) },
        confirmButton = {
            TextButton(onClick = { onIntent(CategoryManageIntent.DeleteConfirmed) }) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = { onIntent(CategoryManageIntent.DeleteCancelled) }) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private val previewCategories = listOf(
    Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65),
    Category(2, "교통", TransactionType.EXPENSE, "transport", 0xFF4FC3F7),
    Category(3, "쇼핑", TransactionType.EXPENSE, "shopping", 0xFFBA68C8)
)

@Preview(name = "카테고리 관리", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun CategoryManageScreenPreview() {
    CashNoteTheme {
        CategoryManageScreen(
            state = CategoryManageUiState(categories = previewCategories),
            onIntent = {}
        )
    }
}
