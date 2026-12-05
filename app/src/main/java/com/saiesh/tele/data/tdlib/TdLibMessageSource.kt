package com.saiesh.tele.data.tdlib

import com.saiesh.tele.core.tdlib.TdLibClient
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap

class TdLibMessageSource(
    private val client: Client = TdLibClient.client,
) {
    private val pendingFastLinks = ConcurrentHashMap<Pair<Long, Long>, Boolean>()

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
        handlerScheduler: java.util.concurrent.ScheduledExecutorService,
        timeoutSeconds: Long,
        onResult: (String?, String?) -> Unit,
    ) {
        val key = chatId to messageId
        if (pendingFastLinks.putIfAbsent(key, true) != null) {
            onResult(null, "Already requesting link for this item")
            return
        }

        client.send(TdApi.SearchPublicChat(botUsername)) { chatResult ->
            val botChat = chatResult as? TdApi.Chat
            if (botChat == null) {
                pendingFastLinks.remove(key)
                val error = (chatResult as? TdApi.Error)?.message ?: "Bot chat not found"
                onResult(null, error)
                return@send
            }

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
                    pendingFastLinks.remove(key)
                    val error = (forwardResult as? TdApi.Error)?.message ?: "Failed to forward"
                    onResult(null, error)
                    return@send
                }

                val completed =
                    java.util.concurrent.atomic
                        .AtomicBoolean(false)
                var timeoutFuture: java.util.concurrent.ScheduledFuture<*>? = null
                lateinit var updateHandler: (TdApi.Object?) -> Unit

                updateHandler = updateHandler@{ update ->
                    if (completed.get()) return@updateHandler
                    val newMsg = (update as? TdApi.UpdateNewMessage)?.message ?: return@updateHandler
                    if (newMsg.chatId != botChat.id) return@updateHandler
                    val text = (newMsg.content as? TdApi.MessageText)?.text?.text ?: return@updateHandler
                    val replyTo = newMsg.replyTo as? TdApi.MessageReplyToMessage
                    if (replyTo?.messageId != forwarded.id) return@updateHandler
                    val link = extractFastLink(text) ?: return@updateHandler
                    if (completed.compareAndSet(false, true)) {
                        pendingFastLinks.remove(key)
                        timeoutFuture?.cancel(false)
                        TdLibClient.removeUpdateHandler(updateHandler)
                        onResult(link, null)
                    }
                }

                timeoutFuture =
                    handlerScheduler.schedule({
                        if (completed.compareAndSet(false, true)) {
                            pendingFastLinks.remove(key)
                            TdLibClient.removeUpdateHandler(updateHandler)
                            onResult(null, "Bot did not respond in time")
                        }
                    }, timeoutSeconds, java.util.concurrent.TimeUnit.SECONDS)
                TdLibClient.addUpdateHandler(updateHandler)
            }
        }
    }

    private fun extractFastLink(text: String): String? {
        val regex = "https?://\\S+".toRegex()
        val fastLine =
            text
                .lineSequence()
                .firstOrNull { it.contains("Download Link:", ignoreCase = true) }
        if (fastLine != null) {
            regex
                .find(fastLine)
                ?.value
                ?.trimEnd('.', ',', ')', ']', '>')
                ?.let { return it }
        }
        val downloadLine =
            text
                .lineSequence()
                .firstOrNull { it.contains("Download", ignoreCase = true) && it.contains("http") }
        if (downloadLine != null) {
            regex
                .find(downloadLine)
                ?.value
                ?.trimEnd('.', ',', ')', ']', '>')
                ?.let { return it }
        }
        return regex.find(text)?.value?.trimEnd('.', ',', ')', ']', '>')
    }

    fun clearPendingFastLinks() {
        pendingFastLinks.clear()
    }
}
