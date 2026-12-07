package com.namhs.cashnote.presentation

import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.usecase.GetThemeModeUseCase
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository = FakeSettingsRepository()

    private fun viewModel() = MainViewModel(GetThemeModeUseCase(settingsRepository))

    @Test
    fun themeMode_loadsSavedValue() {
        settingsRepository.themeMode.value = ThemeMode.DARK

        assertEquals(ThemeMode.DARK, viewModel().themeMode.value)
    }

    @Test
    fun themeMode_followsChanges() {
        val viewModel = viewModel()

        settingsRepository.themeMode.value = ThemeMode.LIGHT

        assertEquals(ThemeMode.LIGHT, viewModel.themeMode.value)
    }
}
