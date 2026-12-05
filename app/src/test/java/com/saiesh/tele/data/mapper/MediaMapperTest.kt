package com.saiesh.tele.data.mapper

import com.saiesh.tele.domain.model.MediaType
import org.drinkless.tdlib.TdApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MediaMapperTest {
    private fun message(content: TdApi.MessageContent) =
        TdApi.Message().apply {
            id = 7
            chatId = 42
            date = 1_700_000_000
            this.content = content
        }

    private fun videoContent(title: String? = null) =
        TdApi.MessageVideo().apply {
            video =
                TdApi.Video().apply {
                    video =
                        TdApi.File().apply {
                            id = 11
                            size = 500
                        }
                    fileName = "clip.mp4"
                    duration = 90
                }
            caption = TdApi.FormattedText().apply { text = title.orEmpty() }
        }

    private fun documentContent(
        name: String,
        mime: String,
    ) = TdApi.MessageDocument().apply {
        document =
            TdApi.Document().apply {
                fileName = name
                mimeType = mime
                document = TdApi.File().apply { id = 12 }
            }
    }

    private fun animationContent() =
        TdApi.MessageAnimation().apply {
            animation =
                TdApi.Animation().apply {
                    animation = TdApi.File().apply { id = 13 }
                    fileName = "clip.gif"
                    duration = 5
                }
        }

    @Test
    fun mapsVideoWithCaption() {
        val item = MediaMapper.mapMessage(message(videoContent("My clip")))
        assertEquals(MediaType.Video, item?.type)
        assertEquals("My clip", item?.title)
        assertEquals(11, item?.fileId)
        assertEquals(90, item?.durationSeconds)
        assertEquals(500L, item?.fileSizeBytes)
        assertEquals(42L, item?.chatId)
        assertEquals(7L, item?.messageId)
    }

    @Test
    fun fallsBackToFileNames() {
        assertEquals("clip.mp4", MediaMapper.mapMessage(message(videoContent()))?.title)
    }

    @Test
    fun mapsVideoDocumentsByMimeAndExtension() {
        assertEquals(MediaType.Video, MediaMapper.mapMessage(message(documentContent("clip.bin", "video/mkv")))?.type)
        assertEquals(
            MediaType.Video,
            MediaMapper.mapMessage(message(documentContent("clip.mkv", "application/octet-stream")))?.type,
        )
        assertNull(MediaMapper.mapMessage(message(documentContent("notes.txt", "text/plain"))))
    }

    @Test
    fun mapsAnimation() {
        assertEquals(MediaType.Video, MediaMapper.mapMessage(message(animationContent()))?.type)
    }

    @Test
    fun skipsPhotoAndText() {
        assertNull(MediaMapper.mapMessage(message(TdApi.MessagePhoto().apply { photo = TdApi.Photo() })))
        assertNull(MediaMapper.mapMessage(message(TdApi.MessageText())))
    }

    @Test
    fun videoTypeAgreesWithMapper() {
        val contents =
            listOf(
                videoContent(),
                documentContent("clip.mkv", "application/octet-stream"),
                animationContent(),
                TdApi.MessagePhoto().apply { photo = TdApi.Photo() },
                TdApi.MessageText(),
            )
        contents.forEach { content ->
            val message = message(content)
            assertEquals(MediaMapper.isMessageVideoType(message), MediaMapper.mapMessage(message)?.type == MediaType.Video)
        }
    }
}
