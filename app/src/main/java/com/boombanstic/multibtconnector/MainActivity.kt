package com.boombanstic.multibtconnector

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private lateinit var audioHelper: AudioDeviceHelper
    private val tester = SplitAudioTester()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        audioHelper = AudioDeviceHelper(this)

        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MultiAudioRouterScreen(audioHelper = audioHelper, tester = tester)
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        tester.stop()
        audioHelper.release()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiAudioRouterScreen(
    audioHelper: AudioDeviceHelper,
    tester: SplitAudioTester
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val inputs by audioHelper.inputDevices.collectAsState()
    val outputs by audioHelper.outputDevices.collectAsState()

    var selectedInputId by remember { mutableStateOf<Int?>(null) }
    var selectedOutputId by remember { mutableStateOf<Int?>(null) }
    var isTesting by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Auto-select USB-C Mic and Bluetooth Earbuds when detected
    LaunchedEffect(inputs) {
        if (selectedInputId == null || inputs.none { it.id == selectedInputId }) {
            selectedInputId = inputs.firstOrNull { it.isUsbMic }?.id ?: inputs.firstOrNull()?.id
        }
    }
    LaunchedEffect(outputs) {
        if (selectedOutputId == null || outputs.none { it.id == selectedOutputId }) {
            selectedOutputId = outputs.firstOrNull { it.isBluetooth }?.id ?: outputs.firstOrNull()?.id
        }
    }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }.toTypedArray()
    }

    var hasPermissions by remember {
        mutableStateOf(
            requiredPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasPermissions = results.values.all { it }
        if (hasPermissions) {
            audioHelper.refreshDevices()
        }
    }

    val hasUsbMic = inputs.any { it.isUsbMic }
    val hasBtOutput = outputs.any { it.isBluetooth }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("USB-C Mic + BT Earbuds") },
                actions = {
                    IconButton(onClick = { audioHelper.refreshDevices() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh Devices")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (!hasPermissions) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Permissions Required",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Grant Microphone & Bluetooth permissions to detect devices and test split audio.")
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { permissionLauncher.launch(requiredPermissions) }) {
                                Text("Grant Permissions")
                            }
                        }
                    }
                }
            }

            item {
                SetupStatusCard(hasUsbMic = hasUsbMic, hasBtOutput = hasBtOutput)
            }

            item {
                val selectedIn = inputs.firstOrNull { it.id == selectedInputId }
                val selectedOut = outputs.firstOrNull { it.id == selectedOutputId }

                Button(
                    onClick = {
                        errorMessage = null
                        if (isTesting) {
                            tester.stop()
                            isTesting = false
                        } else if (selectedIn != null && selectedOut != null) {
                            tester.start(
                                inputDevice = selectedIn.deviceInfo,
                                outputDevice = selectedOut.deviceInfo,
                                scope = scope,
                                onError = { msg ->
                                    errorMessage = msg
                                    isTesting = false
                                }
                            )
                            isTesting = true
                        }
                    },
                    enabled = hasPermissions && selectedIn != null && selectedOut != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isTesting) "Stop Live Mic → Earbuds Test" else "Test Live Mic → Earbuds")
                }

                errorMessage?.let {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                Text(
                    "Speaking Device (Microphone Input)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(inputs, key = { "in_${it.id}" }) { device ->
                DeviceRow(
                    device = device,
                    selected = device.id == selectedInputId,
                    onClick = {
                        selectedInputId = device.id
                        if (isTesting) {
                            tester.stop()
                            isTesting = false
                        }
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Listening Device (Audio Output)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(outputs, key = { "out_${it.id}" }) { device ->
                DeviceRow(
                    device = device,
                    selected = device.id == selectedOutputId,
                    onClick = {
                        selectedOutputId = device.id
                        if (isTesting) {
                            tester.stop()
                            isTesting = false
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun SetupStatusCard(hasUsbMic: Boolean, hasBtOutput: Boolean) {
    val bothReady = hasUsbMic && hasBtOutput
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (bothReady) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (bothReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (bothReady) {
                        "Ready for WhatsApp / Zoom / Meet"
                    } else {
                        "Connect Your Devices"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Text("• USB-C Wireless Mic: ${if (hasUsbMic) "Connected" else "Not detected (plug in receiver)"}")
            Text("• Bluetooth Earbuds: ${if (hasBtOutput) "Connected" else "Not detected (pair in Settings)"}")
        }
    }
}

@Composable
fun DeviceRow(
    device: AudioEndpoint,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    device.isUsbMic -> Icons.Default.Usb
                    device.isBluetooth -> Icons.Default.BluetoothAudio
                    else -> Icons.Default.Mic
                },
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(device.name, fontWeight = FontWeight.SemiBold)
                Text(device.typeLabel, style = MaterialTheme.typography.bodySmall)
            }
            RadioButton(selected = selected, onClick = onClick)
        }
    }
}
