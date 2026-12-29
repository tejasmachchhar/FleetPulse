package com.fleetpulse.app.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Resumable HTTPS APK download using HTTP Range requests.
 *
 * Existing partial bytes are resumed with `Range: bytes=<existing>-`. A server
 * that ignores Range (`200 OK`) restarts cleanly; a matching `206 Partial
 * Content` appends. Partial files are kept on network failure so retry can
 * continue, and writes are bounded by the manifest's expected size.
 */
class UrlConnectionUpdateDownloadClient(
    private val connectTimeoutMs: Int = 15_000,
    private val readTimeoutMs: Int = 30_000,
) : UpdateDownloadClient {

    override suspend fun download(
        url: String,
        destination: File,
        expectedSizeBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): UpdateDownloadClientResult = withContext(Dispatchers.IO) {
        val existing = if (destination.isFile) destination.length() else 0L
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                instanceFollowRedirects = true
                doInput = true
                doOutput = false
                setRequestProperty("User-Agent", "FleetPulse-Updater/1")
                setRequestProperty(
                    "Accept",
                    "application/vnd.android.package-archive, application/octet-stream",
                )
                if (existing > 0L && existing <= expectedSizeBytes) {
                    setRequestProperty("Range", "bytes=$existing-")
                }
            }
            val code = connection.responseCode
            val append = when (code) {
                HttpURLConnection.HTTP_OK -> false
                206 -> {
                    val start = parseContentRangeStart(connection.getHeaderField("Content-Range"))
                    if (start != existing) {
                        destination.delete()
                        return@withContext UpdateDownloadClientResult.Failed(
                            "Download could not resume cleanly. Retry to start again.",
                            retryable = true,
                        )
                    }
                    true
                }
                416 -> {
                    if (existing == expectedSizeBytes) {
                        return@withContext UpdateDownloadClientResult.Completed(existing)
                    }
                    destination.delete()
                    return@withContext UpdateDownloadClientResult.Failed(
                        "Download resumed from an invalid position. Retry to start again.",
                        retryable = true,
                    )
                }
                else -> {
                    val retryable = code >= 500 || code == 408 || code == 429
                    return@withContext UpdateDownloadClientResult.Failed(
                        "Download server returned HTTP $code.",
                        retryable = retryable,
                    )
                }
            }

            var downloaded = if (append) existing else 0L
            var lastReported = downloaded
            connection.inputStream.use { input ->
                FileOutputStream(destination, append).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        val next = downloaded + read
                        if (next > expectedSizeBytes) {
                            throw IOException("Response exceeded expected APK size")
                        }
                        output.write(buffer, 0, read)
                        downloaded = next
                        if (downloaded == expectedSizeBytes || downloaded - lastReported >= 64 * 1024) {
                            onProgress(downloaded, expectedSizeBytes)
                            lastReported = downloaded
                        }
                    }
                    output.flush()
                    runCatching { output.fd.sync() }
                }
            }
            onProgress(downloaded, expectedSizeBytes)
            if (downloaded < expectedSizeBytes) {
                UpdateDownloadClientResult.Failed(
                    "Download was interrupted before completion. Retry to resume.",
                    retryable = true,
                )
            } else {
                UpdateDownloadClientResult.Completed(downloaded)
            }
        } catch (_: IOException) {
            UpdateDownloadClientResult.Failed(
                "Download interrupted. Check your connection and retry to resume.",
                retryable = true,
            )
        } catch (_: Exception) {
            UpdateDownloadClientResult.Failed(
                "Download failed. Check your connection and retry.",
                retryable = true,
            )
        } finally {
            connection?.disconnect()
        }
    }
}

internal fun parseContentRangeStart(header: String?): Long? {
    val value = header?.trim().orEmpty()
    val match = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)$").matchEntire(value) ?: return null
    return match.groupValues[1].toLongOrNull()
}
