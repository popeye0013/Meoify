package com.meoify.music.widget

import android.os.Bundle
import com.meoify.music.R

/** Classic Pixel Squircle & Pill 4x2 widget with dynamic Monet pastel palette. */
class PixelSquircleWidgetProvider : BaseMusicWidgetProvider() {
    override val artShape: ArtShape = ArtShape.SQUIRCLE
    override val artSizePx: Int = 320
    override val hasProgressBar: Boolean = false

    override fun layoutForOptions(options: Bundle): Int = R.layout.widget_pixel_squircle
}
