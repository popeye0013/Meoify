package com.meoify.music.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.meoify.music.R
import com.meoify.music.playback.PlayerUiState

/** Responsive Material 3 widget adapting across 2x2, 3x2, and 4x1 home screen grids. */
class ResponsiveGridWidgetProvider : BaseMusicWidgetProvider() {
    override val artShape: ArtShape = ArtShape.CIRCLE
    override val artSizePx: Int = 256
    override val hasProgressBar: Boolean = false

    override fun layoutForOptions(options: Bundle): Int {
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        return when (MusicWidgetSupport.resolveResponsiveSize(minW, minH)) {
            ResponsiveLayoutSize.COMPACT_4X1 -> R.layout.widget_responsive_4x1
            ResponsiveLayoutSize.SQUARE_2X2 -> R.layout.widget_responsive_2x2
            ResponsiveLayoutSize.WIDE_3X2 -> R.layout.widget_responsive_3x2
        }
    }

    override fun buildRemoteViews(
        context: Context,
        mgr: AppWidgetManager,
        appWidgetId: Int,
        state: PlayerUiState,
        artwork: Bitmap?,
    ): RemoteViews {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val view4x1 = createBoundView(context, R.layout.widget_responsive_4x1, state, artwork, hasProgress = false)
            val view2x2 = createBoundView(context, R.layout.widget_responsive_2x2, state, artwork, hasProgress = false)
            val view3x2 = createBoundView(context, R.layout.widget_responsive_3x2, state, artwork, hasProgress = true)
            return RemoteViews(
                mapOf(
                    SizeF(220f, 56f) to view4x1,
                    SizeF(120f, 110f) to view2x2,
                    SizeF(210f, 110f) to view3x2,
                ),
            )
        }
        val layoutRes = layoutForOptions(mgr.getAppWidgetOptions(appWidgetId))
        return createBoundView(
            context = context,
            layoutRes = layoutRes,
            state = state,
            artwork = artwork,
            hasProgress = layoutRes == R.layout.widget_responsive_3x2,
        )
    }

    private fun createBoundView(
        context: Context,
        layoutRes: Int,
        state: PlayerUiState,
        artwork: Bitmap?,
        hasProgress: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutRes)
        MusicWidgetSupport.bindPlaybackViews(
            context = context,
            views = views,
            providerClass = javaClass,
            state = state,
            artwork = artwork,
            artShape = artShape,
            artSizePx = artSizePx,
            hasProgressBar = hasProgress,
        )
        return views
    }
}
