package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.domain.repository.AppLockRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** 앱 잠금 설정을 구독한다 (#150). 잠금 화면 표시 여부와 위젯(#113)의 금액 가리기에도 쓴다 */
class ObserveAppLockSettingsUseCase @Inject constructor(private val repository: AppLockRepository) {
    operator fun invoke(): Flow<AppLockSettings> = repository.observeSettings()
}
