package com.namhs.cashnote.data.repository

import com.namhs.cashnote.di.AppVersionModule
import com.namhs.cashnote.di.NetworkModule
import com.namhs.cashnote.domain.model.AppVersionInfo
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 버전 파일 조회를 실제 HTTP(MockWebServer)로 검증한다. 받지 못하는 경우는 모두 null이어야 한다 */
class AppVersionRepositoryHttpTest {
    private lateinit var server: MockWebServer
    private lateinit var repository: AppVersionRepositoryImpl

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        val api = AppVersionModule.createAppVersionApi(
            baseUrl = server.url("/CashNote/").toString(),
            okHttpClient = NetworkModule.provideOkHttpClient(),
            json = NetworkModule.provideJson(),
            timeoutMillis = TEST_TIMEOUT_MILLIS
        )
        repository = AppVersionRepositoryImpl(api)
    }

    @After
    fun tearDown() {
        server.close()
    }

    private fun enqueue(body: String, code: Int = 200) {
        server.enqueue(MockResponse.Builder().code(code).body(body).build())
    }

    @Test
    fun validFile_returnsVersionInfo() = runBlocking {
        enqueue("""{ "minVersionCode": 2, "latestVersionCode": 3 }""")

        val info = repository.getAppVersionInfo()

        assertEquals(AppVersionInfo(minVersionCode = 2, latestVersionCode = 3), info)
        assertEquals("/CashNote/app-version.json", server.takeRequest().url.encodedPath)
    }

    @Test
    fun unknownField_isIgnored() = runBlocking {
        enqueue("""{ "minVersionCode": 2, "latestVersionCode": 2, "message": "새 기능" }""")

        assertEquals(AppVersionInfo(2, 2), repository.getAppVersionInfo())
    }

    @Test
    fun notFound_returnsNull() = runBlocking {
        enqueue("<html>404</html>", code = 404)

        assertNull(repository.getAppVersionInfo())
    }

    @Test
    fun malformedJson_returnsNull() = runBlocking {
        enqueue("""{ "minVersionCode": 2, """)

        assertNull(repository.getAppVersionInfo())
    }

    @Test
    fun missingField_returnsNull() = runBlocking {
        enqueue("""{ "minVersionCode": 2 }""")

        assertNull(repository.getAppVersionInfo())
    }

    @Test
    fun timeout_returnsNull() = runBlocking {
        server.enqueue(
            MockResponse.Builder()
                .body("""{ "minVersionCode": 2, "latestVersionCode": 2 }""")
                .headersDelay(TEST_TIMEOUT_MILLIS * 3, TimeUnit.MILLISECONDS)
                .build()
        )

        val startedAt = System.nanoTime()
        val info = repository.getAppVersionInfo()
        val elapsedMillis = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)

        assertNull(info)
        // 응답을 끝까지 기다리지 않고 타임아웃에서 끊는다
        assertTrue("elapsed=$elapsedMillis", elapsedMillis < TEST_TIMEOUT_MILLIS * 3)
    }

    @Test
    fun serverDown_returnsNull() = runBlocking {
        // 오프라인처럼 연결할 곳이 없는 경우
        server.close()

        assertNull(repository.getAppVersionInfo())
    }

    private companion object {
        const val TEST_TIMEOUT_MILLIS = 300L
    }
}
