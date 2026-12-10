package com.saiesh.tele.domain.model

import java.io.Serializable

const val SAVED_MESSAGES_TITLE = "Saved Messages"

data class VideoChatItem(
    val chatId: Long,
    val title: String,
    val isSavedMessages: Boolean,
    val isSelected: Boolean = false,
) : Serializable {
    companion object {
        private const val serialVersionUID: Long = 1884871243306707738L
    }
}
