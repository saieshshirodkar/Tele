package com.saiesh.tele.data.repository

import com.saiesh.tele.core.cache.TeleCache
import com.saiesh.tele.data.mapper.MediaMapper
import com.saiesh.tele.data.tdlib.BOT_USERNAME
import com.saiesh.tele.data.tdlib.FAST_LINK_TIMEOUT_SECONDS
import com.saiesh.tele.data.tdlib.HISTORY_PAGE_SIZE
import com.saiesh.tele.data.tdlib.SEARCH_LIMIT_PER_FILTER
import com.saiesh.tele.data.tdlib.TdLibChatSource
import com.saiesh.tele.data.tdlib.TdLibFileSource
import com.saiesh.tele.data.tdlib.TdLibMediaSource
import com.saiesh.tele.data.tdlib.TdLibMessageSource
import com.saiesh.tele.domain.model.MediaItem
import com.saiesh.tele.domain.model.MediaType
import com.saiesh.tele.domain.model.SAVED_MESSAGES_TITLE
import com.saiesh.tele.domain.model.VideoChatItem
import com.saiesh.tele.domain.repository.TeleRepository
import org.drinkless.tdlib.TdApi
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class TeleRepositoryImpl(
    private val chatSource: TdLibChatSource = TdLibChatSource(),
    private val mediaSource: TdLibMediaSource = TdLibMediaSource(),
    private val fileSource: TdLibFileSource = TdLibFileSource(),
    private val messageSource: TdLibMessageSource = TdLibMessageSource(),
) : TeleRepository {
    private val handlerScheduler = Executors.newSingleThreadScheduledExecutor()

    override fun getCachedSavedMessagesChatId(): Long? = chatSource.getCachedSavedMessagesChatId()

    override fun loadChatsWithVideos(
        limit: Int,
        selectedChatId: Long?,
        onResult: (List<VideoChatItem>, String?) -> Unit,
    ) {
        chatSource.resolveSavedMessagesChat { savedChatId, error ->
            if (savedChatId == null) {
                onResult(emptyList(), error ?: "Saved Messages unavailable")
                return@resolveSavedMessagesChat
            }

            val mainList = TdApi.ChatListMain()
            val filters =
                listOf(
                    TdApi.SearchMessagesFilterVideo(),
                    TdApi.SearchMessagesFilterVideoNote(),
                    TdApi.SearchMessagesFilterAnimation(),
                    TdApi.SearchMessagesFilterDocument(),
                )

            val searchPending = AtomicInteger(filters.size)
            val lock = Any()
            val videoChats = mutableSetOf<Long>()
            var firstError: String? = null

            for (filter in filters) {
                chatSource.searchMessagesAcrossChats(mainList, filter, SEARCH_LIMIT_PER_FILTER) { messages, error ->
                    synchronized(lock) {
                        if (error != null && firstError == null) firstError = error
                        for (msg in messages) {
                            if (MediaMapper.isMessageVideoType(msg)) {
                                videoChats.add(msg.chatId)
                            }
                        }
                        if (searchPending.decrementAndGet() == 0) {
                            val searchError = firstError
                            chatSource.getChatsInOrder(SEARCH_LIMIT_PER_FILTER * 4) { orderedIds, chatsError ->
                                val chatIdsToFetch = mutableListOf(savedChatId)
                                for (id in orderedIds) {
                                    if (id != savedChatId && id in videoChats) {
                                        chatIdsToFetch.add(id)
                                        if (chatIdsToFetch.size >= limit * 2 + 1) break
                                    }
                                }
                                fetchChatTitles(
                                    chatIdsToFetch,
                                    savedChatId,
                                    selectedChatId,
                                    limit,
                                    chatsError ?: searchError,
                                    onResult,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun fetchChatTitles(
        chatIds: List<Long>,
        savedChatId: Long,
        selectedChatId: Long?,
        limit: Int,
        finishError: String?,
        onResult: (List<VideoChatItem>, String?) -> Unit,
    ) {
        if (chatIds.isEmpty()) {
            onResult(emptyList(), finishError)
            return
        }

        val pending = AtomicInteger(chatIds.size)
        val lock = Any()
        val chatMap = mutableMapOf<Long, VideoChatItem>()

        fun finish() {
            TeleCache.saveChatTitles(
                chatMap.filterKeys { it != savedChatId }.mapValues { it.value.title },
            )
            val ordered = mutableListOf<VideoChatItem>()
            chatMap[savedChatId]?.let { ordered.add(it) }
            for (id in chatIds) {
                if (id == savedChatId) continue
                chatMap[id]?.let { ordered.add(it) }
                if (ordered.size >= limit + 1) break
            }
            onResult(ordered, finishError)
        }

        for (chatId in chatIds) {
            if (chatId == savedChatId) {
                val isSelected = selectedChatId == null
                synchronized(lock) {
                    chatMap[chatId] =
                        VideoChatItem(
                            chatId = chatId,
                            title = SAVED_MESSAGES_TITLE,
                            isSavedMessages = true,
                            isSelected = isSelected,
                        )
                }
                if (pending.decrementAndGet() == 0) finish()
                continue
            }

            val cachedTitle = TeleCache.loadChatTitle(chatId)
            if (cachedTitle != null) {
                val isSelected = selectedChatId != null && chatId == selectedChatId
                synchronized(lock) {
                    chatMap[chatId] =
                        VideoChatItem(
                            chatId = chatId,
                            title = cachedTitle,
                            isSavedMessages = false,
                            isSelected = isSelected,
                        )
                }
                if (pending.decrementAndGet() == 0) finish()
                continue
            }

            chatSource.getChat(chatId) { chat, _ ->
                synchronized(lock) {
                    val title =
                        chat?.title ?: run {
                            if (pending.decrementAndGet() == 0) finish()
                            return@getChat
                        }
                    val isSelected = selectedChatId != null && chatId == selectedChatId
                    chatMap[chatId] =
                        VideoChatItem(
                            chatId = chatId,
                            title = title,
                            isSavedMessages = false,
                            isSelected = isSelected,
                        )
                    if (pending.decrementAndGet() == 0) finish()
                }
            }
        }
    }

    override fun loadLatestMediaPaged(
        limit: Int,
        fromMessageId: Long?,
        onResult: (List<MediaItem>, Long, String?) -> Unit,
    ) {
        chatSource.resolveSavedMessagesChat { savedChatId, error ->
            if (savedChatId == null) {
                onResult(emptyList(), 0L, error ?: "Saved Messages unavailable")
                return@resolveSavedMessagesChat
            }
            loadMediaInChat(savedChatId, limit, fromMessageId, onResult)
        }
    }

    override fun loadChatMediaPaged(
        chatId: Long,
        limit: Int,
        fromMessageId: Long?,
        onResult: (List<MediaItem>, Long, String?) -> Unit,
    ) {
        loadMediaInChat(chatId, limit, fromMessageId, onResult)
    }

    private fun loadMediaInChat(
        chatId: Long,
        limit: Int,
        fromMessageId: Long?,
        onResult: (List<MediaItem>, Long, String?) -> Unit,
    ) {
        if (fromMessageId != null && fromMessageId != 0L) {
            loadMediaPageViaHistory(chatId, limit, fromMessageId, onResult)
        } else {
            loadMediaInitial(chatId, limit, onResult)
        }
    }

    private fun loadMediaInitial(
        chatId: Long,
        limit: Int,
        onResult: (List<MediaItem>, Long, String?) -> Unit,
    ) {
        val filters =
            listOf(
                TdApi.SearchMessagesFilterVideo(),
                TdApi.SearchMessagesFilterVideoNote(),
                TdApi.SearchMessagesFilterAnimation(),
                TdApi.SearchMessagesFilterDocument(),
            )

        if (limit <= 0) {
            onResult(emptyList(), 0L, "Invalid page size")
            return
        }

        val pending = AtomicInteger(filters.size)
        val lock = Any()
        val collected = mutableListOf<MediaItem>()
        var firstError: String? = null
        var hasMoreSignal = false

        for (filter in filters) {
            mediaSource.searchChatMessages(chatId, filter, limit * 3, null) { messages, nextFromMessageId, error ->
                synchronized(lock) {
                    if (error != null && firstError == null) firstError = error
                    if (nextFromMessageId != 0L) hasMoreSignal = true
                    for (msg in messages) {
                        val item = MediaMapper.mapMessage(msg)
                        if (item != null && item.type == MediaType.Video) {
                            collected.add(item)
                        }
                    }
                    if (pending.decrementAndGet() == 0) {
                        if (collected.isEmpty() && firstError != null) {
                            onResult(emptyList(), 0L, firstError)
                        } else {
                            val (page, nextId) = mergeInitialPage(collected, limit, hasMoreSignal)
                            onResult(page, nextId, null)
                        }
                    }
                }
            }
        }
    }

    private fun loadMediaPageViaHistory(
        chatId: Long,
        limit: Int,
        fromMessageId: Long,
        onResult: (List<MediaItem>, Long, String?) -> Unit,
    ) {
        if (limit <= 0) {
            onResult(emptyList(), 0L, "Invalid page size")
            return
        }

        val accumulated = mutableListOf<MediaItem>()
        var lastBatchLastId = fromMessageId

        fun fetchBatch(fromId: Long) {
            mediaSource.getChatHistory(chatId, fromId, HISTORY_PAGE_SIZE) { messages, error ->
                if (error != null) {
                    if (accumulated.isEmpty()) {
                        onResult(emptyList(), 0L, error)
                    } else {
                        onResult(accumulated.take(limit), lastBatchLastId, error)
                    }
                    return@getChatHistory
                }
                val batchIds = messages.map { it.id }
                val trimmed =
                    if (messages.firstOrNull()?.id == fromId) {
                        messages.drop(1)
                    } else {
                        messages
                    }
                val seen = accumulated.mapTo(mutableSetOf()) { it.messageId }
                for (msg in trimmed) {
                    val item = MediaMapper.mapMessage(msg) ?: continue
                    if (item.type == MediaType.Video && seen.add(item.messageId)) {
                        accumulated.add(item)
                    }
                }
                if (accumulated.size >= limit) {
                    onResult(accumulated.take(limit), accumulated[limit - 1].messageId, null)
                    return@getChatHistory
                }
                val cursor = nextHistoryCursor(batchIds, fromId)
                if (cursor == null) {
                    onResult(accumulated.take(limit), 0L, null)
                } else {
                    lastBatchLastId = cursor
                    fetchBatch(cursor)
                }
            }
        }

        fetchBatch(fromMessageId)
    }

    override fun deleteMessage(
        chatId: Long,
        messageId: Long,
        onResult: (String?) -> Unit,
    ) {
        messageSource.deleteMessages(chatId, longArrayOf(messageId), onResult)
    }

    override fun fetchThumbnailPath(
        fileId: Int,
        onResult: (String?) -> Unit,
    ) {
        fileSource.downloadThumbnail(fileId, onResult)
    }

    override fun requestFastLink(
        item: MediaItem,
        onResult: (String?, String?) -> Unit,
    ) {
        messageSource.requestFastLink(
            BOT_USERNAME,
            item.chatId,
            item.messageId,
            handlerScheduler,
            FAST_LINK_TIMEOUT_SECONDS,
            onResult,
        )
    }

    override fun shutdown() {
        handlerScheduler.shutdown()
        fileSource.shutdown()
        messageSource.clearPendingFastLinks()
        chatSource.clearCache()
    }
}
