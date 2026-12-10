package com.saiesh.tele.data.repository

import com.saiesh.tele.domain.model.MediaItem

internal fun nextHistoryCursor(
    batchIds: List<Long>,
    fromMessageId: Long,
): Long? {
    val last = batchIds.lastOrNull() ?: return null
    return if (last == fromMessageId) null else last
}

internal fun mergeInitialPage(
    items: List<MediaItem>,
    limit: Int,
    hasMoreSignal: Boolean,
): Pair<List<MediaItem>, Long> {
    if (limit <= 0) return emptyList<MediaItem>() to 0L
    val sorted =
        items
            .distinctBy { it.chatId to it.messageId }
            .sortedByDescending { it.messageId }
    val page = sorted.take(limit)
    val hasMore = sorted.size > limit || hasMoreSignal
    val nextId = if (hasMore && page.isNotEmpty()) page.last().messageId else 0L
    return page to nextId
}
