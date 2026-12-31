package com.namhs.cashnote.presentation.component

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRowScope
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight

/**
 * 여러 칸 중 하나를 고르는 버튼의 한 칸 (#342).
 * 고른 칸은 연한 배경에 primary 색의 굵은 글자와 체크 표시로 보여, 진하게 칠한 주요 버튼과 구분된다
 *
 * @param index 이 칸의 순서(0부터). [count]는 모든 칸 수
 * @param contentDescription 스크린리더가 [text] 대신 읽을 이름. 없으면 [text]를 읽는다
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SingleChoiceSegmentedButtonRowScope.ChoiceSegment(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    index: Int,
    count: Int,
    contentDescription: String? = null
) {
    SegmentedButton(
        selected = selected,
        onClick = onClick,
        shape = SegmentedButtonDefaults.itemShape(index = index, count = count),
        colors = SegmentedButtonDefaults.colors(
            activeContentColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Text(
            text = text,
            modifier = if (contentDescription == null) {
                Modifier
            } else {
                Modifier.semantics { this.contentDescription = contentDescription }
            },
            fontWeight = if (selected) FontWeight.Bold else LocalTextStyle.current.fontWeight
        )
    }
}
