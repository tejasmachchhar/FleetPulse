package com.fleetpulse.app.data.update

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Reads APK archive package metadata and signing certificate digests using
 * Android's package parser, without installing anything.
 */
class AndroidApkInspector(private val context: Context) : UpdateApkInspector {

    override fun inspect(apkFile: File): ApkInspection? = try {
        val packageInfo = archiveInfo(apkFile.absolutePath) ?: return null
        val applicationInfo = packageInfo.applicationInfo ?: return null
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            packageInfo.versionCode.toLong()
        }
        ApkInspection(
            packageName = packageInfo.packageName,
            versionCode = versionCode,
            minSdkVersion = applicationInfo.minSdkVersion,
            signerSha256 = signerDigests(packageInfo),
        )
    } catch (_: Exception) {
        null
    }

    /** SHA-256 digests of the installed app's signing certificate(s). */
    fun installedSignerSha256(): Set<String> = try {
        val packageInfo = installedInfo() ?: return emptySet()
        signerDigests(packageInfo)
    } catch (_: Exception) {
        emptySet()
    }

    private fun archiveInfo(path: String): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager.getPackageArchiveInfo(
                path,
                PackageManager.GET_SIGNING_CERTIFICATES,
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageArchiveInfo(path, PackageManager.GET_SIGNATURES)
        }

    private fun installedInfo(): PackageInfo? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.GET_SIGNING_CERTIFICATES,
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        }

    private fun signerDigests(packageInfo: PackageInfo): Set<String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo ?: return emptySet()
            val current = signingInfo.apkContentsSigners
                ?.takeIf { it.isNotEmpty() }
                ?: signingInfo.signingCertificateHistory
            return current
                ?.map { sha256Hex(it.toByteArray()) }
                ?.toSet()
                .orEmpty()
        }
        @Suppress("DEPRECATION")
        val signatures = packageInfo.signatures ?: return emptySet()
        return signatures.map { sha256Hex(it.toByteArray()) }.toSet()
    }
}

sealed interface InstallLaunchResult {
    data object Launched : InstallLaunchResult
    data object NeedsPermission : InstallLaunchResult
    data class Failed(val message: String) : InstallLaunchResult
}

/**
 * Hands a verified APK to Android's system package installer. The app never
 * installs silently: the system shows its own confirmation screen and enforces
 * the per-app "install unknown apps" permission.
 */
class UpdateInstallLauncher(private val context: Context) {

    fun canRequestPackageInstalls(): Boolean = try {
        context.packageManager.canRequestPackageInstalls()
    } catch (_: Exception) {
        false
    }

    fun openUnknownSourcesSettings(): Boolean = try {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: Exception) {
        false
    }

    fun launchInstaller(apkFile: File): InstallLaunchResult {
        if (!apkFile.isFile) {
            return InstallLaunchResult.Failed("The downloaded update file is no longer available.")
        }
        if (!canRequestPackageInstalls()) return InstallLaunchResult.NeedsPermission
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile,
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                clipData = ClipData.newRawUri("update-apk", uri)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        } catch (_: ActivityNotFoundException) {
            InstallLaunchResult.Failed("No Android package installer is available on this device.")
        } catch (_: Exception) {
            InstallLaunchResult.Failed("Could not open the Android installer for this update.")
        }
    }

    companion object {
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
