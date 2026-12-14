package com.namhs.cashnote.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * 사용자 설정용 DataStore를 제공한다.
 *
 * 같은 파일에 DataStore를 둘 이상 만들면 예외가 나므로 싱글턴으로 하나만 둔다.
 */
@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile(SETTINGS_FILE_NAME) }
        )

    /**
     * 앱 잠금 설정과 PIN 해시용 DataStore (#150).
     *
     * 설정 파일과 나눠 두어 자동 백업·기기 이전에서 빠지게 한다(백업 규칙은 적어 둔 파일만 백업한다).
     */
    @Provides
    @Singleton
    @AppLockDataStore
    fun provideAppLockDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            produceFile = { context.preferencesDataStoreFile(APP_LOCK_FILE_NAME) }
        )

    private const val SETTINGS_FILE_NAME = "settings"
    private const val APP_LOCK_FILE_NAME = "app_lock"
}

/** 앱 잠금용 DataStore를 설정 DataStore와 구분한다 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppLockDataStore
