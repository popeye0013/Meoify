package com.meoify.music.widget

import android.os.Bundle
import com.meoify.music.R

/** Sleek #141414 dark-mode compact player with bottom-edge progress bar. */
class CompactDarkWidgetProvider : BaseMusicWidgetProvider() {
    override val artShape: ArtShape = ArtShape.SQUIRCLE
    override val artSizePx: Int = 180
    override val hasProgressBar: Boolean = true

    override fun layoutForOptions(options: Bundle): Int = R.layout.widget_compact_dark
}
