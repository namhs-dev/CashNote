package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.PinFailures
import com.namhs.cashnote.domain.repository.AppLockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/** 메모리에 잠금 설정을 두는 가짜 Repository. 테스트라 PIN을 원문으로 들고 있다 */
class FakeAppLockRepository : AppLockRepository {
    val settings = MutableStateFlow(AppLockSettings())

    /** 저장된 PIN. 잠금이 꺼져 있으면 null */
    var pin: String? = null
        private set

    var failures = PinFailures()

    /** [setPinFailures]가 불린 횟수. 바뀐 것이 없을 때 쓰지 않는지 확인한다 */
    var failureWrites = 0
        private set

    /** 값이 있으면 설정을 읽을 때 이 오류를 던진다 (#206) */
    var readError: Exception? = null

    override fun observeSettings(): Flow<AppLockSettings> {
        val error = readError ?: return settings
        return flow { throw error }
    }

    override suspend fun setPin(pin: String) {
        this.pin = pin
        settings.value = settings.value.copy(enabled = true)
        failures = PinFailures()
    }

    override suspend fun matchesPin(pin: String): Boolean = this.pin != null && this.pin == pin

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        if (!settings.value.enabled) return
        settings.value = settings.value.copy(biometricEnabled = enabled)
    }

    override suspend fun getPinFailures(): PinFailures = failures

    override suspend fun setPinFailures(failures: PinFailures) {
        this.failures = failures
        failureWrites++
    }

    override suspend fun clear() {
        pin = null
        settings.value = AppLockSettings()
        failures = PinFailures()
    }
}
