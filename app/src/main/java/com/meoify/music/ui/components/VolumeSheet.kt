package com.meoify.music.ui.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Battery0Bar
import androidx.compose.material.icons.filled.Battery1Bar
import androidx.compose.material.icons.filled.Battery2Bar
import androidx.compose.material.icons.filled.Battery3Bar
import androidx.compose.material.icons.filled.Battery4Bar
import androidx.compose.material.icons.filled.Battery5Bar
import androidx.compose.material.icons.filled.Battery6Bar
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.BatteryUnknown
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Speaker
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.meoify.music.playback.isBluetoothAudio

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VolumeSheet(
    selectedOutputType: Int,
    selectedOutputDeviceId: Int?,
    bluetoothBattery: Int?,
    onSelectDevice: (AudioDeviceInfo) -> Unit,
    onRefreshBattery: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var volume by remember { mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)) }
    var lastVolume by remember { mutableStateOf(volume.coerceAtLeast(1)) }
    LaunchedEffect(selectedOutputDeviceId, selectedOutputType) {
        volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        if (volume > 0) lastVolume = volume
    }
    val isBluetooth = selectedOutputType.isBluetoothAudio()
    val batteryPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onRefreshBattery(null)
    }
    LaunchedEffect(isBluetooth) {
        if (isBluetooth && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
        ) batteryPermission.launch(Manifest.permission.BLUETOOTH_CONNECT)
    }

    fun setVolume(value: Int) {
        val level = value.coerceIn(0, max)
        volume = level
        if (level > 0) lastVolume = level
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
    }

    val devices = remember(selectedOutputType, selectedOutputDeviceId) { outputDevices(context, audio) }
    val current = devices.firstOrNull { it.device.id == selectedOutputDeviceId } ?: devices.firstOrNull()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
            Text("Output & volume", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text("Choose where audio plays and adjust volume", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(Modifier.height(18.dp))
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(current?.icon ?: Icons.Filled.Speaker, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(current?.title ?: "Phone speaker", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(if (isBluetooth && bluetoothBattery != null) "${current?.subtitle ?: "Bluetooth"} · $bluetoothBattery%" else current?.subtitle ?: "Built-in speaker", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${volume * 100 / max}%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { setVolume(if (volume == 0) lastVolume else 0) }, modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                            Icon(if (volume == 0) Icons.Filled.VolumeOff else Icons.Filled.VolumeDown, contentDescription = if (volume == 0) "Unmute" else "Mute")
                        }
                        Slider(
                            value = volume.toFloat(),
                            onValueChange = { setVolume(it.toInt()) },
                            valueRange = 0f..max.toFloat(),
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(thumbColor = MaterialTheme.colorScheme.primary, activeTrackColor = MaterialTheme.colorScheme.primary)
                        )
                        IconButton(onClick = { setVolume((volume + 1).coerceAtMost(max)) }, modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Volume up")
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text("Devices", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            devices.forEach { output ->
                val selected = output.device.id == selectedOutputDeviceId || (selectedOutputDeviceId == null && output.isBuiltIn)
                Surface(
                    onClick = { onSelectDevice(output.device) },
                    shape = RoundedCornerShape(18.dp),
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.size(40.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(output.icon, null, tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(output.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface)
                            Text(output.subtitle, style = MaterialTheme.typography.bodySmall, color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            FilledTonalButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.Bluetooth, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pair new device")
            }
        }
    }
}

private data class AudioOutput(val key: String, val title: String, val subtitle: String, val device: AudioDeviceInfo, val icon: ImageVector, val isBuiltIn: Boolean)

private fun outputDevices(context: Context, audio: AudioManager): List<AudioOutput> {
    val devices = runCatching { audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }
        .getOrDefault(emptyArray())
        .toList()
        .distinctBy { it.id }
        .filter { it.isKnownOutputType() }
    val localBtAddress = localBluetoothAddress(context)
    val filtered = devices.filterNot { d ->
        d.type.isBluetoothAudio() && localBtAddress != null && d.address.equals(localBtAddress, ignoreCase = true)
    }
    val builtIn = filtered.filter { it.isBuiltInSpeaker() }
        .minByOrNull { if (it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE) 1 else 0 }
    val others = filtered.filterNot { it.isBuiltInSpeaker() }
        .sortedWith(compareBy<AudioDeviceInfo> { it.bluetoothPriority() }.thenBy { it.type })
        .fold(mutableListOf<AudioDeviceInfo>()) { acc, device ->
            val dominated = acc.any { existing -> samePhysicalOutput(existing, device) }
            if (!dominated) {
                val replaceIndex = acc.indexOfFirst { existing -> samePhysicalOutput(device, existing) && device.bluetoothPriority() < existing.bluetoothPriority() }
                if (replaceIndex >= 0) acc[replaceIndex] = device else acc += device
            }
            acc
        }
        .let { deduped ->
            val bt = deduped.filter { it.type.isBluetoothAudio() }
            if (bt.size <= 1) deduped else {
                val a2dp = bt.filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
                if (a2dp.isNotEmpty()) {
                    // Prefer classic A2DP media endpoints; BLE/SCO duplicates often
                    // appear as a second entry for the same earbuds.
                    deduped.filter { !it.type.isBluetoothAudio() } + a2dp
                } else {
                    deduped
                }
            }
        }
    return listOfNotNull(builtIn?.let { device ->
        AudioOutput("builtin-speaker", "Phone speaker", "Built-in speaker", device, Icons.Filled.Speaker, true)
    }) + others.map { device ->
        val name = device.productName()
        AudioOutput(device.outputKey(), name.ifBlank { outputLabel(device.type) }, outputLabel(device.type), device, outputIcon(device.type), false)
    }
}

private fun samePhysicalOutput(a: AudioDeviceInfo, b: AudioDeviceInfo): Boolean {
    if (a.id == b.id) return true
    val aAddr = a.addressOrNull()
    val bAddr = b.addressOrNull()
    if (a.type.isBluetoothAudio() && b.type.isBluetoothAudio()) {
        if (aAddr != null && bAddr != null) return aAddr == bAddr
        val aName = a.normalizedProductName()
        val bName = b.normalizedProductName()
        if (aName.isNotBlank() && bName.isNotBlank()) return aName == bName
    }
    return false
}

private fun AudioDeviceInfo.bluetoothPriority(): Int = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> 0
    AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST -> 1
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> 2
    else -> 10
}

private fun AudioDeviceInfo.addressOrNull(): String? =
    runCatching { address }.getOrNull()?.trim()?.takeIf { it.isNotBlank() && it != "00:00:00:00:00:00" }?.uppercase()

private fun AudioDeviceInfo.normalizedProductName(): String =
    productName().lowercase().replace(Regex("\\s+"), " ").trim()

private fun AudioDeviceInfo.isKnownOutputType(): Boolean = when (type) {
    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE,
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY,
    AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_LINE_ANALOG, AudioDeviceInfo.TYPE_LINE_DIGITAL -> true
    else -> if (Build.VERSION.SDK_INT >= 31) type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER else false
}
private fun AudioDeviceInfo.isBuiltInSpeaker(): Boolean =
    type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER || type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE
private fun AudioDeviceInfo.bluetoothKey(): String { val addr = runCatching { address }.getOrNull()?.trim().orEmpty(); return if (type.isBluetoothAudio() && addr.isNotBlank()) "bt|$addr" else outputKey() }
private fun localBluetoothAddress(context: Context): String? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return null
        mgr?.adapter?.address
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)?.adapter?.address
    }
} catch (_: Exception) { null }
private fun AudioDeviceInfo.outputKey(): String = "${type}|${productName().lowercase()}"
private fun AudioDeviceInfo.productName(): String = runCatching { productName?.toString()?.trim() }.getOrNull().orEmpty()
fun outputIcon(type: Int): ImageVector = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> Icons.Filled.Bluetooth
    AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> Icons.Filled.Headset
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> Icons.Filled.Usb
    else -> Icons.Filled.Speaker
}
fun batteryIcon(level: Int?): ImageVector = when {
    level == null -> Icons.Filled.BatteryUnknown
    level >= 95 -> Icons.Filled.BatteryFull
    level >= 80 -> Icons.Filled.Battery6Bar
    level >= 65 -> Icons.Filled.Battery5Bar
    level >= 50 -> Icons.Filled.Battery4Bar
    level >= 35 -> Icons.Filled.Battery3Bar
    level >= 20 -> Icons.Filled.Battery2Bar
    level >= 10 -> Icons.Filled.Battery1Bar
    else -> Icons.Filled.Battery0Bar
}
fun batteryColor(level: Int?): Color = when {
    level == null -> Color.Gray
    level < 20 -> Color(0xFFEF4444)
    level < 50 -> Color(0xFFF59E0B)
    else -> Color(0xFF22C55E)
}
fun outputLabel(type: Int): String = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth device"
    AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headset"
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headphones"
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB audio"
    AudioDeviceInfo.TYPE_HDMI -> "HDMI output"
    else -> "Phone speaker"
}
