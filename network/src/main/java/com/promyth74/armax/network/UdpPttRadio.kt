package com.promyth74.armax.network

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import com.promyth74.armax.core.ArmaxBrand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

/**
 * Optional Push-to-Talk (PTT) Squad Voice Radio streaming low-latency 16kHz mono PCM
 * directly over local hotspot UDP (Port 7476). Zero internet required.
 */
class UdpPttRadio(
    private val port: Int = ArmaxBrand.DEFAULT_LAN_PTT_PORT,
) {
    private val sampleRate = 16_000
    private val chunkSizeBytes = 1024
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var recordJob: Job? = null
    private var listenJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var listenSocket: DatagramSocket? = null

    fun startListening() {
        if (listenJob != null) return
        listenJob = scope.launch {
            runCatching {
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(chunkSizeBytes * 2)

                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .build()
                audioTrack = track
                track.play()

                val ds = DatagramSocket(port).apply { reuseAddress = true }
                listenSocket = ds
                val buf = ByteArray(chunkSizeBytes)
                while (isActive && !ds.isClosed) {
                    val dp = DatagramPacket(buf, buf.size)
                    ds.receive(dp)
                    track.write(dp.data, 0, dp.length)
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startTransmitting(targetBroadcastIp: String = "255.255.255.255") {
        if (recordJob != null) return
        recordJob = scope.launch {
            runCatching {
                val minBuf = AudioRecord.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(chunkSizeBytes * 2)

                val recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf,
                )
                audioRecord = recorder
                recorder.startRecording()

                DatagramSocket().use { ds ->
                    ds.broadcast = true
                    val target = InetAddress.getByName(targetBroadcastIp)
                    val buf = ByteArray(chunkSizeBytes)
                    while (isActive && recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                        val read = recorder.read(buf, 0, buf.size)
                        if (read > 0) {
                            runCatching {
                                ds.send(DatagramPacket(buf, read, target, port))
                            }
                        }
                    }
                }
            }
        }
    }

    fun stopTransmitting() {
        recordJob?.cancel()
        recordJob = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
    }

    fun release() {
        stopTransmitting()
        listenJob?.cancel()
        listenJob = null
        runCatching { listenSocket?.close() }
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
        listenSocket = null
    }
}
