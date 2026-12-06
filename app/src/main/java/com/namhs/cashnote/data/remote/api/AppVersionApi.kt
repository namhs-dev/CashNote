package com.namhs.cashnote.data.remote.api

import com.namhs.cashnote.data.remote.dto.AppVersionDto
import retrofit2.http.GET

/** GitHub Pages에 올려 둔 앱 버전 파일 */
interface AppVersionApi {
    @GET("app-version.json")
    suspend fun getAppVersion(): AppVersionDto
}
