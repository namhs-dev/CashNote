package com.namhs.cashnote.presentation.category

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 카테고리 편집 시트의 아이콘 선택과 버튼, 스낵바 위치 (#327) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h740dp")
class CategoryEditorSheetTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val newEditor = CategoryEditorState(color = 0xFFFF8A65, icon = "food")
    private val cardEditor =
        CategoryEditorState(categoryId = 1, name = "신용카드", color = 0xFFFF8A65, icon = "card")

    private val intents = mutableListOf<CategoryManageIntent>()
    private val snackbarHostState = SnackbarHostState()
    private var state by mutableStateOf(CategoryManageUiState())

    private fun setScreen(editor: CategoryEditorState) {
        state = CategoryManageUiState(editor = editor)
        composeRule.setContent {
            CashNoteTheme {
                CategoryManageScreen(
                    state = state,
                    onIntent = { intents += it },
                    snackbarHostState = snackbarHostState
                )
            }
        }
    }

    @Test
    fun iconClick_sendsIconSelected() {
        setScreen(newEditor)

        composeRule.onNodeWithContentDescription("카페").performClick()

        assertEquals(listOf(CategoryManageIntent.EditorIconSelected("cafe")), intents)
    }

    @Test
    fun iconBelow_isReachableByScrolling() {
        setScreen(newEditor)

        composeRule.onNodeWithContentDescription("반려동물").performScrollTo().performClick()

        assertEquals(listOf(CategoryManageIntent.EditorIconSelected("pet")), intents)
    }

    @Test
    fun editing_marksCurrentIconAndColor() {
        setScreen(cardEditor)

        composeRule.onNodeWithContentDescription("카드값").assertIsSelected()
        composeRule.onNodeWithContentDescription("주황").assertIsSelected()
    }

    @Test
    fun deleteButton_isShownOnlyWhenEditing() {
        setScreen(newEditor)
        composeRule.onNodeWithText("삭제").assertDoesNotExist()

        composeRule.runOnIdle { state = state.copy(editor = cardEditor) }

        composeRule.onNodeWithText("삭제").assertIsDisplayed()
    }

    @Test
    fun editorCleared_closesSheet() {
        setScreen(newEditor)
        composeRule.onNodeWithText("저장").assertIsDisplayed()

        composeRule.runOnIdle { state = state.copy(editor = null) }

        composeRule.onNodeWithText("저장").assertDoesNotExist()
    }

    @Test
    fun snackbar_isShownOnceWhileSheetIsOpen() {
        setScreen(cardEditor)

        composeRule.runOnIdle {
            CoroutineScope(Dispatchers.Main).launch { snackbarHostState.showSnackbar("사용 중") }
        }

        // 화면 쪽에도 뜨면 노드가 둘이라 실패한다
        composeRule.onNodeWithText("사용 중").assertIsDisplayed()
    }

    @Test
    fun preview_isAnnouncedWithName() {
        setScreen(cardEditor)

        composeRule.onNodeWithContentDescription("미리보기, 신용카드").assertIsDisplayed()
    }
}
