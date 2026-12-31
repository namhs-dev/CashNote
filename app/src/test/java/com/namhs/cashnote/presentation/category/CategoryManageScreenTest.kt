package com.namhs.cashnote.presentation.category

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 카테고리 관리 목록의 접근성(TalkBack) 동작을 semantics로 확인하고 (#147),
 * 이어서 끌어도 마지막 순서를 보내는지 확인한다 (#338).
 *
 * TalkBack은 행의 동작 메뉴로 순서를 바꾸고, 끌기 손잡이에는 머물지 않아야 한다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CategoryManageScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65)
    private val transport = Category(2, "교통", TransactionType.EXPENSE, "transport", 0xFF4FC3F7)
    private val etc = Category(7, "기타 지출", TransactionType.EXPENSE, "etc", 0xFF90A4AE)

    private val intents = mutableListOf<CategoryManageIntent>()

    private var categories by mutableStateOf(listOf(food, transport, etc))

    private fun setScreen() {
        composeRule.setContent {
            CashNoteTheme {
                CategoryManageScreen(
                    state = CategoryManageUiState(categories = categories),
                    onIntent = {
                        intents += it
                        // 실제 앱처럼 보낸 순서가 저장되어 새 목록으로 돌아온다
                        if (it is CategoryManageIntent.OrderChanged) {
                            val byId = categories.associateBy { category -> category.id }
                            categories = it.orderedIds.map(byId::getValue)
                        }
                    }
                )
            }
        }
    }

    /** [name] 행의 손잡이를 [rows]칸만큼 끌어 놓는다. 음수면 위로 끈다 */
    private fun dragRow(name: String, rows: Int) {
        composeRule.onNodeWithText(name).performTouchInput {
            // 손잡이에는 찾을 수 있는 semantics가 없어 행 오른쪽 끝의 좌표를 누른다
            down(Offset(right - 40.dp.toPx(), centerY))
            repeat(DRAG_STEPS) {
                moveBy(Offset(0f, height * rows * 1.1f / DRAG_STEPS), delayMillis = 50)
            }
            advanceEventTime(300)
            up()
        }
        composeRule.waitForIdle()
    }

    private fun sentOrders() =
        intents.filterIsInstance<CategoryManageIntent.OrderChanged>().map { it.orderedIds }

    /** TalkBack이 초점을 두는 행(텍스트를 합친 노드)의 동작 메뉴 이름 */
    private fun SemanticsNodeInteraction.customActions() =
        fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()

    private fun SemanticsNodeInteraction.customActionLabels(): List<String> =
        customActions().map { it.label }

    /** TalkBack 동작 메뉴에서 [label]을 고른 것처럼 실행한다 */
    private fun SemanticsNodeInteraction.runCustomAction(label: String) {
        val action = customActions().single { it.label == label }
        composeRule.runOnIdle { action.action() }
    }

    @Test
    fun firstRow_hasOnlyMoveDown() {
        setScreen()

        assertEquals(listOf("아래로 이동"), composeRule.onNodeWithText("식비").customActionLabels())
    }

    @Test
    fun middleRow_hasMoveUpAndMoveDown() {
        setScreen()

        assertEquals(
            listOf("위로 이동", "아래로 이동"),
            composeRule.onNodeWithText("교통").customActionLabels()
        )
    }

    @Test
    fun lastRow_hasOnlyMoveUp() {
        setScreen()

        assertEquals(listOf("위로 이동"), composeRule.onNodeWithText("기타 지출").customActionLabels())
    }

    @Test
    fun moveDownAction_sendsMoveDownIntent() {
        setScreen()

        composeRule.onNodeWithText("식비").runCustomAction("아래로 이동")

        assertEquals(listOf(CategoryManageIntent.MoveDown(food)), intents)
    }

    @Test
    fun moveUpAction_sendsMoveUpIntent() {
        setScreen()

        composeRule.onNodeWithText("기타 지출").runCustomAction("위로 이동")

        assertEquals(listOf(CategoryManageIntent.MoveUp(etc)), intents)
    }

    @Test
    fun dragHandle_isNotSeparateAccessibilityTarget() {
        setScreen()

        // 행 안에 따로 누르거나 설명을 읽을 수 있는 노드(손잡이 포함)가 없어야
        // TalkBack이 행 하나에만 초점을 두고 손잡이에 머물지 않는다
        val row = hasClickAction() and hasAnyDescendant(hasText("식비"))
        composeRule.onNode(row, useUnmergedTree = true).assertExists()
        val focusableInsideRow = composeRule
            .onAllNodes(
                hasAnyAncestor(row) and (hasClickAction() or hasContentDescriptionAny()),
                useUnmergedTree = true
            )
            .fetchSemanticsNodes()

        assertEquals(0, focusableInsideRow.size)
    }

    @Test
    fun draggingSameRowTwice_sendsLastOrder() {
        setScreen()

        dragRow("식비", 1)
        dragRow("식비", -1)

        assertEquals(
            listOf(listOf(transport.id, food.id, etc.id), listOf(food.id, transport.id, etc.id)),
            sentOrders()
        )
    }

    @Test
    fun draggingAnotherRowNext_sendsLastOrder() {
        setScreen()

        dragRow("식비", 1)
        dragRow("기타 지출", -1)

        assertEquals(
            listOf(listOf(transport.id, food.id, etc.id), listOf(transport.id, etc.id, food.id)),
            sentOrders()
        )
    }

    /** 설명 텍스트(contentDescription)가 하나라도 있는 노드 */
    private fun hasContentDescriptionAny() = SemanticsMatcher("has contentDescription") {
        it.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty().isNotEmpty()
    }

    private companion object {
        const val DRAG_STEPS = 10
    }
}
