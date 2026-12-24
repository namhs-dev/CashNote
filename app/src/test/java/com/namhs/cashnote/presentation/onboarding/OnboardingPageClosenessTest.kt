package com.namhs.cashnote.presentation.onboarding

import org.junit.Assert.assertEquals
import org.junit.Test

/** 사용법 보기의 장이 가운데에 얼마나 가까운지 계산하는지 (#279) */
class OnboardingPageClosenessTest {
    @Test
    fun centeredPage_isOne() {
        assertEquals(1f, pageCloseness(currentPage = 1, offsetFraction = 0f, index = 1), DELTA)
    }

    @Test
    fun pageOneOrMoreAway_isZero() {
        assertEquals(0f, pageCloseness(currentPage = 0, offsetFraction = 0f, index = 1), DELTA)
        assertEquals(0f, pageCloseness(currentPage = 0, offsetFraction = 0f, index = 2), DELTA)
    }

    @Test
    fun halfSwiped_bothPagesAreHalf() {
        // 0장에서 1장 쪽으로 반쯤 넘긴 상태
        assertEquals(0.5f, pageCloseness(currentPage = 0, offsetFraction = 0.5f, index = 0), DELTA)
        assertEquals(0.5f, pageCloseness(currentPage = 0, offsetFraction = 0.5f, index = 1), DELTA)
    }

    @Test
    fun swipingBack_negativeOffset_isMeasuredFromPreviousPage() {
        // 1장에서 0장 쪽으로 30% 되돌린 상태
        assertEquals(0.7f, pageCloseness(currentPage = 1, offsetFraction = -0.3f, index = 1), DELTA)
        assertEquals(0.3f, pageCloseness(currentPage = 1, offsetFraction = -0.3f, index = 0), DELTA)
        assertEquals(0f, pageCloseness(currentPage = 1, offsetFraction = -0.3f, index = 2), DELTA)
    }

    private companion object {
        const val DELTA = 0.0001f
    }
}
