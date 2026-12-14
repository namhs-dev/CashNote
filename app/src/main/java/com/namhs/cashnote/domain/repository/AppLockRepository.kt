package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.model.PinFailures
import kotlinx.coroutines.flow.Flow

/**
 * 앱 잠금 설정과 PIN (#150).
 *
 * 설정 백업(자동 백업·기기 이전·백업 파일)에 넣지 않는다. 새 기기에서 예전 PIN으로 잠기지 않게 한다.
 * PIN은 원문을 저장하지 않고 해시로만 저장한다.
 */
interface AppLockRepository {
    /** 잠금 설정을 구독한다. 저장한 적이 없으면 꺼짐 */
    fun observeSettings(): Flow<AppLockSettings>

    /** PIN을 저장하고 잠금을 켠다. 이미 켜져 있으면 PIN만 바꾼다. 틀린 기록은 지운다 */
    suspend fun setPin(pin: String)

    /** 저장된 PIN과 같은지. 잠금이 꺼져 있으면 false */
    suspend fun matchesPin(pin: String): Boolean

    /** 잠금이 꺼져 있으면 아무것도 하지 않는다 */
    suspend fun setBiometricEnabled(enabled: Boolean)

    suspend fun getPinFailures(): PinFailures

    suspend fun setPinFailures(failures: PinFailures)

    /** 잠금을 끈다. PIN 해시, 생체인식 사용, 틀린 기록을 모두 지운다 */
    suspend fun clear()
}
