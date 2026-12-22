package com.namhs.cashnote.presentation.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class TextWrapTest {
    @Test
    fun spaces_becomeNoBreakSpaces() {
        val result = "2026. 12. 4.".withNoBreakSpaces()

        assertFalse(result.contains(' '))
        assertEquals("2026.${NO_BREAK_SPACE}12.${NO_BREAK_SPACE}4.", result)
    }

    @Test
    fun noSpaces_staysTheSame() {
        assertEquals("1,321원", "1,321원".withNoBreakSpaces())
    }

    @Test
    fun noBreakSpaces_stayTheSame() {
        val text = "저장${NO_BREAK_SPACE}당시"

        assertEquals(text, text.withNoBreakSpaces())
    }

    // 글자 사이에서도 줄이 바뀌지 않게 (#132)

    @Test
    fun noLineBreaks_joinsEveryCharacter() {
        val j = WORD_JOINER

        assertEquals("계${j}좌${j}이${j}체", "계좌이체".withNoLineBreaks())
    }

    @Test
    fun noLineBreaks_alsoReplacesSpaces() {
        val j = WORD_JOINER

        assertEquals("매${j}월${j}$NO_BREAK_SPACE${j}5${j}일", "매월 5일".withNoLineBreaks())
    }

    @Test
    fun noLineBreaks_shortTextStaysTheSame() {
        assertEquals("", "".withNoLineBreaks())
        assertEquals("가", "가".withNoLineBreaks())
    }

    @Test
    fun noLineBreaks_keepsSurrogatePairsTogether() {
        val result = "a😀b".withNoLineBreaks()

        assertEquals("a$WORD_JOINER😀${WORD_JOINER}b", result)
    }

    @Test
    fun noLineBreaks_lookTheSameWithoutJoiners() {
        // 보이는 글자는 같다(잇기 문자만 빼면 줄바꿈 없는 공백 처리한 원문)
        assertEquals(
            "주거·통신".withNoBreakSpaces(),
            "주거·통신".withNoLineBreaks().filterNot { it == WORD_JOINER }
        )
    }

    @Test
    fun lineBreaksOnlyAtSpaces_keepsSpacesAndJoinsWords() {
        val words = "금액을 찾아 기록".withLineBreaksOnlyAtSpaces().split(' ')

        // 단어 사이 공백은 보통 공백으로 남아 그곳에서만 줄이 바뀐다
        assertEquals(
            listOf("금액을", "찾아", "기록"),
            words.map { word -> word.filterNot { it == WORD_JOINER } }
        )
        // 단어 안에는 잇기 문자가 들어가 음절 사이에서 끊기지 않는다
        assertEquals("기" + WORD_JOINER + "록", words.last())
    }
}
