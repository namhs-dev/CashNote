package com.namhs.cashnote.presentation.update

import com.namhs.cashnote.domain.model.UpdateRequirement
import org.junit.Assert.assertEquals
import org.junit.Test

class UpdatePromptPolicyTest {
    private val policy = UpdatePromptPolicy()

    private fun offer(
        isUpdateAvailable: Boolean = true,
        isFlexibleAllowed: Boolean = true,
        isImmediateAllowed: Boolean = true,
        isFlexibleInProgress: Boolean = false,
        isImmediateInProgress: Boolean = false
    ) = UpdateOffer(
        isUpdateAvailable = isUpdateAvailable,
        isFlexibleAllowed = isFlexibleAllowed,
        isImmediateAllowed = isImmediateAllowed,
        isFlexibleInProgress = isFlexibleInProgress,
        isImmediateInProgress = isImmediateInProgress
    )

    // 강제

    @Test
    fun required_withInAppUpdate_isRequired() {
        assertEquals(UpdatePrompt.Required, policy.decide(UpdateRequirement.REQUIRED, offer()))
    }

    @Test
    fun required_withoutPlayInfo_stillBlocks() {
        // Play 외 설치·조회 실패여도 막는다. 버튼은 Play 스토어로 간다
        assertEquals(UpdatePrompt.Required, policy.decide(UpdateRequirement.REQUIRED, null))
    }

    @Test
    fun required_whenPlayDoesNotKnowNewVersionYet_stillBlocks() {
        val offer = offer(isUpdateAvailable = false)

        assertEquals(UpdatePrompt.Required, policy.decide(UpdateRequirement.REQUIRED, offer))
    }

    @Test
    fun required_whileImmediateInProgress_resumesImmediate() {
        val offer = offer(isUpdateAvailable = false, isImmediateInProgress = true)

        assertEquals(UpdatePrompt.ResumeImmediate, policy.decide(UpdateRequirement.REQUIRED, offer))
    }

    @Test
    fun required_isNotAffectedByRecommendedDecline() {
        policy.onRecommendedDeclined()

        assertEquals(UpdatePrompt.Required, policy.decide(UpdateRequirement.REQUIRED, offer()))
    }

    // 권장

    @Test
    fun recommended_withFlexibleUpdate_isFlexible() {
        assertEquals(UpdatePrompt.Flexible, policy.decide(UpdateRequirement.RECOMMENDED, offer()))
    }

    @Test
    fun recommended_withoutPlayInfo_isNone() {
        assertEquals(UpdatePrompt.None, policy.decide(UpdateRequirement.RECOMMENDED, null))
    }

    @Test
    fun recommended_whenPlayHasNoUpdate_isNone() {
        val offer = offer(isUpdateAvailable = false)

        assertEquals(UpdatePrompt.None, policy.decide(UpdateRequirement.RECOMMENDED, offer))
    }

    @Test
    fun recommended_whenFlexibleNotAllowed_isNone() {
        val offer = offer(isFlexibleAllowed = false)

        assertEquals(UpdatePrompt.None, policy.decide(UpdateRequirement.RECOMMENDED, offer))
    }

    @Test
    fun recommended_whileAlreadyDownloading_isNone() {
        val offer = offer(isFlexibleInProgress = true)

        assertEquals(UpdatePrompt.None, policy.decide(UpdateRequirement.RECOMMENDED, offer))
    }

    @Test
    fun recommended_afterDecline_isNone() {
        policy.onRecommendedDeclined()

        assertEquals(UpdatePrompt.None, policy.decide(UpdateRequirement.RECOMMENDED, offer()))
    }

    // 없음

    @Test
    fun none_isNoneEvenIfPlayHasUpdate() {
        assertEquals(UpdatePrompt.None, policy.decide(UpdateRequirement.NONE, offer()))
    }
}
