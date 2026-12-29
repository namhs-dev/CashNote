package com.namhs.cashnote.presentation.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 글자를 하나씩 그려도 숫자와 한글의 기준선이 맞는지 (#328). 실제 글꼴로 재야 해서 NATIVE로 돌린다 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "xxhdpi")
class RollingAmountTextTest {
    @get:Rule
    val composeRule = createComposeRule()

    /** 화면 위에서부터 잰 [char]의 기준선 */
    private fun baselineOf(char: String): Float {
        val node = composeRule.onNodeWithText(char, useUnmergedTree = true).fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        return node.positionInRoot.y + results.single().firstBaseline
    }

    @Test
    fun digitAndHangul_shareBaseline() {
        composeRule.setContent {
            CashNoteTheme {
                RollingAmountText(
                    text = "7원",
                    amount = 7,
                    style = MaterialTheme.typography.headlineMedium
                )
            }
        }

        assertEquals(baselineOf("7"), baselineOf("원"), 1f)
    }
}
