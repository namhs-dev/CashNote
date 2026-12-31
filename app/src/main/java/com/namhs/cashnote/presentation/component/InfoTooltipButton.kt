package com.namhs.cashnote.presentation.component

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider
import com.namhs.cashnote.R
import kotlinx.coroutines.launch

/**
 * 제목 글자 바로 뒤(4dp)에 두는 ⓘ 아이콘. 누르면 [text]를 말풍선으로 보여 주고, 바깥을 누르면 닫힌다 (#227).
 *
 * 제목과 회색 한 줄로 뜻이 전해지지 않는 곳에만 쓴다(설정 전체에서 2~3곳 이하).
 * 아이콘만 따로 눌리므로 행 전체 탭(이동·스위치 전환)과 겹치지 않는다.
 * `!`는 경고처럼 보여 쓰지 않는다.
 *
 * @param contentDescription 스크린리더가 읽을 이름. 예: "앱 잠금 설명"
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoTooltipButton(text: String, contentDescription: String, modifier: Modifier = Modifier) {
    // 저절로 사라지지 않고, 바깥을 누를 때까지 열어 둔다
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    // 말풍선은 포커스를 받지 않는 팝업이라 뒤로 가기가 화면으로 바로 간다.
    // 떠 있을 때만 뒤로 가기를 받아 말풍선만 닫는다 (#287)
    BackHandler(enabled = state.isVisible) { state.dismiss() }
    // "…확인합니" / "다"처럼 단어 중간에서 끊기지 않게 띄어쓰기에서만 줄을 바꾼다
    val wrappedText = remember(text) { text.withLineBreaksOnlyAtSpaces() }
    // 기본 위치는 화면 안으로 밀어 넣을 때 가장자리에 딱 붙인다. 설정 목록처럼 좌우 16dp를 남긴다 (#261)
    val density = LocalDensity.current
    val marginPx = with(density) { TOOLTIP_SCREEN_MARGIN.roundToPx() }
    val basePositionProvider = TooltipDefaults.rememberTooltipPositionProvider(
        TooltipAnchorPosition.Above
    )
    val positionProvider = remember(basePositionProvider, marginPx) {
        HorizontalMarginPositionProvider(basePositionProvider, marginPx)
    }
    // 좁은 화면에서는 말풍선(최대 320dp)이 여백 안에 들어가도록 너비를 줄인다
    val maxWidth = with(density) { LocalWindowInfo.current.containerSize.width.toDp() } -
        TOOLTIP_SCREEN_MARGIN * 2
    TooltipBox(
        positionProvider = positionProvider,
        tooltip = {
            RichTooltip(
                modifier = Modifier.widthIn(max = maxWidth),
                // 기본 배경은 다크에서 화면과 거의 같아 테두리가 흐릿하다. 다이얼로그와 같은 색으로 띄운다 (#355)
                colors = TooltipDefaults.richTooltipColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            ) {
                // 화면에는 줄바꿈을 막는 보이지 않는 문자가 든 글자를 그리고, 스크린리더에는 원래 문장을 준다
                Text(
                    text = wrappedText,
                    modifier = Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) }
                )
            }
        },
        state = state,
        modifier = modifier.padding(start = 4.dp)
    ) {
        // 칸은 24dp로 두어 제목 줄 높이를 늘리지 않는다. 누르는 영역은 Compose가 작은 클릭 요소의
        // 터치 판정을 48dp까지 넓혀 주므로 따로 키우지 않는다. 물결은 다른 아이콘 버튼처럼 동그랗게 퍼진다
        Box(
            modifier = Modifier
                .size(24.dp)
                .clickable(
                    interactionSource = null,
                    indication = ripple(bounded = false, radius = 20.dp),
                    role = Role.Button
                ) { scope.launch { state.show() } },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = contentDescription,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 말풍선과 화면 좌우 끝 사이에 남기는 여백. 설정 목록의 좌우 여백과 같다 */
private val TOOLTIP_SCREEN_MARGIN = 16.dp

/** [base]가 정한 위치에서 가로만 화면 좌우 [marginPx] 안쪽으로 옮긴다. 세로(위·아래)는 그대로 둔다 */
private class HorizontalMarginPositionProvider(
    private val base: PopupPositionProvider,
    private val marginPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val position = base.calculatePosition(
            anchorBounds,
            windowSize,
            layoutDirection,
            popupContentSize
        )
        val maxX = windowSize.width - popupContentSize.width - marginPx
        // 여백 안에 다 들어가지 않으면(너비 제한 전 한 번 등) 왼쪽 여백을 우선한다
        val x = if (maxX < marginPx) marginPx else position.x.coerceIn(marginPx, maxX)
        return IntOffset(x, position.y)
    }
}
