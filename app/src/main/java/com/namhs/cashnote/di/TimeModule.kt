package com.namhs.cashnote.di

import android.os.SystemClock
import com.namhs.cashnote.presentation.applock.ElapsedRealtime
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import java.time.ZoneId

/**
 * 현재 시각을 주는 [Clock]과, 시계를 바꿔도 영향이 없는 [ElapsedRealtime]을 제공한다.
 *
 * 환율 기준일(평일 오전 11시 고시)은 한국 날짜로 정해지므로 기기 시간대와 상관없이 Asia/Seoul을 쓴다.
 * 테스트에서는 고정 시계를 넣는다.
 */
@Module
@InstallIn(SingletonComponent::class)
object TimeModule {
    @Provides
    fun provideClock(): Clock = Clock.system(ZoneId.of("Asia/Seoul"))

    /** 앱 잠금이 백그라운드에 있던 시간을 잴 때 쓴다 (#150) */
    @Provides
    fun provideElapsedRealtime(): ElapsedRealtime = ElapsedRealtime(SystemClock::elapsedRealtime)
}
