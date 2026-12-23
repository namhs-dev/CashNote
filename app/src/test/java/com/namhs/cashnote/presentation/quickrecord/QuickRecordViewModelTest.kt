package com.namhs.cashnote.presentation.quickrecord

import app.cash.turbine.test
import com.namhs.cashnote.presentation.tile.TileAddResult
import com.namhs.cashnote.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** 빠른 기록 방법 안내 화면의 이동과 위젯·타일 바로 추가 (#247) */
class QuickRecordViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val viewModel = QuickRecordViewModel()

    @Test
    fun backClicked_navigatesBack() = runTest {
        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.BackClicked)

            assertEquals(QuickRecordSideEffect.NavigateBack, awaitItem())
        }
    }

    @Test
    fun cardNotificationClicked_navigatesToCardNotificationSettings() = runTest {
        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.CardNotificationClicked)

            assertEquals(QuickRecordSideEffect.NavigateToCardNotification, awaitItem())
        }
    }

    @Test
    fun initialState_supportUnknown() {
        // 확인 전에는 버튼도 안내도 그리지 않도록 "모름"으로 둔다
        assertNull(viewModel.uiState.value.isWidgetPinSupported)
        assertNull(viewModel.uiState.value.isTileRequestSupported)
    }

    @Test
    fun capabilitiesChecked_updatesState() {
        viewModel.onIntent(
            QuickRecordIntent.CapabilitiesChecked(
                isWidgetPinSupported = true,
                isTileRequestSupported = false
            )
        )

        assertEquals(
            QuickRecordUiState(isWidgetPinSupported = true, isTileRequestSupported = false),
            viewModel.uiState.value
        )
    }

    @Test
    fun addWidgetClicked_requestsPin() = runTest {
        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.AddWidgetClicked)

            assertEquals(QuickRecordSideEffect.RequestPinWidget, awaitItem())
        }
    }

    @Test
    fun widgetRequestRejected_showsFailure() = runTest {
        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.WidgetRequested(accepted = false))

            assertEquals(QuickRecordSideEffect.ShowWidgetFailed, awaitItem())
        }
    }

    @Test
    fun widgetRequestAccepted_showsNothing() = runTest {
        viewModel.sideEffect.test {
            // 홈 앱의 확인 창이 추가·취소를 처리하므로 앱은 알리지 않는다
            viewModel.onIntent(QuickRecordIntent.WidgetRequested(accepted = true))

            expectNoEvents()
        }
    }

    @Test
    fun addTileClicked_requestsTile() = runTest {
        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.AddTileClicked)

            assertEquals(QuickRecordSideEffect.RequestAddTile, awaitItem())
        }
    }

    @Test
    fun tileAlreadyAdded_showsAlreadyAdded() = runTest {
        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.TileRequestFinished(TileAddResult.ALREADY_ADDED))

            assertEquals(QuickRecordSideEffect.ShowTileAlreadyAdded, awaitItem())
        }
    }

    @Test
    fun tileRequestFailed_showsFailure() = runTest {
        viewModel.sideEffect.test {
            viewModel.onIntent(QuickRecordIntent.TileRequestFinished(TileAddResult.FAILED))

            assertEquals(QuickRecordSideEffect.ShowTileFailed, awaitItem())
        }
    }

    @Test
    fun tileAddedOrDeclined_showsNothing() = runTest {
        viewModel.sideEffect.test {
            // 추가됨은 시스템 창이 보여 주었고, 추가 안 함은 사용자가 직접 골랐다
            viewModel.onIntent(QuickRecordIntent.TileRequestFinished(TileAddResult.ADDED))
            viewModel.onIntent(QuickRecordIntent.TileRequestFinished(TileAddResult.NOT_ADDED))

            expectNoEvents()
        }
    }
}
