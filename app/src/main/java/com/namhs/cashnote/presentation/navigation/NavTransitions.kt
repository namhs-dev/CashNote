package com.namhs.cashnote.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.DefaultNavTransitions

/**
 * NavHost의 화면 전환 (#222).
 *
 * 하위 화면으로 들어가면 오른쪽에서 밀려 들어오고, 뒤로 가면 이전 화면이 왼쪽에서 돌아와 앞뒤 관계가 보이게 한다.
 * 화면 폭의 1/4만 움직이고 페이드를 함께 써서 어지럽지 않게 한다.
 * 하단 탭끼리는 Navigation 기본값인 페이드를 그대로 쓴다.
 * 설정에서 여는 사용법 보기도 하위 화면이라 슬라이드한다 (#275). 첫 실행 안내는 NavHost 밖에서 그려 이 전환과 상관없다.
 * 예측 뒤로 가기도 같은 슬라이드를 스와이프에 맞춰 보여 준다.
 */
internal object NavTransitions {
    /** 하위 화면이 미끄러지는 시간. 하단 탭 바도 같은 시간 동안 오르내린다 (#291) */
    const val DURATION_MILLIS = SLIDE_DURATION_MILLIS

    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (isSlide()) {
            slideIn(fromStart = false)
        } else {
            DefaultNavTransitions.enterTransition(this)
        }
    }

    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (isSlide()) {
            slideOut(toStart = true)
        } else {
            DefaultNavTransitions.exitTransition(this)
        }
    }

    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (isSlide()) {
            slideIn(fromStart = true)
        } else {
            DefaultNavTransitions.enterTransition(this)
        }
    }

    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (isSlide()) {
            slideOut(toStart = false)
        } else {
            DefaultNavTransitions.exitTransition(this)
        }
    }

    val predictivePopEnter:
        AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> EnterTransition = { swipeEdge ->
            if (isSlide()) {
                slideIn(fromStart = true)
            } else {
                DefaultNavTransitions.predictivePopEnterTransition(this, swipeEdge)
            }
        }

    val predictivePopExit:
        AnimatedContentTransitionScope<NavBackStackEntry>.(Int) -> ExitTransition = { swipeEdge ->
            if (isSlide()) {
                slideOut(toStart = false)
            } else {
                DefaultNavTransitions.predictivePopExitTransition(this, swipeEdge)
            }
        }
}

// 오가는 두 화면 중 하나라도 하위 화면이면 슬라이드한다. 탭끼리는 페이드
private fun AnimatedContentTransitionScope<NavBackStackEntry>.isSlide(): Boolean =
    initialState.destination.isSubScreen() || targetState.destination.isSubScreen()

private fun NavDestination.isSubScreen(): Boolean =
    TopLevelDestination.entries.none { hasRoute(it.destination::class) }

// 홈에서 달을 옮길 때도 같은 움직임을 쓴다 (#331).
// fromStart: 왼쪽(이전 화면 쪽)에서 들어오는지
internal fun slideIn(fromStart: Boolean): EnterTransition =
    slideInHorizontally(tween(SLIDE_DURATION_MILLIS)) { width ->
        if (fromStart) -width / SLIDE_FRACTION else width / SLIDE_FRACTION
    } + fadeIn(tween(SLIDE_DURATION_MILLIS))

// toStart: 왼쪽으로 밀려 나가는지(새 화면에 자리를 내줄 때)
internal fun slideOut(toStart: Boolean): ExitTransition =
    slideOutHorizontally(tween(SLIDE_DURATION_MILLIS)) { width ->
        if (toStart) -width / SLIDE_FRACTION else width / SLIDE_FRACTION
    } + fadeOut(tween(SLIDE_DURATION_MILLIS))

private const val SLIDE_DURATION_MILLIS = 300

// 화면 폭의 1/4만 움직인다
private const val SLIDE_FRACTION = 4
