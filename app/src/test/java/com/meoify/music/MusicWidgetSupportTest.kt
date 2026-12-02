package com.meoify.music

import com.meoify.music.playback.PlayerUiState
import com.meoify.music.widget.MusicWidgetSupport
import com.meoify.music.widget.ResponsiveLayoutSize
import org.junit.Assert.assertEquals
import org.junit.Test

class MusicWidgetSupportTest {

    @Test
    fun testResolveResponsiveSizeBuckets() {
        // 4x1 horizontal strip (short height)
        assertEquals(
            ResponsiveLayoutSize.COMPACT_4X1,
            MusicWidgetSupport.resolveResponsiveSize(minWidthDp = 250, minHeightDp = 64),
        )
        // 2x2 square
        assertEquals(
            ResponsiveLayoutSize.SQUARE_2X2,
            MusicWidgetSupport.resolveResponsiveSize(minWidthDp = 140, minHeightDp = 140),
        )
        // 3x2 / 4x2 wider card
        assertEquals(
            ResponsiveLayoutSize.WIDE_3X2,
            MusicWidgetSupport.resolveResponsiveSize(minWidthDp = 230, minHeightDp = 140),
        )
    }

    @Test
    fun testProgressPermilleBounds() {
        assertEquals(0, MusicWidgetSupport.progressPermille(PlayerUiState(positionMs = 10_000, durationMs = 0)))
        assertEquals(500, MusicWidgetSupport.progressPermille(PlayerUiState(positionMs = 60_000, durationMs = 120_000)))
        assertEquals(1000, MusicWidgetSupport.progressPermille(PlayerUiState(positionMs = 150_000, durationMs = 120_000)))
    }
}
