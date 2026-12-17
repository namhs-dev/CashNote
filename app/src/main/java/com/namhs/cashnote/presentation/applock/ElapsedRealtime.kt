package com.namhs.cashnote.presentation.applock

/**
 * 기기를 켠 뒤 흐른 시간(ms). 휴대폰 시계를 바꿔도 영향을 받지 않아,
 * 앱이 백그라운드에 있던 시간을 재는 데 쓴다 (#150). 테스트에서는 직접 정한 값을 넣는다
 */
fun interface ElapsedRealtime {
    fun millis(): Long
}
