package com.namhs.cashnote.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.namhs.cashnote.domain.model.BudgetStatus
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 예산을 설정해도 요약 카드 높이가 그대로라 아래 내역이 밀리지 않는지 (#353) */
@RunWith(RobolectricTestRunner::class)
// 글자 높이를 실제 글꼴로 재야 카드 높이를 비교할 수 있다
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h740dp")
class HomeBudgetHeightTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var budget by mutableStateOf<BudgetStatus?>(null)
    private var fontScale by mutableFloatStateOf(1f)

    @Before
    fun setContent() {
        composeRule.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                CashNoteTheme {
                    // 폭 360dp 화면에서 카드 안쪽의 폭
                    Box(
                        Modifier
                            .width(296.dp)
                            .testTag(TAG)
                    ) {
                        BudgetSection(budget = budget, onClick = {})
                    }
                }
            }
        }
    }

    private fun heightWith(status: BudgetStatus?): Dp {
        budget = status
        composeRule.waitForIdle()
        return composeRule.onNodeWithTag(TAG).getUnclippedBoundsInRoot().height
    }

    @Test
    fun settingBudget_keepsHeight() {
        for (scale in listOf(0.8f, 1f, 1.3f)) {
            fontScale = scale
            val before = heightWith(null)

            val after = heightWith(BudgetStatus(budget = 500_000, spent = 100_000))

            assertEquals("글꼴 $scale", before.value, after.value, 0.5f)
        }
    }

    @Test
    fun warningMessage_stillGrowsCard() {
        val normal = heightWith(BudgetStatus(budget = 500_000, spent = 100_000))

        val warning = heightWith(BudgetStatus(budget = 500_000, spent = 450_000))

        assertTrue("$normal → $warning", warning > normal)
    }

    private companion object {
        const val TAG = "budget"
    }
}
