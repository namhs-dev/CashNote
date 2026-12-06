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
}
