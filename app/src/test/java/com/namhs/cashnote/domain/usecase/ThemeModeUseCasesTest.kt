package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.testing.FakeSettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeUseCasesTest {
    private val repository = FakeSettingsRepository()
    private val getThemeMode = GetThemeModeUseCase(repository)
    private val setThemeMode = SetThemeModeUseCase(repository)

    @Test
    fun get_initiallySystem() = runTest {
        assertEquals(ThemeMode.SYSTEM, getThemeMode().first())
    }

    @Test
    fun set_updatesObservedMode() = runTest {
        setThemeMode(ThemeMode.DARK)

        assertEquals(ThemeMode.DARK, getThemeMode().first())
    }
}
