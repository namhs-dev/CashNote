package com.namhs.cashnote.presentation.category

import androidx.annotation.StringRes
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType

/** 카테고리 관리 화면 상태 */
data class CategoryManageUiState(
    /** 보고 있는 유형(지출/수입) 탭 */
    val type: TransactionType = TransactionType.EXPENSE,
    /** [type]에 해당하는 카테고리 목록 */
    val categories: List<Category> = emptyList(),
    /** 추가·수정 다이얼로그. null이면 닫혀 있다 */
    val editor: CategoryEditorState? = null
)

/**
 * 카테고리 추가·수정 다이얼로그 상태.
 *
 * 저장 시 검증하므로 입력 내용과 함께 ViewModel이 들고 있는다.
 */
data class CategoryEditorState(
    /** 수정할 카테고리 id. null이면 새 카테고리 */
    val categoryId: Long? = null,
    val name: String = "",
    /** 표시 색상. 0xAARRGGBB */
    val color: Long,
    /** 아이콘 이름(Category.icon) */
    val icon: String,
    val nameError: CategoryNameError? = null,
    /** 저장 또는 삭제 중. 이때는 버튼과 닫기를 막는다 */
    val isSaving: Boolean = false,
    /** 삭제 확인 다이얼로그를 띄웠다 */
    val isConfirmingDelete: Boolean = false
) {
    val isNew: Boolean
        get() = categoryId == null
}

/** 카테고리 이름 검증 오류 */
enum class CategoryNameError {
    /** 비었거나 공백뿐이다 */
    EMPTY,

    /** 같은 유형에 같은 이름이 이미 있다 */
    DUPLICATE
}

/** 카테고리 관리 화면에서 발생하는 사용자 의도 */
sealed interface CategoryManageIntent {
    data class TypeChanged(val type: TransactionType) : CategoryManageIntent

    data object BackClicked : CategoryManageIntent

    /** 새 카테고리 추가 버튼 */
    data object AddClicked : CategoryManageIntent

    /** 목록의 카테고리를 눌러 수정 */
    data class CategoryClicked(val category: Category) : CategoryManageIntent

    data class EditorNameChanged(val name: String) : CategoryManageIntent

    data class EditorColorSelected(val color: Long) : CategoryManageIntent

    data class EditorIconSelected(val icon: String) : CategoryManageIntent

    data object EditorSaveClicked : CategoryManageIntent

    data object EditorDismissed : CategoryManageIntent

    /** 수정 다이얼로그의 삭제 버튼. 확인 다이얼로그를 띄운다 */
    data object EditorDeleteClicked : CategoryManageIntent

    data object DeleteConfirmed : CategoryManageIntent

    data object DeleteCancelled : CategoryManageIntent

    /** 손잡이로 끌기를 마쳤다. 지금 유형의 카테고리 전체 id를 새 순서로 담는다 */
    data class OrderChanged(val orderedIds: List<Long>) : CategoryManageIntent

    /** TalkBack 동작 "위로 이동" */
    data class MoveUp(val category: Category) : CategoryManageIntent

    /** TalkBack 동작 "아래로 이동" */
    data class MoveDown(val category: Category) : CategoryManageIntent
}

/** 카테고리 관리 화면의 일회성 이벤트 */
sealed interface CategoryManageSideEffect {
    data object NavigateBack : CategoryManageSideEffect

    /** 저장 실패 등 사용자에게 알릴 메시지 */
    data class ShowMessage(@StringRes val messageRes: Int) : CategoryManageSideEffect

    /** 이 카테고리를 쓰는 거래가 있어 지우지 못했다 */
    data class ShowCategoryInUse(val transactionCount: Int) : CategoryManageSideEffect

    /** 이 카테고리를 쓰는 반복 거래가 있어 지우지 못했다 */
    data class ShowCategoryUsedByRecurring(val recurringCount: Int) : CategoryManageSideEffect
}
