package com.meoify.music.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRouter
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material3.Button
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.meoify.music.playback.isBluetoothAudio

private enum class OutputSheetTab(val label: String) {
    DEVICES("Bluetooth"),
    CAST("Cast"),
}

/**
 * Redesigned Material 3 Expressive Output & Cast bottom sheet with a connected
 * `Bluetooth` | `Cast` mode switcher beneath the live volume hero card.
 */
@SuppressLint("MissingPermission")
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
    val bluetoothAdapter: BluetoothAdapter? = remember {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }
    val mediaRouter = remember {
        runCatching { context.getSystemService(Context.MEDIA_ROUTER_SERVICE) as? MediaRouter }.getOrNull()
    }
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var volume by remember { mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)) }
    var lastVolume by remember { mutableStateOf(volume.coerceAtLeast(1)) }
    var activeTab by remember { mutableStateOf(OutputSheetTab.DEVICES) }
    var devices by remember { mutableStateOf(outputDevices(context, audio)) }
    val discovered = remember { mutableStateListOf<BluetoothDevice>() }
    var scanning by remember { mutableStateOf(false) }
    var pairingAddress by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val castRoutes = remember(mediaRouter, activeTab) {
        if (mediaRouter == null) emptyList()
        else runCatching {
            (0 until mediaRouter.routeCount)
                .map { mediaRouter.getRouteAt(it) }
                .filter { route ->
                    route.isEnabled && (
                        route.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_VIDEO != 0 ||
                            route.supportedTypes and MediaRouter.ROUTE_TYPE_LIVE_AUDIO != 0
                        )
                }
                .distinctBy { it.name?.toString().orEmpty() }
        }.getOrDefault(emptyList())
    }

    LaunchedEffect(selectedOutputDeviceId, selectedOutputType) {
        volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, max)
        if (volume > 0) lastVolume = volume
        devices = outputDevices(context, audio)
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

    fun hasScanPermission(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
    }

    fun startDiscovery() {
        val adapter = bluetoothAdapter ?: run {
            statusMessage = "Bluetooth isn't available on this device"
            return
        }
        if (!adapter.isEnabled) {
            statusMessage = "Turn on Bluetooth to scan for nearby devices"
            runCatching { context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
            return
        }
        runCatching {
            discovered.clear()
            statusMessage = null
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            val started = adapter.startDiscovery()
            if (started) {
                scanning = true
            } else {
                scanning = false
                statusMessage = "Couldn't start Bluetooth scan — make sure Bluetooth & Location are enabled"
            }
        }.onFailure {
            scanning = false
            statusMessage = "Couldn't start Bluetooth scan"
        }
    }

    val scanPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.all { it }) {
            startDiscovery()
        } else {
            statusMessage = "Bluetooth permission is needed to find nearby devices"
        }
    }

    fun requestScan() {
        if (hasScanPermission()) {
            startDiscovery()
        } else {
            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            scanPermissionLauncher.launch(perms)
        }
    }

    DisposableEffect(context, bluetoothAdapter) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        if (device != null && discovered.none { it.address == device.address }) {
                            val extraName = intent.getStringExtra(BluetoothDevice.EXTRA_NAME)
                            val devName = runCatching { device.name }.getOrNull()
                            if (!extraName.isNullOrBlank() || !devName.isNullOrBlank()) {
                                discovered.add(device)
                            }
                        }
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_STARTED -> scanning = true
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> scanning = false
                    BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        val state = intent.getIntExtra(BluetoothDevice.EXTRA_BOND_STATE, BluetoothDevice.ERROR)
                        if (device != null && device.address == pairingAddress) {
                            when (state) {
                                BluetoothDevice.BOND_BONDED -> {
                                    pairingAddress = null
                                    statusMessage = "Paired with ${device.safeName()}"
                                }
                                BluetoothDevice.BOND_NONE -> {
                                    pairingAddress = null
                                    statusMessage = "Pairing cancelled or failed"
                                }
                            }
                        }
                        devices = outputDevices(context, audio)
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_STARTED)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        onDispose {
            runCatching { bluetoothAdapter?.cancelDiscovery() }
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    fun setVolume(value: Int) {
        val level = value.coerceIn(0, max)
        volume = level
        if (level > 0) lastVolume = level
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, level, 0)
    }

    val current = devices.firstOrNull { it.device.id == selectedOutputDeviceId } ?: devices.firstOrNull()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(start = 20.dp, end = 20.dp, bottom = 22.dp),
        ) {
            // Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (activeTab == OutputSheetTab.CAST) Icons.Rounded.Cast else MeoifyIcons.Speaker,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Audio Output",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Volume, Bluetooth & casting",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Volume & active output hero card (always visible)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = current?.icon ?: MeoifyIcons.Speaker,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = current?.title ?: "Phone speaker",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (isBluetooth && bluetoothBattery != null) {
                                    "${current?.subtitle ?: "Bluetooth"} · $bluetoothBattery%"
                                } else {
                                    current?.subtitle ?: "Built-in speaker"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = "${volume * 100 / max}%",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { setVolume(if (volume == 0) lastVolume else 0) },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            Icon(
                                if (volume == 0) MeoifyIcons.VolumeOff else MeoifyIcons.VolumeDown,
                                contentDescription = if (volume == 0) "Unmute" else "Mute",
                            )
                        }
                        Slider(
                            value = volume.toFloat(),
                            onValueChange = { setVolume(it.toInt()) },
                            valueRange = 0f..max.toFloat(),
                            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                        IconButton(
                            onClick = { setVolume((volume + 1).coerceAtMost(max)) },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                        ) {
                            Icon(MeoifyIcons.VolumeUp, contentDescription = "Volume up")
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Connected mode switcher: Bluetooth | Cast
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutputSheetTab.entries.forEachIndexed { idx, tab ->
                    val selected = activeTab == tab
                    Surface(
                        onClick = {
                            activeTab = tab
                            statusMessage = null
                        },
                        shape = connectedHorizontalItemShape(idx, OutputSheetTab.entries.size, outer = 20.dp, inner = 6.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (tab == OutputSheetTab.CAST) Icons.Rounded.Cast else MeoifyIcons.Bluetooth,
                                contentDescription = null,
                                tint = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "output_cast_tab",
            ) { tab ->
                when (tab) {
                    OutputSheetTab.DEVICES -> {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // Connected outputs
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Connected devices",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(bottom = 4.dp),
                                )
                                devices.forEachIndexed { idx, output ->
                                    val selected = output.device.id == selectedOutputDeviceId ||
                                        (selectedOutputDeviceId == null && output.isBuiltIn)
                                    Surface(
                                        onClick = {
                                            onSelectDevice(output.device)
                                            statusMessage = null
                                        },
                                        shape = connectedVerticalItemShape(idx, devices.size, outer = 20.dp, inner = 6.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceContainerHighest
                                                },
                                                modifier = Modifier.size(38.dp),
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        output.icon,
                                                        contentDescription = null,
                                                        tint = if (selected) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.size(19.dp),
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    output.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onSecondaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                                Text(
                                                    output.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant
                                                    },
                                                )
                                            }
                                            if (selected) {
                                                Icon(
                                                    MeoifyIcons.Check,
                                                    contentDescription = "Active output",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Pair new device
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Pair new device",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    FilledTonalButton(
                                        onClick = {
                                            if (scanning) {
                                                runCatching { bluetoothAdapter?.cancelDiscovery() }
                                                scanning = false
                                            } else {
                                                requestScan()
                                            }
                                        },
                                        shape = RoundedCornerShape(50),
                                    ) {
                                        if (scanning) {
                                            ExpressiveLoadingIndicator(modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Stop", fontWeight = FontWeight.SemiBold)
                                        } else {
                                            Icon(MeoifyIcons.Bluetooth, null, Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Scan", fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                if (discovered.isEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = statusMessage ?: if (scanning) {
                                                "Scanning for nearby Bluetooth speakers and headsets…"
                                            } else {
                                                "Tap Scan to discover and pair nearby Bluetooth devices right here."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(14.dp),
                                        )
                                    }
                                } else {
                                    if (statusMessage != null) {
                                        Text(
                                            text = statusMessage!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        discovered.forEachIndexed { idx, device ->
                                            val isBonded = runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                                            val isPairing = pairingAddress == device.address
                                            Surface(
                                                onClick = {
                                                    if (!hasScanPermission()) {
                                                        requestScan()
                                                        return@Surface
                                                    }
                                                    if (isBonded) {
                                                        statusMessage = "Connecting to ${device.safeName()}…"
                                                        val adapter = bluetoothAdapter
                                                        if (adapter == null) {
                                                            statusMessage = "Bluetooth isn't available on this device"
                                                            return@Surface
                                                        }
                                                        runCatching {
                                                            adapter.getProfileProxy(
                                                                context,
                                                                object : android.bluetooth.BluetoothProfile.ServiceListener {
                                                                    override fun onServiceConnected(
                                                                        profile: Int,
                                                                        proxy: android.bluetooth.BluetoothProfile?,
                                                                    ) {
                                                                        val connected = runCatching {
                                                                            proxy?.javaClass
                                                                                ?.getMethod("connect", BluetoothDevice::class.java)
                                                                                ?.invoke(proxy, device) as? Boolean
                                                                        }.getOrNull() == true
                                                                        runCatching { adapter.closeProfileProxy(profile, proxy) }
                                                                        if (connected) {
                                                                            statusMessage = "Connecting to ${device.safeName()}…"
                                                                            devices = outputDevices(context, audio)
                                                                        } else {
                                                                            statusMessage = "Couldn't connect directly — opening Bluetooth settings"
                                                                            runCatching {
                                                                                context.startActivity(
                                                                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                                                )
                                                                            }
                                                                        }
                                                                    }

                                                                    override fun onServiceDisconnected(profile: Int) {}
                                                                },
                                                                android.bluetooth.BluetoothProfile.A2DP,
                                                            )
                                                        }.onFailure {
                                                            statusMessage = "Opening Bluetooth settings to connect…"
                                                            runCatching {
                                                                context.startActivity(
                                                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                                                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                                )
                                                            }
                                                        }
                                                        return@Surface
                                                    }
                                                    runCatching {
                                                        bluetoothAdapter?.cancelDiscovery()
                                                        scanning = false
                                                        pairingAddress = device.address
                                                        val started = device.createBond()
                                                        statusMessage = if (started) {
                                                            "Pairing with ${device.safeName()}…"
                                                        } else {
                                                            pairingAddress = null
                                                            "Couldn't start pairing with ${device.safeName()}"
                                                        }
                                                    }.onFailure {
                                                        pairingAddress = null
                                                        statusMessage = "Couldn't pair with ${device.safeName()}"
                                                    }
                                                },
                                                shape = connectedVerticalItemShape(idx, discovered.size, outer = 20.dp, inner = 6.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = MaterialTheme.colorScheme.primaryContainer,
                                                        modifier = Modifier.size(38.dp),
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Icon(
                                                                imageVector = device.classIcon(),
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                                modifier = Modifier.size(19.dp),
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.width(12.dp))
                                                    Column(Modifier.weight(1f)) {
                                                        Text(
                                                            text = device.safeName(),
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                        Text(
                                                            text = when {
                                                                isPairing -> "Pairing…"
                                                                isBonded -> "Paired"
                                                                else -> "Tap to pair"
                                                            },
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutputSheetTab.CAST -> {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (castRoutes.isNotEmpty()) {
                                Text(
                                    text = "Available routes",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    castRoutes.forEachIndexed { idx, route ->
                                        val selected = mediaRouter?.getSelectedRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO) == route
                                        Surface(
                                            onClick = {
                                                runCatching {
                                                    mediaRouter?.selectRoute(MediaRouter.ROUTE_TYPE_LIVE_AUDIO, route)
                                                    statusMessage = "Switched to ${route.name}"
                                                }
                                            },
                                            shape = connectedVerticalItemShape(idx, castRoutes.size, outer = 20.dp, inner = 6.dp),
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                            },
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceContainerHighest
                                                    },
                                                    modifier = Modifier.size(38.dp),
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Cast,
                                                            contentDescription = null,
                                                            tint = if (selected) {
                                                                MaterialTheme.colorScheme.onPrimary
                                                            } else {
                                                                MaterialTheme.colorScheme.onSurfaceVariant
                                                            },
                                                            modifier = Modifier.size(19.dp),
                                                        )
                                                    }
                                                }
                                                Spacer(Modifier.width(12.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = route.name?.toString()?.takeIf { it.isNotBlank() } ?: "Wireless display",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    val desc = route.description?.toString()?.takeIf { it.isNotBlank() }
                                                        ?: if (selected) "Active route" else "Tap to cast"
                                                    Text(
                                                        text = desc,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                    )
                                                }
                                                if (selected) {
                                                    Icon(
                                                        imageVector = MeoifyIcons.Check,
                                                        contentDescription = "Selected route",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(20.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = statusMessage
                                            ?: "Make sure your TV or wireless speaker is on the same Wi-Fi network, then tap below to start casting.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val opened = runCatching {
                                        context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                                    }.isSuccess
                                    if (!opened) {
                                        statusMessage = "No cast settings available on this device"
                                    }
                                },
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                            ) {
                                Icon(Icons.Rounded.Cast, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Cast to TV / Wireless display", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class AudioOutput(
    val key: String,
    val title: String,
    val subtitle: String,
    val device: AudioDeviceInfo,
    val icon: ImageVector,
    val isBuiltIn: Boolean,
)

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
                val replaceIndex = acc.indexOfFirst { existing ->
                    samePhysicalOutput(device, existing) && device.bluetoothPriority() < existing.bluetoothPriority()
                }
                if (replaceIndex >= 0) acc[replaceIndex] = device else acc += device
            }
            acc
        }
        .let { deduped ->
            val bt = deduped.filter { it.type.isBluetoothAudio() }
            if (bt.size <= 1) deduped else {
                val a2dp = bt.filter { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
                if (a2dp.isNotEmpty()) {
                    deduped.filter { !it.type.isBluetoothAudio() } + a2dp
                } else {
                    deduped
                }
            }
        }
    return listOfNotNull(builtIn?.let { device ->
        AudioOutput("builtin-speaker", "Phone speaker", "Built-in speaker", device, MeoifyIcons.Speaker, true)
    }) + others.map { device ->
        val name = device.productName()
        AudioOutput(
            device.outputKey(),
            name.ifBlank { outputLabel(device.type) },
            outputLabel(device.type),
            device,
            outputIcon(device.type),
            false,
        )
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

private fun localBluetoothAddress(context: Context): String? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return null
        mgr?.adapter?.address
    } else {
        @Suppress("DEPRECATION")
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter?.address
    }
} catch (_: Exception) {
    null
}

private fun AudioDeviceInfo.outputKey(): String = "${type}|${productName().lowercase()}"
private fun AudioDeviceInfo.productName(): String = runCatching { productName?.toString()?.trim() }.getOrNull().orEmpty()

fun outputIcon(type: Int): ImageVector = when (type) {
    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> MeoifyIcons.Bluetooth
    AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> MeoifyIcons.Headset
    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> MeoifyIcons.Usb
    else -> MeoifyIcons.Speaker
}

fun batteryIcon(level: Int?): ImageVector = MeoifyIcons.battery(level)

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

@SuppressLint("MissingPermission")
private fun BluetoothDevice.safeName(): String =
    runCatching { name?.takeIf { it.isNotBlank() } }.getOrNull() ?: address

@SuppressLint("MissingPermission")
private fun BluetoothDevice.classIcon(): ImageVector =
    when (runCatching { bluetoothClass?.majorDeviceClass }.getOrNull()) {
        BluetoothClass.Device.Major.AUDIO_VIDEO -> MeoifyIcons.Headphones
        else -> MeoifyIcons.Bluetooth
    }
