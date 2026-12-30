package com.meoify.music.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meoify.music.ui.navigation.LocalSettings

/** Pill filter chip matching the Search bar's surfaceContainerHigh / primary pill style. */
@Composable
fun PillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(50),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
) {
    val settings = LocalSettings.current
    val glassOn = settings.blurFilterPills && !selected
    val glassAlpha = (0.78f - ((settings.blurIntensity - 12) / 48f) * 0.24f).coerceIn(0.54f, 0.78f)
    Surface(
        onClick = onClick,
        shape = shape,
        color = when {
            selected -> MaterialTheme.colorScheme.primary
            glassOn -> containerColor.copy(alpha = glassAlpha)
            else -> containerColor
        },
        border = if (glassOn) {
            BorderStroke(0.75.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f))
        } else {
            null
        },
        modifier = modifier,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                modifier = Modifier.padding(contentPadding),
            )
        }
    }
}
