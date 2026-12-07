package com.namhs.cashnote.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.usecase.GetThemeModeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * MainActivity가 앱 전체에 적용할 값을 들고 있는다.
 *
 * 화면이 아니고 사용자 의도(Intent)도 받지 않아서 MviViewModel을 상속하지 않는다.
 */
@HiltViewModel
class MainViewModel @Inject constructor(getThemeMode: GetThemeModeUseCase) : ViewModel() {
    /**
     * 저장된 화면 테마. 처음 읽기 전에는 null이다.
     * MainActivity는 null인 동안 첫 화면을 그리지 않아 시스템 테마 화면이 잠깐 보이지 않게 한다
     */
    val themeMode: StateFlow<ThemeMode?> = getThemeMode()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
}
