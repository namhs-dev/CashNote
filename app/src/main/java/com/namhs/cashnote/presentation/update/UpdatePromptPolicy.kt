package com.namhs.cashnote.presentation.update

import javax.inject.Inject
import javax.inject.Singleton

/**
 * 업데이트 안내를 띄울지 정한다. ViewModel은 이 판단을 그대로 따르기만 한다.
 *
 * 띄우는 기준은 #118(버전 파일)에서 바꿀 예정이라 인터페이스로 나눠 구현체만 갈아 끼운다.
 * 버전 파일을 받아 오는 구현을 위해 [shouldPrompt]는 suspend다.
 */
interface UpdatePromptPolicy {
    suspend fun shouldPrompt(offer: UpdateOffer): Boolean

    /** 사용자가 업데이트 안내를 취소했다 */
    fun onDeclined()
}

/**
 * 새 버전이 나온 지 [MIN_STALENESS_DAYS]일 이상 지났을 때만 안내한다. 사용자 피로도를 줄이기 위해서다.
 *
 * 사용자가 취소하면 이 프로세스가 살아 있는 동안은 다시 안내하지 않는다.
 * 싱글턴이라 Activity를 다시 만들어도 취소 여부가 유지되고, 앱 프로세스가 끝나면 초기화된다.
 */
@Singleton
class StalenessUpdatePromptPolicy @Inject constructor() : UpdatePromptPolicy {
    @Volatile
    private var declined = false

    override suspend fun shouldPrompt(offer: UpdateOffer): Boolean {
        if (declined) return false
        if (!offer.isUpdateAvailable || !offer.isFlexibleAllowed || offer.isInProgress) return false
        val days = offer.stalenessDays ?: return false
        return days >= MIN_STALENESS_DAYS
    }

    override fun onDeclined() {
        declined = true
    }

    companion object {
        const val MIN_STALENESS_DAYS = 3
    }
}
