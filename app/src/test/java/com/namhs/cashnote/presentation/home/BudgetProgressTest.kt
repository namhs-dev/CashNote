package com.namhs.cashnote.presentation.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 예산 막대가 처음엔 바로 그 값으로, 다른 화면에서 돌아오면 저장값부터 차오르는지 (#226) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BudgetProgressTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var spent by mutableStateOf(63_000L)

    // 홈이 보이는지. 내비게이션처럼 SaveableStateHolder로 감싸, 떠나면 컴포지션에서 빠지고 저장값만 남는다
    private var isHomeShown by mutableStateOf(true)

    private fun setSection() {
        composeRule.setContent {
            val holder = rememberSaveableStateHolder()
            CashNoteTheme {
                if (isHomeShown) {
                    holder.SaveableStateProvider("home") {
                        BudgetSection(
                            budget = BudgetStatus(budget = 100_000, spent = spent),
                            onClick = {}
                        )
                    }
                }
            }
        }
    }

    private val progressBar =
        SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    private fun hasProgressBar() = composeRule
        .onAllNodes(progressBar, useUnmergedTree = true)
        .fetchSemanticsNodes()
        .isNotEmpty()

    private fun progress(): Float = composeRule
        .onNode(progressBar, useUnmergedTree = true)
        .fetchSemanticsNode()
        .config[SemanticsProperties.ProgressBarRangeInfo]
        .current

    @Test
    fun firstShown_startsAtValueWithoutFilling() {
        composeRule.mainClock.autoAdvance = false
        setSection()
        composeRule.mainClock.advanceTimeByFrame()

        assertEquals(0.63f, progress(), 0.001f)
    }

    @Test
    fun returningAfterExpenseAdded_fillsFromSavedValue() {
        setSection()
        composeRule.waitForIdle()

        // 거래 입력 화면으로 갔다가, 그 사이 지출이 늘고 돌아온다
        composeRule.runOnIdle { isHomeShown = false }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread {
            spent = 88_000L
            isHomeShown = true
        }
        // 다시 컴포지션해 막대가 나타날 때까지 몇 프레임 걸린다. 이때는 저장값 63%에서 막 출발한 참이다
        repeat(5) { if (!hasProgressBar()) composeRule.mainClock.advanceTimeByFrame() }
        assertEquals(0.63f, progress(), 0.01f)

        composeRule.mainClock.advanceTimeBy(300)
        val middle = progress()
        assertTrue("300ms에는 63%와 88% 사이여야 한다: $middle", middle > 0.64f && middle < 0.87f)

        composeRule.mainClock.advanceTimeBy(400)
        assertEquals(0.88f, progress(), 0.001f)
    }

    @Test
    fun overBudget_stopsAtFull() {
        setSection()
        composeRule.waitForIdle()

        composeRule.runOnIdle { spent = 130_000L }
        composeRule.waitForIdle()

        assertEquals(1f, progress(), 0.001f)
    }
}
