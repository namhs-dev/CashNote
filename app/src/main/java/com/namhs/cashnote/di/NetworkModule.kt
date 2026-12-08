package com.namhs.cashnote.di

import com.namhs.cashnote.BuildConfig
import com.namhs.cashnote.data.remote.api.ExchangeRatesApi
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * GitHub Pages에서 받는 파일(환율 JSON, 버전 파일)에 쓰는 Json, OkHttpClient, Retrofit, [ExchangeRatesApi]를 제공한다.
 *
 * 로깅 인터셉터는 debug 빌드에서만 붙여 release에 요청·응답이 남지 않게 한다.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
    /** 환율 JSON과 버전 파일(#118)이 함께 올라가는 GitHub Pages 주소 */
    internal const val PAGES_BASE_URL = "https://namhs-dev.github.io/CashNote/"

    /** 환율은 백그라운드 Worker가 받으므로 버전 파일(3초)보다 넉넉히 둔다 */
    private const val TIMEOUT_SECONDS = 15L

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        // API에 필드가 추가돼도 파싱이 깨지지 않게 모르는 키는 무시한다
        ignoreUnknownKeys = true
    }

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BODY
                    }
                )
            }
        }
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient, json: Json): Retrofit =
        createRetrofit(PAGES_BASE_URL, okHttpClient, json)

    /** Retrofit 구성. 테스트에서 MockWebServer 주소로 같은 설정의 Retrofit을 만들 때도 쓴다 */
    internal fun createRetrofit(baseUrl: String, okHttpClient: OkHttpClient, json: Json): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttpClient)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()

    @Provides
    @Singleton
    fun provideExchangeRatesApi(retrofit: Retrofit): ExchangeRatesApi =
        retrofit.create(ExchangeRatesApi::class.java)
}
