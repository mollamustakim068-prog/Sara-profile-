package com.example.companion

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object AppDownloadHelper {

    const val DEFAULT_SARA_DOWNLOAD_URL =
        "https://ais-pre-jagrpc4a54b4myamgu5ave-993332379356.asia-northeast1.run.app"

    fun isValidHttpsUrl(url: String): Boolean {
        val trimmed = url.trim()
        return trimmed.startsWith("https://", ignoreCase = true) && trimmed.length in 12..300
    }

    fun openDownloadLink(context: Context, rawUrl: String): Boolean {
        val target = rawUrl.trim().ifBlank { DEFAULT_SARA_DOWNLOAD_URL }
        if (!isValidHttpsUrl(target)) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(target)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareDownloadLink(context: Context, rawUrl: String) {
        val target = rawUrl.trim().ifBlank { DEFAULT_SARA_DOWNLOAD_URL }
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Sara AI App Download")
                putExtra(Intent.EXTRA_TEXT, "Download Sara AI here: $target")
            }
            val chooser = Intent.createChooser(send, "Share Sara AI Download Link").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun copyDownloadLink(context: Context, rawUrl: String) {
        val target = rawUrl.trim().ifBlank { DEFAULT_SARA_DOWNLOAD_URL }
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Sara AI Download Link", target))
    }

    suspend fun exportInstalledApkToUri(context: Context, destinationUri: Uri): Result<Long> =
        withContext(Dispatchers.IO) {
            runCatching {
                val sourcePath = context.applicationInfo.sourceDir
                    ?: throw IllegalStateException("Installed APK source not found.")
                val sourceFile = File(sourcePath)
                if (!sourceFile.exists()) {
                    throw IllegalStateException("APK package path is unavailable.")
                }
                var copiedBytes = 0L
                context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        copiedBytes = input.copyTo(out, bufferSize = 16 * 1024)
                    }
                    out.flush()
                } ?: throw IllegalStateException("Unable to open destination file.")
                copiedBytes
            }
        }
}
