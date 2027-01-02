package com.meoify.music.ui.screens.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.meoify.music.playback.SleepTimerOption
import com.meoify.music.playback.SleepTimerState
import com.meoify.music.ui.components.MeoifyIcons
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.components.connectedVerticalItemShape

/** Bottom sheet with Material 3 Expressive connected button cards for sleep timer options. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SleepTimerDialog(
    sleepTimer: SleepTimerState,
    sleepLeftMinutes: Int?,
    hasTrack: Boolean,
    hasQueue: Boolean,
    onSelect: (SleepTimerOption) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = scheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
                .selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (sleepTimer.isActive) scheme.primaryContainer else scheme.surfaceContainerHigh,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        imageVector = MeoifyIcons.Timer,
                        contentDescription = null,
                        tint = if (sleepTimer.isActive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        modifier = Modifier.padding(11.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Sleep timer",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = when (sleepTimer.option) {
                            SleepTimerOption.Off -> "Pause playback automatically after a while."
                            is SleepTimerOption.AfterMinutes -> sleepLeftMinutes?.let {
                                "Playback pauses in about $it min."
                            } ?: "Pause playback automatically after a while."
                            SleepTimerOption.EndOfTrack -> "Playback pauses at the end of the current track."
                            SleepTimerOption.EndOfQueue -> "Playback pauses at the end of the current queue."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            // Duration button cards (5, 15, 30, 60 min)
            val durations = listOf(5, 15, 30, 60)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                durations.forEachIndexed { idx, minutes ->
                    val option = SleepTimerOption.AfterMinutes(minutes)
                    val selected = sleepTimer.option == option
                    Surface(
                        onClick = { onSelect(option) },
                        shape = connectedHorizontalItemShape(idx, durations.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh,
                        modifier = Modifier
                            .weight(1f)
                            .height(58.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "$minutes",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
                            )
                            Text(
                                text = "min",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    scheme.onPrimaryContainer.copy(alpha = 0.8f)
                                } else {
                                    scheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // Playback-based & Off connected button cards
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SleepTimerButtonCard(
                    index = 0,
                    count = 3,
                    label = "End of current track",
                    option = SleepTimerOption.EndOfTrack,
                    selected = sleepTimer.option == SleepTimerOption.EndOfTrack,
                    enabled = hasTrack,
                    onSelect = onSelect,
                )
                SleepTimerButtonCard(
                    index = 1,
                    count = 3,
                    label = "End of current queue",
                    option = SleepTimerOption.EndOfQueue,
                    selected = sleepTimer.option == SleepTimerOption.EndOfQueue,
                    enabled = hasQueue,
                    onSelect = onSelect,
                )
                SleepTimerButtonCard(
                    index = 2,
                    count = 3,
                    label = if (sleepTimer.isActive) "Turn off timer" else "Off",
                    option = SleepTimerOption.Off,
                    selected = !sleepTimer.isActive,
                    onSelect = onSelect,
                )
            }

            Spacer(Modifier.height(2.dp))

            FilledTonalButton(
                onClick = onDismiss,
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("Close", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun SleepTimerButtonCard(
    index: Int,
    count: Int,
    label: String,
    option: SleepTimerOption,
    selected: Boolean,
    enabled: Boolean = true,
    onSelect: (SleepTimerOption) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = { onSelect(option) },
        enabled = enabled,
        shape = connectedVerticalItemShape(index, count, outer = 20.dp, inner = 6.dp),
        color = when {
            !enabled -> scheme.surfaceContainerHigh.copy(alpha = 0.5f)
            selected -> scheme.primaryContainer
            else -> scheme.surfaceContainerHigh
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = when (option) {
                    SleepTimerOption.EndOfTrack -> MeoifyIcons.MusicNote
                    SleepTimerOption.EndOfQueue -> MeoifyIcons.QueueMusic
                    SleepTimerOption.Off -> MeoifyIcons.Close
                    is SleepTimerOption.AfterMinutes -> MeoifyIcons.Timer
                },
                contentDescription = null,
                tint = when {
                    !enabled -> scheme.onSurface.copy(alpha = 0.38f)
                    selected -> scheme.onPrimaryContainer
                    else -> scheme.primary
                },
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = when {
                    !enabled -> scheme.onSurface.copy(alpha = 0.38f)
                    selected -> scheme.onPrimaryContainer
                    else -> scheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
            RadioButton(
                selected = selected,
                onClick = null,
                enabled = enabled,
            )
        }
    }
}
