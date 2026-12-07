package com.namhs.cashnote.presentation.onboarding

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.theme.CashNoteTheme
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
        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { index ->
            OnboardingPageContent(OnboardingPage.entries[index])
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
                    TextButton(
                        onClick = { onIntent(OnboardingIntent.SkipClicked) },
                        enabled = !state.isSaving
                    ) {
                        Text(stringResource(R.string.onboarding_skip))
                    }
                }
            }
            PageIndicator(
                current = pagerState.currentPage,
                count = OnboardingPage.entries.size
            )
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                // 스와이프가 어려운 스크린리더 사용자도 넘길 수 있게 [다음] 버튼을 둔다
                Button(
                    onClick = {
                        if (isLastPage) {
                            onIntent(OnboardingIntent.StartClicked)
                        } else {
                            scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    enabled = !state.isSaving
                ) {
                    Text(
                        stringResource(
                            if (isLastPage) R.string.onboarding_start else R.string.onboarding_next
                        )
                    )
                }
            }
        }
    }
}

/** 한 장. 큰 글꼴이나 작은 화면에서도 잘리지 않게 세로로 스크롤된다 */
@Composable
private fun OnboardingPageContent(page: OnboardingPage) {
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
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(page.iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(ICON_SIZE)
                    )
                }
            }
            Spacer(Modifier.height(32.dp))
            Text(
                text = stringResource(page.titleRes),
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(page.bodyRes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** 지금 장을 점으로 보여 준다. 스크린리더는 점 대신 "3장 중 1장"으로 읽는다 */
@Composable
private fun PageIndicator(current: Int, count: Int) {
    val description = stringResource(R.string.onboarding_page_description, current + 1, count)
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(
                        if (index == current) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    )
            )
        }
    }
}

private val ICON_CIRCLE_SIZE = 120.dp
private val ICON_SIZE = 56.dp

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
