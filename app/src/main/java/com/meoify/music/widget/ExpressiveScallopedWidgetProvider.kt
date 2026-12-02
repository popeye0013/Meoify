package com.meoify.music.widget

import android.os.Bundle
import com.meoify.music.R

/** Material 3 Expressive widget with scalloped flower artwork frame and tactile pills. */
class ExpressiveScallopedWidgetProvider : BaseMusicWidgetProvider() {
    override val artShape: ArtShape = ArtShape.SCALLOPED_FLOWER
    override val artSizePx: Int = 320
    override val hasProgressBar: Boolean = true

    override fun layoutForOptions(options: Bundle): Int = R.layout.widget_expressive_scalloped
}
