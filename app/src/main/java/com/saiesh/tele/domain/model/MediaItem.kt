package com.saiesh.tele.domain.model

import java.io.Serializable
import java.util.Locale

private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 60 * SECONDS_PER_MINUTE

data class MediaItem(
    val chatId: Long,
    val messageId: Long,
    val date: Int,
    val type: MediaType,
    val title: String,
    val fileId: Int?,
    val thumbnailFileId: Int? = null,
    val thumbnailPath: String? = null,
    val miniThumbnailBytes: ByteArray? = null,
    val thumbnailWidth: Int = 0,
    val thumbnailHeight: Int = 0,
    val durationSeconds: Int = 0,
    val fileSizeBytes: Long = 0,
) : Serializable {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MediaItem) return false
        return chatId == other.chatId &&
            messageId == other.messageId &&
            date == other.date &&
            type == other.type &&
            title == other.title &&
            fileId == other.fileId &&
            thumbnailFileId == other.thumbnailFileId &&
            thumbnailPath == other.thumbnailPath &&
            miniThumbnailBytes.contentEquals(other.miniThumbnailBytes) &&
            thumbnailWidth == other.thumbnailWidth &&
            thumbnailHeight == other.thumbnailHeight &&
            durationSeconds == other.durationSeconds &&
            fileSizeBytes == other.fileSizeBytes
    }

    override fun hashCode(): Int {
        var result = chatId.hashCode()
        result = 31 * result + messageId.hashCode()
        result = 31 * result + date
        result = 31 * result + type.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + (fileId ?: 0)
        result = 31 * result + (thumbnailFileId ?: 0)
        result = 31 * result + (thumbnailPath?.hashCode() ?: 0)
        result = 31 * result + miniThumbnailBytes.contentHashCode()
        result = 31 * result + thumbnailWidth
        result = 31 * result + thumbnailHeight
        result = 31 * result + durationSeconds
        result = 31 * result + fileSizeBytes.hashCode()
        return result
    }

    companion object {
        private const val serialVersionUID: Long = -1912426820707296851L
    }
}

fun formatDuration(totalSeconds: Int): String {
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = (totalSeconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    return String.format(Locale.ROOT, "%02dh%02dm%02ds", hours, minutes, seconds)
}
