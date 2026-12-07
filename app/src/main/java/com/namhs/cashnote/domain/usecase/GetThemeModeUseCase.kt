package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** 화면 테마를 구독한다. 저장한 적이 없으면 [ThemeMode.SYSTEM] */
class GetThemeModeUseCase @Inject constructor(private val repository: SettingsRepository) {
    operator fun invoke(): Flow<ThemeMode> = repository.observeThemeMode()
}
