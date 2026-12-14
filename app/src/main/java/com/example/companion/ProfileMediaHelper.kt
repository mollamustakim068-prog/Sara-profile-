package com.example.companion

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.util.Base64
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.sqrt

data class VoicePrintResult(
    val frequencyHz: Int,
    val summary: String
)

object ProfileMediaHelper {

    suspend fun encodePhotoUriToBase64(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }

                var sampleSize = 1
                while (bounds.outWidth / sampleSize > 384 || bounds.outHeight / sampleSize > 384) {
                    sampleSize *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@runCatching null

                val maxSide = 192
                val scale = minOf(
                    maxSide.toFloat() / raw.width.coerceAtLeast(1),
                    maxSide.toFloat() / raw.height.coerceAtLeast(1),
                    1f
                )
                val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
                val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
                val resized = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                if (resized !== raw) raw.recycle()

                var quality = 70
                var encoded: String
                do {
                    val out = ByteArrayOutputStream()
                    resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    quality -= 15
                } while (encoded.length > 65000 && quality >= 20)

                resized.recycle()
                encoded.takeIf { it.length <= 68000 }
            }.getOrNull()
        }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    suspend fun sampleOfflineVoiceSignature(
        context: Context,
        durationMs: Long = 1200L
    ): VoicePrintResult = withContext(Dispatchers.IO) {
        val hasMic = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            return@withContext VoicePrintResult(
                frequencyHz = 0,
                summary = "Microphone permission needed to sample vocal pitch."
            )
        }

        val sampleRate = 16000
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(2048)

        val recorder = runCatching {
            AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2
            )
        }.getOrNull() ?: return@withContext VoicePrintResult(
            frequencyHz = 0,
            summary = "Audio hardware busy; enter your voice note manually."
        )

        val targetSamples = ((sampleRate * durationMs) / 1000L).toInt()
        val collected = ShortArray(targetSamples)
        var offset = 0
        try {
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext VoicePrintResult(0, "Voice recorder uninitialized.")
            }
            recorder.startRecording()
            val chunk = ShortArray(1024)
            while (offset < targetSamples) {
                val read = recorder.read(chunk, 0, minOf(chunk.size, targetSamples - offset))
                if (read <= 0) break
                System.arraycopy(chunk, 0, collected, offset, read)
                offset += read
            }
        } catch (_: SecurityException) {
            return@withContext VoicePrintResult(0, "Microphone permission denied.")
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
        }

        if (offset < 512) {
            return@withContext VoicePrintResult(0, "Insufficient audio captured.")
        }

        var sumSq = 0.0
        var zeroCrossings = 0
        for (i in 1 until offset) {
            val prev = collected[i - 1].toDouble()
            val cur = collected[i].toDouble()
            sumSq += cur * cur
            if ((prev >= 0 && cur < 0) || (prev < 0 && cur >= 0)) {
                zeroCrossings++
            }
        }
        val rms = sqrt(sumSq / offset)
        if (rms < 120.0) {
            return@withContext VoicePrintResult(0, "Low signal detected; speak closer to mic.")
        }

        val durationSec = offset.toDouble() / sampleRate.toDouble()
        val estimatedHz = ((zeroCrossings / 2.0) / durationSec).toInt().coerceIn(70, 500)
        val timbre = when {
            estimatedHz < 145 -> "Deep resonance"
            estimatedHz < 220 -> "Balanced warm timbre"
            else -> "Bright clear timbre"
        }
        VoicePrintResult(
            frequencyHz = estimatedHz,
            summary = "Captured $estimatedHz Hz ($timbre) • No AI reply triggered"
        )
    }
}
