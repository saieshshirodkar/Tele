package com.saiesh.tele.data.repository

import com.saiesh.tele.domain.model.MediaItem
import com.saiesh.tele.domain.model.MediaType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PagingTest {
    private fun item(messageId: Long) =
        MediaItem(
            chatId = 42,
            messageId = messageId,
            date = 1_700_000_000,
            type = MediaType.Video,
            title = "clip $messageId",
            fileId = 11,
        )

    @Test
    fun historyCursorContinuesOnPartialBatch() {
        assertEquals(40L, nextHistoryCursor(listOf(100L, 80L, 40L), 100L))
    }

    @Test
    fun historyCursorContinuesOnFullBatch() {
        assertEquals(1L, nextHistoryCursor(listOf(100L, 50L, 1L), 100L))
    }

    @Test
    fun historyCursorStopsOnAnchorOnlyBatch() {
        assertNull(nextHistoryCursor(listOf(100L), 100L))
    }

    @Test
    fun historyCursorStopsOnEmptyBatch() {
        assertNull(nextHistoryCursor(emptyList(), 100L))
    }

    @Test
    fun historyCursorStopsWhenNoProgress() {
        assertNull(nextHistoryCursor(listOf(90L, 100L), 100L))
    }

    @Test
    fun mergeSortsByMessageIdDescendingAndDedupes() {
        val items = listOf(item(5), item(9), item(5), item(7))
        val (page, nextId) = mergeInitialPage(items, limit = 2, hasMoreSignal = false)
        assertEquals(listOf(9L, 7L), page.map { it.messageId })
        assertEquals(7L, nextId)
    }

    @Test
    fun mergeCursorZeroWhenNothingBeyondPage() {
        val (page, nextId) = mergeInitialPage(listOf(item(3), item(2)), limit = 30, hasMoreSignal = false)
        assertEquals(listOf(3L, 2L), page.map { it.messageId })
        assertEquals(0L, nextId)
    }

    @Test
    fun mergeCursorFromSignalWhenPageExactlyFull() {
        val (_, nextId) = mergeInitialPage(listOf(item(3), item(2)), limit = 2, hasMoreSignal = true)
        assertEquals(2L, nextId)
    }

    @Test
    fun mergeCursorZeroWhenPageExactlyFullWithoutSignal() {
        val (_, nextId) = mergeInitialPage(listOf(item(3), item(2)), limit = 2, hasMoreSignal = false)
        assertEquals(0L, nextId)
    }

    @Test
    fun mergeEmptyInput() {
        val (page, nextId) = mergeInitialPage(emptyList(), limit = 30, hasMoreSignal = true)
        assertEquals(emptyList(), page)
        assertEquals(0L, nextId)
    }

    @Test
    fun mergeRejectsNonPositiveLimit() {
        val (page, nextId) = mergeInitialPage(listOf(item(1)), limit = 0, hasMoreSignal = true)
        assertEquals(emptyList(), page)
        assertEquals(0L, nextId)
    }
}
