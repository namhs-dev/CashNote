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

/** 단어 잇기 문자(U+2060). 보이지 않고 폭도 없으며, 앞뒤 글자 사이에서 줄이 바뀌지 않게 한다 */
internal val WORD_JOINER = Char(0x2060)

/**
 * 글자 사이 어디에서도 줄이 바뀌지 않는 한 덩어리로 만든다. 공백은 줄바꿈 없는 공백으로 바꾸고,
 * 글자 사이에 [WORD_JOINER]를 넣는다.
 *
 * Android는 한글을 음절 사이에서도 줄을 바꿀 수 있는 글자로 보므로, [withNoBreakSpaces]만으로는
 * "계좌이체"가 "계좌이" / "체"처럼 단어 중간에서 끊길 수 있다. 짧은 이름·라벨에만 쓴다.
 * 덩어리가 한 줄보다 길면 Android가 덩어리 안에서 강제로 줄을 바꾼다.
 */
internal fun String.withNoLineBreaks(): String {
    val chars = withNoBreakSpaces()
    if (chars.length < 2) return chars
    return buildString {
        chars.forEachIndexed { index, char ->
            append(char)
            // 서로게이트 쌍(이모지 등) 가운데에는 넣지 않는다
            val isLast = index == chars.lastIndex
            if (!isLast && !char.isHighSurrogate()) append(WORD_JOINER)
        }
    }
}

/**
 * 띄어쓰기에서만 줄이 바뀌게 한다. 단어마다 [withNoLineBreaks]로 묶고, 단어 사이의 보통 공백은 남긴다 (#227).
 *
 * Android는 한글을 음절 사이에서도 줄을 바꿔 "…찾아 기" / "록 대기로"처럼 단어 중간에서 끊길 수 있다.
 * 여러 줄인 안내 문장에 쓴다. 보이지 않는 문자가 들어가므로 스크린리더에는 원래 문장을 따로 준다.
 */
internal fun String.withLineBreaksOnlyAtSpaces(): String =
    split(' ').joinToString(" ") { it.withNoLineBreaks() }
