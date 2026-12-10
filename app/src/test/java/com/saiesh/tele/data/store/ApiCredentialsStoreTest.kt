package com.saiesh.tele.data.store

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ApiCredentialsStoreTest {
    private fun reversed(value: String): String = value.reversed()

    @Test
    fun roundTripsThroughEncoding() {
        val encoded = encodeValue("12345", ::reversed)
        assertTrue(encoded.startsWith("v1:"))
        assertEquals("12345", decodeValue(encoded, ::reversed))
    }

    @Test
    fun legacyPlaintextPassesThrough() {
        assertEquals("12345", decodeValue("12345", ::reversed))
    }

    @Test
    fun nullStaysNull() {
        assertNull(decodeValue(null, ::reversed))
    }

    @Test
    fun decryptionFailureReturnsNull() {
        assertNull(decodeValue("v1:garbage", { null }))
    }
}
