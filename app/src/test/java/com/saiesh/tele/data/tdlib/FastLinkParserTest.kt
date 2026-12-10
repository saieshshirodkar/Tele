package com.saiesh.tele.data.tdlib

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FastLinkParserTest {
    private val currentBotReply =
        """
        The.Mentalist.S03E10.720p.WEB-DL.x264.350MB-PaHe.in.mkv
        Size : 350.62 MiB

        Download link 👇(Tap to copy) | Expires in 24hrs

        Link: https://f2l.reaperzclub.dpdns.org/xp16mt9?hash=AgADfw&dl=1
        """.trimIndent()

    @Test
    fun readsCurrentBotReply() {
        assertEquals(
            "https://f2l.reaperzclub.dpdns.org/xp16mt9?hash=AgADfw&dl=1",
            extractFastLink(currentBotReply),
        )
    }

    @Test
    fun prefersLinkLineOverOtherUrls() {
        assertEquals("https://x/y", extractFastLink("Join https://t.me/chat\nLink: https://x/y"))
    }

    @Test
    fun stripsTrailingPunctuation() {
        assertEquals("https://x/y", extractFastLink("Download Link: https://x/y."))
        assertEquals("https://x/y", extractFastLink("Link: https://x/y)"))
    }

    @Test
    fun acceptsOldAndUppercaseLabels() {
        assertEquals("https://x/y", extractFastLink("DOWNLOAD LINK: https://x/y"))
        assertEquals("https://x/y", extractFastLink("Download here: https://x/y"))
    }

    @Test
    fun returnsNullWithoutUrl() {
        assertNull(extractFastLink("Download link unavailable"))
    }

    @Test
    fun stripsMarkdownWrapping() {
        assertEquals("https://x/y", extractFastLink("Link: **https://x/y**"))
        assertEquals("https://x/y", extractFastLink("Link: `https://x/y`"))
    }

    @Test
    fun acceptsUppercaseScheme() {
        assertEquals("HTTPS://x/y", extractFastLink("Link: HTTPS://x/y"))
    }
}
