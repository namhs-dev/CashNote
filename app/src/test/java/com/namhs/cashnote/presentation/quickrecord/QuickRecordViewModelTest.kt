package com.namhs.cashnote.presentation.quickrecord

import app.cash.turbine.test
import com.namhs.cashnote.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** 빠른 기록 방법 안내 화면의 이동 (#247) */
class QuickRecordViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun backClicked_navigatesBack() = runTest {
        val viewModel = QuickRecordViewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.BackClicked)

            assertEquals(QuickRecordSideEffect.NavigateBack, awaitItem())
        }
    }

    @Test
    fun cardNotificationClicked_navigatesToCardNotificationSettings() = runTest {
        val viewModel = QuickRecordViewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.CardNotificationClicked)

            assertEquals(QuickRecordSideEffect.NavigateToCardNotification, awaitItem())
        }
    }
}
