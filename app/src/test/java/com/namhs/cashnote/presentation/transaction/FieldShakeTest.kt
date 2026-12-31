package com.namhs.cashnote.presentation.transaction

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.FieldShakeState
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 저장하지 못했을 때 오류가 난 칸만 흔들리고, 가려져 있으면 먼저 보이게 하는지 (#363) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h2000dp")
class FieldShakeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val valid = TransactionEditUiState(
        amountInput = "5000",
        categories = listOf(Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)),
        selectedCategoryId = 1,
        date = LocalDate.of(2026, 12, 31)
    )
    private val noAmount = valid.copy(amountInput = "", isAmountError = true)

    private var state by mutableStateOf(valid)
    private var saveCount by mutableIntStateOf(0)

    private fun setScreen(motionScale: Float = 1f) {
        val scale = object : MotionDurationScale {
            override val scaleFactor = motionScale
        }
        composeRule.setContent {
            val shakeState = remember { FieldShakeState() }
            LaunchedEffect(saveCount) {
                if (saveCount > 0) withContext(scale) { shakeState.shake() }
            }
            CashNoteTheme {
                TransactionEditScreen(state = state, onIntent = {}, shakeState = shakeState)
            }
        }
        composeRule.waitForIdle()
    }

    private fun left(text: String): Float =
        composeRule.onNodeWithText(text).getUnclippedBoundsInRoot().left.value

    /** [next]로 저장에 실패한 뒤, 흔들리는 동안 [texts]가 처음 자리에서 가장 멀리 간 거리(dp) */
    private fun maxShift(next: TransactionEditUiState, vararg texts: String): List<Float> {
        val origins = texts.map(::left)
        val shifts = FloatArray(texts.size)
        composeRule.mainClock.autoAdvance = false
        state = next
        saveCount++
        // 시계를 멈춘 동안에는 바뀐 값을 직접 알려야 다음 프레임에 그린다
        Snapshot.sendApplyNotifications()
        repeat(60) {
            composeRule.mainClock.advanceTimeByFrame()
            texts.forEachIndexed { i, text ->
                shifts[i] = maxOf(shifts[i], kotlin.math.abs(left(text) - origins[i]))
            }
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        texts.forEachIndexed { i, text -> assertEquals(text, origins[i], left(text), 0.5f) }
        return shifts.toList()
    }

    @Test
    fun onlyFieldWithErrorShakes_andAgainOnNextSave() {
        setScreen()

        repeat(2) {
            val (amount, category) = maxShift(noAmount, "금액", "카테고리")
            assertTrue("금액 $amount", amount > 4f)
            assertEquals(0f, category, 0.5f)
        }
    }

    @Test
    fun missingCategory_shakesCategory() {
        setScreen()

        val next = valid.copy(selectedCategoryId = null, isCategoryError = true)
        val (amount, category) = maxShift(next, "금액", "카테고리")

        assertEquals(0f, amount, 0.5f)
        assertTrue("카테고리 $category", category > 4f)
    }

    @Test
    fun invalidMonths_shakesMonths() {
        val installment = InstallmentInput(isSelected = true)
        state = valid.copy(installment = installment)
        setScreen()

        val next = valid.copy(installment = installment.copy(isMonthsError = true))
        val (amount, months) = maxShift(next, "총 금액", "할부 개월 수")

        assertEquals(0f, amount, 0.5f)
        assertTrue("개월 수 $months", months > 4f)
    }

    @Test
    fun animationsOff_doesNotShake() {
        setScreen(motionScale = 0f)

        assertEquals(0f, maxShift(noAmount, "금액").single(), 0.5f)
    }

    @Test
    @Config(qualifiers = "ko-rKR-w360dp-h400dp")
    fun hiddenField_scrollsIntoView() {
        setScreen()
        composeRule.onNodeWithText("저장").performScrollTo()
        composeRule.onNodeWithText("금액").assertIsNotDisplayed()

        state = noAmount
        saveCount++
        composeRule.waitForIdle()

        composeRule.onNodeWithText("금액").assertIsDisplayed()
        composeRule.onNodeWithText("0보다 큰 금액을 입력해 주세요").assertIsDisplayed()
    }
}
