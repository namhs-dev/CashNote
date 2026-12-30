package com.namhs.cashnote.presentation.component

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/**
 * 보여 줄 내용이 없는 화면의 그림 안내 (#330, #348).
 * 가로 화면이나 큰 글씨처럼 자리가 좁으면 그림을 빼고, 글자도 넘치면 스크롤한다.
 *
 * @param description 제목 아래 설명. 제목만으로 충분하면 null
 * @param showAddBadge 그림에 + 배지를 붙일지. 배지가 버튼처럼 보일 수 있어 홈처럼 추가를 권하는 화면에만 쓴다
 * @param bottomSpace 아래에 떠 있는 버튼과 겹치지 않게 비워 둘 높이
 */
@Composable
fun EmptyGuide(
    @DrawableRes iconRes: Int,
    title: String,
    description: AnnotatedString?,
    modifier: Modifier = Modifier,
    showAddBadge: Boolean = false,
    bottomSpace: Dp = 0.dp
) {
    val titleStyle = MaterialTheme.typography.titleMedium.copy(
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
    )
    val descriptionStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center)
    val textMeasurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        // 설명 길이가 화면마다 달라, 글자가 실제로 차지할 높이를 재서 그림까지 들어가는지 본다
        val textWidth = Constraints(
            maxWidth = with(LocalDensity.current) { (maxWidth - SIDE_PADDING * 2).roundToPx() }
        )
        val titleHeight = textMeasurer
            .measure(title, titleStyle, constraints = textWidth)
            .size.height
        val descriptionHeight = description?.let {
            textMeasurer.measure(it, descriptionStyle, constraints = textWidth).size.height
        } ?: 0
        val textHeight = with(LocalDensity.current) { (titleHeight + descriptionHeight).toDp() }
        val hasRoomForIllustration =
            maxHeight >= EMPTY_ILLUSTRATION_HEIGHT + textHeight + bottomSpace
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(start = SIDE_PADDING, end = SIDE_PADDING, bottom = bottomSpace),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hasRoomForIllustration) {
                EmptyIllustration(iconRes, showAddBadge)
                Spacer(Modifier.height(20.dp))
            }
            Text(text = title, style = titleStyle)
            if (description != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = description,
                    style = descriptionStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** 옅은 초록 원 안의 아이콘. 꾸밈이라 스크린리더가 읽지 않는다 */
@Composable
private fun EmptyIllustration(@DrawableRes iconRes: Int, showAddBadge: Boolean) {
    Box(Modifier.testTag(EMPTY_ILLUSTRATION_TAG)) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        if (showAddBadge) {
            AddBadge(Modifier.align(Alignment.BottomEnd))
        }
    }
}

/** 화면 배경색 테두리로 큰 원과 떨어져 보이게 한 + 배지 */
@Composable
private fun AddBadge(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(38.dp)
            .background(MaterialTheme.colorScheme.background, CircleShape)
            .padding(3.dp)
            .background(CashNoteTheme.colors.mainButton, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_add),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = CashNoteTheme.colors.onMainButton
        )
    }
}

internal const val EMPTY_ILLUSTRATION_TAG = "emptyIllustration"

// 그림 112dp + 아래 간격 20dp + 제목과 설명 사이 8dp
private val EMPTY_ILLUSTRATION_HEIGHT = 140.dp

private val SIDE_PADDING = 16.dp

@Preview(name = "라이트", widthDp = 360, heightDp = 400, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "다크", widthDp = 360, heightDp = 400, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun EmptyGuidePreview() {
    CashNoteTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            EmptyGuide(
                iconRes = R.drawable.ic_receipt_long,
                title = "12월 첫 기록을 남겨 보세요",
                description = AnnotatedString("아래 내역 추가를 누르고\n금액과 카테고리만 넣으면 끝나요"),
                modifier = Modifier.fillMaxSize(),
                showAddBadge = true
            )
        }
    }
}
