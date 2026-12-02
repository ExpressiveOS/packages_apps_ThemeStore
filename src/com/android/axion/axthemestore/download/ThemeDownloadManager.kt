/*
 * Copyright (C) 2025-2026 AxionOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.axion.axthemestore.download

import android.content.Context
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

class ThemeDownloadManager(private val context: Context) {

    companion object {
        private const val TAG = "ThemeDownloadManager"
        private const val BUFFER_SIZE = 8192
        private const val PROGRESS_EMIT_MIN_INTERVAL_MS = 100L
        private const val PROGRESS_EMIT_MIN_DELTA = 0.02f
    }

    private val downloadLocks = ConcurrentHashMap<String, Mutex>()

    private val downloadDir: File
        get() = File(context.cacheDir, "theme_downloads").also {
            if (!it.exists()) it.mkdirs()
        }

    sealed class DownloadState {
        data object Starting : DownloadState()
        data class Progress(val bytesDownloaded: Long, val totalBytes: Long) : DownloadState() {
            val progressPercent: Float = if (totalBytes > 0) {
                (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else 0f
        }
        data class Success(val file: File) : DownloadState()
        data class Error(val exception: Exception) : DownloadState()
    }

    fun downloadTheme(
        themeId: String,
        downloadUrl: String,
        expectedSha256: String? = null,
    ): Flow<DownloadState> = flow {
        val lock = downloadLocks.computeIfAbsent(themeId) { Mutex() }
        lock.withLock {
            emit(DownloadState.Starting)

            val sanitizedKey = themeId.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val outputFile = File(downloadDir, "${sanitizedKey}.apk")
            val tempFile = File(downloadDir, "${sanitizedKey}.apk.tmp")
            var connection: HttpURLConnection? = null

            try {
                val url = URL(downloadUrl)
                if (!url.protocol.equals("https", ignoreCase = true)) {
                    throw SecurityException("Insecure download scheme rejected: ${url.protocol}")
                }

                if (tempFile.exists()) {
                    tempFile.delete()
                }

                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 30000
                    readTimeout = 30000
                    instanceFollowRedirects = true
                }

                val responseCode = connection.responseCode
                if (responseCode != HttpURLConnection.HTTP_OK) {
                    throw Exception("HTTP error: $responseCode")
                }

                if (!connection.url.protocol.equals("https", ignoreCase = true)) {
                    throw SecurityException("Redirected to non-HTTPS URL: ${connection.url.protocol}")
                }

                val totalBytes = connection.contentLengthLong
                var bytesDownloaded = 0L
                var lastEmitTimeMs = 0L
                var lastEmitPercent = -1f
                val normalizedExpectedSha = expectedSha256?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
                val digest = if (normalizedExpectedSha != null) {
                    MessageDigest.getInstance("SHA-256")
                } else {
                    null
                }

                connection.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var bytesRead: Int

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            currentCoroutineContext().ensureActive()
                            output.write(buffer, 0, bytesRead)
                            digest?.update(buffer, 0, bytesRead)
                            bytesDownloaded += bytesRead

                            val now = SystemClock.elapsedRealtime()
                            val percent = if (totalBytes > 0) {
                                (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val shouldEmit = (now - lastEmitTimeMs >= PROGRESS_EMIT_MIN_INTERVAL_MS) ||
                                (totalBytes > 0 && (percent - lastEmitPercent >= PROGRESS_EMIT_MIN_DELTA || bytesDownloaded >= totalBytes))
                            if (shouldEmit) {
                                lastEmitTimeMs = now
                                lastEmitPercent = percent
                                emit(DownloadState.Progress(bytesDownloaded, totalBytes))
                            }
                        }
                    }
                }

                currentCoroutineContext().ensureActive()

                if (digest != null && normalizedExpectedSha != null) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (actualSha != normalizedExpectedSha) {
                        throw SecurityException(
                            "SHA-256 mismatch for $themeId: expected $normalizedExpectedSha, got $actualSha"
                        )
                    }
                }

                if (outputFile.exists() && !outputFile.delete()) {
                    Log.w(TAG, "Failed to remove previous downloaded APK: ${outputFile.absolutePath}")
                }
                if (!tempFile.renameTo(outputFile)) {
                    tempFile.copyTo(outputFile, overwrite = true)
                    tempFile.delete()
                }

                Log.d(TAG, "Download complete: ${outputFile.absolutePath}")
                emit(DownloadState.Success(outputFile))
            } catch (e: CancellationException) {
                Log.d(TAG, "Download cancelled for $themeId")
                if (tempFile.exists()) tempFile.delete()
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Download failed for $themeId", e)
                if (tempFile.exists()) tempFile.delete()
                if (outputFile.exists()) outputFile.delete()
                emit(DownloadState.Error(e))
            } finally {
                connection?.disconnect()
            }
        }
    }.flowOn(Dispatchers.IO)

    fun getDownloadedFile(themeId: String): File? {
        val sanitizedKey = themeId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(downloadDir, "${sanitizedKey}.apk")
        return if (file.exists()) file else null
    }

    fun deleteDownload(themeId: String): Boolean {
        val sanitizedKey = themeId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(downloadDir, "${sanitizedKey}.apk")
        return if (file.exists()) file.delete() else true
    }

    fun clearDownloads() {
        downloadDir.listFiles()?.forEach { it.delete() }
    }
}
