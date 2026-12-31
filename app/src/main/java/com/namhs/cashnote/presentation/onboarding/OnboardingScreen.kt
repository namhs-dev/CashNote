package com.namhs.cashnote.presentation.onboarding

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.util.lerp
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.mainButtonColors
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import kotlin.math.abs
import kotlinx.coroutines.launch

/** 안내 장. 앱 화면 캡처 대신 아이콘을 써서 화면이 바뀌어도 고칠 필요가 없게 한다 */
private enum class OnboardingPage(
    @DrawableRes val iconRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val bodyRes: Int
) {
    RECORD(R.drawable.ic_add, R.string.onboarding_record_title, R.string.onboarding_record_body),
    FOREIGN(
        R.drawable.ic_currency_exchange,
        R.string.onboarding_foreign_title,
        R.string.onboarding_foreign_body
    ),
    STATISTICS(
        R.drawable.ic_bar_chart,
        R.string.onboarding_statistics_title,
        R.string.onboarding_statistics_body
    )
}

/**
 * 첫 실행 안내. 장을 옆으로 넘기거나 [다음]으로 넘기고, [건너뛰기]·[시작하기]로 끝낸다.
 *
 * 뒤로 가기는 둘째 장부터는 이전 장으로 간다. 첫 장에서는 처리하지 않아
 * 처음 실행이면 앱이 닫히고, 설정에서 다시 보는 중이면 설정으로 돌아간다.
 */
@Composable
fun OnboardingScreen(
    state: OnboardingUiState,
    onIntent: (OnboardingIntent) -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState = rememberPagerState { OnboardingPage.entries.size }
) {
    val scope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == OnboardingPage.entries.lastIndex

    BackHandler(enabled = pagerState.currentPage > 0) {
        scope.launch {
            pagerState.animateScrollToPage(
                pagerState.currentPage - 1,
                animationSpec = PAGE_TURN_SPEC
            )
        }
    }

    // 처음 열 때 첫 장이 장을 넘겨 들어온 것처럼 등장한다 (#279). 화면을 돌려 다시 그릴 때는 다시 하지 않는다.
    // 프리뷰는 첫 프레임만 그리므로 바로 다 보이게 한다
    val isPreview = LocalInspectionMode.current
    var hasEntered by rememberSaveable { mutableStateOf(isPreview) }
    val entrance = remember { Animatable(if (hasEntered) 1f else 0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, tween(ENTRANCE_MILLIS))
        hasEntered = true
    }
    // 그리기 단계에서 읽어, 넘기는 동안 화면 전체를 다시 구성하지 않는다
    val closeness = { index: Int ->
        pageCloseness(pagerState.currentPage, pagerState.currentPageOffsetFraction, index) *
            entrance.value
    }

    // 첫 실행 때는 Scaffold 밖에 그려지므로 배경과 글자색을 여기서 함께 정한다 (#352)
    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { index ->
                OnboardingPageContent(
                    page = OnboardingPage.entries[index],
                    closeness = { closeness(index) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    // 마지막 장에서는 [시작하기]와 같은 일이라 숨긴다
                    if (!isLastPage) {
                        // 닫히는 동안 버튼이 회색으로 바뀌지 않게 비활성으로 만들지 않는다.
                        // 두 번 누르는 것은 ViewModel이 isSaving으로 막는다
                        TextButton(onClick = { onIntent(OnboardingIntent.SkipClicked) }) {
                            Text(stringResource(R.string.onboarding_skip))
                        }
                    }
                }
                PageIndicator(
                    current = pagerState.currentPage,
                    count = OnboardingPage.entries.size,
                    closeness = closeness
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    // 스와이프가 어려운 스크린리더 사용자도 넘길 수 있게 [다음] 버튼을 둔다
                    Button(
                        onClick = {
                            if (isLastPage) {
                                onIntent(OnboardingIntent.StartClicked)
                            } else if (!state.isSaving) {
                                // [건너뛰기]를 누른 뒤 닫히는 동안에는 장을 넘기지 않는다
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        pagerState.currentPage + 1,
                                        animationSpec = PAGE_TURN_SPEC
                                    )
                                }
                            }
                        },
                        colors = mainButtonColors()
                    ) {
                        Text(
                            stringResource(
                                if (isLastPage) {
                                    R.string.onboarding_start
                                } else {
                                    R.string.onboarding_next
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * 한 장. 큰 글꼴이나 작은 화면에서도 잘리지 않게 세로로 스크롤된다.
 *
 * [closeness]는 이 장이 가운데에 얼마나 가까운지(0~1)다. 가운데로 올수록 아이콘이 커지며 선명해지고,
 * 제목·본문이 차례로 떠오른다 (#279). 넘기는 정도에 묶여 있어 손가락을 따라 움직인다.
 * graphicsLayer로 그리기만 바꾸므로 레이아웃과 스크린리더가 읽는 내용은 그대로다
 */
@Composable
private fun OnboardingPageContent(page: OnboardingPage, closeness: () -> Float) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 그림은 꾸밈이라 스크린리더가 읽지 않는다
            Surface(
                modifier = Modifier
                    .size(ICON_CIRCLE_SIZE)
                    .graphicsLayer {
                        val c = closeness()
                        val scale = lerp(ICON_START_SCALE, 1f, c)
                        scaleX = scale
                        scaleY = scale
                        alpha = c
                    }
                    .clip(CircleShape),
                color = CashNoteTheme.colors.mainButton
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(page.iconRes),
                        contentDescription = null,
                        tint = CashNoteTheme.colors.onMainButton,
                        modifier = Modifier.size(ICON_SIZE)
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            Text(
                text = stringResource(page.titleRes),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .semantics { heading() }
                    .riseIn(closeness, delay = TITLE_DELAY, distance = TITLE_RISE)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(page.bodyRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.riseIn(closeness, delay = BODY_DELAY, distance = BODY_RISE)
            )
        }
    }
}

/**
 * [closeness]가 [delay]를 넘은 뒤부터 아래에서 [distance]만큼 떠오르며 선명해진다.
 * 제목보다 본문의 [delay]를 크게 두어 아이콘 → 제목 → 본문 순서로 자리 잡는다
 */
private fun Modifier.riseIn(closeness: () -> Float, delay: Float, distance: Dp): Modifier =
    graphicsLayer {
        val progress = ((closeness() - delay) / (1f - delay)).coerceIn(0f, 1f)
        translationY = (1f - progress) * distance.toPx()
        alpha = progress
    }

/**
 * Pager의 [index] 장이 가운데에 얼마나 가까운지. 가운데면 1, 한 장 이상 떨어지면 0이다 (#279).
 * [currentPage]와 [offsetFraction]은 PagerState의 currentPage·currentPageOffsetFraction이다
 */
internal fun pageCloseness(currentPage: Int, offsetFraction: Float, index: Int): Float =
    (1f - abs(currentPage + offsetFraction - index)).coerceIn(0f, 1f)

/**
 * 지금 장을 점으로 보여 준다. 스크린리더는 점 대신 "3장 중 1장"으로 읽는다.
 * 지금 장의 점은 막대로 늘어나고, 넘기는 만큼 옆 점으로 늘었다 줄며 옮겨 간다 (#279).
 * [closeness]는 [index] 장이 가운데에 얼마나 가까운지(0~1)다
 */
@Composable
private fun PageIndicator(current: Int, count: Int, closeness: (index: Int) -> Float) {
    val description = stringResource(R.string.onboarding_page_description, current + 1, count)
    val activeColor = MaterialTheme.colorScheme.primary
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(count) { index ->
            val c = closeness(index)
            Box(
                modifier = Modifier
                    .size(width = lerp(DOT_SIZE, DOT_ACTIVE_WIDTH, c), height = DOT_SIZE)
                    .clip(CircleShape)
                    .background(lerp(inactiveColor, activeColor, c))
            )
        }
    }
}

private val ICON_CIRCLE_SIZE = 120.dp
private val ICON_SIZE = 56.dp

// 장이 가운데에서 멀 때 아이콘 크기. 가운데로 오면 1배가 된다
private const val ICON_START_SCALE = 0.8f

// 제목·본문이 떠오르기 시작하는 closeness와 떠오르는 거리
private const val TITLE_DELAY = 0.15f
private const val BODY_DELAY = 0.3f
private val TITLE_RISE = 16.dp
private val BODY_RISE = 24.dp

private val DOT_SIZE = 8.dp
private val DOT_ACTIVE_WIDTH = 24.dp

// [다음]·뒤로 가기로 장을 넘기는 애니메이션. 기본 스프링은 너무 빨라 장 안의 차례 등장이
// 보이지 않으므로 천천히 감속하게 한다 (#279). 손으로 넘길 때는 손가락을 따라가 영향이 없다
private const val PAGE_TURN_MILLIS = 500
private val PAGE_TURN_SPEC = tween<Float>(PAGE_TURN_MILLIS, easing = FastOutSlowInEasing)

// 처음 열 때 첫 장이 등장하는 시간
private const val ENTRANCE_MILLIS = 600

@Preview(name = "첫 장", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "첫 장 · 다크", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "첫 장 · S8 글꼴 1.3", widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
private fun OnboardingScreenPreview() {
    CashNoteTheme {
        OnboardingScreen(state = OnboardingUiState(), onIntent = {})
    }
}

@Preview(name = "마지막 장", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun OnboardingScreenLastPagePreview() {
    CashNoteTheme {
        OnboardingScreen(
            state = OnboardingUiState(),
            onIntent = {},
            pagerState = rememberPagerState(initialPage = OnboardingPage.entries.lastIndex) {
                OnboardingPage.entries.size
            }
        )
    }
}
