package com.meoify.music

import com.meoify.music.data.model.StreamDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamDetailsTest {

    @Test
    fun streamSummaryIncludesCodecAndBitrate() {
        val details = StreamDetails(
            source = "YouTube Music",
            codec = "opus",
            bitrateKbps = 128,
        )
        assertTrue(details.summary.contains("YouTube Music"))
        assertTrue(details.summary.contains("opus"))
        assertTrue(details.summary.contains("128 kbps"))
    }

    @Test
    fun offlineCopyUsesItsOwnSource() {
        val details = StreamDetails(source = "Downloaded")
        assertEquals("Downloaded", details.summary)
    }
}
