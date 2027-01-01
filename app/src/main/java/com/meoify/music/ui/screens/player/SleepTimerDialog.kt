package com.meoify.music.ui.screens.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.meoify.music.playback.SleepTimerOption
import com.meoify.music.playback.SleepTimerState
import com.meoify.music.ui.components.MeoifyIcons

/** Renders timer choices; scheduling and selection remain with the caller. */
@Composable
internal fun SleepTimerDialog(
    sleepTimer: SleepTimerState,
    sleepLeftMinutes: Int?,
    hasTrack: Boolean,
    hasQueue: Boolean,
    onSelect: (SleepTimerOption) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sleep timer") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                listOf(5, 10, 15, 30, 45, 60).forEach { minutes ->
                    SleepTimerChoice(
                        label = "$minutes minutes",
                        option = SleepTimerOption.AfterMinutes(minutes),
                        selected = sleepTimer.option == SleepTimerOption.AfterMinutes(minutes),
                        onSelect = onSelect,
                    )
                }
                SleepTimerChoice(
                    label = "End of current track",
                    option = SleepTimerOption.EndOfTrack,
                    selected = sleepTimer.option == SleepTimerOption.EndOfTrack,
                    enabled = hasTrack,
                    onSelect = onSelect,
                )
                SleepTimerChoice(
                    label = "End of current queue",
                    option = SleepTimerOption.EndOfQueue,
                    selected = sleepTimer.option == SleepTimerOption.EndOfQueue,
                    enabled = hasQueue,
                    onSelect = onSelect,
                )
                SleepTimerChoice(
                    label = if (sleepTimer.isActive) "Turn off timer" else "Off",
                    option = SleepTimerOption.Off,
                    selected = !sleepTimer.isActive,
                    onSelect = onSelect,
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
            ) { Text("Close") }
        },
    )
}

@Composable
private fun SleepTimerChoice(
    label: String,
    option: SleepTimerOption,
    selected: Boolean,
    enabled: Boolean = true,
    onSelect: (SleepTimerOption) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) scheme.secondaryContainer else Color.Transparent)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = { onSelect(option) },
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (option == SleepTimerOption.Off) MeoifyIcons.Close else MeoifyIcons.Timer,
            contentDescription = null,
            tint = if (enabled) scheme.primary else scheme.onSurface.copy(alpha = 0.38f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = when {
                !enabled -> scheme.onSurface.copy(alpha = 0.38f)
                selected -> scheme.onSecondaryContainer
                else -> scheme.onSurface
            },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled,
        )
    }
}
