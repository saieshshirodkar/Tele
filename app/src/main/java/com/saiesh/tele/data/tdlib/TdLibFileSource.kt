package com.saiesh.tele.data.tdlib

import com.saiesh.tele.core.tdlib.TdLibClient
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val DOWNLOAD_TIMEOUT_SECONDS = 30L
private const val THUMBNAIL_DOWNLOAD_PRIORITY = 32

class TdLibFileSource(
    private val client: Client = TdLibClient.client,
) {
    private val pendingDownloads = ConcurrentHashMap<Int, MutableList<(String?) -> Unit>>()
    private val pendingLock = Any()
    private val scheduler = Executors.newSingleThreadScheduledExecutor()

    fun downloadThumbnail(
        fileId: Int,
        onResult: (String?) -> Unit,
    ) {
        val isFirst =
            synchronized(pendingLock) {
                val existing = pendingDownloads[fileId]
                if (existing != null) {
                    existing.add(onResult)
                    false
                } else {
                    pendingDownloads[fileId] = mutableListOf(onResult)
                    true
                }
            }
        if (!isFirst) return

        fun dispatch(path: String?) {
            val cbs = synchronized(pendingLock) { pendingDownloads.remove(fileId) } ?: return
            for (cb in cbs) cb(path)
        }

        client.send(TdApi.GetFile(fileId)) { result ->
            if (result is TdApi.Error) {
                dispatch(null)
                return@send
            }
            val file =
                result as? TdApi.File ?: run {
                    dispatch(null)
                    return@send
                }
            val local = file.local
            val existing = local?.path?.takeIf { it.isNotBlank() && local.isDownloadingCompleted }
            if (existing != null) {
                dispatch(existing)
                return@send
            }

            val completed = AtomicBoolean(false)
            lateinit var updateHandler: (TdApi.Object?) -> Unit
            var timeoutFuture: ScheduledFuture<*>? = null

            fun cleanup(path: String?) {
                TdLibClient.removeUpdateHandler(updateHandler)
                timeoutFuture?.cancel(false)
                dispatch(path)
            }

            updateHandler = updateHandler@{ update ->
                if (completed.get()) return@updateHandler
                val updateFile = update as? TdApi.UpdateFile ?: return@updateHandler
                if (updateFile.file.id != fileId) return@updateHandler
                val path =
                    updateFile.file.local
                        ?.path
                        ?.takeIf { it.isNotBlank() }
                val isReady = updateFile.file.local?.isDownloadingCompleted == true
                if (path != null && isReady && completed.compareAndSet(false, true)) {
                    cleanup(path)
                }
            }

            TdLibClient.addUpdateHandler(updateHandler)
            timeoutFuture =
                scheduler.schedule({
                    if (completed.compareAndSet(false, true)) {
                        client.send(TdApi.CancelDownloadFile(fileId, true)) {}
                        cleanup(null)
                    }
                }, DOWNLOAD_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            client.send(TdApi.DownloadFile(fileId, THUMBNAIL_DOWNLOAD_PRIORITY, 0, 0, true)) { downloadResult ->
                when (downloadResult) {
                    is TdApi.File -> {
                        val path = downloadResult.local?.path?.takeIf { it.isNotBlank() }
                        val ready = downloadResult.local?.isDownloadingCompleted == true
                        if (ready && path != null && completed.compareAndSet(false, true)) {
                            cleanup(path)
                        }
                    }

                    is TdApi.Error -> {
                        if (completed.compareAndSet(false, true)) {
                            cleanup(null)
                        }
                    }
                }
            }
        }
    }

    fun clearPending() {
        synchronized(pendingLock) { pendingDownloads.clear() }
        scheduler.shutdownNow()
    }
}
