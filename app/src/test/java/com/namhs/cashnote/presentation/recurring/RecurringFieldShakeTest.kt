package com.namhs.cashnote.presentation.recurring

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.FieldShakeState
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 반복 거래를 저장하지 못했을 때 오류가 난 칸만 흔들리는지 (#363) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h2000dp")
class RecurringFieldShakeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val valid = RecurringEditUiState(
        amountInput = "17000",
        categories = listOf(Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)),
        selectedCategoryId = 1,
        name = "구독",
        dayOfMonth = 15,
        startDate = LocalDate.of(2026, 12, 31)
    )
    private val labels = listOf("금액", "카테고리", "이름")

    private var state by mutableStateOf(valid)
    private var saveCount by mutableIntStateOf(0)

    private fun lefts(): List<Float> = labels.map {
        composeRule.onNodeWithText(it).getUnclippedBoundsInRoot().left.value
    }

    /** [next]로 저장에 실패했을 때 흔들린 칸의 이름 */
    private fun shakenFields(next: RecurringEditUiState): List<String> {
        composeRule.setContent {
            val shakeState = remember { FieldShakeState() }
            LaunchedEffect(saveCount) { if (saveCount > 0) shakeState.shake() }
            CashNoteTheme {
                RecurringEditScreen(state = state, onIntent = {}, shakeState = shakeState)
            }
        }
        composeRule.waitForIdle()
        val origins = lefts()
        val shaken = mutableSetOf<String>()
        composeRule.mainClock.autoAdvance = false
        state = next
        saveCount++
        // 시계를 멈춘 동안에는 바뀐 값을 직접 알려야 다음 프레임에 그린다
        Snapshot.sendApplyNotifications()
        repeat(60) {
            composeRule.mainClock.advanceTimeByFrame()
            lefts().forEachIndexed { i, left ->
                if (abs(left - origins[i]) > 4f) shaken += labels[i]
            }
        }
        lefts().forEachIndexed { i, left -> assertEquals(labels[i], origins[i], left, 0.5f) }
        return labels.filter { it in shaken }
    }

    @Test
    fun allMissing_shakesAll() {
        val next = valid.copy(isAmountError = true, isCategoryError = true, isNameError = true)
        assertEquals(labels, shakenFields(next))
    }

    @Test
    fun onlyNameMissing_shakesName() {
        assertEquals(listOf("이름"), shakenFields(valid.copy(name = "", isNameError = true)))
    }
}
