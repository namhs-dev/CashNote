package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.repository.SettingsRepository
import javax.inject.Inject

/** 화면 테마를 바꾼다 */
class SetThemeModeUseCase @Inject constructor(private val repository: SettingsRepository) {
    suspend operator fun invoke(mode: ThemeMode) = repository.setThemeMode(mode)
}
