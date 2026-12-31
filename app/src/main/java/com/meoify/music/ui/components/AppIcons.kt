package com.meoify.music.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom 24dp rounded-corner outlined icons crafted for Meoify's navigation
 * bar and playback controls so every stroke shares soft round caps, joins,
 * and generous corner radii.
 */
object MeoifyIcons {

    private val strokeBrush = SolidColor(Color.Black)

    val Feed: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeoifyFeed",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Soft rounded house body
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.6f, 10.7f)
                quadTo(3.6f, 9.5f, 4.6f, 8.7f)
                lineTo(10.6f, 3.9f)
                quadTo(12f, 2.8f, 13.4f, 3.9f)
                lineTo(19.4f, 8.7f)
                quadTo(20.4f, 9.5f, 20.4f, 10.7f)
                lineTo(20.4f, 17.6f)
                quadTo(20.4f, 20.4f, 17.6f, 20.4f)
                lineTo(6.4f, 20.4f)
                quadTo(3.6f, 20.4f, 3.6f, 17.6f)
                close()
            }
            // Curved doorway arch
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.4f, 20.4f)
                lineTo(9.4f, 15.6f)
                quadTo(9.4f, 13.3f, 12f, 13.3f)
                quadTo(14.6f, 13.3f, 14.6f, 15.6f)
                lineTo(14.6f, 20.4f)
            }
        }.build()
    }

    val Stats: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeoifyStats",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Left short rounded bar
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                roundedRect(3.4f, 12.2f, 7.6f, 20.0f, 1.8f)
            }
            // Center tall rounded bar
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                roundedRect(9.9f, 4.0f, 14.1f, 20.0f, 1.8f)
            }
            // Right medium rounded bar
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                roundedRect(16.4f, 8.6f, 20.6f, 20.0f, 1.8f)
            }
        }.build()
    }

    val Library: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeoifyLibrary",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Rounded back shelf frame
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.6f, 7.6f)
                lineTo(3.6f, 16.9f)
                quadTo(3.6f, 20.4f, 7.1f, 20.4f)
                lineTo(16.4f, 20.4f)
            }
            // Front rounded collection card
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                roundedRect(7.1f, 3.6f, 20.4f, 16.9f, 3.2f)
            }
            // Soft outlined music note inside
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Stem + flag
                moveTo(14.3f, 12.1f)
                lineTo(14.3f, 7.4f)
                lineTo(16.7f, 8.0f)
                // Note head circle (centered at 12.6, 12.2, r = 1.7)
                moveTo(14.3f, 12.2f)
                arcTo(1.7f, 1.7f, 0f, true, true, 10.9f, 12.2f)
                arcTo(1.7f, 1.7f, 0f, true, true, 14.3f, 12.2f)
            }
        }.build()
    }

    val Search: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeoifySearch",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Smooth circular lens
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(17.6f, 10.8f)
                arcTo(6.8f, 6.8f, 0f, true, true, 4.0f, 10.8f)
                arcTo(6.8f, 6.8f, 0f, true, true, 17.6f, 10.8f)
            }
            // Soft rounded handle
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.95f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(15.9f, 15.9f)
                lineTo(20.1f, 20.1f)
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeoifyPause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Left outlined rounded pill bar
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.NonZero,
            ) {
                roundedRect(6.0f, 4.6f, 10.3f, 19.4f, 2.15f)
            }
            // Right outlined rounded pill bar
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathFillType = PathFillType.NonZero,
            ) {
                roundedRect(13.7f, 4.6f, 18.0f, 19.4f, 2.15f)
            }
        }.build()
    }

    val PlayArrow: ImageVector by lazy {
        ImageVector.Builder(
            name = "MeoifyPlay",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // Outlined rounded play triangle with smooth curved vertices
            path(
                fill = null,
                stroke = strokeBrush,
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.8f, 6.7f)
                quadTo(6.8f, 4.4f, 8.9f, 5.5f)
                lineTo(18.4f, 10.7f)
                quadTo(20.5f, 11.9f, 18.4f, 13.1f)
                lineTo(8.9f, 18.3f)
                quadTo(6.8f, 19.5f, 6.8f, 17.2f)
                close()
            }
        }.build()
    }

    private fun icon(
        name: String,
        strokeWidth: Float = 1.9f,
        block: PathBuilder.() -> Unit,
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(
            fill = null,
            stroke = strokeBrush,
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }.build()

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx + r, cy)
        arcTo(r, r, 0f, true, true, cx - r, cy)
        arcTo(r, r, 0f, true, true, cx + r, cy)
    }

    val Share: ImageVector by lazy {
        icon("MeoifyShare") {
            circle(17.5f, 5.5f, 2.5f)
            circle(6.5f, 12f, 2.5f)
            circle(17.5f, 18.5f, 2.5f)
            moveTo(8.7f, 10.7f); lineTo(15.3f, 6.8f)
            moveTo(8.7f, 13.3f); lineTo(15.3f, 17.2f)
        }
    }

    val Download: ImageVector by lazy {
        icon("MeoifyDownload") {
            moveTo(12f, 4.0f); lineTo(12f, 14.5f)
            moveTo(7.8f, 10.8f); lineTo(12f, 15.0f); lineTo(16.2f, 10.8f)
            moveTo(4.5f, 16.5f); lineTo(4.5f, 17.8f)
            quadTo(4.5f, 20.0f, 6.7f, 20.0f)
            lineTo(17.3f, 20.0f)
            quadTo(19.5f, 20.0f, 19.5f, 17.8f)
            lineTo(19.5f, 16.5f)
        }
    }

    val OfflinePin: ImageVector by lazy {
        icon("MeoifyOfflinePin") {
            circle(12f, 12f, 8.6f)
            moveTo(8.5f, 11.4f); lineTo(10.8f, 13.7f); lineTo(15.6f, 8.9f)
            moveTo(8.5f, 16.3f); lineTo(15.5f, 16.3f)
        }
    }

    val Delete: ImageVector by lazy {
        icon("MeoifyDelete") {
            moveTo(4.5f, 7.0f); lineTo(19.5f, 7.0f)
            moveTo(9.0f, 7.0f); lineTo(9.0f, 5.2f)
            quadTo(9.0f, 4.0f, 10.2f, 4.0f)
            lineTo(13.8f, 4.0f)
            quadTo(15.0f, 4.0f, 15.0f, 5.2f)
            lineTo(15.0f, 7.0f)
            moveTo(6.5f, 7.0f); lineTo(7.2f, 17.6f)
            quadTo(7.4f, 20.0f, 9.8f, 20.0f)
            lineTo(14.2f, 20.0f)
            quadTo(16.6f, 20.0f, 16.8f, 17.6f)
            lineTo(17.5f, 7.0f)
            moveTo(10.2f, 11.2f); lineTo(10.4f, 16.2f)
            moveTo(13.8f, 11.2f); lineTo(13.6f, 16.2f)
        }
    }

    val Edit: ImageVector by lazy {
        icon("MeoifyEdit") {
            moveTo(4.5f, 19.5f); lineTo(5.6f, 15.1f)
            lineTo(15.4f, 5.3f)
            quadTo(16.8f, 3.9f, 18.2f, 5.3f)
            lineTo(18.7f, 5.8f)
            quadTo(20.1f, 7.2f, 18.7f, 8.6f)
            lineTo(8.9f, 18.4f)
            close()
            moveTo(13.8f, 6.9f); lineTo(17.1f, 10.2f)
        }
    }

    val Refresh: ImageVector by lazy {
        icon("MeoifyRefresh") {
            moveTo(19.5f, 12.0f)
            arcTo(7.5f, 7.5f, 0f, true, true, 17.0f, 6.4f)
            moveTo(19.5f, 4.5f); lineTo(19.5f, 8.5f); lineTo(15.5f, 8.5f)
        }
    }

    val Close: ImageVector by lazy {
        icon("MeoifyClose", 2.0f) {
            moveTo(6.2f, 6.2f); lineTo(17.8f, 17.8f)
            moveTo(17.8f, 6.2f); lineTo(6.2f, 17.8f)
        }
    }

    val Add: ImageVector by lazy {
        icon("MeoifyAdd", 2.0f) {
            moveTo(12f, 5.0f); lineTo(12f, 19.0f)
            moveTo(5.0f, 12f); lineTo(19.0f, 12f)
        }
    }

    val Check: ImageVector by lazy {
        icon("MeoifyCheck", 2.1f) {
            moveTo(5.0f, 12.4f); lineTo(9.8f, 17.2f); lineTo(19.0f, 7.0f)
        }
    }

    val CheckCircle: ImageVector by lazy {
        icon("MeoifyCheckCircle") {
            circle(12f, 12f, 8.6f)
            moveTo(8.3f, 12.2f); lineTo(10.8f, 14.7f); lineTo(15.8f, 9.5f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        icon("MeoifyArrowBack", 2.0f) {
            moveTo(19.2f, 12f); lineTo(5.0f, 12f)
            moveTo(10.8f, 6.2f); lineTo(5.0f, 12f); lineTo(10.8f, 17.8f)
        }
    }

    val KeyboardArrowDown: ImageVector by lazy {
        icon("MeoifyArrowDown", 2.0f) {
            moveTo(6.2f, 9.2f); lineTo(12f, 15.0f); lineTo(17.8f, 9.2f)
        }
    }

    val KeyboardArrowUp: ImageVector by lazy {
        icon("MeoifyArrowUp", 2.0f) {
            moveTo(6.2f, 14.8f); lineTo(12f, 9.0f); lineTo(17.8f, 14.8f)
        }
    }

    val KeyboardArrowRight: ImageVector by lazy {
        icon("MeoifyArrowRight", 2.0f) {
            moveTo(9.2f, 6.2f); lineTo(15.0f, 12f); lineTo(9.2f, 17.8f)
        }
    }

    val MoreVert: ImageVector by lazy {
        icon("MeoifyMoreVert", 2.1f) {
            circle(12f, 6.0f, 0.9f)
            circle(12f, 12.0f, 0.9f)
            circle(12f, 18.0f, 0.9f)
        }
    }

    val Person: ImageVector by lazy {
        icon("MeoifyPerson") {
            circle(12f, 8.0f, 3.6f)
            moveTo(5.0f, 19.6f)
            quadTo(5.0f, 14.6f, 12f, 14.6f)
            quadTo(19.0f, 14.6f, 19.0f, 19.6f)
        }
    }

    val Album: ImageVector by lazy {
        icon("MeoifyAlbum") {
            circle(12f, 12f, 8.6f)
            circle(12f, 12f, 2.5f)
        }
    }

    val MusicNote: ImageVector by lazy {
        icon("MeoifyMusicNote") {
            moveTo(13.2f, 16.4f); lineTo(13.2f, 5.2f)
            quadTo(13.2f, 4.2f, 14.2f, 4.5f)
            lineTo(18.0f, 5.7f)
            circle(10.0f, 16.5f, 3.2f)
        }
    }

    val LibraryMusic: ImageVector by lazy {
        Library
    }

    val Folder: ImageVector by lazy {
        icon("MeoifyFolder") {
            moveTo(3.8f, 7.6f)
            quadTo(3.8f, 5.2f, 6.2f, 5.2f)
            lineTo(9.3f, 5.2f)
            quadTo(10.3f, 5.2f, 11.0f, 6.0f)
            lineTo(12.2f, 7.4f)
            lineTo(17.8f, 7.4f)
            quadTo(20.2f, 7.4f, 20.2f, 9.8f)
            lineTo(20.2f, 16.8f)
            quadTo(20.2f, 19.2f, 17.8f, 19.2f)
            lineTo(6.2f, 19.2f)
            quadTo(3.8f, 19.2f, 3.8f, 16.8f)
            close()
        }
    }

    val QueueMusic: ImageVector by lazy {
        icon("MeoifyQueueMusic") {
            moveTo(4.0f, 7.2f); lineTo(15.0f, 7.2f)
            moveTo(4.0f, 12.0f); lineTo(15.0f, 12.0f)
            moveTo(4.0f, 16.8f); lineTo(11.0f, 16.8f)
            moveTo(16.8f, 16.5f); lineTo(16.8f, 9.8f); lineTo(20.2f, 10.8f)
            circle(14.8f, 16.8f, 2.0f)
        }
    }

    val SkipPrevious: ImageVector by lazy {
        icon("MeoifySkipPrev") {
            moveTo(6.2f, 6.0f); lineTo(6.2f, 18.0f)
            moveTo(18.2f, 7.2f)
            quadTo(18.2f, 5.2f, 16.4f, 6.2f)
            lineTo(9.4f, 10.9f)
            quadTo(7.8f, 12.0f, 9.4f, 13.1f)
            lineTo(16.4f, 17.8f)
            quadTo(18.2f, 18.8f, 18.2f, 16.8f)
            close()
        }
    }

    val SkipNext: ImageVector by lazy {
        icon("MeoifySkipNext") {
            moveTo(17.8f, 6.0f); lineTo(17.8f, 18.0f)
            moveTo(5.8f, 7.2f)
            quadTo(5.8f, 5.2f, 7.6f, 6.2f)
            lineTo(14.6f, 10.9f)
            quadTo(16.2f, 12.0f, 14.6f, 13.1f)
            lineTo(7.6f, 17.8f)
            quadTo(5.8f, 18.8f, 5.8f, 16.8f)
            close()
        }
    }

    val Shuffle: ImageVector by lazy {
        icon("MeoifyShuffle") {
            moveTo(4.0f, 16.8f); lineTo(6.8f, 16.8f)
            quadTo(8.5f, 16.8f, 9.5f, 15.4f)
            lineTo(14.5f, 8.6f)
            quadTo(15.5f, 7.2f, 17.2f, 7.2f)
            lineTo(19.8f, 7.2f)
            moveTo(17.2f, 4.7f); lineTo(19.8f, 7.2f); lineTo(17.2f, 9.7f)
            moveTo(4.0f, 7.2f); lineTo(6.8f, 7.2f)
            quadTo(8.5f, 7.2f, 9.5f, 8.6f)
            lineTo(10.6f, 10.1f)
            moveTo(13.4f, 13.9f); lineTo(14.5f, 15.4f)
            quadTo(15.5f, 16.8f, 17.2f, 16.8f)
            lineTo(19.8f, 16.8f)
            moveTo(17.2f, 14.3f); lineTo(19.8f, 16.8f); lineTo(17.2f, 19.3f)
        }
    }

    val Repeat: ImageVector by lazy {
        icon("MeoifyRepeat") {
            moveTo(17.2f, 4.6f); lineTo(19.6f, 7.0f); lineTo(17.2f, 9.4f)
            moveTo(4.4f, 11.4f); lineTo(4.4f, 9.6f)
            quadTo(4.4f, 7.0f, 7.0f, 7.0f)
            lineTo(19.4f, 7.0f)
            moveTo(6.8f, 19.4f); lineTo(4.4f, 17.0f); lineTo(6.8f, 14.6f)
            moveTo(19.6f, 12.6f); lineTo(19.6f, 14.4f)
            quadTo(19.6f, 17.0f, 17.0f, 17.0f)
            lineTo(4.6f, 17.0f)
        }
    }

    val Tune: ImageVector by lazy {
        icon("MeoifyTune") {
            moveTo(4.2f, 7.5f); lineTo(9.0f, 7.5f)
            moveTo(14.2f, 7.5f); lineTo(19.8f, 7.5f)
            circle(11.6f, 7.5f, 2.2f)
            moveTo(4.2f, 16.5f); lineTo(12.2f, 16.5f)
            moveTo(17.4f, 16.5f); lineTo(19.8f, 16.5f)
            circle(14.8f, 16.5f, 2.2f)
        }
    }

    val History: ImageVector by lazy {
        icon("MeoifyHistory") {
            moveTo(4.5f, 12.0f)
            arcTo(7.5f, 7.5f, 0f, true, true, 7.0f, 17.6f)
            moveTo(4.5f, 5.2f); lineTo(4.5f, 9.2f); lineTo(8.5f, 9.2f)
            moveTo(12.0f, 8.2f); lineTo(12.0f, 12.2f); lineTo(14.8f, 14.0f)
        }
    }

    val Schedule: ImageVector by lazy {
        icon("MeoifySchedule") {
            circle(12f, 12f, 8.6f)
            moveTo(12f, 7.2f); lineTo(12f, 12.2f); lineTo(15.2f, 14.0f)
        }
    }

    val Timer: ImageVector by lazy {
        icon("MeoifyTimer") {
            moveTo(9.5f, 3.6f); lineTo(14.5f, 3.6f)
            moveTo(12f, 3.6f); lineTo(12f, 5.6f)
            circle(12f, 13.0f, 7.2f)
            moveTo(12f, 9.4f); lineTo(12f, 13.0f); lineTo(14.6f, 14.6f)
        }
    }

    val Lock: ImageVector by lazy {
        icon("MeoifyLock") {
            roundedRect(5.2f, 10.6f, 18.8f, 20.0f, 2.6f)
            moveTo(8.2f, 10.6f); lineTo(8.2f, 7.8f)
            quadTo(8.2f, 4.0f, 12.0f, 4.0f)
            quadTo(15.8f, 4.0f, 15.8f, 7.8f)
            lineTo(15.8f, 10.6f)
            circle(12f, 15.0f, 1.0f)
        }
    }

    val AutoAwesome: ImageVector by lazy {
        icon("MeoifyAutoAwesome") {
            moveTo(12f, 3.6f)
            quadTo(12.6f, 9.8f, 18.8f, 10.4f)
            quadTo(12.6f, 11.0f, 12f, 17.2f)
            quadTo(11.4f, 11.0f, 5.2f, 10.4f)
            quadTo(11.4f, 9.8f, 12f, 3.6f)
            close()
            moveTo(18.2f, 15.2f); lineTo(18.2f, 19.6f)
            moveTo(16.0f, 17.4f); lineTo(20.4f, 17.4f)
        }
    }

    val Explore: ImageVector by lazy {
        icon("MeoifyExplore") {
            circle(12f, 12f, 8.6f)
            moveTo(9.0f, 15.0f); lineTo(10.6f, 10.6f); lineTo(15.0f, 9.0f); lineTo(13.4f, 13.4f); close()
        }
    }

    val Public: ImageVector by lazy {
        icon("MeoifyPublic") {
            circle(12f, 12f, 8.6f)
            moveTo(3.6f, 12f); lineTo(20.4f, 12f)
            moveTo(12f, 3.4f)
            quadTo(16.0f, 7.5f, 16.0f, 12f)
            quadTo(16.0f, 16.5f, 12f, 20.6f)
            quadTo(8.0f, 16.5f, 8.0f, 12f)
            quadTo(8.0f, 7.5f, 12f, 3.4f)
        }
    }

    val Verified: ImageVector by lazy {
        icon("MeoifyVerified") {
            circle(12f, 12f, 8.4f)
            moveTo(8.6f, 12.2f); lineTo(11.0f, 14.6f); lineTo(15.6f, 9.8f)
        }
    }

    val FavoriteBorder: ImageVector by lazy {
        icon("MeoifyFavoriteBorder") {
            moveTo(12f, 19.4f)
            quadTo(4.0f, 14.4f, 4.0f, 9.2f)
            quadTo(4.0f, 5.2f, 7.8f, 5.2f)
            quadTo(10.2f, 5.2f, 12f, 7.4f)
            quadTo(13.8f, 5.2f, 16.2f, 5.2f)
            quadTo(20.0f, 5.2f, 20.0f, 9.2f)
            quadTo(20.0f, 14.4f, 12f, 19.4f)
            close()
        }
    }

    val BookmarkBorder: ImageVector by lazy {
        icon("MeoifyBookmarkBorder") {
            moveTo(6.4f, 6.4f)
            quadTo(6.4f, 4.0f, 8.8f, 4.0f)
            lineTo(15.2f, 4.0f)
            quadTo(17.6f, 4.0f, 17.6f, 6.4f)
            lineTo(17.6f, 19.6f)
            lineTo(12.0f, 15.8f)
            lineTo(6.4f, 19.6f)
            close()
        }
    }

    val GridView: ImageVector by lazy {
        icon("MeoifyGridView") {
            roundedRect(4.0f, 4.0f, 10.6f, 10.6f, 2.2f)
            roundedRect(13.4f, 4.0f, 20.0f, 10.6f, 2.2f)
            roundedRect(4.0f, 13.4f, 10.6f, 20.0f, 2.2f)
            roundedRect(13.4f, 13.4f, 20.0f, 20.0f, 2.2f)
        }
    }

    val Headphones: ImageVector by lazy {
        icon("MeoifyHeadphones") {
            moveTo(4.6f, 14.6f); lineTo(4.6f, 12.2f)
            quadTo(4.6f, 4.6f, 12f, 4.6f)
            quadTo(19.4f, 4.6f, 19.4f, 12.2f)
            lineTo(19.4f, 14.6f)
            roundedRect(4.0f, 13.4f, 7.6f, 19.2f, 1.8f)
            roundedRect(16.4f, 13.4f, 20.0f, 19.2f, 1.8f)
        }
    }

    val Bolt: ImageVector by lazy {
        icon("MeoifyBolt") {
            moveTo(13.2f, 3.8f)
            lineTo(6.0f, 13.0f)
            lineTo(11.4f, 13.0f)
            lineTo(10.8f, 20.2f)
            lineTo(18.0f, 11.0f)
            lineTo(12.6f, 11.0f)
            close()
        }
    }

    val Mood: ImageVector by lazy {
        icon("MeoifyMood") {
            circle(12f, 12f, 8.6f)
            circle(9.0f, 10.2f, 0.7f)
            circle(15.0f, 10.2f, 0.7f)
            moveTo(8.5f, 14.4f)
            quadTo(12f, 17.6f, 15.5f, 14.4f)
        }
    }

    val Spa: ImageVector by lazy {
        icon("MeoifySpa") {
            moveTo(12f, 4.8f)
            quadTo(16.4f, 9.6f, 12f, 18.8f)
            quadTo(7.6f, 9.6f, 12f, 4.8f)
            close()
            moveTo(12f, 18.8f)
            quadTo(5.6f, 16.4f, 4.4f, 11.2f)
            quadTo(8.2f, 11.8f, 10.4f, 14.6f)
            moveTo(12f, 18.8f)
            quadTo(18.4f, 16.4f, 19.6f, 11.2f)
            quadTo(15.8f, 11.8f, 13.6f, 14.6f)
        }
    }

    val FitnessCenter: ImageVector by lazy {
        icon("MeoifyFitness") {
            moveTo(7.6f, 12f); lineTo(16.4f, 12f)
            roundedRect(4.4f, 7.8f, 7.2f, 16.2f, 1.3f)
            roundedRect(16.8f, 7.8f, 19.6f, 16.2f, 1.3f)
            moveTo(2.8f, 10.0f); lineTo(2.8f, 14.0f)
            moveTo(21.2f, 10.0f); lineTo(21.2f, 14.0f)
        }
    }

    val Celebration: ImageVector by lazy {
        icon("MeoifyCelebration") {
            moveTo(5.2f, 18.8f); lineTo(9.2f, 8.6f); lineTo(15.4f, 14.8f); close()
            moveTo(13.2f, 6.2f); lineTo(14.8f, 4.6f)
            moveTo(17.8f, 9.2f); lineTo(19.6f, 8.8f)
            moveTo(15.8f, 11.0f); lineTo(18.6f, 12.6f)
        }
    }

    val TrendingUp: ImageVector by lazy {
        icon("MeoifyTrendingUp") {
            moveTo(4.0f, 16.8f); lineTo(9.6f, 11.2f); lineTo(13.6f, 15.2f); lineTo(19.8f, 8.0f)
            moveTo(15.2f, 8.0f); lineTo(19.8f, 8.0f); lineTo(19.8f, 12.6f)
        }
    }

    val AllInclusive: ImageVector by lazy {
        icon("MeoifyAll") {
            circle(8.0f, 12f, 3.8f)
            circle(16.0f, 12f, 3.8f)
        }
    }

    val FormatQuote: ImageVector by lazy {
        icon("MeoifyQuote") {
            roundedRect(4.8f, 7.2f, 10.2f, 13.0f, 2.0f)
            moveTo(10.2f, 12.2f); quadTo(10.2f, 16.6f, 6.8f, 17.6f)
            roundedRect(13.8f, 7.2f, 19.2f, 13.0f, 2.0f)
            moveTo(19.2f, 12.2f); quadTo(19.2f, 16.6f, 15.8f, 17.6f)
        }
    }

    val GraphicEq: ImageVector by lazy {
        icon("MeoifyGraphicEq", 2.0f) {
            moveTo(4.5f, 10.5f); lineTo(4.5f, 13.5f)
            moveTo(8.2f, 7.5f); lineTo(8.2f, 16.5f)
            moveTo(12.0f, 4.5f); lineTo(12.0f, 19.5f)
            moveTo(15.8f, 7.5f); lineTo(15.8f, 16.5f)
            moveTo(19.5f, 10.5f); lineTo(19.5f, 13.5f)
        }
    }

    val Backup: ImageVector by lazy {
        icon("MeoifyBackup") {
            moveTo(6.8f, 18.2f)
            quadTo(3.5f, 18.0f, 3.5f, 14.8f)
            quadTo(3.5f, 12.1f, 6.2f, 11.7f)
            quadTo(6.8f, 6.4f, 12.0f, 6.4f)
            quadTo(16.7f, 6.4f, 17.6f, 11.0f)
            quadTo(20.5f, 11.3f, 20.5f, 14.6f)
            quadTo(20.5f, 18.2f, 17.0f, 18.2f)
            close()
            moveTo(12.0f, 15.8f); lineTo(12.0f, 10.4f)
            moveTo(9.4f, 12.8f); lineTo(12.0f, 10.2f); lineTo(14.6f, 12.8f)
        }
    }

    val CloudSync: ImageVector by lazy {
        icon("MeoifyCloudSync") {
            moveTo(6.8f, 18.0f)
            quadTo(3.5f, 17.8f, 3.5f, 14.6f)
            quadTo(3.5f, 11.9f, 6.2f, 11.5f)
            quadTo(6.8f, 6.2f, 12.0f, 6.2f)
            quadTo(16.7f, 6.2f, 17.6f, 10.8f)
            quadTo(20.5f, 11.1f, 20.5f, 14.4f)
            quadTo(20.5f, 18.0f, 17.0f, 18.0f)
            close()
            moveTo(9.5f, 13.0f); arcTo(2.7f, 2.7f, 0f, false, true, 14.5f, 12.2f)
            moveTo(14.5f, 14.4f); arcTo(2.7f, 2.7f, 0f, false, true, 9.5f, 15.2f)
        }
    }

    val CloudOff: ImageVector by lazy {
        icon("MeoifyCloudOff") {
            moveTo(7.0f, 18.0f)
            quadTo(3.5f, 17.8f, 3.5f, 14.6f)
            quadTo(3.5f, 11.9f, 6.2f, 11.5f)
            quadTo(6.5f, 9.0f, 8.2f, 7.6f)
            moveTo(12.0f, 6.2f)
            quadTo(16.7f, 6.2f, 17.6f, 10.8f)
            quadTo(20.5f, 11.1f, 20.5f, 14.4f)
            quadTo(20.5f, 16.5f, 19.2f, 17.4f)
            moveTo(7.0f, 18.0f); lineTo(16.5f, 18.0f)
            moveTo(4.2f, 4.2f); lineTo(19.8f, 19.8f)
        }
    }

    val Logout: ImageVector by lazy {
        icon("MeoifyLogout") {
            moveTo(10.0f, 4.5f); lineTo(6.8f, 4.5f)
            quadTo(4.5f, 4.5f, 4.5f, 6.8f)
            lineTo(4.5f, 17.2f)
            quadTo(4.5f, 19.5f, 6.8f, 19.5f)
            lineTo(10.0f, 19.5f)
            moveTo(9.5f, 12.0f); lineTo(19.2f, 12.0f)
            moveTo(15.6f, 8.2f); lineTo(19.4f, 12.0f); lineTo(15.6f, 15.8f)
        }
    }

    val Login: ImageVector by lazy {
        icon("MeoifyLogin") {
            moveTo(14.0f, 4.5f); lineTo(17.2f, 4.5f)
            quadTo(19.5f, 4.5f, 19.5f, 6.8f)
            lineTo(19.5f, 17.2f)
            quadTo(19.5f, 19.5f, 17.2f, 19.5f)
            lineTo(14.0f, 19.5f)
            moveTo(4.8f, 12.0f); lineTo(14.5f, 12.0f)
            moveTo(10.9f, 8.2f); lineTo(14.7f, 12.0f); lineTo(10.9f, 15.8f)
        }
    }

    val ColorLens: ImageVector by lazy {
        icon("MeoifyColorLens") {
            circle(12f, 12f, 8.6f)
            circle(8.4f, 10.6f, 1.0f)
            circle(11.8f, 7.6f, 1.0f)
            circle(15.6f, 10.2f, 1.0f)
            circle(14.6f, 15.2f, 1.2f)
        }
    }

    val Contrast: ImageVector by lazy {
        icon("MeoifyContrast") {
            circle(12f, 12f, 8.6f)
            moveTo(12f, 3.6f); lineTo(12f, 20.4f)
            moveTo(12f, 7.2f); lineTo(18.0f, 13.2f)
            moveTo(12f, 11.4f); lineTo(16.6f, 16.0f)
            moveTo(12f, 15.6f); lineTo(14.6f, 18.2f)
        }
    }

    val Badge: ImageVector by lazy {
        icon("MeoifyBadge") {
            roundedRect(4.0f, 6.2f, 20.0f, 19.2f, 2.6f)
            roundedRect(10.0f, 3.6f, 14.0f, 6.2f, 1.2f)
            circle(9.2f, 12.0f, 1.8f)
            moveTo(6.8f, 16.4f); quadTo(9.2f, 14.4f, 11.6f, 16.4f)
            moveTo(13.8f, 11.2f); lineTo(17.4f, 11.2f)
            moveTo(13.8f, 14.6f); lineTo(17.4f, 14.6f)
        }
    }

    val HighQuality: ImageVector by lazy {
        icon("MeoifyHQ") {
            roundedRect(3.6f, 5.6f, 20.4f, 18.4f, 3.0f)
            moveTo(7.4f, 9.2f); lineTo(7.4f, 14.8f)
            moveTo(10.6f, 9.2f); lineTo(10.6f, 14.8f)
            moveTo(7.4f, 12.0f); lineTo(10.6f, 12.0f)
            roundedRect(13.2f, 9.2f, 16.8f, 14.8f, 1.6f)
            moveTo(15.6f, 13.8f); lineTo(17.4f, 15.6f)
        }
    }

    val Layers: ImageVector by lazy {
        icon("MeoifyLayers") {
            moveTo(12f, 4.4f); lineTo(19.6f, 8.8f); lineTo(12f, 13.2f); lineTo(4.4f, 8.8f); close()
            moveTo(4.4f, 13.2f); lineTo(12f, 17.6f); lineTo(19.6f, 13.2f)
            moveTo(4.4f, 16.8f); lineTo(12f, 20.8f); lineTo(19.6f, 16.8f)
        }
    }

    val BlurOn: ImageVector by lazy {
        icon("MeoifyBlurOn", 2.0f) {
            circle(8.0f, 8.0f, 1.2f)
            circle(16.0f, 8.0f, 1.2f)
            circle(8.0f, 16.0f, 1.2f)
            circle(16.0f, 16.0f, 1.2f)
            circle(12.0f, 12.0f, 1.6f)
        }
    }

    val PhotoCamera: ImageVector by lazy {
        icon("MeoifyCamera") {
            moveTo(4.0f, 9.8f)
            quadTo(4.0f, 7.6f, 6.2f, 7.6f)
            lineTo(8.0f, 7.6f)
            lineTo(9.4f, 5.4f)
            lineTo(14.6f, 5.4f)
            lineTo(16.0f, 7.6f)
            lineTo(17.8f, 7.6f)
            quadTo(20.0f, 7.6f, 20.0f, 9.8f)
            lineTo(20.0f, 16.8f)
            quadTo(20.0f, 19.0f, 17.8f, 19.0f)
            lineTo(6.2f, 19.0f)
            quadTo(4.0f, 19.0f, 4.0f, 16.8f)
            close()
            circle(12f, 13.2f, 3.2f)
        }
    }

    val OpenInFull: ImageVector by lazy {
        icon("MeoifyOpenInFull") {
            moveTo(14.2f, 4.6f); lineTo(19.4f, 4.6f); lineTo(19.4f, 9.8f)
            moveTo(19.2f, 4.8f); lineTo(13.6f, 10.4f)
            moveTo(9.8f, 19.4f); lineTo(4.6f, 19.4f); lineTo(4.6f, 14.2f)
            moveTo(4.8f, 19.2f); lineTo(10.4f, 13.6f)
        }
    }

    val SearchOff: ImageVector by lazy {
        icon("MeoifySearchOff") {
            circle(10.8f, 10.8f, 6.4f)
            moveTo(15.6f, 15.6f); lineTo(19.8f, 19.8f)
            moveTo(8.4f, 8.4f); lineTo(13.2f, 13.2f)
            moveTo(13.2f, 8.4f); lineTo(8.4f, 13.2f)
        }
    }

    val DeleteSweep: ImageVector by lazy {
        icon("MeoifyDeleteSweep") {
            moveTo(3.8f, 7.6f); lineTo(13.8f, 7.6f)
            moveTo(5.2f, 7.6f); lineTo(5.8f, 17.2f)
            quadTo(5.9f, 19.2f, 7.9f, 19.2f)
            lineTo(9.7f, 19.2f)
            quadTo(11.7f, 19.2f, 11.8f, 17.2f)
            lineTo(12.4f, 7.6f)
            moveTo(7.4f, 5.2f); lineTo(10.2f, 5.2f)
            moveTo(15.6f, 9.0f); lineTo(20.2f, 9.0f)
            moveTo(15.6f, 12.6f); lineTo(19.0f, 12.6f)
            moveTo(15.6f, 16.2f); lineTo(17.8f, 16.2f)
        }
    }

    val Restore: ImageVector by lazy {
        icon("MeoifyRestore") {
            moveTo(4.6f, 12.0f)
            arcTo(7.4f, 7.4f, 0f, true, true, 7.0f, 17.5f)
            moveTo(4.6f, 5.4f); lineTo(4.6f, 9.4f); lineTo(8.6f, 9.4f)
            moveTo(12.0f, 8.4f); lineTo(12.0f, 12.2f); lineTo(14.6f, 14.0f)
        }
    }

    val Code: ImageVector by lazy {
        icon("MeoifyCode") {
            moveTo(8.8f, 7.2f); lineTo(4.0f, 12.0f); lineTo(8.8f, 16.8f)
            moveTo(15.2f, 7.2f); lineTo(20.0f, 12.0f); lineTo(15.2f, 16.8f)
            moveTo(13.2f, 5.4f); lineTo(10.8f, 18.6f)
        }
    }

    val ArrowOutward: ImageVector by lazy {
        icon("MeoifyArrowOutward", 2.0f) {
            moveTo(7.0f, 17.0f); lineTo(17.0f, 7.0f)
            moveTo(9.4f, 7.0f); lineTo(17.0f, 7.0f); lineTo(17.0f, 14.6f)
        }
    }

    val VolunteerActivism: ImageVector by lazy {
        icon("MeoifyVolunteer") {
            moveTo(12f, 11.4f)
            quadTo(8.6f, 9.0f, 8.6f, 6.8f)
            quadTo(8.6f, 5.0f, 10.3f, 5.0f)
            quadTo(11.3f, 5.0f, 12f, 6.1f)
            quadTo(12.7f, 5.0f, 13.7f, 5.0f)
            quadTo(15.4f, 5.0f, 15.4f, 6.8f)
            quadTo(15.4f, 9.0f, 12f, 11.4f)
            close()
            moveTo(4.2f, 15.6f); lineTo(8.6f, 14.2f); lineTo(14.8f, 14.2f)
            quadTo(17.8f, 14.2f, 19.8f, 16.0f)
            lineTo(14.0f, 19.4f); lineTo(4.2f, 19.4f)
        }
    }

    val CurrencyRupee: ImageVector by lazy {
        icon("MeoifyRupee") {
            moveTo(7.0f, 5.2f); lineTo(17.2f, 5.2f)
            moveTo(7.0f, 9.6f); lineTo(17.2f, 9.6f)
            moveTo(9.0f, 5.2f)
            quadTo(14.4f, 5.2f, 14.4f, 9.4f)
            quadTo(14.4f, 13.6f, 7.6f, 13.6f)
            lineTo(15.0f, 19.6f)
        }
    }

    val LocalCafe: ImageVector by lazy {
        icon("MeoifyCafe") {
            moveTo(5.0f, 8.6f); lineTo(16.2f, 8.6f); lineTo(16.2f, 14.4f)
            quadTo(16.2f, 18.0f, 12.6f, 18.0f)
            lineTo(8.6f, 18.0f)
            quadTo(5.0f, 18.0f, 5.0f, 14.4f)
            close()
            moveTo(16.2f, 10.0f); lineTo(18.0f, 10.0f)
            quadTo(20.0f, 10.0f, 20.0f, 12.0f)
            quadTo(20.0f, 14.0f, 18.0f, 14.0f)
            lineTo(16.2f, 14.0f)
            moveTo(4.2f, 20.2f); lineTo(17.8f, 20.2f)
            moveTo(8.6f, 4.2f); lineTo(8.6f, 6.2f)
            moveTo(12.2f, 4.2f); lineTo(12.2f, 6.2f)
        }
    }

    val Lyrics: ImageVector by lazy {
        icon("MeoifyLyrics") {
            roundedRect(4.0f, 4.4f, 18.0f, 16.0f, 3.0f)
            moveTo(7.0f, 16.0f); lineTo(4.0f, 19.6f); lineTo(4.0f, 15.0f)
            moveTo(8.0f, 8.6f); lineTo(14.0f, 8.6f)
            moveTo(8.0f, 12.0f); lineTo(12.4f, 12.0f)
            moveTo(18.4f, 15.6f); lineTo(18.4f, 10.2f); lineTo(20.6f, 11.0f)
            circle(16.8f, 16.0f, 1.6f)
        }
    }

    val ViewAgenda: ImageVector by lazy {
        icon("MeoifyViewAgenda") {
            roundedRect(4.0f, 4.2f, 20.0f, 10.8f, 2.6f)
            roundedRect(4.0f, 13.2f, 20.0f, 19.8f, 2.6f)
        }
    }

    val Group: ImageVector by lazy {
        icon("MeoifyGroup") {
            circle(9.2f, 8.4f, 3.0f)
            moveTo(3.8f, 19.0f); quadTo(3.8f, 14.4f, 9.2f, 14.4f); quadTo(14.6f, 14.4f, 14.6f, 19.0f)
            circle(16.2f, 9.4f, 2.2f)
            moveTo(15.6f, 14.8f); quadTo(19.8f, 14.8f, 20.2f, 19.0f)
        }
    }

    val Speed: ImageVector by lazy {
        icon("MeoifySpeed") {
            moveTo(4.8f, 16.8f)
            arcTo(8.0f, 8.0f, 0f, true, true, 19.2f, 16.8f)
            moveTo(12.0f, 15.2f); lineTo(16.2f, 9.8f)
            circle(12.0f, 15.4f, 1.4f)
        }
    }

    val Vibration: ImageVector by lazy {
        icon("MeoifyVibration") {
            roundedRect(8.4f, 5.0f, 15.6f, 19.0f, 2.2f)
            moveTo(5.2f, 8.4f); lineTo(5.2f, 15.6f)
            moveTo(2.8f, 10.2f); lineTo(2.8f, 13.8f)
            moveTo(18.8f, 8.4f); lineTo(18.8f, 15.6f)
            moveTo(21.2f, 10.2f); lineTo(21.2f, 13.8f)
        }
    }

    val Settings: ImageVector by lazy {
        icon("MeoifySettings") {
            circle(12f, 12f, 3.2f)
            circle(12f, 12f, 7.6f)
            moveTo(12f, 2.8f); lineTo(12f, 4.4f)
            moveTo(12f, 19.6f); lineTo(12f, 21.2f)
            moveTo(2.8f, 12f); lineTo(4.4f, 12f)
            moveTo(19.6f, 12f); lineTo(21.2f, 12f)
        }
    }

    val PushPin: ImageVector by lazy {
        icon("MeoifyPushPin") {
            moveTo(9.0f, 4.4f); lineTo(15.0f, 4.4f)
            moveTo(10.0f, 4.4f); lineTo(10.0f, 10.6f); lineTo(7.4f, 13.8f); lineTo(16.6f, 13.8f); lineTo(14.0f, 10.6f); lineTo(14.0f, 4.4f)
            moveTo(12.0f, 13.8f); lineTo(12.0f, 20.0f)
        }
    }

    val BatterySaver: ImageVector by lazy {
        icon("MeoifyBatterySaver") {
            roundedRect(7.0f, 5.2f, 17.0f, 20.0f, 2.4f)
            moveTo(10.0f, 3.4f); lineTo(14.0f, 3.4f)
            moveTo(12.0f, 9.6f); lineTo(12.0f, 15.6f)
            moveTo(9.0f, 12.6f); lineTo(15.0f, 12.6f)
        }
    }

    val Wifi: ImageVector by lazy {
        icon("MeoifyWifi") {
            moveTo(3.8f, 9.6f); quadTo(12.0f, 2.6f, 20.2f, 9.6f)
            moveTo(6.8f, 13.2f); quadTo(12.0f, 8.6f, 17.2f, 13.2f)
            moveTo(9.8f, 16.6f); quadTo(12.0f, 14.6f, 14.2f, 16.6f)
            circle(12.0f, 19.2f, 0.9f)
        }
    }

    val DarkMode: ImageVector by lazy {
        icon("MeoifyDarkMode") {
            moveTo(15.6f, 4.2f)
            arcTo(7.8f, 7.8f, 0f, true, false, 19.8f, 15.2f)
            arcTo(6.4f, 6.4f, 0f, false, true, 15.6f, 4.2f)
            close()
        }
    }

    val Timeline: ImageVector by lazy {
        icon("MeoifyTimeline") {
            circle(5.4f, 15.8f, 1.8f)
            circle(10.4f, 10.0f, 1.8f)
            circle(14.8f, 14.2f, 1.8f)
            circle(19.0f, 7.6f, 1.8f)
            moveTo(6.6f, 14.4f); lineTo(9.2f, 11.4f)
            moveTo(11.7f, 11.2f); lineTo(13.5f, 13.0f)
            moveTo(15.9f, 12.6f); lineTo(18.0f, 9.2f)
        }
    }

    val VolumeUp: ImageVector by lazy {
        icon("MeoifyVolumeUp") {
            moveTo(4.4f, 9.8f); lineTo(8.0f, 9.8f); lineTo(12.2f, 6.0f); lineTo(12.2f, 18.0f); lineTo(8.0f, 14.2f); lineTo(4.4f, 14.2f); close()
            moveTo(15.6f, 9.4f); quadTo(17.8f, 12.0f, 15.6f, 14.6f)
            moveTo(18.2f, 6.8f); quadTo(21.6f, 12.0f, 18.2f, 17.2f)
        }
    }

    val VolumeDown: ImageVector by lazy {
        icon("MeoifyVolumeDown") {
            moveTo(5.0f, 9.8f); lineTo(8.6f, 9.8f); lineTo(12.8f, 6.0f); lineTo(12.8f, 18.0f); lineTo(8.6f, 14.2f); lineTo(5.0f, 14.2f); close()
            moveTo(16.4f, 9.2f); quadTo(18.8f, 12.0f, 16.4f, 14.8f)
        }
    }

    val VolumeOff: ImageVector by lazy {
        icon("MeoifyVolumeOff") {
            moveTo(4.4f, 9.8f); lineTo(8.0f, 9.8f); lineTo(12.2f, 6.0f); lineTo(12.2f, 18.0f); lineTo(8.0f, 14.2f); lineTo(4.4f, 14.2f); close()
            moveTo(15.6f, 9.6f); lineTo(20.0f, 14.4f)
            moveTo(20.0f, 9.6f); lineTo(15.6f, 14.4f)
        }
    }

    val Speaker: ImageVector by lazy {
        icon("MeoifySpeaker") {
            roundedRect(6.0f, 3.6f, 18.0f, 20.4f, 3.0f)
            circle(12.0f, 8.2f, 1.1f)
            circle(12.0f, 14.6f, 3.0f)
        }
    }

    val Bluetooth: ImageVector by lazy {
        icon("MeoifyBluetooth") {
            moveTo(7.4f, 8.0f); lineTo(16.6f, 16.0f); lineTo(12.0f, 20.0f); lineTo(12.0f, 4.0f); lineTo(16.6f, 8.0f); lineTo(7.4f, 16.0f)
        }
    }

    val BluetoothAudio: ImageVector by lazy {
        icon("MeoifyBluetoothAudio") {
            moveTo(5.6f, 8.4f); lineTo(13.6f, 15.6f); lineTo(9.6f, 19.6f); lineTo(9.6f, 4.4f); lineTo(13.6f, 8.4f); lineTo(5.6f, 15.6f)
            moveTo(16.6f, 9.2f); quadTo(18.6f, 12.0f, 16.6f, 14.8f)
            moveTo(19.0f, 6.8f); quadTo(22.0f, 12.0f, 19.0f, 17.2f)
        }
    }

    val Headset: ImageVector by lazy {
        icon("MeoifyHeadset") {
            moveTo(4.6f, 14.4f); lineTo(4.6f, 12.0f)
            quadTo(4.6f, 4.6f, 12.0f, 4.6f)
            quadTo(19.4f, 4.6f, 19.4f, 12.0f)
            lineTo(19.4f, 16.2f)
            quadTo(19.4f, 19.8f, 15.8f, 19.8f)
            lineTo(13.6f, 19.8f)
            roundedRect(4.0f, 13.0f, 7.6f, 18.4f, 1.8f)
            roundedRect(16.4f, 13.0f, 20.0f, 18.4f, 1.8f)
        }
    }

    val Usb: ImageVector by lazy {
        icon("MeoifyUsb") {
            roundedRect(8.4f, 11.4f, 15.6f, 18.2f, 2.2f)
            moveTo(10.0f, 11.4f); lineTo(10.0f, 6.6f)
            quadTo(10.0f, 5.2f, 11.4f, 5.2f)
            lineTo(12.6f, 5.2f)
            quadTo(14.0f, 5.2f, 14.0f, 6.6f)
            lineTo(14.0f, 11.4f)
            moveTo(12.0f, 18.2f); lineTo(12.0f, 20.6f)
        }
    }

    val Podcasts: ImageVector by lazy {
        icon("MeoifyPodcasts") {
            circle(12.0f, 11.4f, 1.7f)
            moveTo(12.0f, 13.4f); lineTo(12.0f, 19.8f)
            moveTo(8.5f, 14.8f); arcTo(4.9f, 4.9f, 0f, true, true, 15.5f, 14.8f)
            moveTo(5.8f, 17.4f); arcTo(8.6f, 8.6f, 0f, true, true, 18.2f, 17.4f)
        }
    }

    fun battery(level: Int?): ImageVector = icon("MeoifyBattery_${level ?: "u"}", 1.8f) {
        roundedRect(7.4f, 5.2f, 16.6f, 20.2f, 2.2f)
        moveTo(10.2f, 3.6f); lineTo(13.8f, 3.6f)
        if (level == null) {
            moveTo(10.8f, 10.6f); quadTo(12.0f, 9.2f, 13.2f, 10.6f)
            quadTo(13.2f, 11.8f, 12.0f, 12.6f); lineTo(12.0f, 13.8f)
            circle(12.0f, 16.0f, 0.5f)
        } else {
            val bars = ((level.coerceIn(0, 100) + 19) / 20).coerceIn(0, 5)
            for (i in 0 until bars) {
                val y = 17.8f - i * 2.4f
                moveTo(9.8f, y); lineTo(14.2f, y)
            }
        }
    }

    private fun PathBuilder.roundedRect(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        radius: Float,
    ) {
        val r = radius.coerceAtMost((right - left) / 2f).coerceAtMost((bottom - top) / 2f)
        moveTo(left + r, top)
        lineTo(right - r, top)
        quadTo(right, top, right, top + r)
        lineTo(right, bottom - r)
        quadTo(right, bottom, right - r, bottom)
        lineTo(left + r, bottom)
        quadTo(left, bottom, left, bottom - r)
        lineTo(left, top + r)
        quadTo(left, top, left + r, top)
        close()
    }
}
