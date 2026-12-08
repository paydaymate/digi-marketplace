package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

private const val TAG = "MediaPreviewEngine"
const val MAX_PREVIEW_DURATION_US = 30_000_000L
const val MAX_PREVIEW_DURATION_MS = 30_000L

data class PreviewExtractionResult(
    val previewFile: File,
    val displayFileName: String,
    val mimeType: String,
    val originalDurationSec: Int,
    val previewDurationSec: Int,
    val extractedFrame: Bitmap?,
    val hardwareTrimmed: Boolean
)

/**
 * Handles automatic 30-second preview extraction for uploaded audio/video tracks via MediaExtractor
 * and MediaMuxer, plus real 16-bit 44.1kHz PCM WAV synthesis from AI-generated music scores.
 */
object MediaPreviewEngine {

    fun queryFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "media_asset"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "media_asset"
    }

    suspend fun extractThirtySecondPreview(
        context: Context,
        sourceUri: Uri,
        isVideo: Boolean
    ): PreviewExtractionResult = withContext(Dispatchers.IO) {
        val displayName = queryFileName(context, sourceUri)
        val mimeType = context.contentResolver.getType(sourceUri)
            ?: if (isVideo) "video/mp4" else "audio/mpeg"

        // Read metadata duration + first video frame for watermarked cover thumbnail
        var originalDurationMs = 30_000L
        var videoFrame: Bitmap? = null
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, sourceUri)
            val durStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            originalDurationMs = durStr?.toLongOrNull() ?: 30_000L
            if (isVideo) {
                videoFrame = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Metadata extraction fallback for $displayName: ${e.message}")
        } finally {
            try { retriever.release() } catch (_: Exception) {}
        }

        val cappedPreviewSec = min((originalDurationMs / 1000L).toInt().coerceAtLeast(1), 30)
        val ext = if (isVideo) "mp4" else "m4a"
        val trimmedFile = File(context.cacheDir, "preview_30s_${System.currentTimeMillis()}.$ext")

        // Attempt real MediaExtractor -> MediaMuxer 30-second clip extraction
        val trimmedSuccessfully = tryTrimWithMuxer(context, sourceUri, trimmedFile, MAX_PREVIEW_DURATION_US)

        if (trimmedSuccessfully && trimmedFile.exists() && trimmedFile.length() > 1024L) {
            PreviewExtractionResult(
                previewFile = trimmedFile,
                displayFileName = displayName,
                mimeType = mimeType,
                originalDurationSec = (originalDurationMs / 1000L).toInt().coerceAtLeast(1),
                previewDurationSec = cappedPreviewSec,
                extractedFrame = videoFrame,
                hardwareTrimmed = true
            )
        } else {
            // Fallback for formats MediaMuxer cannot directly remux (e.g. raw MP3/WAV):
            // copy locally into cache and enforce strict 30-second playback gate in player.
            if (trimmedFile.exists()) trimmedFile.delete()
            val fallbackExt = displayName.substringAfterLast('.', if (isVideo) "mp4" else "mp3")
            val cachedCopy = File(context.cacheDir, "preview_gated_${System.currentTimeMillis()}.$fallbackExt")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(cachedCopy).use { output ->
                    input.copyTo(output)
                }
            }
            PreviewExtractionResult(
                previewFile = cachedCopy,
                displayFileName = displayName,
                mimeType = mimeType,
                originalDurationSec = (originalDurationMs / 1000L).toInt().coerceAtLeast(1),
                previewDurationSec = cappedPreviewSec,
                extractedFrame = videoFrame,
                hardwareTrimmed = false
            )
        }
    }

    private fun tryTrimWithMuxer(
        context: Context,
        sourceUri: Uri,
        outputFile: File,
        maxDurationUs: Long
    ): Boolean {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        return try {
            extractor = MediaExtractor().apply { setDataSource(context, sourceUri, null) }
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackIndexMap = mutableMapOf<Int, Int>()
            var maxBufferSize = 256 * 1024

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/") || mime.startsWith("video/")) {
                    extractor.selectTrack(i)
                    val dstIndex = muxer.addTrack(format)
                    trackIndexMap[i] = dstIndex
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }
            if (trackIndexMap.isEmpty()) return false

            muxer.start()
            muxerStarted = true

            val buffer = ByteBuffer.allocate(maxBufferSize)
            val bufferInfo = MediaCodec.BufferInfo()
            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > maxDurationUs) break

                bufferInfo.presentationTimeUs = sampleTimeUs
                bufferInfo.flags = extractor.sampleFlags
                val trackIndex = extractor.sampleTrackIndex
                val dstTrack = trackIndexMap[trackIndex]
                if (dstTrack != null) {
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                }
                extractor.advance()
            }
            true
        } catch (e: Exception) {
            Log.w(TAG, "MediaMuxer trim fallback: ${e.message}")
            false
        } finally {
            try {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            } catch (_: Exception) {}
            try {
                extractor?.release()
            } catch (_: Exception) {}
        }
    }

    /**
     * Synthesizes a real playable 30-second 16-bit 44.1kHz PCM WAV track from an AI-generated
     * musical composition (melody frequencies, BPM, harmonic bassline, and beat pulse).
     */
    suspend fun synthesizeAiMusicWav(
        context: Context,
        title: String,
        bpm: Int,
        melodyFrequencies: List<Double>,
        durationSec: Int = 30
    ): File = withContext(Dispatchers.IO) {
        val sampleRate = 44100
        val safeBpm = bpm.coerceIn(72, 168)
        val clampedDuration = durationSec.coerceIn(10, 30)
        val totalSamples = sampleRate * clampedDuration
        val pcmData = ByteArray(totalSamples * 2)

        val notes = melodyFrequencies.filter { it in 110.0..1760.0 }.ifEmpty {
            listOf(293.66, 349.23, 440.0, 523.25, 440.0, 392.0, 349.23, 329.63)
        }
        val stepDurationSec = 60.0 / safeBpm / 2.0 // Eighth-note melodic steps
        val beatDurationSec = 60.0 / safeBpm

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate
            val stepIndex = (t / stepDurationSec).toInt()
            val stepLocalT = t - stepIndex * stepDurationSec
            val noteFreq = notes[stepIndex % notes.size]
            val bassFreq = noteFreq * 0.5

            // Smooth ADSR-like pluck envelope per melodic step
            val noteEnv = (1.0 - exp(-stepLocalT * 45.0)) * exp(-stepLocalT * 3.8)
            val lead = (sin(2.0 * PI * noteFreq * t) * 0.55 +
                sin(2.0 * PI * noteFreq * 2.0 * t) * 0.18 +
                sin(2.0 * PI * noteFreq * 1.5 * t) * 0.12) * noteEnv

            // Warm pad chord root + fifth
            val padRoot = notes[(stepIndex / 4) % notes.size] * 0.5
            val pad = (sin(2.0 * PI * padRoot * t) + sin(2.0 * PI * padRoot * 1.498 * t)) * 0.16

            // Sub-bass pulse on every beat
            val beatLocalT = t % beatDurationSec
            val kickEnv = exp(-beatLocalT * 18.0)
            val kickFreq = 110.0 * exp(-beatLocalT * 12.0) + 46.0
            val kick = sin(2.0 * PI * kickFreq * beatLocalT) * kickEnv * 0.34
            val bass = sin(2.0 * PI * bassFreq * t) * exp(-beatLocalT * 3.0) * 0.24

            // Gentle fade-in (0.5s) and fade-out (1.5s) for smooth 30s preview edge
            val fadeIn = (t / 0.5).coerceIn(0.0, 1.0)
            val fadeOut = ((clampedDuration - t) / 1.5).coerceIn(0.0, 1.0)
            val mixed = ((lead * 0.48 + pad + kick + bass) * fadeIn * fadeOut).coerceIn(-0.95, 0.95)
            val sample16 = (mixed * 32767.0).toInt().toShort()

            pcmData[i * 2] = (sample16.toInt() and 0xFF).toByte()
            pcmData[i * 2 + 1] = ((sample16.toInt() shr 8) and 0xFF).toByte()
        }

        val safeName = title.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(28).ifBlank { "ai_track" }
        val wavFile = File(context.cacheDir, "${safeName}_30s_preview.wav")
        writeWavHeaderAndPcm(wavFile, pcmData, sampleRate)
        wavFile
    }

    private fun writeWavHeaderAndPcm(file: File, pcm: ByteArray, sampleRate: Int) {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val dataSize = pcm.size
        val chunkSize = 36 + dataSize

        FileOutputStream(file).use { out ->
            fun writeIntLE(v: Int) {
                out.write(byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte(), ((v shr 16) and 0xFF).toByte(), ((v shr 24) and 0xFF).toByte()))
            }
            fun writeShortLE(v: Int) {
                out.write(byteArrayOf((v and 0xFF).toByte(), ((v shr 8) and 0xFF).toByte()))
            }
            out.write("RIFF".toByteArray())
            writeIntLE(chunkSize)
            out.write("WAVE".toByteArray())
            out.write("fmt ".toByteArray())
            writeIntLE(16)
            writeShortLE(1) // PCM
            writeShortLE(channels)
            writeIntLE(sampleRate)
            writeIntLE(byteRate)
            writeShortLE(channels * bitsPerSample / 8)
            writeShortLE(bitsPerSample)
            out.write("data".toByteArray())
            writeIntLE(dataSize)
            out.write(pcm)
        }
    }
}
