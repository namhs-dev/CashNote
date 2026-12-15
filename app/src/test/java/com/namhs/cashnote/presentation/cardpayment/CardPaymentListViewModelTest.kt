package com.namhs.cashnote.presentation.cardpayment

import app.cash.turbine.test
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.usecase.GetPendingCardPaymentsUseCase
import com.namhs.cashnote.domain.usecase.RestoreCardPaymentUseCase
import com.namhs.cashnote.domain.usecase.SkipCardPaymentUseCase
import com.namhs.cashnote.testing.FakeCardPaymentRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.time.Instant
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 카드 결제 기록 대기 목록의 표시·이동·건너뛰기와 실행 취소 (#130) */
class CardPaymentListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val samsung = payment(1, CardCompany.SAMSUNG, 12_000, "2026-12-15T03:34:00Z")
    private val hyundai = payment(2, CardCompany.HYUNDAI, 45_000, "2026-12-15T10:05:00Z")

    // 카드사를 모르는 대기(앞으로 항목을 뺀 경우)는 채울 수 없으므로 목록에서 뺀다
    private val unknown = payment(3, null, 8_000, "2026-12-15T11:00:00Z")

    private val repository = FakeCardPaymentRepository().apply {
        pending.value = listOf(samsung, hyundai, unknown)
    }

    private fun payment(id: Long, company: CardCompany?, amount: Long, postedAt: String) =
        PendingCardPayment(
            id = id,
            company = company,
            amount = amount,
            postedAt = Instant.parse(postedAt),
            source = CardNotificationSource.SMS
        )

    private fun viewModel() = CardPaymentListViewModel(
        GetPendingCardPaymentsUseCase(repository),
        SkipCardPaymentUseCase(repository),
        RestoreCardPaymentUseCase(repository)
    )

    @Test
    fun init_showsKnownPaymentsInOrder() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(listOf(samsung, hyundai), state.items)
    }

    @Test
    fun itemClicked_navigatesToRecord() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(CardPaymentListIntent.ItemClicked(hyundai.id))

            assertEquals(CardPaymentListSideEffect.NavigateToRecord(hyundai.id), awaitItem())
        }
    }

    @Test
    fun skip_removesAndOffersUndo() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(CardPaymentListIntent.SkipClicked(samsung.id))

            assertEquals(CardPaymentListSideEffect.ShowSkipUndo(samsung), awaitItem())
        }
        assertEquals(listOf(hyundai), viewModel.uiState.value.items)
    }

    @Test
    fun undoSkip_restoresSameIdInOrder() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(CardPaymentListIntent.SkipClicked(samsung.id))

        viewModel.onIntent(CardPaymentListIntent.UndoSkipClicked)

        assertEquals(listOf(samsung, hyundai), viewModel.uiState.value.items)
        // 두 번 눌러도 한 번만 되돌린다
        viewModel.onIntent(CardPaymentListIntent.UndoSkipClicked)
        assertEquals(3, repository.pending.value.size)
    }

    @Test
    fun skipFailure_keepsItemAndShowsMessage() = runTest {
        repository.failSkip = true
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(CardPaymentListIntent.SkipClicked(samsung.id))

            assertEquals(
                CardPaymentListSideEffect.ShowMessage(R.string.pending_skip_failed),
                awaitItem()
            )
        }
        assertTrue(samsung in viewModel.uiState.value.items)
    }

    @Test
    fun back_navigatesBack() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(CardPaymentListIntent.BackClicked)

            assertEquals(CardPaymentListSideEffect.NavigateBack, awaitItem())
        }
    }
}
