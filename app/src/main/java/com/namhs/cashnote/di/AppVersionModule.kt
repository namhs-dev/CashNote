package com.namhs.cashnote.di

import com.namhs.cashnote.BuildConfig
import com.namhs.cashnote.data.remote.api.AppVersionApi
import com.namhs.cashnote.domain.model.CurrentVersionCode
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient

/**
 * 버전 파일([AppVersionApi])과 지금 앱의 versionCode를 제공한다.
 *
 * 환율 API와 base URL이 달라 Retrofit을 따로 만들되, DI에는 Api만 노출해 기존 Retrofit과 겹치지 않게 한다.
 * OkHttpClient는 기존 것을 newBuilder()로 재사용해 연결 풀·로깅 설정을 공유하고 타임아웃만 짧게 둔다.
 */
@Module
@InstallIn(SingletonComponent::class)
object AppVersionModule {
    private const val PAGES_BASE_URL = "https://namhs-dev.github.io/CashNote/"

    /** 버전 파일 때문에 업데이트 판단이 오래 늦어지지 않게 짧게 둔다 */
    private const val TIMEOUT_MILLIS = 3_000L

    @Provides
    @Singleton
    fun provideAppVersionApi(okHttpClient: OkHttpClient, json: Json): AppVersionApi =
        createAppVersionApi(PAGES_BASE_URL, okHttpClient, json, TIMEOUT_MILLIS)

    /** 테스트에서 MockWebServer 주소와 더 짧은 타임아웃으로 같은 설정의 Api를 만들 때도 쓴다 */
    internal fun createAppVersionApi(
        baseUrl: String,
        okHttpClient: OkHttpClient,
        json: Json,
        timeoutMillis: Long
    ): AppVersionApi {
        val client = okHttpClient.newBuilder()
            .connectTimeout(timeoutMillis, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMillis, TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMillis, TimeUnit.MILLISECONDS)
            .build()
        return NetworkModule.createRetrofit(baseUrl, client, json).create(AppVersionApi::class.java)
    }

    @Provides
    @CurrentVersionCode
    fun provideCurrentVersionCode(): Int = BuildConfig.VERSION_CODE
}
