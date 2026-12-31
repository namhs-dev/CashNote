package com.namhs.cashnote.presentation.component

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/** 저장·다음처럼 화면에서 가장 중요한 버튼의 색. 누를 수 없을 때는 기본 회색을 쓴다 (#342) */
@Composable
internal fun mainButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = CashNoteTheme.colors.mainButton,
    contentColor = CashNoteTheme.colors.onMainButton
)
