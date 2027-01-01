package com.boombanstic.multibtconnector

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioEndpoint(
    val id: Int,
    val name: String,
    val typeLabel: String,
    val isUsbMic: Boolean,
    val isBluetooth: Boolean,
    val deviceInfo: AudioDeviceInfo
)

class AudioDeviceHelper(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _inputDevices = MutableStateFlow<List<AudioEndpoint>>(emptyList())
    val inputDevices: StateFlow<List<AudioEndpoint>> = _inputDevices.asStateFlow()

    private val _outputDevices = MutableStateFlow<List<AudioEndpoint>>(emptyList())
    val outputDevices: StateFlow<List<AudioEndpoint>> = _outputDevices.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }
    }

    init {
        refreshDevices()
        audioManager.registerAudioDeviceCallback(deviceCallback, null)
    }

    fun release() {
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
    }

    fun refreshDevices() {
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .map { toEndpoint(it) }
            .distinctBy { it.id }

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .map { toEndpoint(it) }
            .distinctBy { it.id }

        _inputDevices.value = inputs
        _outputDevices.value = outputs
    }

    private fun toEndpoint(info: AudioDeviceInfo): AudioEndpoint {
        val productName = info.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Audio Device"
        val (label, isUsb, isBt) = when (info.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            AudioDeviceInfo.TYPE_USB_HEADSET -> Triple("USB-C Audio", true, false)

            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> Triple("Bluetooth (A2DP Media)", false, true)
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> Triple("Bluetooth (SCO Call)", false, true)
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> Triple("Phone Built-in Mic", false, false)
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> Triple("Phone Speaker", false, false)
            AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> Triple("Phone Earpiece", false, false)
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> Triple("Wired Headset", false, false)
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    info.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                ) {
                    Triple("Bluetooth LE Audio", false, true)
                } else {
                    Triple("Other (${info.type})", false, false)
                }
            }
        }

        return AudioEndpoint(
            id = info.id,
            name = productName,
            typeLabel = label,
            isUsbMic = isUsb,
            isBluetooth = isBt,
            deviceInfo = info
        )
    }
}
