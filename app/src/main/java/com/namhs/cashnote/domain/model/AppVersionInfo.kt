package com.namhs.cashnote.domain.model

/**
 * 서버(GitHub Pages 버전 파일)가 알려 주는 앱 버전 기준.
 *
 * @property minVersionCode 이보다 낮은 버전은 업데이트해야만 쓸 수 있다
 * @property latestVersionCode 가장 최근 버전. 이보다 낮으면 업데이트를 권장한다
 */
data class AppVersionInfo(val minVersionCode: Int, val latestVersionCode: Int)
