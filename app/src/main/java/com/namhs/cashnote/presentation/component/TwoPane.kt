package com.namhs.cashnote.presentation.component

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 내용을 좌우로 나눌 크기인지 (#344). 상단 바와 하단 탭을 뺀 자리로 잰다.
 * 휴대폰 가로 화면만 해당하고, 세로 화면과 태블릿은 위아래로 놓는다
 */
internal fun usesTwoPane(width: Dp, height: Dp): Boolean =
    width >= TWO_PANE_MIN_WIDTH && height < TWO_PANE_MAX_HEIGHT

private val TWO_PANE_MIN_WIDTH = 600.dp
private val TWO_PANE_MAX_HEIGHT = 480.dp
