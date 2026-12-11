package com.namhs.cashnote.di

import android.content.Context
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.WhatsNewItems
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent

/** 이번 버전의 바뀐 점 안내 문구를 domain에 넘긴다. 빈 줄은 없는 것으로 본다 */
@Module
@InstallIn(SingletonComponent::class)
object WhatsNewModule {
    @Provides
    @WhatsNewItems
    fun provideWhatsNewItems(@ApplicationContext context: Context): List<String> =
        context.resources.getStringArray(R.array.whats_new).filter { it.isNotBlank() }
}
