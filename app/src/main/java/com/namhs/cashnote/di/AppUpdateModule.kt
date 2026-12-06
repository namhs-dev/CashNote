package com.namhs.cashnote.di

import android.content.Context
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.namhs.cashnote.presentation.update.StalenessUpdatePromptPolicy
import com.namhs.cashnote.presentation.update.UpdatePromptPolicy
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Play 인앱 업데이트에 쓰는 [AppUpdateManager]와 안내 조건([UpdatePromptPolicy])을 제공한다.
 *
 * 정책은 #118에서 버전 파일 기준 구현으로 바꿀 때 이 바인딩만 바꾼다.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppUpdateModule {
    @Binds
    abstract fun bindUpdatePromptPolicy(impl: StalenessUpdatePromptPolicy): UpdatePromptPolicy

    companion object {
        @Provides
        @Singleton
        fun provideAppUpdateManager(@ApplicationContext context: Context): AppUpdateManager =
            AppUpdateManagerFactory.create(context)
    }
}
