package com.namhs.cashnote.domain.model

import javax.inject.Qualifier

/**
 * 지금 설치된 앱의 versionCode(Int) 주입용 Qualifier.
 *
 * 값은 di에서 BuildConfig.VERSION_CODE로 넣는다. domain이 BuildConfig(Android)를 모르게 하려고 둔다.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class CurrentVersionCode
