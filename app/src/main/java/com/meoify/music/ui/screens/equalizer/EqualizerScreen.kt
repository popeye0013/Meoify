package com.meoify.music.ui.screens.equalizer

import com.meoify.music.ui.components.MeoifyIcons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.meoify.music.MeoifyApplication
import com.meoify.music.playback.AudioEngineController
import com.meoify.music.playback.AvlMode
import com.meoify.music.playback.EqBandCount
import com.meoify.music.playback.EqualizerState
import com.meoify.music.playback.OutputDeviceProfile
import com.meoify.music.playback.RoomAcoustics
import com.meoify.music.playback.SoundMode
import com.meoify.music.ui.components.connectedHorizontalItemShape
import com.meoify.music.ui.navigation.LocalPlayerState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EqualizerScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val app = context.applicationContext as MeoifyApplication
    val engine = app.container.audioEngine
    val eqState by engine.state.collectAsStateWithLifecycle()
    val playerState = LocalPlayerState.current
    val haptic = LocalHapticFeedback.current

    val scheme = MaterialTheme.colorScheme
    val active = eqState.enabled && !eqState.bypassed

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Top App Bar with instant A/B Bypass pill toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MeoifyIcons.ArrowBack,
                        contentDescription = "Back",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Spatial & EQ",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    text = if (eqState.bypassed) "A/B Bypass Active" else "Dolby-inspired DSP Engine",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (eqState.bypassed) scheme.error else scheme.primary,
                )
            }
            val bypassBg by animateColorAsState(
                targetValue = if (eqState.bypassed) scheme.errorContainer else scheme.primaryContainer,
                label = "bypassBg",
            )
            val bypassFg by animateColorAsState(
                targetValue = if (eqState.bypassed) scheme.onErrorContainer else scheme.onPrimaryContainer,
                label = "bypassFg",
            )
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    engine.toggleBypass()
                },
                shape = RoundedCornerShape(if (eqState.bypassed) 14.dp else 999.dp),
                color = bypassBg,
            ) {
                Text(
                    text = if (eqState.bypassed) "Bypassed" else "A/B Active",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = bypassFg,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    engine.reset()
                },
                shape = CircleShape,
                color = scheme.surfaceContainerHigh,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = MeoifyIcons.Refresh,
                        contentDescription = "Reset DSP",
                        tint = scheme.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. AI Sound Optimization Engine Hero Card
            AiOptimizationHeroCard(
                state = eqState,
                onToggleAi = engine::setAiAutoTune,
                onSelectDevice = engine::selectDeviceProfile,
            )

            // 2. Smart Sound Modes & Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Sound Modes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val modes = SoundMode.entries
                    modes.forEachIndexed { idx, mode ->
                        val selected = eqState.soundMode == mode
                        val chipShape = connectedHorizontalItemShape(idx, modes.size, outer = 20.dp, inner = 6.dp)
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                engine.selectSoundMode(mode)
                            },
                            shape = chipShape,
                            color = if (selected) scheme.primary else scheme.surfaceContainerHigh,
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) scheme.onPrimary else scheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            // 3. Multi-Band Equalizer + Bezier Curve + Live Reactive Spectrum Visualizer
            val eqCardShape = RoundedCornerShape(28.dp)
            Surface(
                shape = eqCardShape,
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Parametric Equalizer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "20 Hz – 20 kHz · Q ${"%.1f".format(eqState.qFactor)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        val bands = eqState.activeBands()
                        val peakBandDb = bands.maxByOrNull { kotlin.math.abs(it) } ?: 0f
                        val displayDb = if (kotlin.math.abs(peakBandDb) >= 0.05f) peakBandDb else eqState.preAmpDb
                        val displayRounded = (displayDb * 10f).roundToInt() / 10f
                        val preAmpLabel = when {
                            displayRounded > 0f -> "+${"%.1f".format(displayRounded)} dB"
                            displayRounded < 0f -> "${"%.1f".format(displayRounded)} dB"
                            else -> "0.0 dB"
                        }
                        Surface(
                            shape = CircleShape,
                            color = scheme.primaryContainer,
                        ) {
                            Text(
                                text = preAmpLabel,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = scheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        EqBandCount.entries.forEachIndexed { idx, count ->
                            SegmentedButton(
                                selected = eqState.bandCount == count,
                                onClick = { engine.setBandCount(count) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = EqBandCount.entries.size,
                                ),
                            ) {
                                Text(count.label, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Bezier Frequency Response Curve + Live Spectrum Visualizer
                    FrequencyResponseVisualizer(
                        bands = eqState.activeBands(),
                        isPlaying = playerState.isPlaying && active,
                        active = active,
                        primaryColor = scheme.primary,
                        secondaryColor = scheme.tertiary,
                        surfaceColor = scheme.surfaceContainerHighest,
                    )

                    // Tactile Band Sliders (±12 dB)
                    val bands = eqState.activeBands()
                    val labels = if (eqState.bandCount == EqBandCount.TEN) {
                        AudioEngineController.LABELS_10
                    } else {
                        AudioEngineController.FREQS_31.map { f ->
                            if (f >= 1000f) "${(f / 1000f).let { if (it % 1f == 0f) it.toInt() else it }}k"
                            else "${f.toInt()}"
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        bands.forEachIndexed { index, db ->
                            EqBandColumn(
                                label = labels.getOrElse(index) { "" },
                                gainDb = db,
                                onGainChange = { next -> engine.setBandGain(index, next) },
                            )
                        }
                    }

                    // Pre-Amp & Q-Factor Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val preAmpRounded = (eqState.preAmpDb * 10f).roundToInt() / 10f
                            val preAmpText = when {
                                preAmpRounded > 0f -> "+${"%.1f".format(preAmpRounded)} dB"
                                preAmpRounded < 0f -> "${"%.1f".format(preAmpRounded)} dB"
                                else -> "0.0 dB"
                            }
                            Text(
                                text = "Pre-Amp ($preAmpText)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Slider(
                                value = eqState.preAmpDb,
                                onValueChange = { raw ->
                                    engine.setPreAmp(if (kotlin.math.abs(raw) < 0.25f) 0f else raw)
                                },
                                valueRange = -12f..12f,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Q-Factor (${"%.2f".format(eqState.qFactor)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Slider(
                                value = eqState.qFactor,
                                onValueChange = { engine.setQFactor(it) },
                                valueRange = 0.5f..4.0f,
                            )
                        }
                    }
                }
            }

            // 4. Spatial & Acoustic Enhancement
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.SurroundSound,
                            contentDescription = null,
                            tint = scheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Spatial & Acoustic Engine",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RotaryDialCard(
                            title = "Surround",
                            value = eqState.surroundVirtualizer,
                            onValueChange = engine::setSurroundVirtualizer,
                            modifier = Modifier.weight(1f),
                        )
                        RotaryDialCard(
                            title = "Sub-Bass",
                            value = eqState.subBassEnhancer,
                            onValueChange = engine::setSubBassEnhancer,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        RotaryDialCard(
                            title = "Vocal Clarity",
                            value = eqState.vocalClarity,
                            onValueChange = engine::setVocalClarity,
                            modifier = Modifier.weight(1f),
                        )
                        RotaryDialCard(
                            title = "Air / Brilliance",
                            value = eqState.airBrilliance,
                            onValueChange = engine::setAirBrilliance,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Text(
                        text = "Room Acoustics",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        RoomAcoustics.entries.forEachIndexed { idx, room ->
                            SegmentedButton(
                                selected = eqState.roomAcoustics == room,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    engine.setRoomAcoustics(room)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = RoomAcoustics.entries.size,
                                ),
                            ) {
                                Text(room.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 5. Smart Loudness & Dynamics Control
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = scheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Loudness & Dynamics",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                            )
                            Text(
                                text = "Adaptive Volume Leveler & -0.1 dBFS Limiter",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = "${eqState.targetLufs.roundToInt()} LUFS",
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Black,
                            color = scheme.primary,
                        )
                    }

                    Text(
                        text = "Adaptive Volume Leveler (AVL)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        AvlMode.entries.forEachIndexed { idx, avl ->
                            SegmentedButton(
                                selected = eqState.avlMode == avl,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    engine.setAvlMode(avl)
                                },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = AvlMode.entries.size,
                                ),
                            ) {
                                Text(avl.label, maxLines = 1)
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "Target Loudness (${eqState.targetLufs.roundToInt()} LUFS)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Slider(
                            value = eqState.targetLufs,
                            onValueChange = engine::setTargetLufs,
                            valueRange = -23f..-8f,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "True-Peak Limiter (-0.1 dBFS)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Multi-band compressor prevents digital clipping",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = eqState.limiterEnabled,
                            onCheckedChange = engine::setLimiterEnabled,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiOptimizationHeroCard(
    state: EqualizerState,
    onToggleAi: (Boolean) -> Unit,
    onSelectDevice: (OutputDeviceProfile) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = scheme.primaryContainer.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = scheme.primary,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            MeoifyIcons.AutoAwesome,
                            contentDescription = null,
                            tint = scheme.onPrimary,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "SPATIAL AI",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = scheme.onPrimary,
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Switch(
                    checked = state.aiAutoTune,
                    onCheckedChange = onToggleAi,
                )
            }

            Column {
                Text(
                    text = "AI Auto-Tune · ${state.detectedGenre}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.onPrimaryContainer,
                )
                Text(
                    text = "Balances vocals, bass, drums & highs and tames sibilance for your output device",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }

            // Real-time stem levels
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StemBar("Vocals", state.vocalsStem, Modifier.weight(1f))
                StemBar("Bass", state.bassStem, Modifier.weight(1f))
                StemBar("Drums", state.drumsStem, Modifier.weight(1f))
                StemBar("Highs", state.highsStem, Modifier.weight(1f))
            }

            // Output Device Profile selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutputDeviceProfile.entries.forEach { profile ->
                    val selected = state.deviceProfile == profile
                    Surface(
                        onClick = { onSelectDevice(profile) },
                        shape = CircleShape,
                        color = if (selected) scheme.primary else scheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                MeoifyIcons.Headphones,
                                contentDescription = null,
                                tint = if (selected) scheme.onPrimary else scheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = profile.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) scheme.onPrimary else scheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StemBar(
    label: String,
    level: Float,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val animated by animateFloatAsState(
        targetValue = level.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "stemBar",
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = scheme.onPrimaryContainer,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(scheme.onPrimaryContainer.copy(alpha = 0.18f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(scheme.primary),
            )
        }
    }
}

@Composable
private fun FrequencyResponseVisualizer(
    bands: List<Float>,
    isPlaying: Boolean,
    active: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    surfaceColor: Color,
) {
    val transition = rememberInfiniteTransition(label = "spectrumPhase")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    val spectrum = remember(bands, phase, isPlaying) {
        AudioEngineController.sampleSpectrum(bands, phase, isPlaying)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(surfaceColor)
            .padding(12.dp),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val midY = h / 2f

            // Zero dB reference line
            drawLine(
                color = Color.Gray.copy(alpha = 0.25f),
                start = Offset(0f, midY),
                end = Offset(w, midY),
                strokeWidth = 2f,
            )

            // Reactive spectrum bars
            val barSlot = w / spectrum.size.coerceAtLeast(1)
            val barWidth = (barSlot * 0.55f).coerceAtLeast(3f)
            spectrum.forEachIndexed { idx, amp ->
                val barH = amp * h * 0.85f
                val x = idx * barSlot + (barSlot - barWidth) / 2f
                drawRoundRect(
                    color = secondaryColor.copy(alpha = if (active) 0.28f else 0.12f),
                    topLeft = Offset(x, h - barH),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }

            // Smooth Bezier EQ curve
            if (bands.size >= 2) {
                val points = bands.mapIndexed { i, db ->
                    val x = (i.toFloat() / (bands.size - 1)) * w
                    val normY = 1f - ((db + 12f) / 24f).coerceIn(0f, 1f)
                    Offset(x, normY * h)
                }
                val curvePath = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 0 until points.lastIndex) {
                        val p0 = points[i]
                        val p1 = points[i + 1]
                        val cx = (p0.x + p1.x) / 2f
                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(curvePath)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            primaryColor.copy(alpha = if (active) 0.30f else 0.10f),
                            Color.Transparent,
                        ),
                    ),
                )
                drawPath(
                    path = curvePath,
                    color = if (active) primaryColor else primaryColor.copy(alpha = 0.45f),
                    style = Stroke(width = 5f, cap = StrokeCap.Round),
                )
                points.forEach { pt ->
                    drawCircle(
                        color = primaryColor,
                        radius = 6f,
                        center = pt,
                    )
                }
            }
        }
    }
}

@Composable
private fun EqBandColumn(
    label: String,
    gainDb: Float,
    onGainChange: (Float) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val currentOnGainChange by rememberUpdatedState(onGainChange)
    var lastDetent by remember { mutableIntStateOf(gainDb.roundToInt()) }
    val animatedDb by animateFloatAsState(
        targetValue = gainDb,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "eqBand",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(56.dp),
    ) {
        val roundedGain = animatedDb.roundToInt()
        Text(
            text = if (roundedGain > 0) "+$roundedGain" else "$roundedGain",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Box(
            modifier = Modifier
                .height(132.dp)
                .width(42.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .pointerInput(label) {
                    detectTapGestures { offset ->
                        val frac = 1f - (offset.y / size.height).coerceIn(0f, 1f)
                        val db = -12f + frac * 24f
                        val detent = db.roundToInt()
                        if (detent != lastDetent) {
                            lastDetent = detent
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentOnGainChange(db)
                    }
                }
                .pointerInput(label) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        val frac = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                        val db = -12f + frac * 24f
                        val detent = db.roundToInt()
                        if (detent != lastDetent) {
                            lastDetent = detent
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentOnGainChange(db)
                    }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            val fillFrac = ((animatedDb + 12f) / 24f).coerceIn(0.05f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((132f * fillFrac).dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)),
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RotaryDialCard(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val animated by animateFloatAsState(
        targetValue = value.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "rotaryDial",
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .pointerInput(title) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val delta = (dragAmount.x - dragAmount.y) / 180f
                            val next = (currentValue + delta).coerceIn(0f, 1f)
                            if ((next * 10).roundToInt() != (currentValue * 10).roundToInt()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            currentOnValueChange(next)
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 10.dp.toPx()
                    drawArc(
                        color = scheme.outlineVariant.copy(alpha = 0.35f),
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    drawArc(
                        color = scheme.primary,
                        startAngle = 135f,
                        sweepAngle = 270f * animated,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                Text(
                    text = "${(animated * 100).roundToInt()}%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Slider(
                value = value,
                onValueChange = onValueChange,
                colors = SliderDefaults.colors(thumbColor = scheme.primary),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
