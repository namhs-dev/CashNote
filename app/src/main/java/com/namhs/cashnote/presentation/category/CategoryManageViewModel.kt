package com.namhs.cashnote.presentation.category

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.CategoryDeleteResult
import com.namhs.cashnote.domain.usecase.AddCategoryUseCase
import com.namhs.cashnote.domain.usecase.DeleteCategoryUseCase
import com.namhs.cashnote.domain.usecase.GetCategoriesUseCase
import com.namhs.cashnote.domain.usecase.ReorderCategoriesUseCase
import com.namhs.cashnote.domain.usecase.UpdateCategoryUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel
class CategoryManageViewModel @Inject constructor(
    private val getCategories: GetCategoriesUseCase,
    private val addCategory: AddCategoryUseCase,
    private val updateCategory: UpdateCategoryUseCase,
    private val deleteCategory: DeleteCategoryUseCase,
    private val reorderCategories: ReorderCategoriesUseCase
) : MviViewModel<CategoryManageUiState, CategoryManageIntent, CategoryManageSideEffect>(
    CategoryManageUiState()
) {

    init {
        observeCategories()
    }

    override fun onIntent(intent: CategoryManageIntent) {
        when (intent) {
            is CategoryManageIntent.TypeChanged -> setState { copy(type = intent.type) }

            CategoryManageIntent.BackClicked ->
                postSideEffect(CategoryManageSideEffect.NavigateBack)

            CategoryManageIntent.AddClicked ->
                setState {
                    copy(
                        editor = CategoryEditorState(
                            color = categoryColorPalette.first(),
                            icon = ICON_DEFAULT
                        )
                    )
                }

            is CategoryManageIntent.CategoryClicked -> setState {
                copy(
                    editor = CategoryEditorState(
                        categoryId = intent.category.id,
                        name = intent.category.name,
                        color = intent.category.color,
                        icon = intent.category.icon
                    )
                )
            }

            is CategoryManageIntent.EditorNameChanged ->
                updateEditor { copy(name = intent.name, nameError = null) }

            is CategoryManageIntent.EditorColorSelected -> updateEditor {
                copy(color = intent.color)
            }

            is CategoryManageIntent.EditorIconSelected -> updateEditor { copy(icon = intent.icon) }

            CategoryManageIntent.EditorSaveClicked -> saveEditor()

            CategoryManageIntent.EditorDismissed -> {
                // 저장 중에는 닫지 않는다. 저장이 끝나면 알아서 닫힌다
                if (currentState.editor?.isSaving == true) return
                setState { copy(editor = null) }
            }

            CategoryManageIntent.EditorDeleteClicked -> updateEditor {
                if (isNew) this else copy(isConfirmingDelete = true)
            }

            CategoryManageIntent.DeleteConfirmed -> deleteEditingCategory()

            CategoryManageIntent.DeleteCancelled -> updateEditor {
                copy(isConfirmingDelete = false)
            }

            is CategoryManageIntent.OrderChanged -> saveOrder(intent.orderedIds)

            is CategoryManageIntent.MoveUp -> moveBy(intent.category, -1)

            is CategoryManageIntent.MoveDown -> moveBy(intent.category, 1)
        }
    }

    /** 카테고리를 한 칸 옮긴다. 맨 위에서 위로, 맨 아래에서 아래로는 무시한다 */
    private fun moveBy(category: Category, offset: Int) {
        val ids = currentState.categories.map { it.id }
        val from = ids.indexOf(category.id)
        val to = from + offset
        if (from < 0 || to !in ids.indices) return
        saveOrder(ids.toMutableList().apply { add(to, removeAt(from)) })
    }

    /**
     * 지금 유형의 카테고리 순서를 저장한다.
     *
     * 화면이 놓은 자리에 그대로 머물도록 State를 먼저 바꾸고 저장한다.
     * 저장에 성공하면 Room이 같은 순서를 다시 내보내고, 실패하면 이전 순서로 되돌린다.
     */
    private fun saveOrder(orderedIds: List<Long>) {
        val state = currentState
        val previous = state.categories
        if (previous.map { it.id } == orderedIds) return
        val byId = previous.associateBy { it.id }
        val reordered = orderedIds.mapNotNull { byId[it] }
        // 화면 목록과 State가 어긋났다(그 사이 DB가 바뀜). 저장하지 않고 State를 그대로 둔다
        if (orderedIds.size != previous.size || reordered.size != previous.size) return

        setState { copy(categories = reordered) }
        viewModelScope.launch {
            try {
                reorderCategories(state.type, orderedIds)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 그 사이 탭을 바꿨으면 다른 유형의 목록이므로 되돌리지 않는다
                setState { if (type == state.type) copy(categories = previous) else this }
                postSideEffect(
                    CategoryManageSideEffect.ShowMessage(R.string.category_reorder_failed)
                )
            }
        }
    }

    private fun deleteEditingCategory() {
        val state = currentState
        val editor = state.editor ?: return
        if (editor.isSaving) return
        val category = state.categories.firstOrNull { it.id == editor.categoryId } ?: return

        updateEditor { copy(isSaving = true, isConfirmingDelete = false) }
        viewModelScope.launch {
            try {
                when (val result = deleteCategory(category)) {
                    CategoryDeleteResult.Deleted -> setState { copy(editor = null) }

                    // 수정 다이얼로그는 그대로 두어 이름·아이콘·색상만 바꾸는 쪽으로 이어갈 수 있게 한다
                    is CategoryDeleteResult.InUse -> {
                        updateEditor { copy(isSaving = false) }
                        postSideEffect(
                            CategoryManageSideEffect.ShowCategoryInUse(result.transactionCount)
                        )
                    }

                    is CategoryDeleteResult.InUseByRecurring -> {
                        updateEditor { copy(isSaving = false) }
                        postSideEffect(
                            CategoryManageSideEffect.ShowCategoryUsedByRecurring(
                                result.recurringCount
                            )
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateEditor { copy(isSaving = false) }
                postSideEffect(
                    CategoryManageSideEffect.ShowMessage(R.string.category_delete_failed)
                )
            }
        }
    }

    // 탭(유형)이 바뀔 때마다 해당 유형의 카테고리를 다시 구독한다
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeCategories() {
        viewModelScope.launch {
            uiState.map { it.type }
                .distinctUntilChanged()
                .flatMapLatest { type -> getCategories(type) }
                .collect { categories -> setState { copy(categories = categories) } }
        }
    }

    private fun updateEditor(reduce: CategoryEditorState.() -> CategoryEditorState) {
        setState { copy(editor = editor?.reduce()) }
    }

    private fun saveEditor() {
        val state = currentState
        val editor = state.editor ?: return
        if (editor.isSaving) return

        val name = editor.name.trim()
        val nameError = validateName(name, editor.categoryId, state.categories)
        if (nameError != null) {
            updateEditor { copy(nameError = nameError) }
            return
        }

        updateEditor { copy(isSaving = true) }
        viewModelScope.launch {
            try {
                if (editor.categoryId == null) {
                    addCategory(Category(0, name, state.type, editor.icon, editor.color))
                } else {
                    // 유형은 바꾸지 않는다. 이미 이 카테고리를 쓰는 거래의 유형과 어긋나기 때문이다
                    val original = state.categories.first { it.id == editor.categoryId }
                    updateCategory(
                        original.copy(name = name, icon = editor.icon, color = editor.color)
                    )
                }
                setState { copy(editor = null) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                updateEditor { copy(isSaving = false) }
                postSideEffect(CategoryManageSideEffect.ShowMessage(R.string.category_save_failed))
            }
        }
    }

    companion object {
        /** 새 카테고리에 처음 골라져 있는 아이콘. 기타(···) */
        const val ICON_DEFAULT = "etc"

        /** 비었거나, 같은 유형에서 자기 자신이 아닌 카테고리와 이름이 같으면 오류 */
        internal fun validateName(
            name: String,
            categoryId: Long?,
            categories: List<Category>
        ): CategoryNameError? = when {
            name.isBlank() -> CategoryNameError.EMPTY
            categories.any { it.id != categoryId && it.name == name } -> CategoryNameError.DUPLICATE
            else -> null
        }
    }
}
