package com.namhs.cashnote.domain.model

/**
 * 앱 화면 테마.
 *
 * 저장할 때는 enum 이름(name)을 쓴다. 순서를 바꾸거나 값을 추가해도 저장된 값이 깨지지 않는다.
 */
enum class ThemeMode {
    /** 기기의 다크 모드 설정을 따른다. 기본값 */
    SYSTEM,
    LIGHT,
    DARK
}
