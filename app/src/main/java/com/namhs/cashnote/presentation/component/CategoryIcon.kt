package com.namhs.cashnote.presentation.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.presentation.category.categoryColorPalette
import com.namhs.cashnote.presentation.theme.CashNoteTheme

private const val CONTAINER_ALPHA = 0.2f

// 0.7이면 노랑·연두·귤색이 라이트 배경에서 3:1에 못 미친다
private const val LIGHT_ICON_SHADE = 0.6f

/**
 * 카테고리 색을 옅게 깐 원 안에 같은 색 계열의 아이콘을 그린다.
 *
 * 스크린리더가 같은 말을 두 번 읽지 않도록 설명을 붙이지 않는다. 늘 카테고리나 거래 이름과 함께 쓴다.
 */
@Composable
fun CategoryIcon(icon: String, color: Long, modifier: Modifier = Modifier) {
    // 시스템이 아니라 앱 설정의 라이트·다크를 따르도록 지금 그리는 테마의 배경 밝기로 판단한다
    val isDarkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val categoryColor = Color(color)
    Box(
        modifier = modifier
            .size(40.dp)
            .background(categoryIconContainerColor(categoryColor), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(categoryIconRes(icon)),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = categoryIconColor(categoryColor, isDarkTheme)
        )
    }
}

/** 아이콘 뒤 원의 색. 반투명이라 놓인 배경과 섞여 보인다 */
internal fun categoryIconContainerColor(color: Color): Color = color.copy(alpha = CONTAINER_ALPHA)

/** 아이콘 색. 라이트에서는 옅은 원과 구분되게 어둡게 하고, 다크에서는 카테고리 색을 그대로 쓴다 */
internal fun categoryIconColor(color: Color, isDarkTheme: Boolean): Color = if (isDarkTheme) {
    color
} else {
    Color(
        red = color.red * LIGHT_ICON_SHADE,
        green = color.green * LIGHT_ICON_SHADE,
        blue = color.blue * LIGHT_ICON_SHADE
    )
}

@Preview(name = "라이트", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "다크", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategoryIconPreview() {
    CashNoteTheme {
        Surface {
            FlowRow(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 아이콘 36개를 모두 그리면서 팔레트 14색을 돌려 쓴다
                categoryIcons.keys.forEachIndexed { index, icon ->
                    CategoryIcon(
                        icon = icon,
                        color = categoryColorPalette[index % categoryColorPalette.size]
                    )
                }
            }
        }
    }
}
