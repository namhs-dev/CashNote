package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.remote.api.AppVersionApi
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.domain.model.AppVersionInfo
import com.namhs.cashnote.domain.repository.AppVersionRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * GitHub Pages의 버전 파일을 받아 온다.
 *
 * 다른 네트워크 응답과 달리 Room에 저장하지 않는다. 실행할 때마다 서버 기준으로 새로 판단하는 값이고,
 * 저장해 두면 오프라인에서 지난번의 "강제 업데이트" 판단으로 앱을 막을 수 있기 때문이다(오프라인 우선).
 */
class AppVersionRepositoryImpl @Inject constructor(private val api: AppVersionApi) :
    AppVersionRepository {
    /** 오프라인·타임아웃·HTTP 오류·형식 오류 등 어떤 이유로든 받지 못하면 null */
    override suspend fun getAppVersionInfo(): AppVersionInfo? = try {
        api.getAppVersion().toDomain()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}
