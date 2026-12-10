package com.saiesh.tele.data.tdlib

import com.saiesh.tele.core.tdlib.TdLibClient
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class TdLibMessageSource(
    private val client: Client = TdLibClient.client,
) {
    private class PendingFastLink(
        val onResult: (String?, String?) -> Unit,
    ) {
        val completed = AtomicBoolean(false)

        @Volatile var forwardedId: Long? = null

        @Volatile var botChatId: Long? = null

        @Volatile var handler: ((TdApi.Object?) -> Unit)? = null

        @Volatile var timeoutFuture: ScheduledFuture<*>? = null
    }

    private val pendingFastLinks = ConcurrentHashMap<Pair<Long, Long>, PendingFastLink>()

    fun deleteMessages(
        chatId: Long,
        messageIds: LongArray,
        onResult: (String?) -> Unit,
    ) {
        client.send(TdApi.DeleteMessages(chatId, messageIds, false)) { result ->
            when (result) {
                is TdApi.Ok -> onResult(null)
                is TdApi.Error -> onResult(result.message)
                else -> onResult("Failed to delete message")
            }
        }
    }

    fun requestFastLink(
        botUsername: String,
        chatId: Long,
        messageId: Long,
        handlerScheduler: ScheduledExecutorService,
        timeoutSeconds: Long,
        onResult: (String?, String?) -> Unit,
    ) {
        val key = chatId to messageId
        val pending = PendingFastLink(onResult)
        if (pendingFastLinks.putIfAbsent(key, pending) != null) {
            onResult(null, "Already requesting link for this item")
            return
        }

        fun finish(
            link: String?,
            error: String?,
        ) = finishPending(key, pending, link, error)

        try {
            pending.timeoutFuture =
                handlerScheduler.schedule(
                    { finish(null, "Bot did not respond in time") },
                    timeoutSeconds,
                    TimeUnit.SECONDS,
                )
        } catch (e: RejectedExecutionException) {
            finish(null, "Bot did not respond in time")
            return
        }

        val handler: (TdApi.Object?) -> Unit =
            handler@{ update ->
                if (pending.completed.get()) return@handler
                val forwardedId = pending.forwardedId ?: return@handler
                val newMsg = (update as? TdApi.UpdateNewMessage)?.message ?: return@handler
                if (newMsg.chatId != pending.botChatId) return@handler
                val text = (newMsg.content as? TdApi.MessageText)?.text?.text ?: return@handler
                val replyTo = newMsg.replyTo as? TdApi.MessageReplyToMessage
                if (replyTo?.messageId != forwardedId) return@handler
                val link = extractFastLink(text) ?: return@handler
                finish(link, null)
            }
        pending.handler = handler
        TdLibClient.addUpdateHandler(handler)

        client.send(TdApi.SearchPublicChat(botUsername)) { chatResult ->
            val botChat = chatResult as? TdApi.Chat
            if (botChat == null) {
                val error = (chatResult as? TdApi.Error)?.message ?: "Bot chat not found"
                finish(null, error)
                return@send
            }
            pending.botChatId = botChat.id
            if (pending.completed.get()) return@send

            val forwardRequest =
                TdApi.ForwardMessages(
                    botChat.id,
                    null,
                    chatId,
                    longArrayOf(messageId),
                    null,
                    true,
                    true,
                )
            client.send(forwardRequest) { forwardResult ->
                val forwarded = (forwardResult as? TdApi.Messages)?.messages?.firstOrNull()
                if (forwarded == null) {
                    val error = (forwardResult as? TdApi.Error)?.message ?: "Failed to forward"
                    finish(null, error)
                    return@send
                }
                pending.forwardedId = forwarded.id
            }
        }
    }

    private fun finishPending(
        key: Pair<Long, Long>,
        pending: PendingFastLink,
        link: String?,
        error: String?,
    ) {
        if (!pending.completed.compareAndSet(false, true)) return
        pendingFastLinks.remove(key, pending)
        pending.handler?.let { TdLibClient.removeUpdateHandler(it) }
        pending.timeoutFuture?.cancel(false)
        pending.onResult(link, error)
    }

    fun clearPendingFastLinks() {
        val pendings = pendingFastLinks.entries.toList()
        pendings.forEach { (key, pending) -> finishPending(key, pending, null, "Request cancelled") }
    }
}

private val fastLinkRegex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
private val fastLinkTrailing = charArrayOf('.', ',', ')', ']', '>', '*', '_', '`', '\'', '"')

internal fun extractFastLink(text: String): String? {
    fun clean(line: String): String? =
        fastLinkRegex
            .find(line)
            ?.value
            ?.trimEnd(*fastLinkTrailing)
            ?.takeIf { it.isNotEmpty() }

    text
        .lineSequence()
        .firstOrNull { it.contains("Link:", ignoreCase = true) }
        ?.let { clean(it) }
        ?.let { return it }
    text
        .lineSequence()
        .firstOrNull { it.contains("Download", ignoreCase = true) && it.contains("http", ignoreCase = true) }
        ?.let { clean(it) }
        ?.let { return it }
    return clean(text)
}
