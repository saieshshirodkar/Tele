package com.saiesh.tele.data.tdlib

import com.saiesh.tele.core.cache.TeleCache
import com.saiesh.tele.core.tdlib.TdLibClient
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi

class TdLibChatSource(
    private val client: Client = TdLibClient.client,
) {
    @Volatile private var cachedMeId: Long? = null

    @Volatile private var cachedSavedMessagesChatId: Long? = null

    private val resolveLock = Any()
    private var resolveWaiters: MutableList<(Long?, String?) -> Unit>? = null

    init {
        cachedSavedMessagesChatId = TeleCache.loadSavedMessagesChatId()
        cachedMeId = TeleCache.loadMeId()
    }

    fun getCachedSavedMessagesChatId(): Long? = cachedSavedMessagesChatId

    fun resolveSavedMessagesChat(onResult: (Long?, String?) -> Unit) {
        val cached = cachedSavedMessagesChatId
        if (cached != null) {
            onResult(cached, null)
            return
        }

        val isFirst =
            synchronized(resolveLock) {
                val existing = resolveWaiters
                if (existing != null) {
                    existing.add(onResult)
                    false
                } else {
                    resolveWaiters = mutableListOf(onResult)
                    true
                }
            }
        if (!isFirst) return

        fun finish(
            chatId: Long?,
            error: String?,
        ) {
            val waiters =
                synchronized(resolveLock) {
                    val taken = resolveWaiters
                    resolveWaiters = null
                    taken
                } ?: return
            waiters.forEach { it(chatId, error) }
        }

        fun createChat(userId: Long) {
            client.send(TdApi.CreatePrivateChat(userId, false)) { result ->
                when (result) {
                    is TdApi.Chat -> {
                        cachedSavedMessagesChatId = result.id
                        finish(result.id, null)
                        TeleCache.saveSavedMessagesChatId(result.id)
                    }

                    is TdApi.Error -> {
                        finish(null, result.message)
                    }

                    else -> {
                        finish(null, "Failed to open Saved Messages")
                    }
                }
            }
        }

        val cachedUser = cachedMeId
        if (cachedUser != null) {
            createChat(cachedUser)
            return
        }

        client.send(TdApi.GetMe()) { result ->
            when (result) {
                is TdApi.User -> {
                    cachedMeId = result.id
                    TeleCache.saveMeId(result.id)
                    createChat(result.id)
                }

                is TdApi.Error -> {
                    finish(null, result.message)
                }

                else -> {
                    finish(null, "Failed to load user")
                }
            }
        }
    }

    fun getChat(
        chatId: Long,
        onResult: (TdApi.Chat?, String?) -> Unit,
    ) {
        client.send(TdApi.GetChat(chatId)) { result ->
            when (result) {
                is TdApi.Chat -> onResult(result, null)
                is TdApi.Error -> onResult(null, result.message)
                else -> onResult(null, "Unexpected response")
            }
        }
    }

    fun getChatsInOrder(
        limit: Int,
        onResult: (List<Long>, String?) -> Unit,
    ) {
        client.send(TdApi.GetChats(TdApi.ChatListMain(), limit)) { result ->
            when (result) {
                is TdApi.Chats -> onResult(result.chatIds?.toList().orEmpty(), null)
                is TdApi.Error -> onResult(emptyList(), result.message)
                else -> onResult(emptyList(), "Unexpected response")
            }
        }
    }

    fun searchMessagesAcrossChats(
        chatList: TdApi.ChatList?,
        filter: TdApi.SearchMessagesFilter,
        limit: Int,
        onResult: (List<TdApi.Message>, String?) -> Unit,
    ) {
        val query =
            TdApi.SearchMessages(
                chatList ?: TdApi.ChatListMain(),
                "",
                "",
                limit,
                filter,
                null,
                0,
                0,
            )
        client.send(query) { result ->
            when (result) {
                is TdApi.FoundMessages -> {
                    onResult(result.messages?.toList().orEmpty(), null)
                }

                is TdApi.Error -> {
                    onResult(emptyList(), result.message)
                }

                else -> {
                    onResult(emptyList(), "Unexpected response")
                }
            }
        }
    }

    fun clearCache() {
        cachedMeId = null
        cachedSavedMessagesChatId = null
    }
}
