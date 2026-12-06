package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.AppVersionInfo

/** 서버에 올려 둔 앱 버전 기준을 가져온다 */
interface AppVersionRepository {
    /** 버전 기준. 받지 못하면(오프라인, 타임아웃, 형식 오류 등) null */
    suspend fun getAppVersionInfo(): AppVersionInfo?
}
