package com.saiesh.tele.core.cache

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class TeleCacheTest {
    @Test
    fun keepsSafeKeysUnchanged() {
        assertEquals("saved", sanitizeCacheKey("saved"))
        assertEquals("-100123_456", sanitizeCacheKey("-100123_456"))
    }

    @Test
    fun replacesUnsafeCharacters() {
        assertEquals("a_b_c", sanitizeCacheKey("a/b.c"))
        assertEquals("___", sanitizeCacheKey("../"))
    }

    @Test
    fun emptyFallsBackAndLongKeysTruncate() {
        assertEquals("x", sanitizeCacheKey(""))
        assertEquals(64, sanitizeCacheKey("a".repeat(100)).length)
        assertFalse(sanitizeCacheKey("../../etc/passwd").contains('/'))
    }
}
