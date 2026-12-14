package com.namhs.cashnote.domain.usecase

import app.cash.turbine.test
import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.testing.FakeAppLockRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** 앱 잠금에 따라 알림·위젯의 금액을 숨길지 구독한다 (#206, #113) */
class ObserveShouldHideAmountUseCaseTest {
    private val repository = FakeAppLockRepository()
    private val observeShouldHideAmount = ObserveShouldHideAmountUseCase(repository)

    @Test
    fun followsAppLockOnAndOff() = runTest {
        observeShouldHideAmount().test {
            assertEquals(false, awaitItem())

            repository.settings.value = AppLockSettings(enabled = true)
            assertEquals(true, awaitItem())

            // 지문 사용만 바뀌면 다시 알리지 않는다
            repository.settings.value = AppLockSettings(enabled = true, biometricEnabled = true)
            repository.settings.value = AppLockSettings(enabled = false)
            assertEquals(false, awaitItem())
        }
    }

    @Test
    fun readFails_hides() = runTest {
        repository.readError = IllegalStateException("읽기 실패")

        observeShouldHideAmount().test {
            assertEquals(true, awaitItem())
            awaitComplete()
        }
    }
}
