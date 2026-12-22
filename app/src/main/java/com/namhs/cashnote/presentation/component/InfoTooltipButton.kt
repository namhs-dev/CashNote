package com.namhs.cashnote.presentation.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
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
    // "…확인합니" / "다"처럼 단어 중간에서 끊기지 않게 띄어쓰기에서만 줄을 바꾼다
    val wrappedText = remember(text) { text.withLineBreaksOnlyAtSpaces() }
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(
            TooltipAnchorPosition.Above
        ),
        tooltip = {
            RichTooltip {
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
