package com.namhs.cashnote.presentation.transaction

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 할부 칸이 펼쳐지고 접히며, 다 접히면 빈 간격을 남기지 않는지 (#361) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h2000dp")
class InstallmentExpandTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val lumpSum = TransactionEditUiState(
        amountInput = "1000000",
        date = LocalDate.of(2026, 12, 25),
        paymentMethod = PaymentMethod.CARD,
        installment = InstallmentInput(isSelected = false, monthsInput = "3")
    )
    private val installment = lumpSum.copy(
        installment = lumpSum.installment.copy(isSelected = true)
    )

    private var state by mutableStateOf(lumpSum)

    private fun setScreen(initial: TransactionEditUiState) {
        state = initial
        composeRule.setContent {
            CashNoteTheme { TransactionEditScreen(state = state, onIntent = {}) }
        }
    }

    // 할부 칸 아래에서 밀리는 카테고리 이름표의 위치
    private fun categoryTop(): Dp =
        composeRule.onNodeWithText("카테고리").getUnclippedBoundsInRoot().top

    /** [next]로 바꾸고 (바꾸기 전, 움직이는 도중, 끝난 뒤)의 카테고리 위치를 잰다 */
    private fun moveTo(next: TransactionEditUiState): Triple<Dp, Dp, Dp> {
        composeRule.waitForIdle()
        val before = categoryTop()
        composeRule.mainClock.autoAdvance = false
        state = next
        // 시계를 멈춘 동안에는 바뀐 값을 직접 알려야 다음 프레임에 그린다
        Snapshot.sendApplyNotifications()
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.mainClock.advanceTimeBy(125)
        val middle = categoryTop()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        return Triple(before, middle, categoryTop())
    }

    @Test
    fun selectingInstallment_expandsGradually() {
        setScreen(lumpSum)

        val (before, middle, after) = moveTo(installment)

        assertTrue("$before → $middle → $after", before < middle && middle < after)
    }

    @Test
    fun selectingLumpSum_collapsesWithoutGap() {
        setScreen(lumpSum)
        composeRule.waitForIdle()
        val original = categoryTop()
        state = installment

        val (before, middle, after) = moveTo(lumpSum)

        assertTrue("$before → $middle → $after", before > middle && middle > after)
        assertEquals(original.value, after.value, 0.5f)
        composeRule.onNodeWithText("할부 개월 수").assertDoesNotExist()
    }

    @Test
    fun changingInterestType_doesNotLeaveGap() {
        setScreen(installment)
        composeRule.waitForIdle()
        val interestFree = categoryTop()
        val withInterest = installment.copy(
            installment = installment.installment.copy(hasInterest = true)
        )

        val (before, middle, after) = moveTo(withInterest)
        assertTrue("$before → $middle → $after", before < middle && middle < after)

        assertEquals(interestFree.value, moveTo(installment).third.value, 0.5f)
    }

    @Test
    fun typingMonths_showsResultImmediately() {
        val noMonths = installment.copy(
            installment = installment.installment.copy(monthsInput = "")
        )
        setScreen(noMonths)

        val (before, middle, after) = moveTo(installment)

        assertTrue("$before → $middle → $after", before < middle)
        // 입력칸 이름표가 위로 올라가며 생기는 1dp 남짓의 차이는 넘어간다
        assertEquals(after.value, middle.value, 2f)
    }

    @Test
    fun changingPaymentMethod_collapsesWithoutGap() {
        setScreen(lumpSum)

        val (before, middle, after) = moveTo(lumpSum.copy(paymentMethod = PaymentMethod.CASH))

        assertTrue("$before → $middle → $after", before > middle && middle > after)
        // 금액 칸과 카테고리 사이에는 다른 칸과 같은 간격만 남는다
        val amountBottom = composeRule.onNodeWithText("금액").getUnclippedBoundsInRoot().bottom
        assertEquals(16.dp.value, (after - amountBottom).value, 0.5f)
    }

    @Test
    fun openingSavedInstallment_isExpandedFromFirstFrame() {
        composeRule.mainClock.autoAdvance = false
        setScreen(installment)
        composeRule.mainClock.advanceTimeByFrame()
        val first = categoryTop()

        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        assertEquals(categoryTop().value, first.value, 0.5f)
        composeRule.onNodeWithText("할부 개월 수").assertExists()
    }
}
