package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.testing.FakeAppLockRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 앱 잠금 중 알림 금액 숨기기 (#206) */
class ShouldHideAmountUseCaseTest {
    private val repository = FakeAppLockRepository()
    private val shouldHideAmount =
        ShouldHideAmountUseCase(ObserveShouldHideAmountUseCase(repository))

    @Test
    fun appLockOff_showsAmount() = runTest {
        assertFalse(shouldHideAmount())
    }

    @Test
    fun appLockOn_hidesAmount() = runTest {
        repository.settings.value = AppLockSettings(enabled = true)

        assertTrue(shouldHideAmount())
    }

    @Test
    fun readFails_hidesAmount() = runTest {
        repository.readError = IllegalStateException("읽기 실패")

        assertTrue(shouldHideAmount())
    }
}
