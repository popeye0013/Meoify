package com.meoify.music.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meoify.music.ui.navigation.LocalSettings

/** Standalone filter chip with optional Frosted Glass glassmorphism finish. */
@Composable
fun PillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
    leadingIcon: ImageVector? = null,
) {
    val settings = LocalSettings.current
    val glassOn = settings.blurFilterPills && !selected
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val glassAlpha = (0.64f - ((settings.blurIntensity - 12) / 48f) * 0.28f).coerceIn(0.36f, 0.64f)
    val contentColor = if (selected) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val chipBorder = when {
        selected -> null
        glassOn -> BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                if (dark) {
                    listOf(Color.White.copy(alpha = 0.30f), Color.White.copy(alpha = 0.08f))
                } else {
                    listOf(Color.White.copy(alpha = 0.78f), MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                },
            ),
        )
        else -> null
    }
    Surface(
        onClick = onClick,
        shape = shape,
        color = when {
            selected -> MaterialTheme.colorScheme.primary
            glassOn -> containerColor.copy(alpha = glassAlpha)
            else -> containerColor
        },
        border = chipBorder,
        modifier = modifier,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = if (glassOn) {
                Modifier.background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.10f else 0.32f),
                            Color.Transparent,
                        ),
                    ),
                )
            } else {
                Modifier
            },
        ) {
            Row(
                modifier = Modifier.padding(contentPadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                if (leadingIcon != null) {
                    Icon(
                        imageVector = leadingIcon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
    }
}
