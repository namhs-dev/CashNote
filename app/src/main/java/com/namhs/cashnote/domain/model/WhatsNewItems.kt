package com.namhs.cashnote.domain.model

import javax.inject.Qualifier

/**
 * 이번 버전의 바뀐 점 안내 문구(줄 목록, List<String>) 주입용 Qualifier.
 *
 * 값은 di에서 strings.xml의 whats_new 배열로 넣는다. 버그 수정만 있는 버전은 배열을 비워 빈 목록이 된다.
 * domain이 Android 리소스를 모르게 하려고 둔다.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class WhatsNewItems
