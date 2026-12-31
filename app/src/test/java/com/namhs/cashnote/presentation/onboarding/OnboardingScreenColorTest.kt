package com.namhs.cashnote.presentation.onboarding

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.presentation.theme.DarkColorScheme
import com.namhs.cashnote.presentation.theme.LightColorScheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 첫 실행 때처럼 Scaffold 밖에 그려도 제목이 배경에서 읽히는 색인지 (#352) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingScreenColorTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun titleColor(darkTheme: Boolean): Color {
        composeRule.setContent {
            CashNoteTheme(darkTheme = darkTheme) {
                OnboardingScreen(state = OnboardingUiState(), onIntent = {})
            }
        }
        val results = mutableListOf<TextLayoutResult>()
        composeRule.onAllNodes(isHeading())
            .onFirst()
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        return results.single().layoutInput.style.color
    }

    @Test
    fun darkTheme_titleUsesOnBackground() {
        assertEquals(DarkColorScheme.onBackground, titleColor(darkTheme = true))
    }

    @Test
    fun lightTheme_titleUsesOnBackground() {
        assertEquals(LightColorScheme.onBackground, titleColor(darkTheme = false))
    }
}
