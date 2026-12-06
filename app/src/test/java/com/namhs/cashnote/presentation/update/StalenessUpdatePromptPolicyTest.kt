package com.namhs.cashnote.presentation.update

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StalenessUpdatePromptPolicyTest {
    private val policy = StalenessUpdatePromptPolicy()

    private fun offer(
        stalenessDays: Int? = 3,
        isUpdateAvailable: Boolean = true,
        isFlexibleAllowed: Boolean = true,
        isInProgress: Boolean = false
    ) = UpdateOffer(isUpdateAvailable, isFlexibleAllowed, isInProgress, stalenessDays)

    @Test
    fun threeDaysOrMore_prompts() = runTest {
        assertTrue(policy.shouldPrompt(offer(stalenessDays = 3)))
        assertTrue(policy.shouldPrompt(offer(stalenessDays = 10)))
    }

    @Test
    fun lessThanThreeDays_doesNotPrompt() = runTest {
        assertFalse(policy.shouldPrompt(offer(stalenessDays = 2)))
        assertFalse(policy.shouldPrompt(offer(stalenessDays = 0)))
    }

    @Test
    fun unknownStaleness_doesNotPrompt() = runTest {
        assertFalse(policy.shouldPrompt(offer(stalenessDays = null)))
    }

    @Test
    fun noUpdate_doesNotPrompt() = runTest {
        assertFalse(policy.shouldPrompt(offer(isUpdateAvailable = false)))
    }

    @Test
    fun flexibleNotAllowed_doesNotPrompt() = runTest {
        assertFalse(policy.shouldPrompt(offer(isFlexibleAllowed = false)))
    }

    @Test
    fun alreadyInProgress_doesNotPrompt() = runTest {
        assertFalse(policy.shouldPrompt(offer(isInProgress = true)))
    }

    @Test
    fun afterDeclined_doesNotPromptAgain() = runTest {
        policy.onDeclined()

        assertFalse(policy.shouldPrompt(offer(stalenessDays = 30)))
    }
}
