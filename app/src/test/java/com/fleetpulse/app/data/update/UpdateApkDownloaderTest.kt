package com.fleetpulse.app.data.update

import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.FileOutputStream

class UpdateApkDownloaderTest {

    private lateinit var tempDir: File
    private lateinit var updatesDir: File
    private val payload = ByteArray(10_000) { (it % 251).toByte() }
    private val payloadSha = sha256Hex(payload)

    private val artifact = UpdateArtifact(
        versionName = "5.11.0",
        versionCode = 24,
        apkUrl = "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/FleetPulse-5.11.0-release.apk",
        sizeBytes = payload.size.toLong(),
        sha256 = payloadSha,
    )

    @Before
    fun setUp() {
        tempDir = kotlin.io.path.createTempDirectory(prefix = "fleetpulse-update-test-").toFile()
        updatesDir = File(tempDir, "updates").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        tempDir.deleteRecursively()
    }

    private class FakeInspector(
        var inspection: ApkInspection?,
    ) : UpdateApkInspector {
        var calls = 0
        override fun inspect(apkFile: File): ApkInspection? {
            calls++
            return inspection
        }
    }

    private class ScriptedClient(
        private val payload: ByteArray,
        var failAfterFirstWrite: Boolean = false,
    ) : UpdateDownloadClient {
        var calls = 0
        val startingLengths = mutableListOf<Long>()
        var lastReportedBytes = -1L

        override suspend fun download(
            url: String,
            destination: File,
            expectedSizeBytes: Long,
            onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        ): UpdateDownloadClientResult {
            calls++
            val existing = if (destination.isFile) destination.length() else 0L
            startingLengths += existing
            val chunk = if (failAfterFirstWrite && calls == 1) 4_000 else payload.size - existing.toInt()
            val end = minOf(payload.size, existing.toInt() + chunk)
            FileOutputStream(destination, existing > 0L).use { output ->
                output.write(payload, existing.toInt(), end - existing.toInt())
            }
            lastReportedBytes = end.toLong()
            onProgress(end.toLong(), expectedSizeBytes)
            return if (end < payload.size) {
                UpdateDownloadClientResult.Failed(
                    "Download was interrupted before completion. Retry to resume.",
                    retryable = true,
                )
            } else {
                UpdateDownloadClientResult.Completed(end.toLong())
            }
        }
    }

    private fun validInspection() = ApkInspection(
        packageName = "com.fleetpulse.app",
        versionCode = 24L,
        minSdkVersion = 26,
        signerSha256 = setOf("cert-a"),
    )

    private fun downloader(
        client: UpdateDownloadClient,
        inspector: UpdateApkInspector = FakeInspector(validInspection()),
        currentVersionCode: Int = 23,
        currentSignerSha256: Set<String> = setOf("cert-a"),
        currentSdkInt: Int = 35,
    ) = UpdateApkDownloader(
        updatesDir = updatesDir,
        client = client,
        inspector = inspector,
        currentVersionCode = currentVersionCode,
        currentSignerSha256 = currentSignerSha256,
        currentSdkInt = currentSdkInt,
    )

    @Test
    fun `downloads verifies and stores an update apk`() = runTest {
        val client = ScriptedClient(payload)
        val progress = mutableListOf<Pair<Long, Long>>()
        var verifying = 0
        val outcome = downloader(client).downloadAndVerify(
            artifact = artifact,
            onProgress = { downloaded, total -> progress += downloaded to total },
            onVerifying = { verifying++ },
        )

        assertTrue(outcome is UpdateDownloadOutcome.Ready)
        val ready = outcome as UpdateDownloadOutcome.Ready
        assertTrue(ready.apkFile.isFile)
        assertEquals(artifact.sha256, sha256Hex(ready.apkFile))
        assertEquals(1, client.calls)
        assertEquals(1, verifying)
        assertEquals(listOf(0L), client.startingLengths)
        assertEquals(payload.size.toLong() to payload.size.toLong(), progress.last())
    }

    @Test
    fun `interrupted download keeps the partial file and resumes with range continuation`() = runTest {
        val client = ScriptedClient(payload, failAfterFirstWrite = true)
        val downloader = downloader(client)

        val first = downloader.downloadAndVerify(artifact)
        assertTrue(first is UpdateDownloadOutcome.Failed)
        assertTrue((first as UpdateDownloadOutcome.Failed).retryable)
        val part = downloader.partFile(artifact)
        assertEquals(4_000L, part.length())
        assertNull(downloader.finalFile(artifact).takeIf { it.exists() })

        val second = downloader.downloadAndVerify(artifact)
        assertTrue(second is UpdateDownloadOutcome.Ready)
        assertEquals(2, client.calls)
        assertEquals(listOf(0L, 4_000L), client.startingLengths)
        assertEquals(artifact.sha256, sha256Hex((second as UpdateDownloadOutcome.Ready).apkFile))
        assertFalse(part.exists())
    }

    @Test
    fun `existing partial file is reported and resumed`() = runTest {
        val part = downloader(ScriptedClient(payload)).partFile(artifact)
        FileOutputStream(part).use { it.write(payload, 0, 3_000) }
        val client = ScriptedClient(payload)
        val progress = mutableListOf<Pair<Long, Long>>()

        val outcome = downloader(client).downloadAndVerify(
            artifact = artifact,
            onProgress = { downloaded, total -> progress += downloaded to total },
        )

        assertTrue(outcome is UpdateDownloadOutcome.Ready)
        assertEquals(listOf(3_000L), client.startingLengths)
        assertEquals(3_000L to payload.size.toLong(), progress.first())
        assertEquals(payload.size.toLong() to payload.size.toLong(), progress.last())
    }

    @Test
    fun `already verified final file is reused without another request`() = runTest {
        val downloader = downloader(ScriptedClient(payload))
        val finalFile = downloader.finalFile(artifact)
        finalFile.writeBytes(payload)
        val client = ScriptedClient(payload)

        val outcome = downloader(client).downloadAndVerify(artifact)

        assertTrue(outcome is UpdateDownloadOutcome.Ready)
        assertEquals(0, client.calls)
        assertEquals(artifact.sha256, sha256Hex(finalFile))
    }

    @Test
    fun `corrupted existing final file is discarded and downloaded again`() = runTest {
        val downloader = downloader(ScriptedClient(payload))
        val finalFile = downloader.finalFile(artifact)
        finalFile.writeBytes(ByteArray(payload.size) { 1 })
        val client = ScriptedClient(payload)

        val outcome = downloader(client).downloadAndVerify(artifact)

        assertTrue(outcome is UpdateDownloadOutcome.Ready)
        assertEquals(1, client.calls)
        assertEquals(artifact.sha256, sha256Hex(finalFile))
    }

    @Test
    fun `sha256 mismatch deletes the downloaded file and reports retryable failure`() = runTest {
        val badArtifact = artifact.copy(sha256 = "f".repeat(64))
        val client = ScriptedClient(payload)
        val downloader = downloader(client)

        val outcome = downloader.downloadAndVerify(badArtifact)

        assertTrue(outcome is UpdateDownloadOutcome.Failed)
        val failed = outcome as UpdateDownloadOutcome.Failed
        assertTrue(failed.message.contains("SHA-256"))
        assertTrue(failed.retryable)
        assertFalse(downloader.partFile(badArtifact).exists())
        assertFalse(downloader.finalFile(badArtifact).exists())
        assertEquals(0, downloader.cleanupObsolete(setOf()))
    }

    @Test
    fun `overlapping full-size partial with bad hash is deleted and fails`() = runTest {
        val wrongPayload = ByteArray(payload.size) { 7 }
        val badArtifact = artifact.copy(sha256 = "e".repeat(64))
        val downloader = downloader(ScriptedClient(wrongPayload))
        downloader.partFile(badArtifact).writeBytes(wrongPayload)

        val outcome = downloader.downloadAndVerify(badArtifact)

        assertTrue(outcome is UpdateDownloadOutcome.Failed)
        assertFalse(downloader.partFile(badArtifact).exists())
    }

    @Test
    fun `signer mismatch is rejected without retry and the file is deleted`() = runTest {
        val downloader = downloader(
            client = ScriptedClient(payload),
            currentSignerSha256 = setOf("cert-installed"),
        )

        val outcome = downloader.downloadAndVerify(artifact)

        assertTrue(outcome is UpdateDownloadOutcome.Failed)
        val failed = outcome as UpdateDownloadOutcome.Failed
        assertTrue(failed.message.contains("different certificate"))
        assertFalse(failed.retryable)
        assertFalse(downloader.partFile(artifact).exists())
        assertFalse(downloader.finalFile(artifact).exists())
    }

    @Test
    fun `empty installed signer rejects before downloading`() = runTest {
        val client = ScriptedClient(payload)
        val outcome = downloader(client, currentSignerSha256 = emptySet()).downloadAndVerify(artifact)

        assertTrue(outcome is UpdateDownloadOutcome.Failed)
        assertFalse((outcome as UpdateDownloadOutcome.Failed).retryable)
        assertEquals(0, client.calls)
    }

    @Test
    fun `wrong package version or min sdk is rejected`() = runTest {
        data class Case(
            val name: String,
            val inspection: ApkInspection,
            val currentVersionCode: Int = 23,
            val sdk: Int = 35,
            val message: String,
        )

        listOf(
            Case(
                "package",
                validInspection().copy(packageName = "com.evil.app"),
                message = "different application",
            ),
            Case(
                "version code",
                validInspection().copy(versionCode = 25L),
                message = "version does not match",
            ),
            Case(
                "installed version code",
                validInspection().copy(versionCode = 24L),
                currentVersionCode = 24,
                message = "not newer",
            ),
            Case(
                "min sdk",
                validInspection().copy(minSdkVersion = 36),
                sdk = 35,
                message = "newer Android version",
            ),
            Case(
                "missing signer",
                validInspection().copy(signerSha256 = emptySet()),
                message = "no readable signing certificate",
            ),
        ).forEach { case ->
            val downloader = downloader(
                client = ScriptedClient(payload),
                inspector = FakeInspector(case.inspection),
                currentVersionCode = case.currentVersionCode,
                currentSdkInt = case.sdk,
            )
            val outcome = downloader.downloadAndVerify(artifact)
            assertTrue("$case failed", outcome is UpdateDownloadOutcome.Failed)
            val failed = outcome as UpdateDownloadOutcome.Failed
            assertTrue("${case.name}: ${failed.message}", failed.message.contains(case.message))
            assertFalse(case.name, failed.retryable)
        }
    }

    @Test
    fun `unparseable apk is rejected`() = runTest {
        val outcome = downloader(
            client = ScriptedClient(payload),
            inspector = FakeInspector(null),
        ).downloadAndVerify(artifact)

        assertTrue(outcome is UpdateDownloadOutcome.Failed)
        assertTrue((outcome as UpdateDownloadOutcome.Failed).message.contains("not a valid Android application package"))
    }

    @Test
    fun `artifact not newer than installed app fails before network access`() = runTest {
        val client = ScriptedClient(payload)
        val outcome = downloader(client, currentVersionCode = 24).downloadAndVerify(artifact)

        assertTrue(outcome is UpdateDownloadOutcome.Failed)
        assertFalse((outcome as UpdateDownloadOutcome.Failed).retryable)
        assertEquals(0, client.calls)
    }

    @Test
    fun `invalid artifact size fails before network access`() = runTest {
        val client = ScriptedClient(payload)
        val tooBig = artifact.copy(sizeBytes = UpdateManifestParser.MAX_APK_BYTES + 1)
        val outcome = downloader(client).downloadAndVerify(tooBig)

        assertTrue(outcome is UpdateDownloadOutcome.Failed)
        assertEquals(0, client.calls)
    }

    @Test
    fun `cleanup deletes obsolete files and keeps active files`() = runTest {
        val keep = File(updatesDir, "keep.apk").apply { writeBytes(byteArrayOf(1)) }
        val obsolete = File(updatesDir, "old.apk").apply { writeBytes(byteArrayOf(2)) }
        val oldPart = File(updatesDir, "old.apk.part").apply { writeBytes(byteArrayOf(3)) }
        val outside = File(tempDir, "outside.apk").apply { writeBytes(byteArrayOf(4)) }

        val deleted = downloader(ScriptedClient(payload)).cleanupObsolete(setOf(keep.name))

        assertEquals(2, deleted)
        assertTrue(keep.exists())
        assertFalse(obsolete.exists())
        assertFalse(oldPart.exists())
        assertTrue(outside.exists())
    }

    @Test
    fun `download state percent is clamped`() {
        assertEquals(0, UpdateDownloadState.Downloading("5.11.0", 24, 0L, 1_000L).percent)
        assertEquals(50, UpdateDownloadState.Downloading("5.11.0", 24, 500L, 1_000L).percent)
        assertEquals(100, UpdateDownloadState.Downloading("5.11.0", 24, 1_500L, 1_000L).percent)
        assertEquals(0, UpdateDownloadState.Downloading("5.11.0", 24, 10L, 0L).percent)
    }

    @Test
    fun `content range header parsing validates partial responses`() {
        assertEquals(123L, parseContentRangeStart("bytes 123-999/1000"))
        assertEquals(0L, parseContentRangeStart("bytes 0-99/*"))
        assertNull(parseContentRangeStart(null))
        assertNull(parseContentRangeStart("bytes */1000"))
        assertNull(parseContentRangeStart("items 0-10/20"))
    }

    @Test
    fun `sha256 helper matches known digest`() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Hex("abc".toByteArray()),
        )
        val file = File(tempDir, "abc.bin").apply { writeBytes("abc".toByteArray()) }
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256Hex(file),
        )
    }

    @Test
    fun `home update summary skips markdown headings and cleans list text`() {
        val notes = """
            ## FleetPulse 5.11.0

            ### Added
            - **Faster update downloads** with resume support and `SHA-256` verification.
            - Second line should not be chosen.
        """.trimIndent()
        assertEquals(
            "Faster update downloads with resume support and SHA-256 verification.",
            summarizeUpdateNotes(notes),
        )
        assertEquals(
            "A newer FleetPulse release is available.",
            summarizeUpdateNotes("### Only a heading\n\n> quoted"),
        )
        assertEquals(
            "A newer FleetPulse release is available.",
            summarizeUpdateNotes(null),
        )
    }

    @Test
    fun `release dismiss key changes with version code`() {
        val release = (UpdateManifestParser.parse(
            org.json.JSONObject().apply {
                put("schemaVersion", 1)
                put("packageName", "com.fleetpulse.app")
                put("versionName", "5.11.0")
                put("versionCode", 24)
                put(
                    "apkUrl",
                    "https://github.com/tejasmachchhar/FleetPulse/releases/download/v5.11.0/FleetPulse-5.11.0-release.apk",
                )
                put("apkSizeBytes", 100L)
                put("apkSha256", "a".repeat(64))
                put("htmlUrl", "https://github.com/tejasmachchhar/FleetPulse/releases/tag/v5.11.0")
            }.toString(),
        ) as UpdateManifestParser.ParseResult.Valid).release
        assertEquals("code:24", release.dismissKey())
        assertNotNull(release.apk)
    }
}
