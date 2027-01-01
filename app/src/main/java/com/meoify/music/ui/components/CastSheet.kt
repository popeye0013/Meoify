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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * In-app Cast & Devices bottom sheet.
 *
 * - Lists connected audio outputs (phone speaker, wired/USB headset, Bluetooth)
 *   and switches playback routing directly in-app.
 * - Scans for nearby Bluetooth devices and initiates pairing (`createBond`)
 *   in-app without leaving Meoify.
 * - Provides a fallback button to Android's system Cast picker for TVs that
 *   require OS-level Miracast / Chromecast selection.
 */
@SuppressLint("MissingPermission")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastSheet(
    selectedOutputDeviceId: Int?,
    onSelectOutputDevice: (AudioDeviceInfo) -> Unit,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val bluetoothAdapter: BluetoothAdapter? = remember {
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    }

    var outputs by remember { mutableStateOf(loadOutputs(audio)) }
    val discovered = remember { mutableStateListOf<BluetoothDevice>() }
    var scanning by remember { mutableStateOf(false) }
    var pairingAddress by remember { mutableStateOf<String?>(null) }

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
            onFeedback("Bluetooth isn't available on this device")
            return
        }
        if (!adapter.isEnabled) {
            onFeedback("Turn on Bluetooth to scan for devices")
            runCatching { context.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
            return
        }
        runCatching {
            discovered.clear()
            adapter.cancelDiscovery()
            adapter.startDiscovery()
            scanning = true
        }.onFailure {
            scanning = false
            onFeedback("Couldn't start Bluetooth scan")
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.all { it }) {
            startDiscovery()
        } else {
            onFeedback("Bluetooth permission is needed to find nearby devices")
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
            permissionLauncher.launch(perms)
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
                            val hasName = runCatching { !device.name.isNullOrBlank() }.getOrDefault(false)
                            if (hasName) discovered.add(device)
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
                                    onFeedback("Paired with ${device.safeName()}")
                                    outputs = loadOutputs(audio)
                                }
                                BluetoothDevice.BOND_NONE -> {
                                    pairingAddress = null
                                    onFeedback("Pairing cancelled or failed")
                                }
                            }
                        }
                        outputs = loadOutputs(audio)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose {
            runCatching { bluetoothAdapter?.cancelDiscovery() }
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    LaunchedEffect(Unit) {
        outputs = loadOutputs(audio)
    }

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
                .heightIn(max = 580.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Cast,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cast & Devices",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = "Switch output or pair a new device in-app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Connected audio outputs
            Text(
                text = "Connected outputs",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 6.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                outputs.forEachIndexed { idx, out ->
                    val selected = out.device.id == selectedOutputDeviceId ||
                        (selectedOutputDeviceId == null && out.isBuiltIn)
                    Surface(
                        onClick = {
                            onSelectOutputDevice(out.device)
                            outputs = loadOutputs(audio)
                            onFeedback("Playing on ${out.title}")
                        },
                        shape = connectedVerticalItemShape(idx, outputs.size, outer = 20.dp, inner = 6.dp),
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
                                        imageVector = out.icon,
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = out.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = out.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active output",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Pair new device in-app
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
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
                        Icon(MeoifyIcons.Bluetooth, null, modifier = Modifier.size(16.dp))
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
                        text = if (scanning) {
                            "Scanning for nearby Bluetooth speakers and headsets…"
                        } else {
                            "Tap Scan to discover nearby Bluetooth devices and pair them right here."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            } else {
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
                                    onFeedback("${device.safeName()} is already paired")
                                    return@Surface
                                }
                                runCatching {
                                    bluetoothAdapter?.cancelDiscovery()
                                    scanning = false
                                    pairingAddress = device.address
                                    val started = device.createBond()
                                    if (!started) {
                                        pairingAddress = null
                                        onFeedback("Couldn't start pairing with ${device.safeName()}")
                                    } else {
                                        onFeedback("Pairing with ${device.safeName()}…")
                                    }
                                }.onFailure {
                                    pairingAddress = null
                                    onFeedback("Couldn't pair with ${device.safeName()}")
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
                                Column(modifier = Modifier.weight(1f)) {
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

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val opened = runCatching {
                        context.startActivity(Intent(Settings.ACTION_CAST_SETTINGS))
                    }.isSuccess
                    if (!opened) {
                        onFeedback("No cast settings available on this device")
                    }
                },
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Icon(Icons.Rounded.Cast, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Cast to TV / Wireless display", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private data class CastOutputEntry(
    val device: AudioDeviceInfo,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val isBuiltIn: Boolean,
)

private fun loadOutputs(audio: AudioManager): List<CastOutputEntry> {
    val all = runCatching { audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList() }
        .getOrDefault(emptyList())
    val mapped = all.mapNotNull { dev ->
        when (dev.type) {
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> CastOutputEntry(
                device = dev,
                title = "Phone speaker",
                subtitle = "Built-in speaker",
                icon = MeoifyIcons.Speaker,
                isBuiltIn = true,
            )
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> CastOutputEntry(
                device = dev,
                title = dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth audio",
                subtitle = "Bluetooth device",
                icon = MeoifyIcons.BluetoothAudio,
                isBuiltIn = false,
            )
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> CastOutputEntry(
                device = dev,
                title = dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired headset",
                subtitle = "3.5 mm audio",
                icon = MeoifyIcons.Headphones,
                isBuiltIn = false,
            )
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> CastOutputEntry(
                device = dev,
                title = dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB audio",
                subtitle = "USB device",
                icon = MeoifyIcons.Usb,
                isBuiltIn = false,
            )
            else -> null
        }
    }
    return mapped.distinctBy { it.device.type to it.title }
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
