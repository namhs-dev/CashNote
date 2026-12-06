package com.namhs.cashnote.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * GitHub Pages의 버전 파일(docs/app-version.json).
 *
 * 두 값 모두 필수라 빠지면 파싱 오류가 난다. 모르는 필드는 공용 Json 설정(ignoreUnknownKeys)으로 무시한다.
 */
@Serializable
data class AppVersionDto(
    @SerialName("minVersionCode")
    val minVersionCode: Int,
    @SerialName("latestVersionCode")
    val latestVersionCode: Int
)
