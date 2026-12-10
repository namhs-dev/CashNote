package com.namhs.cashnote.domain.model

/** 지금 버전에 업데이트가 얼마나 필요한지 */
enum class UpdateRequirement {
    /** 지원이 끝난 버전. 업데이트해야만 앱을 쓸 수 있다 */
    REQUIRED,

    /** 최신이 아니다. 업데이트를 권장한다 */
    RECOMMENDED,

    /** 최신이거나 버전 정보를 받지 못했다 */
    NONE
}
