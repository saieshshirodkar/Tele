package com.saiesh.tele.core.cache

import android.content.Context
import android.util.Log
import com.saiesh.tele.domain.model.MediaItem
import com.saiesh.tele.domain.model.VideoChatItem
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ObjectInputStream
import java.io.ObjectOutputStream

private const val MEDIA_CACHE_TTL_MS = 7 * 24 * 60 * 60 * 1000L
private const val TAG = "TeleCache"

object TeleCache {
    private var cacheDir: File? = null
    private val lock = Any()
    private var titlesCache: MutableMap<Long, String>? = null

    fun init(context: Context) {
        val dir = File(context.cacheDir, "tele_cache")
        dir.mkdirs()
        synchronized(lock) { cacheDir = dir }
        dir
            .listFiles()
            ?.filter { it.name.startsWith("media_") && System.currentTimeMillis() - it.lastModified() > MEDIA_CACHE_TTL_MS }
            ?.forEach { it.delete() }
    }

    fun saveVideoChats(chats: List<VideoChatItem>) {
        writeObject("sidebar.dat", chats)
    }

    fun loadVideoChats(): List<VideoChatItem>? {
        val file = cacheFile("sidebar.dat") ?: return null
        if (!file.exists()) return null
        return readObject(file)
    }

    fun saveMediaItems(
        items: List<MediaItem>,
        chatKey: String,
    ) {
        writeObject("media_${sanitizeCacheKey(chatKey)}.dat", items)
    }

    fun loadMediaItems(chatKey: String): List<MediaItem>? {
        val file = cacheFile("media_${sanitizeCacheKey(chatKey)}.dat") ?: return null
        if (!file.exists()) return null
        if (System.currentTimeMillis() - file.lastModified() > MEDIA_CACHE_TTL_MS) {
            file.delete()
            return null
        }
        return readObject(file)
    }

    fun saveChatTitles(titles: Map<Long, String>) {
        if (titles.isEmpty()) return
        synchronized(lock) {
            val all = titlesLocked().toMutableMap()
            all.putAll(titles)
            titlesCache = all
            writeObjectLocked("chat_titles.dat", all)
        }
    }

    fun loadChatTitle(chatId: Long): String? = synchronized(lock) { titlesLocked()[chatId] }

    fun saveSavedMessagesChatId(chatId: Long) {
        writeObject("saved_chat_id.dat", chatId)
    }

    fun loadSavedMessagesChatId(): Long? {
        val file = cacheFile("saved_chat_id.dat") ?: return null
        if (!file.exists()) return null
        return readObject(file)
    }

    fun saveMeId(userId: Long) {
        writeObject("me_id.dat", userId)
    }

    fun loadMeId(): Long? {
        val file = cacheFile("me_id.dat") ?: return null
        if (!file.exists()) return null
        return readObject(file)
    }

    private fun titlesLocked(): MutableMap<Long, String> {
        titlesCache?.let { return it }
        val file = cacheFile("chat_titles.dat")
        val loaded: MutableMap<Long, String> =
            if (file != null && file.exists()) {
                readObject<Map<Long, String>>(file)?.toMutableMap() ?: mutableMapOf()
            } else {
                mutableMapOf()
            }
        titlesCache = loaded
        return loaded
    }

    private fun cacheFile(name: String): File? = synchronized(lock) { cacheDir }?.let { File(it, name) }

    private fun writeObject(
        name: String,
        obj: Any,
    ) {
        synchronized(lock) { writeObjectLocked(name, obj) }
    }

    private fun writeObjectLocked(
        name: String,
        obj: Any,
    ) {
        val dir = cacheDir ?: return
        try {
            val bytes = serialize(obj)
            val temp = File(dir, "$name.tmp")
            temp.writeBytes(bytes)
            val target = File(dir, name)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "cache write failed: $name", e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> readObject(file: File): T? =
        try {
            deserialize<T>(file.readBytes())
        } catch (e: Exception) {
            Log.w(TAG, "cache read failed: ${file.name}", e)
            null
        }

    private fun serialize(obj: Any): ByteArray {
        ByteArrayOutputStream().use { baos ->
            ObjectOutputStream(baos).use { oos ->
                oos.writeObject(obj)
            }
            return baos.toByteArray()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> deserialize(bytes: ByteArray): T {
        ByteArrayInputStream(bytes).use { bais ->
            ObjectInputStream(bais).use { ois ->
                return ois.readObject() as T
            }
        }
    }
}

internal fun sanitizeCacheKey(chatKey: String): String {
    val cleaned =
        chatKey
            .map { if (it.isLetterOrDigit() || it == '-' || it == '_') it else '_' }
            .joinToString("")
            .take(64)
    return cleaned.ifEmpty { "x" }
}
