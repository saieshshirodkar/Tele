package com.saiesh.tele.presentation.media

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.saiesh.tele.core.cache.TeleCache
import com.saiesh.tele.core.tdlib.TdLibClient
import com.saiesh.tele.data.mapper.MediaMapper
import com.saiesh.tele.data.repository.TeleRepositoryImpl
import com.saiesh.tele.domain.model.MediaItem
import com.saiesh.tele.domain.model.MediaUiState
import com.saiesh.tele.domain.model.SAVED_MESSAGES_TITLE
import com.saiesh.tele.domain.repository.TeleRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap

private const val THUMB_FLUSH_DELAY_MS = 250L

class MediaViewModel(
    private val repository: TeleRepository = TeleRepositoryImpl(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {
    private val _uiState = MutableStateFlow(MediaUiState())
    val uiState: StateFlow<MediaUiState> = _uiState.asStateFlow()
    private val _events = Channel<String>(Channel.BUFFERED)
    val events: Flow<String> = _events.receiveAsFlow()
    private val pageSize = 30

    @Volatile private var isInitialized = false

    @Volatile private var loadGeneration = 0

    @Volatile private var sidebarGeneration = 0

    private val thumbInFlight = ConcurrentHashMap<Pair<Long, Long>, Boolean>()
    private val pendingThumbPaths = ConcurrentHashMap<Pair<Long, Long>, String>()
    private var thumbFlushJob: Job? = null

    private fun isMessageInSelectedChat(chatId: Long): Boolean {
        val state = _uiState.value
        return if (state.isSavedMessagesSelected) {
            repository.getCachedSavedMessagesChatId() == chatId
        } else {
            chatId == state.selectedChatId
        }
    }

    private var sidebarRefreshJob: Job? = null

    private val newMessageHandler: (TdApi.UpdateNewMessage) -> Unit = { update ->
        val message = update.message
        if (MediaMapper.isMessageVideoType(message)) {
            val chatInSidebar = _uiState.value.videoChats.any { it.chatId == message.chatId }
            if (!chatInSidebar) {
                triggerSidebarRefresh()
            }
            if (isMessageInSelectedChat(message.chatId)) {
                val item = MediaMapper.mapMessage(message)
                item?.let { newItem ->
                    _uiState.update { current ->
                        val exists = current.items.any { it.chatId == newItem.chatId && it.messageId == newItem.messageId }
                        if (exists) {
                            current
                        } else {
                            current.copy(items = listOf(newItem) + current.items)
                        }
                    }
                    fetchThumbnails(listOf(item))
                }
            }
        }
    }

    private val deleteMessageHandler: (TdApi.UpdateDeleteMessages) -> Unit = { update ->
        if (update.isPermanent) {
            val inSelected = isMessageInSelectedChat(update.chatId)
            if (inSelected) {
                _uiState.update { current ->
                    current.copy(
                        items =
                            current.items.filterNot {
                                it.chatId == update.chatId && update.messageIds.contains(it.messageId)
                            },
                    )
                }
            }
            triggerSidebarRefresh()
        }
    }

    private val chatUpdateHandler: (TdApi.Object?) -> Unit = { update ->
        when (update) {
            is TdApi.UpdateNewChat,
            is TdApi.UpdateChatAddedToList,
            is TdApi.UpdateChatRemovedFromList,
            -> triggerSidebarRefresh()
        }
    }

    private fun triggerSidebarRefresh() {
        sidebarRefreshJob?.cancel()
        sidebarRefreshJob =
            viewModelScope.launch {
                delay(500)
                loadVideoChats()
            }
    }

    init {
        TdLibClient.addNewMessageHandler(newMessageHandler)
        TdLibClient.addDeleteMessageHandler(deleteMessageHandler)
        TdLibClient.addUpdateHandler(chatUpdateHandler)
    }

    fun initialize() {
        if (isInitialized) return
        isInitialized = true
        loadCachedData()
        loadVideoChats()
        refresh()
    }

    private fun loadCachedData() {
        viewModelScope.launch(ioDispatcher) {
            val cachedChats = TeleCache.loadVideoChats()
            val cachedItems = TeleCache.loadMediaItems("saved")
            if (cachedChats != null || cachedItems != null) {
                _uiState.update {
                    it.copy(
                        videoChats = cachedChats ?: it.videoChats,
                        items = cachedItems ?: it.items,
                    )
                }
            }
        }
    }

    override fun onCleared() {
        TdLibClient.removeNewMessageHandler(newMessageHandler)
        TdLibClient.removeDeleteMessageHandler(deleteMessageHandler)
        TdLibClient.removeUpdateHandler(chatUpdateHandler)
        repository.shutdown()
    }

    private fun sendError(message: String) {
        viewModelScope.launch { _events.send(message) }
    }

    fun refresh() {
        _uiState.update {
            it.copy(
                isLoading = true,
                isLoadingMore = false,
                selectedChatTitle = SAVED_MESSAGES_TITLE,
                selectedChatId = null,
                isSavedMessagesSelected = true,
                hasMore = true,
                nextFromMessageId = 0L,
            )
        }
        val generation = ++loadGeneration
        repository.loadLatestMediaPaged(pageSize, null) { items, nextFromMessageId, error ->
            if (generation != loadGeneration) return@loadLatestMediaPaged
            _uiState.update { current ->
                current.copy(
                    items = items,
                    isLoading = false,
                    hasMore = nextFromMessageId != 0L,
                    nextFromMessageId = nextFromMessageId,
                )
            }
            error?.let(::sendError)
            if (error == null) {
                saveMediaCache(items, "saved")
            }
            fetchThumbnails(items)
        }
    }

    fun load() {
        _uiState.update {
            it.copy(
                isSavedMessagesSelected = true,
                selectedChatId = null,
                selectedChatTitle = SAVED_MESSAGES_TITLE,
            )
        }
        updateSidebarSelection()
        refresh()
    }

    fun loadChat(
        chatId: Long,
        title: String,
    ) {
        val chatKey = chatId.toString()
        _uiState.update {
            it.copy(
                isLoading = true,
                isLoadingMore = false,
                selectedChatTitle = title,
                selectedChatId = chatId,
                isSavedMessagesSelected = false,
                hasMore = true,
                nextFromMessageId = 0L,
            )
        }
        updateSidebarSelection()
        val generation = ++loadGeneration
        viewModelScope.launch(ioDispatcher) {
            val cachedItems = TeleCache.loadMediaItems(chatKey)
            if (cachedItems != null && generation == loadGeneration) {
                _uiState.update { it.copy(items = cachedItems) }
            }
        }
        repository.loadChatMediaPaged(chatId, pageSize, null) { items, nextFromMessageId, error ->
            if (generation != loadGeneration) return@loadChatMediaPaged
            _uiState.update { current ->
                current.copy(
                    items = items,
                    isLoading = false,
                    hasMore = nextFromMessageId != 0L,
                    nextFromMessageId = nextFromMessageId,
                )
            }
            error?.let(::sendError)
            if (error == null) {
                saveMediaCache(items, chatKey)
            }
            fetchThumbnails(items)
        }
    }

    fun loadMoreIfNeeded() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore || state.items.isEmpty()) return
        val nextFromMessageId = state.nextFromMessageId
        if (nextFromMessageId == 0L) {
            _uiState.update { it.copy(hasMore = false, isLoadingMore = false) }
            return
        }
        val generation = loadGeneration
        _uiState.update { it.copy(isLoadingMore = true) }
        if (state.isSavedMessagesSelected) {
            repository.loadLatestMediaPaged(pageSize, nextFromMessageId) { items, nextFromId, error ->
                val current = _uiState.value
                if (generation != loadGeneration || !current.isLoadingMore) return@loadLatestMediaPaged
                handleLoadMore(items, nextFromId, error)
            }
        } else {
            val chatId = state.selectedChatId ?: return
            repository.loadChatMediaPaged(chatId, pageSize, nextFromMessageId) { items, nextFromId, error ->
                val current = _uiState.value
                if (generation != loadGeneration || !current.isLoadingMore) return@loadChatMediaPaged
                handleLoadMore(items, nextFromId, error)
            }
        }
    }

    private fun handleLoadMore(
        items: List<MediaItem>,
        nextFromMessageId: Long,
        error: String?,
    ) {
        _uiState.update { current ->
            val merged = (current.items + items).distinctBy { it.chatId to it.messageId }
            current.copy(
                items = merged,
                isLoadingMore = false,
                hasMore = if (error != null) current.hasMore else nextFromMessageId != 0L,
                nextFromMessageId = if (error != null) current.nextFromMessageId else nextFromMessageId,
            )
        }
        error?.let(::sendError)
        if (items.isNotEmpty()) {
            fetchThumbnails(items)
        }
    }

    private fun fetchThumbnails(items: List<MediaItem>) {
        for (item in items) {
            requestThumbnail(item)
        }
    }

    private fun requestThumbnail(item: MediaItem) {
        val fileId = item.thumbnailFileId ?: return
        if (!item.thumbnailPath.isNullOrBlank()) return
        val key = item.chatId to item.messageId
        if (thumbInFlight.putIfAbsent(key, true) != null) return
        repository.fetchThumbnailPath(fileId) { path ->
            thumbInFlight.remove(key)
            if (!path.isNullOrBlank()) {
                pendingThumbPaths[key] = path
                viewModelScope.launch { scheduleThumbFlush() }
            }
        }
    }

    private fun scheduleThumbFlush() {
        thumbFlushJob?.cancel()
        thumbFlushJob =
            viewModelScope.launch {
                delay(THUMB_FLUSH_DELAY_MS)
                if (pendingThumbPaths.isEmpty()) return@launch
                val paths = HashMap(pendingThumbPaths)
                for (key in paths.keys) {
                    pendingThumbPaths.remove(key)
                }
                _uiState.update { current ->
                    current.copy(
                        items =
                            current.items.map { item ->
                                val path = paths[item.chatId to item.messageId]
                                if (path != null) item.copy(thumbnailPath = path) else item
                            },
                    )
                }
            }
    }

    private fun saveMediaCache(
        items: List<MediaItem>,
        chatKey: String,
    ) {
        viewModelScope.launch(ioDispatcher) {
            TeleCache.saveMediaItems(items, chatKey)
        }
    }

    private fun updateSidebarSelection() {
        val selectedId = if (_uiState.value.isSavedMessagesSelected) null else _uiState.value.selectedChatId
        _uiState.update { current ->
            val updated =
                current.videoChats.map { chat ->
                    val isSelected = if (selectedId != null) chat.chatId == selectedId else chat.isSavedMessages
                    chat.copy(isSelected = isSelected)
                }
            current.copy(videoChats = updated)
        }
    }

    private fun loadVideoChats() {
        val generation = ++sidebarGeneration
        val selectedId = if (_uiState.value.isSavedMessagesSelected) null else _uiState.value.selectedChatId
        _uiState.update { current ->
            val updated =
                current.videoChats.map { chat ->
                    val isSelected = if (selectedId != null) chat.chatId == selectedId else chat.isSavedMessages
                    chat.copy(isSelected = isSelected)
                }
            current.copy(videoChats = updated, isSidebarLoading = true)
        }
        repository.loadChatsWithVideos(15, selectedId) { chats, error ->
            if (generation != sidebarGeneration) return@loadChatsWithVideos
            _uiState.update { current ->
                current.copy(
                    videoChats = chats,
                    isSidebarLoading = false,
                )
            }
            error?.let(::sendError)
            if (error == null) {
                viewModelScope.launch(ioDispatcher) {
                    TeleCache.saveVideoChats(chats)
                }
            }
        }
    }

    fun requestFastLink(
        item: MediaItem,
        onResult: (String?, String?) -> Unit,
    ) {
        repository.requestFastLink(item, onResult)
    }

    fun deleteMediaItem(
        item: MediaItem,
        onResult: (String?) -> Unit,
    ) {
        repository.deleteMessage(item.chatId, item.messageId) { error ->
            if (error != null) {
                sendError(error)
                onResult(error)
            } else {
                _uiState.update { current ->
                    current.copy(items = current.items.filterNot { it.chatId == item.chatId && it.messageId == item.messageId })
                }
                onResult(null)
            }
        }
    }

    fun onItemFocused(item: MediaItem) {
        requestThumbnail(item)
    }
}
