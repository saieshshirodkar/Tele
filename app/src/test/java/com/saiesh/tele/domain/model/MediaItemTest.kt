package com.saiesh.tele.domain.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class MediaItemTest {
    private fun sample(
        mini: ByteArray? = byteArrayOf(1, 2, 3),
        thumbnailPath: String? = null,
    ) = MediaItem(
        chatId = 42,
        messageId = 7,
        date = 1_700_000_000,
        type = MediaType.Video,
        title = "clip",
        fileId = 11,
        thumbnailPath = thumbnailPath,
        miniThumbnailBytes = mini,
    )

    @Test
    fun equalityUsesByteArrayContent() {
        val a = sample()
        val b = sample()
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
    }

    @Test
    fun inequalityOnDifferentBytesAndPath() {
        assertNotEquals(sample(), sample(mini = byteArrayOf(1, 2, 4)))
        assertNotEquals(sample(), sample(mini = null))
        assertNotEquals(sample(), sample(thumbnailPath = "/tmp/thumb.jpg"))
    }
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
