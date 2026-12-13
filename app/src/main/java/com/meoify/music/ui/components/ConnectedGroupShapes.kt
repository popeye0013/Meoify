package com.meoify.music.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Material 3 Expressive connected Button Group shapes.
 *
 * Outer edges of a group keep large rounded corners, while adjacent inner
 * edges use tight corners so cards read as one cohesive group.
 */
fun connectedHorizontalItemShape(
    index: Int,
    count: Int,
    outer: Dp = 22.dp,
    inner: Dp = 6.dp,
): Shape {
    if (count <= 1) return RoundedCornerShape(outer)
    return when (index) {
        0 -> RoundedCornerShape(
            topStart = outer,
            bottomStart = outer,
            topEnd = inner,
            bottomEnd = inner,
        )
        count - 1 -> RoundedCornerShape(
            topStart = inner,
            bottomStart = inner,
            topEnd = outer,
            bottomEnd = outer,
        )
        else -> RoundedCornerShape(inner)
    }
}

fun connectedVerticalItemShape(
    index: Int,
    count: Int,
    outer: Dp = 20.dp,
    inner: Dp = 6.dp,
): Shape {
    if (count <= 1) return RoundedCornerShape(outer)
    return when (index) {
        0 -> RoundedCornerShape(
            topStart = outer,
            topEnd = outer,
            bottomStart = inner,
            bottomEnd = inner,
        )
        count - 1 -> RoundedCornerShape(
            topStart = inner,
            topEnd = inner,
            bottomStart = outer,
            bottomEnd = outer,
        )
        else -> RoundedCornerShape(inner)
    }
}

fun connectedGridItemShape(
    row: Int,
    col: Int,
    rows: Int,
    cols: Int,
    outer: Dp = 22.dp,
    inner: Dp = 6.dp,
): Shape {
    val isTop = row == 0
    val isBottom = row == rows - 1
    val isStart = col == 0
    val isEnd = col == cols - 1
    return RoundedCornerShape(
        topStart = if (isTop && isStart) outer else inner,
        topEnd = if (isTop && isEnd) outer else inner,
        bottomStart = if (isBottom && isStart) outer else inner,
        bottomEnd = if (isBottom && isEnd) outer else inner,
    )
}
