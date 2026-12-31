package com.meoify.music.ui.screens.home

import com.meoify.music.ui.components.MeoifyIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meoify.music.ui.components.ExpressiveLoadingIndicator

/**
 * Material 3 Expressive offline modal overlay shown over the preloaded Home
 * screen without a dark scrim so cached content remains clearly visible behind it.
 */
@Composable
fun OfflineHomeModal(
    visible: Boolean,
    retrying: Boolean,
    onPlayOfflineSongs: () -> Unit,
    onRetryConnection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(240)),
        exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180)),
        modifier = modifier,
    ) {
        val scheme = MaterialTheme.colorScheme
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(32.dp),
                color = scheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AnimatedOfflineCatIllustration()

                    Spacer(Modifier.height(16.dp))

                    Text(
                        text = "You're Offline",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = scheme.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(Modifier.height(8.dp))

                    Text(
                        text = "No connection right now. Reconnect to get back to your music.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp,
                    )

                    Spacer(Modifier.height(24.dp))

                    Button(
                        onClick = onPlayOfflineSongs,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Play Offline Songs",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    FilledTonalButton(
                        onClick = onRetryConnection,
                        enabled = !retrying,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = scheme.secondaryContainer,
                            contentColor = scheme.onSecondaryContainer,
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        if (retrying) {
                            ExpressiveLoadingIndicator(
                                color = scheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Reconnecting…",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else {
                            Icon(
                                imageVector = MeoifyIcons.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Retry Connection",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedOfflineCatIllustration() {
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "offlineCat")

    val chewBob by transition.animateFloat(
        initialValue = -2.5f,
        targetValue = 2.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "catChewBob",
    )
    val tailWag by transition.animateFloat(
        initialValue = -6f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "catTailWag",
    )
    val badgePulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "wifiBadgePulse",
    )
    val blinkCycle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "catBlink",
    )
    val isBlinking = blinkCycle in 0.90f..0.96f

    Box(
        modifier = Modifier.size(184.dp, 152.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .offset { IntOffset(0, (chewBob * 0.4f).dp.roundToPx()) },
        ) {
            val w = size.width
            val h = size.height

            val furLight = Color(0xFFFCE0C8)
            val furMid = Color(0xFFF4CBA8)
            val furPaw = Color(0xFFF8D6BA)
            val wireColor = Color(0xFF2E5674)
            val wifiGrey = scheme.onSurfaceVariant.copy(alpha = 0.28f)
            val alertOrange = Color(0xFFF57C00)
            val eyeOutline = Color(0xFF8C6239)
            val pupilColor = Color(0xFF3E2723)
            val mouthPink = Color(0xFFE89CA4)

            // Soft oval floor shadow
            drawOval(
                color = scheme.primaryContainer.copy(alpha = 0.45f),
                topLeft = Offset(w * 0.19f, h * 0.77f),
                size = Size(w * 0.58f, h * 0.11f),
            )

            // Wi-Fi symbol above right
            val wifiCenter = Offset(w * 0.69f, h * 0.36f)
            drawCircle(
                color = wifiGrey,
                radius = w * 0.032f,
                center = wifiCenter,
            )
            drawArc(
                color = wifiGrey,
                startAngle = -135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(wifiCenter.x - w * 0.10f, wifiCenter.y - w * 0.10f),
                size = Size(w * 0.20f, w * 0.20f),
                style = Stroke(width = w * 0.045f, cap = StrokeCap.Butt),
            )
            drawArc(
                color = wifiGrey,
                startAngle = -135f,
                sweepAngle = 90f,
                useCenter = false,
                topLeft = Offset(wifiCenter.x - w * 0.17f, wifiCenter.y - w * 0.17f),
                size = Size(w * 0.34f, w * 0.34f),
                style = Stroke(width = w * 0.045f, cap = StrokeCap.Butt),
            )

            // Pulsing orange "!" badge on Wi-Fi
            val badgeCenter = Offset(w * 0.79f, h * 0.16f)
            val badgeR = w * 0.052f * badgePulse
            drawCircle(
                color = alertOrange,
                radius = badgeR,
                center = badgeCenter,
            )
            drawLine(
                color = Color.White,
                start = Offset(badgeCenter.x, badgeCenter.y - badgeR * 0.45f),
                end = Offset(badgeCenter.x, badgeCenter.y + badgeR * 0.12f),
                strokeWidth = badgeR * 0.34f,
                cap = StrokeCap.Round,
            )
            drawCircle(
                color = Color.White,
                radius = badgeR * 0.18f,
                center = Offset(badgeCenter.x, badgeCenter.y + badgeR * 0.46f),
            )

            // Long curved tail (animated sway)
            rotate(degrees = tailWag, pivot = Offset(w * 0.56f, h * 0.75f)) {
                val tailPath = Path().apply {
                    moveTo(w * 0.56f, h * 0.76f)
                    cubicTo(
                        w * 0.72f, h * 0.77f,
                        w * 0.84f, h * 0.72f,
                        w * 0.87f, h * 0.65f,
                    )
                }
                drawPath(
                    path = tailPath,
                    color = furPaw,
                    style = Stroke(width = w * 0.068f, cap = StrokeCap.Round),
                )
            }

            // Second half of severed wire trailing under tail
            val rightWire = Path().apply {
                moveTo(w * 0.48f, h * 0.87f)
                cubicTo(
                    w * 0.62f, h * 0.89f,
                    w * 0.77f, h * 0.81f,
                    w * 0.82f, h * 0.69f,
                )
            }
            drawPath(
                path = rightWire,
                color = wireColor,
                style = Stroke(width = w * 0.011f, cap = StrokeCap.Round),
            )
            // Tiny copper tip on severed end under belly
            drawCircle(color = Color(0xFFE57373), radius = w * 0.008f, center = Offset(w * 0.478f, h * 0.87f))

            // Cat body (chubby sitting pear shape)
            val bodyPath = Path().apply {
                moveTo(w * 0.39f, h * 0.33f)
                cubicTo(w * 0.31f, h * 0.46f, w * 0.30f, h * 0.74f, w * 0.35f, h * 0.81f)
                cubicTo(w * 0.43f, h * 0.84f, w * 0.55f, h * 0.83f, w * 0.60f, h * 0.78f)
                cubicTo(w * 0.63f, h * 0.66f, w * 0.58f, h * 0.43f, w * 0.52f, h * 0.33f)
                close()
            }
            drawPath(bodyPath, color = furLight)

            // Belly oval patch
            drawOval(
                color = furMid,
                topLeft = Offset(w * 0.37f, h * 0.50f),
                size = Size(w * 0.18f, h * 0.30f),
            )

            // Left & right sitting feet
            drawOval(
                color = furPaw,
                topLeft = Offset(w * 0.30f, h * 0.76f),
                size = Size(w * 0.14f, h * 0.075f),
            )
            drawOval(
                color = furPaw,
                topLeft = Offset(w * 0.54f, h * 0.76f),
                size = Size(w * 0.13f, h * 0.075f),
            )

            // Outstretched left arm
            val leftArm = Path().apply {
                moveTo(w * 0.56f, h * 0.49f)
                quadraticTo(w * 0.64f, h * 0.57f, w * 0.68f, h * 0.52f)
            }
            drawPath(
                path = leftArm,
                color = furPaw,
                style = Stroke(width = w * 0.055f, cap = StrokeCap.Round),
            )

            // Cat ears
            val leftEar = Path().apply {
                moveTo(w * 0.395f, h * 0.36f)
                lineTo(w * 0.39f, h * 0.25f)
                lineTo(w * 0.445f, h * 0.31f)
                close()
            }
            val rightEar = Path().apply {
                moveTo(w * 0.525f, h * 0.36f)
                lineTo(w * 0.54f, h * 0.25f)
                lineTo(w * 0.485f, h * 0.31f)
                close()
            }
            drawPath(leftEar, color = furLight)
            drawPath(rightEar, color = furLight)
            drawPath(
                Path().apply {
                    moveTo(w * 0.402f, h * 0.34f)
                    lineTo(w * 0.398f, h * 0.275f)
                    lineTo(w * 0.435f, h * 0.315f)
                    close()
                },
                color = furMid,
            )
            drawPath(
                Path().apply {
                    moveTo(w * 0.518f, h * 0.34f)
                    lineTo(w * 0.530f, h * 0.275f)
                    lineTo(w * 0.492f, h * 0.315f)
                    close()
                },
                color = furMid,
            )

            // Head
            drawOval(
                color = furLight,
                topLeft = Offset(w * 0.385f, h * 0.28f),
                size = Size(w * 0.165f, h * 0.19f),
            )

            // Big surprised eyes
            val eyeR = w * 0.032f
            val leftEye = Offset(w * 0.432f, h * 0.365f)
            val rightEye = Offset(w * 0.498f, h * 0.372f)
            if (isBlinking) {
                listOf(leftEye, rightEye).forEach { center ->
                    drawLine(
                        color = pupilColor,
                        start = Offset(center.x - eyeR * 0.7f, center.y),
                        end = Offset(center.x + eyeR * 0.7f, center.y),
                        strokeWidth = w * 0.012f,
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                listOf(leftEye, rightEye).forEach { center ->
                    drawCircle(color = Color.White, radius = eyeR, center = center)
                    drawCircle(
                        color = eyeOutline.copy(alpha = 0.45f),
                        radius = eyeR,
                        center = center,
                        style = Stroke(width = w * 0.006f),
                    )
                }
                drawCircle(color = pupilColor, radius = eyeR * 0.42f, center = Offset(leftEye.x + eyeR * 0.18f, leftEye.y + eyeR * 0.08f))
                drawCircle(color = pupilColor, radius = eyeR * 0.42f, center = Offset(rightEye.x - eyeR * 0.18f, rightEye.y + eyeR * 0.08f))
                drawCircle(color = Color.White, radius = eyeR * 0.16f, center = Offset(leftEye.x + eyeR * 0.3f, leftEye.y - eyeR * 0.15f))
                drawCircle(color = Color.White, radius = eyeR * 0.16f, center = Offset(rightEye.x - eyeR * 0.05f, rightEye.y - eyeR * 0.15f))
            }

            // Nose & open chewing mouth
            val noseCenter = Offset(w * 0.46f, h * 0.405f)
            drawPath(
                Path().apply {
                    moveTo(noseCenter.x - w * 0.012f, noseCenter.y)
                    lineTo(noseCenter.x + w * 0.012f, noseCenter.y)
                    lineTo(noseCenter.x, noseCenter.y + h * 0.016f)
                    close()
                },
                color = Color(0xFF6D4C41),
            )
            // Mouth with teeth biting wire
            drawOval(
                color = mouthPink,
                topLeft = Offset(w * 0.438f, h * 0.422f + chewBob * 0.5f),
                size = Size(w * 0.044f, h * 0.036f),
            )
            drawLine(
                color = Color.White,
                start = Offset(w * 0.445f, h * 0.436f + chewBob * 0.5f),
                end = Offset(w * 0.475f, h * 0.436f + chewBob * 0.5f),
                strokeWidth = w * 0.010f,
                cap = StrokeCap.Round,
            )

            // Severed wire held by right paw & chewed in mouth
            val leftWire = Path().apply {
                moveTo(w * 0.15f, h * 0.85f)
                cubicTo(w * 0.28f, h * 0.84f, w * 0.19f, h * 0.64f, w * 0.305f, h * 0.525f)
                cubicTo(w * 0.36f, h * 0.47f, w * 0.42f, h * 0.435f, w * 0.458f, h * 0.434f + chewBob * 0.5f)
                cubicTo(w * 0.495f, h * 0.435f, w * 0.525f, h * 0.465f, w * 0.530f, h * 0.525f)
            }
            drawPath(
                path = leftWire,
                color = wireColor,
                style = Stroke(width = w * 0.012f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // Tiny copper tip on dangling chewed end
            drawCircle(color = Color(0xFF4DB6AC), radius = w * 0.008f, center = Offset(w * 0.530f, h * 0.528f))

            // Right paw holding the wire
            drawOval(
                color = furPaw,
                topLeft = Offset(w * 0.285f, h * 0.50f),
                size = Size(w * 0.075f, h * 0.055f),
            )
        }
    }
}
