package com.meoify.music.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun NowPlayingBars(tint: Color, large: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "nowPlayingBars")
    val h1 by transition.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520), RepeatMode.Reverse),
        label = "bar1",
    )
    val h2 by transition.animateFloat(
        initialValue = 1f, targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(680), RepeatMode.Reverse),
        label = "bar2",
    )
    val h3 by transition.animateFloat(
        initialValue = 0.5f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "bar3",
    )
    val maxH = if (large) 22.dp else 14.dp
    val barW = if (large) 4.dp else 3.dp
    val gap = if (large) 3.dp else 2.dp
    Row(
        horizontalArrangement = Arrangement.spacedBy(gap),
        verticalAlignment = Alignment.Bottom,
        modifier = Modifier.height(maxH),
    ) {
        listOf(h1, h2, h3).forEach { f ->
            Box(
                modifier = Modifier
                    .width(barW)
                    .height(maxH * f)
                    .clip(RoundedCornerShape(50))
                    .background(tint),
            )
        }
    }
}
