package com.namhs.cashnote.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** PIN 해시: salt, 확인, 원문 미저장 (#150) */
class PinHasherTest {
    // 실제 반복 횟수는 테스트에 느려 줄인다. 방식은 같다
    private val hasher = PinHasher(iterations = 1_000)

    @Test
    fun hash_samePin_differsBySalt() {
        val first = hasher.hash("1234")
        val second = hasher.hash("1234")

        assertFalse(first.salt.contentEquals(second.salt))
        assertFalse(first.hash.contentEquals(second.hash))
    }

    @Test
    fun hash_recordsAlgorithmAndIterations() {
        val hashed = hasher.hash("1234")

        assertEquals(PinHasher.ALGORITHM, hashed.algorithm)
        assertEquals(1_000, hashed.iterations)
        assertEquals(32, hashed.hash.size)
        assertEquals(16, hashed.salt.size)
    }

    @Test
    fun verify_correctPin() {
        assertTrue(hasher.verify("1234", hasher.hash("1234")))
    }

    @Test
    fun verify_wrongPin() {
        val hashed = hasher.hash("1234")

        listOf("1235", "0000", "123", "12345", "").forEach { pin ->
            assertFalse(pin, hasher.verify(pin, hashed))
        }
    }

    @Test
    fun verify_usesStoredIterations() {
        // 기본 반복 횟수를 바꾼 뒤에도 예전 해시를 확인할 수 있다
        val old = PinHasher(iterations = 500).hash("1234")

        assertTrue(hasher.verify("1234", old))
    }

    @Test
    fun verify_unknownAlgorithm_fails() {
        val hashed = hasher.hash("1234")
        val other = PinHash(hashed.hash, hashed.salt, hashed.iterations, algorithm = "MD5")

        assertFalse(hasher.verify("1234", other))
    }

    @Test
    fun hash_doesNotContainPin() {
        val hashed = hasher.hash("1234")

        assertNotEquals("1234", String(hashed.hash, Charsets.ISO_8859_1))
        assertFalse(String(hashed.hash, Charsets.ISO_8859_1).contains("1234"))
    }

    @Test
    fun defaultIterations_isNotTooSmall() {
        assertTrue(PinHasher.DEFAULT_ITERATIONS >= 10_000)
    }
}
