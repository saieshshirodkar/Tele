package com.saiesh.tele.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals

class MediaItemTest {
    @Test
    fun formatsDuration() {
        assertEquals("00h00m00s", formatDuration(0))
        assertEquals("00h00m59s", formatDuration(59))
        assertEquals("00h01m00s", formatDuration(60))
        assertEquals("00h59m59s", formatDuration(3599))
        assertEquals("01h00m00s", formatDuration(3600))
        assertEquals("25h01m01s", formatDuration(90_061))
    }
}
