package com.boombanstic.multibtconnector

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Streams live audio from the selected input device (e.g. 2.4GHz USB-C Collar Mic)
 * directly to the selected output device (e.g. Bluetooth Earbuds) so the user can
 * verify their split-routing setup works cleanly.
 */
class SplitAudioTester {

    private var loopJob: Job? = null

    val isRunning: Boolean
        get() = loopJob?.isActive == true

    @SuppressLint("MissingPermission")
    fun start(
        inputDevice: AudioDeviceInfo,
        outputDevice: AudioDeviceInfo,
        scope: CoroutineScope,
        onError: (String) -> Unit
    ) {
        stop()

        val sampleRate = 48000
        val channelIn = AudioFormat.CHANNEL_IN_MONO
        val channelOut = AudioFormat.CHANNEL_OUT_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT

        val minInBuf = AudioRecord.getMinBufferSize(sampleRate, channelIn, encoding)
        val minOutBuf = AudioTrack.getMinBufferSize(sampleRate, channelOut, encoding)
        val bufferSize = maxOf(minInBuf, minOutBuf, 4096)

        val recorder = AudioRecord.Builder()
            .setAudioSource(MediaRecorder.AudioSource.MIC)
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelIn)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelOut)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        recorder.preferredDevice = inputDevice
        track.preferredDevice = outputDevice

        if (recorder.state != AudioRecord.STATE_INITIALIZED || track.state != AudioTrack.STATE_INITIALIZED) {
            recorder.release()
            track.release()
            onError("Failed to initialize audio stream for the selected devices.")
            return
        }

        loopJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(bufferSize)
            try {
                recorder.startRecording()
                track.play()

                while (isActive) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        track.write(buffer, 0, read)
                    }
                }
            } catch (e: Exception) {
                onError(e.message ?: "Audio loopback error")
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                runCatching { track.stop() }
                runCatching { track.release() }
            }
        }
    }

    fun stop() {
        loopJob?.cancel()
        loopJob = null
    }
}
