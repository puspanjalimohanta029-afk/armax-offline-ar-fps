package com.promyth74.armax.core

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.view.View
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque

/**
 * Metadata for an auto-saved 10-second highlight clip in Movies/Armax/.
 */
data class HighlightClipRecord(
    val uriString: String,
    val displayName: String,
    val reason: String,
    val durationSec: Int,
    val savedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Lightweight rolling ring buffer holding up to 10 seconds of gameplay+HUD frames
 * (encoded compactly as JPEG bytes in RAM so low-RAM phones like OPPO F11 stay safe).
 * When a Headshot Kill, Multi-Kill, or Boss/BR Victory occurs, flushes the buffer to
 * Movies/Armax/ MP4 files via Android MediaCodec + MediaMuxer + MediaStore (zero storage permissions).
 *
 * OFF by default on OPPO F11 Smooth preset for thermal safety.
 */
class HighlightRingBuffer(
    val maxDurationMs: Long = 10_000L,
    val targetFps: Int = 4,
    private val maxFrames: Int = (10 * targetFps).coerceAtLeast(10),
) {
    private data class BufferedFrame(val timestampMs: Long, val jpegBytes: ByteArray)

    private val frames = ArrayDeque<BufferedFrame>()

    @Synchronized
    fun pushFrame(bitmap: Bitmap, timestampMs: Long = System.currentTimeMillis()) {
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 58, baos)
        frames.addLast(BufferedFrame(timestampMs, baos.toByteArray()))
        while (frames.size > maxFrames || (frames.isNotEmpty() && (timestampMs - frames.first.timestampMs) > maxDurationMs)) {
            frames.pollFirst()
        }
    }

    @Synchronized
    fun frameCount(): Int = frames.size

    @Synchronized
    fun snapshotJpegs(): List<Pair<Long, ByteArray>> = frames.map { it.timestampMs to it.jpegBytes }

    @Synchronized
    fun clear() {
        frames.clear()
    }
}

object HighlightClipRecorder {
    const val OUTPUT_DIR = "Movies/Armax"

    fun captureViewFrame(view: View, maxWidth: Int = 640): Bitmap? = runCatching {
        if (view.width <= 0 || view.height <= 0) return null
        val scale = (maxWidth.toFloat() / view.width.toFloat()).coerceAtMost(1f)
        val w = ((view.width * scale).toInt() / 2 * 2).coerceAtLeast(160)
        val h = ((view.height * scale).toInt() / 2 * 2).coerceAtLeast(90)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val canvas = android.graphics.Canvas(bmp)
        canvas.scale(w.toFloat() / view.width.toFloat(), h.toFloat() / view.height.toFloat())
        view.draw(canvas)
        bmp
    }.getOrNull()

    /**
     * Flushes the rolling 10-second ring buffer into a playable H.264 `.mp4` saved in Movies/Armax/.
     * Returns a MediaStore HighlightClipRecord usable with ACTION_VIEW / ACTION_SEND.
     */
    suspend fun exportMp4Clip(
        context: Context,
        buffer: HighlightRingBuffer,
        reason: String,
    ): HighlightClipRecord? = withContext(Dispatchers.IO) {
        val snapshot = buffer.snapshotJpegs()
        if (snapshot.isEmpty()) return@withContext null

        val safeReason = reason.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "highlight" }
        val fileName = "Armax_${safeReason}_${System.currentTimeMillis() % 100000}.mp4"

        val firstBmp = android.graphics.BitmapFactory.decodeByteArray(snapshot.first().second, 0, snapshot.first().second.size)
            ?: return@withContext null
        val width = (firstBmp.width / 2 * 2).coerceAtLeast(160)
        val height = (firstBmp.height / 2 * 2).coerceAtLeast(90)
        firstBmp.recycle()

        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/Armax")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri: Uri = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: return@withContext null

        var pfd: ParcelFileDescriptor? = null
        var muxer: MediaMuxer? = null
        var encoder: MediaCodec? = null
        val ok = runCatching {
            pfd = context.contentResolver.openFileDescriptor(uri, "rw") ?: return@runCatching false
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, 1_200_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, buffer.targetFps.coerceAtLeast(4))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            encoder!!.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder!!.createInputSurface()
            encoder!!.start()

            muxer = MediaMuxer(pfd!!.fileDescriptor, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder!!.signalEndOfInputStream()
                while (true) {
                    val outIdx = encoder!!.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!endOfStream) break
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            trackIndex = muxer!!.addTrack(encoder!!.outputFormat)
                            muxer!!.start()
                            muxerStarted = true
                        }
                        outIdx >= 0 -> {
                            val outBuf = encoder!!.getOutputBuffer(outIdx)
                            if (outBuf != null && bufferInfo.size > 0 && muxerStarted && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer!!.writeSampleData(trackIndex, outBuf, bufferInfo)
                            }
                            encoder!!.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                        }
                    }
                }
            }

            snapshot.forEach { (_, bytes) ->
                val bmp = android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@forEach
                val canvas = inputSurface.lockCanvas(null)
                canvas.drawBitmap(bmp, null, android.graphics.Rect(0, 0, width, height), null)
                inputSurface.unlockCanvasAndPost(canvas)
                bmp.recycle()
                drainEncoder(endOfStream = false)
            }
            drainEncoder(endOfStream = true)
            true
        }.getOrDefault(false)

        runCatching { encoder?.stop() }
        runCatching { encoder?.release() }
        runCatching { muxer?.stop() }
        runCatching { muxer?.release() }
        runCatching { pfd?.close() }

        if (ok) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            runCatching { context.contentResolver.update(uri, values, null, null) }
            val durationSec = ((snapshot.last().first - snapshot.first().first) / 1000L).toInt().coerceIn(1, 10)
            HighlightClipRecord(
                uriString = uri.toString(),
                displayName = fileName,
                reason = reason,
                durationSec = durationSec,
            )
        } else {
            runCatching { context.contentResolver.delete(uri, null, null) }
            null
        }
    }
}
