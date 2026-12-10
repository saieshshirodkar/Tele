package com.saiesh.tele.data.tdlib

import com.saiesh.tele.core.tdlib.TdLibClient
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val DOWNLOAD_TIMEOUT_SECONDS = 30L
private const val THUMBNAIL_DOWNLOAD_PRIORITY = 32

class TdLibFileSource(
    private val client: Client = TdLibClient.client,
) {
    private class PendingDownload {
        val callbacks = mutableListOf<(String?) -> Unit>()
        val completed = AtomicBoolean(false)

        @Volatile var handler: ((TdApi.Object?) -> Unit)? = null

        @Volatile var timeoutFuture: ScheduledFuture<*>? = null
    }

    private val pendingDownloads = ConcurrentHashMap<Int, PendingDownload>()
    private val pendingLock = Any()
    private val scheduler = Executors.newSingleThreadScheduledExecutor()

    fun downloadThumbnail(
        fileId: Int,
        onResult: (String?) -> Unit,
    ) {
        val created = PendingDownload()
        val existing =
            synchronized(pendingLock) {
                val current = pendingDownloads[fileId]
                if (current != null) {
                    current.callbacks.add(onResult)
                    current
                } else {
                    created.callbacks.add(onResult)
                    pendingDownloads[fileId] = created
                    null
                }
            }
        if (existing != null) return
        val target = created

        fun finish(path: String?) {
            if (!target.completed.compareAndSet(false, true)) return
            val callbacks =
                synchronized(pendingLock) {
                    pendingDownloads.remove(fileId, target)
                    val taken = target.callbacks.toList()
                    target.callbacks.clear()
                    taken
                }
            target.handler?.let { TdLibClient.removeUpdateHandler(it) }
            target.timeoutFuture?.cancel(false)
            callbacks.forEach { it(path) }
        }

        try {
            target.timeoutFuture =
                scheduler.schedule(
                    {
                        if (target.completed.compareAndSet(false, true)) {
                            client.send(TdApi.CancelDownloadFile(fileId, true)) {}
                            val callbacks =
                                synchronized(pendingLock) {
                                    pendingDownloads.remove(fileId, target)
                                    val taken = target.callbacks.toList()
                                    target.callbacks.clear()
                                    taken
                                }
                            target.handler?.let { TdLibClient.removeUpdateHandler(it) }
                            callbacks.forEach { it(null) }
                        }
                    },
                    DOWNLOAD_TIMEOUT_SECONDS,
                    TimeUnit.SECONDS,
                )
        } catch (e: RejectedExecutionException) {
            finish(null)
            return
        }

        val handler: (TdApi.Object?) -> Unit =
            handler@{ update ->
                if (target.completed.get()) return@handler
                val updateFile = update as? TdApi.UpdateFile ?: return@handler
                if (updateFile.file.id != fileId) return@handler
                val path =
                    updateFile.file.local
                        ?.path
                        ?.takeIf { it.isNotBlank() }
                val isReady = updateFile.file.local?.isDownloadingCompleted == true
                if (path != null && isReady) {
                    finish(path)
                }
            }
        target.handler = handler
        TdLibClient.addUpdateHandler(handler)

        client.send(TdApi.GetFile(fileId)) { result ->
            if (result is TdApi.Error) {
                finish(null)
                return@send
            }
            val file =
                result as? TdApi.File ?: run {
                    finish(null)
                    return@send
                }
            val local = file.local
            val existingPath =
                local?.path?.takeIf { it.isNotBlank() && local.isDownloadingCompleted }
            if (existingPath != null) {
                finish(existingPath)
                return@send
            }
            if (target.completed.get()) return@send

            client.send(TdApi.DownloadFile(fileId, THUMBNAIL_DOWNLOAD_PRIORITY, 0, 0, true)) { downloadResult ->
                when (downloadResult) {
                    is TdApi.File -> {
                        val path = downloadResult.local?.path?.takeIf { it.isNotBlank() }
                        val ready = downloadResult.local?.isDownloadingCompleted == true
                        if (ready && path != null) {
                            finish(path)
                        }
                    }

                    is TdApi.Error -> {
                        finish(null)
                    }

                    else -> {
                        Unit
                    }
                }
            }
        }
    }

    fun clearPending() {
        val targets =
            synchronized(pendingLock) {
                val taken = pendingDownloads.values.toList()
                pendingDownloads.clear()
                taken
            }
        targets.forEach { target ->
            if (target.completed.compareAndSet(false, true)) {
                target.handler?.let { TdLibClient.removeUpdateHandler(it) }
                target.timeoutFuture?.cancel(false)
                val callbacks =
                    synchronized(pendingLock) {
                        val taken = target.callbacks.toList()
                        target.callbacks.clear()
                        taken
                    }
                callbacks.forEach { it(null) }
            }
        }
    }

    fun shutdown() {
        clearPending()
        scheduler.shutdownNow()
    }
}
