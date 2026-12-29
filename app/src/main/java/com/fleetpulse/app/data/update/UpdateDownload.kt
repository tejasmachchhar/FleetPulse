package com.fleetpulse.app.data.update

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/** APK coordinates and integrity data required for a verified update. */
data class UpdateArtifact(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val sizeBytes: Long,
    val sha256: String,
)

/** Only manifest-backed releases can be downloaded in-app. */
fun ReleaseInfo.toUpdateArtifact(): UpdateArtifact? {
    val code = versionCode ?: return null
    val payload = apk ?: return null
    return UpdateArtifact(
        versionName = version.toString(),
        versionCode = code,
        apkUrl = payload.url,
        sizeBytes = payload.sizeBytes,
        sha256 = payload.sha256,
    )
}

/** Metadata read from a downloaded APK archive for compatibility/trust checks. */
data class ApkInspection(
    val packageName: String,
    val versionCode: Long,
    val minSdkVersion: Int,
    val signerSha256: Set<String>,
)

fun interface UpdateApkInspector {
    /** Reads package/signing metadata without installing the archive. */
    fun inspect(apkFile: File): ApkInspection?
}

sealed interface UpdateDownloadClientResult {
    data class Completed(val bytesWritten: Long) : UpdateDownloadClientResult
    data class Failed(val message: String, val retryable: Boolean) : UpdateDownloadClientResult
}

/** Transport abstraction so resumable download behaviour is testable on the JVM. */
interface UpdateDownloadClient {
    suspend fun download(
        url: String,
        destination: File,
        expectedSizeBytes: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
    ): UpdateDownloadClientResult
}

/** UI state for the in-app update download and installer hand-off. */
sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState

    data class Downloading(
        val versionName: String,
        val versionCode: Int,
        val bytesDownloaded: Long,
        val totalBytes: Long,
    ) : UpdateDownloadState {
        val percent: Int
            get() = if (totalBytes <= 0L) 0 else {
                ((bytesDownloaded * 100L) / totalBytes).coerceIn(0L, 100L).toInt()
            }
    }

    data class Verifying(
        val versionName: String,
        val versionCode: Int,
    ) : UpdateDownloadState

    data class InstallerOpened(
        val versionName: String,
        val versionCode: Int,
    ) : UpdateDownloadState

    data class PermissionRequired(
        val versionName: String,
        val versionCode: Int,
    ) : UpdateDownloadState

    data class ReadyToInstall(
        val versionName: String,
        val versionCode: Int,
        val message: String,
    ) : UpdateDownloadState

    data class Failed(
        val versionName: String,
        val versionCode: Int,
        val message: String,
        val canRetry: Boolean,
    ) : UpdateDownloadState
}

sealed interface UpdateDownloadOutcome {
    data class Ready(
        val apkFile: File,
        val artifact: UpdateArtifact,
    ) : UpdateDownloadOutcome

    data class Failed(
        val message: String,
        val retryable: Boolean,
    ) : UpdateDownloadOutcome
}

/**
 * Downloads an update APK into the app-private updates directory, resumes an
 * interrupted partial file with HTTP Range requests (delegated to the
 * transport), verifies size/SHA-256/package/version/minSdk/signing certificate,
 * and cleans obsolete temporary files. It never launches an installer itself.
 */
class UpdateApkDownloader(
    private val updatesDir: File,
    private val client: UpdateDownloadClient,
    private val inspector: UpdateApkInspector,
    private val currentVersionCode: Int,
    private val currentSignerSha256: Set<String>,
    private val currentSdkInt: Int,
    private val expectedPackageName: String = UpdateManifestParser.DEFAULT_PACKAGE_NAME,
) {

    fun finalFile(artifact: UpdateArtifact): File = File(
        updatesDir,
        "fleetpulse-${artifact.versionCode}-${artifact.sha256.take(16)}.apk",
    )

    fun partFile(artifact: UpdateArtifact): File =
        File(updatesDir, finalFile(artifact).name + ".part")

    /**
     * Deletes files in the dedicated updates directory that are not present in
     * [keepFileNames]. Only direct regular files owned by this directory are
     * touched; no other app data is ever modified.
     */
    fun cleanupObsolete(keepFileNames: Set<String> = emptySet()): Int {
        val files = updatesDir.listFiles() ?: return 0
        val canonicalDir = runCatching { updatesDir.canonicalFile }.getOrNull() ?: return 0
        var deleted = 0
        for (file in files) {
            if (file.name in keepFileNames) continue
            val canonical = runCatching { file.canonicalFile }.getOrNull() ?: continue
            if (canonical.parentFile != canonicalDir) continue
            if (file.isFile && runCatching { file.delete() }.getOrDefault(false)) {
                deleted++
            }
        }
        return deleted
    }

    suspend fun downloadAndVerify(
        artifact: UpdateArtifact,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
        onVerifying: () -> Unit = {},
    ): UpdateDownloadOutcome = withContext(Dispatchers.IO) {
        if (artifact.versionCode <= currentVersionCode) {
            return@withContext UpdateDownloadOutcome.Failed(
                "This update is not newer than the installed app.",
                retryable = false,
            )
        }
        if (artifact.sizeBytes <= 0L || artifact.sizeBytes > UpdateManifestParser.MAX_APK_BYTES) {
            return@withContext UpdateDownloadOutcome.Failed(
                "Update size is invalid.",
                retryable = false,
            )
        }
        if (currentSignerSha256.isEmpty()) {
            return@withContext UpdateDownloadOutcome.Failed(
                "Could not read the installed app signing certificate; update was not downloaded.",
                retryable = false,
            )
        }
        if (!updatesDir.exists() && !updatesDir.mkdirs()) {
            return@withContext UpdateDownloadOutcome.Failed(
                "Could not prepare app storage for the update.",
                retryable = false,
            )
        }

        val finalFile = finalFile(artifact)
        val partFile = partFile(artifact)
        cleanupObsolete(setOf(finalFile.name, partFile.name))

        if (finalFile.isFile) {
            when (val existing = verifyFile(finalFile, artifact)) {
                Verification.Valid -> return@withContext UpdateDownloadOutcome.Ready(finalFile, artifact)
                is Verification.Invalid -> {
                    if (existing.delete) runCatching { finalFile.delete() }
                    if (!existing.retryable) {
                        return@withContext UpdateDownloadOutcome.Failed(existing.message, false)
                    }
                }
            }
        }

        if (partFile.exists()) {
            if (!partFile.isFile || partFile.length() > artifact.sizeBytes) {
                runCatching { partFile.delete() }
            } else if (partFile.length() == artifact.sizeBytes) {
                onVerifying()
                return@withContext finishVerification(partFile, finalFile, artifact)
            } else if (partFile.length() > 0L) {
                onProgress(partFile.length(), artifact.sizeBytes)
            }
        }

        when (
            val result = client.download(
                url = artifact.apkUrl,
                destination = partFile,
                expectedSizeBytes = artifact.sizeBytes,
                onProgress = onProgress,
            )
        ) {
            is UpdateDownloadClientResult.Failed ->
                return@withContext UpdateDownloadOutcome.Failed(result.message, result.retryable)
            is UpdateDownloadClientResult.Completed -> Unit
        }

        val downloaded = if (partFile.isFile) partFile.length() else 0L
        if (downloaded != artifact.sizeBytes) {
            if (downloaded > artifact.sizeBytes) {
                runCatching { partFile.delete() }
                return@withContext UpdateDownloadOutcome.Failed(
                    "Downloaded file is larger than the release manifest allows.",
                    retryable = true,
                )
            }
            return@withContext UpdateDownloadOutcome.Failed(
                "Download was interrupted before completion. Retry to resume.",
                retryable = true,
            )
        }
        onVerifying()
        finishVerification(partFile, finalFile, artifact)
    }

    private fun finishVerification(
        partFile: File,
        finalFile: File,
        artifact: UpdateArtifact,
    ): UpdateDownloadOutcome {
        return when (val result = verifyFile(partFile, artifact)) {
            Verification.Valid -> {
                if (finalFile.exists()) runCatching { finalFile.delete() }
                val moved = runCatching { partFile.renameTo(finalFile) }.getOrDefault(false)
                if (!moved) {
                    val copied = runCatching {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                        finalFile.isFile && finalFile.length() == artifact.sizeBytes
                    }.getOrDefault(false)
                    if (!copied) {
                        runCatching { finalFile.delete() }
                        return UpdateDownloadOutcome.Failed(
                            "Could not store the verified update.",
                            retryable = true,
                        )
                    }
                }
                UpdateDownloadOutcome.Ready(finalFile, artifact)
            }
            is Verification.Invalid -> {
                if (result.delete) runCatching { partFile.delete() }
                UpdateDownloadOutcome.Failed(result.message, result.retryable)
            }
        }
    }

    private sealed interface Verification {
        data object Valid : Verification

        data class Invalid(
            val message: String,
            val retryable: Boolean,
            val delete: Boolean,
        ) : Verification
    }

    private fun verifyFile(file: File, artifact: UpdateArtifact): Verification {
        if (!file.isFile || file.length() != artifact.sizeBytes) {
            return Verification.Invalid(
                "Downloaded update size does not match the release manifest.",
                retryable = true,
                delete = true,
            )
        }
        val actualHash = runCatching { sha256Hex(file) }.getOrNull()
            ?: return Verification.Invalid(
                "Could not read the downloaded update for verification.",
                retryable = true,
                delete = true,
            )
        if (!actualHash.equals(artifact.sha256, ignoreCase = true)) {
            return Verification.Invalid(
                "Downloaded update failed integrity verification (SHA-256 mismatch).",
                retryable = true,
                delete = true,
            )
        }
        val inspection = runCatching { inspector.inspect(file) }.getOrNull()
            ?: return Verification.Invalid(
                "Downloaded file is not a valid Android application package.",
                retryable = true,
                delete = true,
            )
        if (inspection.packageName != expectedPackageName) {
            return Verification.Invalid(
                "Downloaded update is for a different application.",
                retryable = false,
                delete = true,
            )
        }
        if (inspection.versionCode != artifact.versionCode.toLong()) {
            return Verification.Invalid(
                "Downloaded update version does not match the release manifest.",
                retryable = false,
                delete = true,
            )
        }
        if (inspection.versionCode <= currentVersionCode) {
            return Verification.Invalid(
                "Downloaded update is not newer than the installed app.",
                retryable = false,
                delete = true,
            )
        }
        if (inspection.minSdkVersion > currentSdkInt) {
            return Verification.Invalid(
                "This update requires a newer Android version.",
                retryable = false,
                delete = true,
            )
        }
        if (inspection.signerSha256.isEmpty()) {
            return Verification.Invalid(
                "Downloaded update has no readable signing certificate.",
                retryable = false,
                delete = true,
            )
        }
        if (inspection.signerSha256.map { it.lowercase() }.toSet() !=
            currentSignerSha256.map { it.lowercase() }.toSet()
        ) {
            return Verification.Invalid(
                "Downloaded update is signed by a different certificate than the installed app.",
                retryable = false,
                delete = true,
            )
        }
        return Verification.Valid
    }
}

fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().toHex()
}

fun sha256Hex(bytes: ByteArray): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

private fun ByteArray.toHex(): String =
    joinToString("") { "%02x".format(it) }
