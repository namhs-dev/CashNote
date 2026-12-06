package com.namhs.cashnote.presentation.component

/** 줄바꿈 없는 공백(U+00A0). 이 공백에서는 줄이 바뀌지 않는다 */
internal val NO_BREAK_SPACE = Char(0x00A0)

/**
 * 공백을 줄바꿈 없는 공백으로 바꿔 한 덩어리로 만든다.
 *
 * "2026. 12. 4."처럼 공백이 든 날짜가 큰 글꼴에서 "2026. 12." / "4."로 끊기지 않게 할 때 쓴다.
 * 덩어리가 한 줄보다 길면 Android가 덩어리 안에서 강제로 줄을 바꾼다.
 */
internal fun String.withNoBreakSpaces(): String = replace(' ', NO_BREAK_SPACE)
