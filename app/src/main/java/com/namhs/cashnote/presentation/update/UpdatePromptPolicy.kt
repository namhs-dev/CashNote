package com.namhs.cashnote.presentation.update

import com.namhs.cashnote.domain.model.UpdateRequirement
import javax.inject.Inject
import javax.inject.Singleton

/** 업데이트 안내를 어떻게 띄울지 */
sealed interface UpdatePrompt {
    /** 띄우지 않는다 */
    data object None : UpdatePrompt

    /** 권장: 유연한 업데이트 창을 띄운다 */
    data object Flexible : UpdatePrompt

    /** 강제: 닫을 수 없는 안내로 막는다. 버튼을 누르면 즉시 업데이트나 Play 스토어로 간다 */
    data object Required : UpdatePrompt

    /** 강제: 시작했던 즉시 업데이트를 이어서 다시 띄운다(업데이트 중 앱으로 돌아온 경우) */
    data object ResumeImmediate : UpdatePrompt
}

/**
 * 버전 파일의 판단([UpdateRequirement])과 Play 상태([UpdateOffer])로 안내 방식을 정한다.
 * ViewModel은 이 결과를 그대로 따르기만 한다.
 *
 * 권장 안내를 사용자가 취소하면 이 프로세스가 살아 있는 동안은 다시 띄우지 않는다.
 * 싱글턴이라 Activity를 다시 만들어도 유지되고, 앱 프로세스가 끝나면 초기화된다.
 * 강제는 취소해도 다시 막는다.
 */
@Singleton
class UpdatePromptPolicy @Inject constructor() {
    @Volatile
    private var recommendedDeclined = false

    /** @param offer Play 상태. Play에서 설치하지 않았거나 조회에 실패하면 null */
    fun decide(requirement: UpdateRequirement, offer: UpdateOffer?): UpdatePrompt =
        when (requirement) {
            UpdateRequirement.REQUIRED ->
                if (offer?.isImmediateInProgress == true) {
                    UpdatePrompt.ResumeImmediate
                } else {
                    // 인앱 업데이트를 쓸 수 없어도 막는다. 그때는 버튼이 Play 스토어로 간다
                    UpdatePrompt.Required
                }

            UpdateRequirement.RECOMMENDED ->
                if (!recommendedDeclined && offer != null && offer.canStartFlexible()) {
                    UpdatePrompt.Flexible
                } else {
                    // 인앱 업데이트를 쓸 수 없으면 권장은 띄우지 않는다
                    UpdatePrompt.None
                }

            UpdateRequirement.NONE -> UpdatePrompt.None
        }

    /** 사용자가 권장(유연한) 업데이트 안내를 취소했다 */
    fun onRecommendedDeclined() {
        recommendedDeclined = true
    }

    private fun UpdateOffer.canStartFlexible(): Boolean =
        isUpdateAvailable && isFlexibleAllowed && !isFlexibleInProgress && !isImmediateInProgress
}
