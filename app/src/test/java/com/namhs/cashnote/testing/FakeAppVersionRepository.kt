package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.AppVersionInfo
import com.namhs.cashnote.domain.repository.AppVersionRepository

/** 정해 둔 버전 기준을 돌려주는 가짜 Repository. null이면 받지 못한 경우다 */
class FakeAppVersionRepository(var info: AppVersionInfo? = null) : AppVersionRepository {
    override suspend fun getAppVersionInfo(): AppVersionInfo? = info
}
