package com.fleetpulse.app.support

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build

/**
 * Small, permission-free hand-offs to other Android apps.
 *
 * Opening a browser, share sheet, email app, or UPI app does not give
 * FleetPulse network access and does not transmit anything by itself. The user
 * chooses the destination and completes the action there.
 */
object SupportActions {

    fun openUrl(context: Context, url: String): Boolean = runCatching {
        start(context, Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    }.getOrDefault(false)

    fun shareText(context: Context, text: String, chooserTitle: String = "Share report"): Boolean =
        runCatching {
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            start(context, Intent.createChooser(send, chooserTitle))
            true
        }.getOrDefault(false)

    fun copyText(context: Context, label: String, text: String): Boolean = runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
        true
    }.getOrDefault(false)

    fun email(
        context: Context,
        address: String,
        subject: String,
        body: String,
    ): Boolean = emailChooserIntent(context, address, subject, body)?.let {
        runCatching {
            start(context, it)
            true
        }.getOrDefault(false)
    } ?: false

    /**
     * Builds a mailto: draft with the recipient, subject and body already
     * filled in. The chooser lets the user pick any installed email app; the
     * app never sends silently and cannot confirm delivery.
     */
    fun emailChooserIntent(
        context: Context,
        address: String,
        subject: String,
        body: String,
    ): Intent? {
        val mailto = Uri.parse("mailto:${Uri.encode(address, "@")}")
            .buildUpon()
            .appendQueryParameter("subject", subject)
            .appendQueryParameter("body", body)
            .build()
        val intent = Intent(Intent.ACTION_SENDTO, mailto).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        return chooserIntent(context, intent, "Send email")
    }

    /**
     * Outcome of a UPI hand-off.
     *
     * [Launched] only means control left FleetPulse — it never confirms that a
     * payment screen was shown or that a payment happened.
     */
    sealed interface UpiLaunchResult {
        object Launched : UpiLaunchResult
        object NoHandler : UpiLaunchResult
        data class Failed(val cause: Throwable) : UpiLaunchResult
    }

    /**
     * Opens an installed UPI app for the payment URI.
     *
     * Every resolved handler is addressed through an explicit ComponentName:
     * a package-level target is ambiguous when a UPI app exposes several VIEW
     * activities, which could fail or open the wrong screen. Resolution stays
     * generic (no hardcoded package names) and is de-duplicated per activity.
     * If resolution comes up empty — OEM package-visibility quirks can hide a
     * handler from queryIntentActivities even with `<queries>` declared — the
     * implicit intent is still attempted, and a missing handler surfaces as
     * [UpiLaunchResult.NoHandler] rather than a generic failure. The UPI app
     * receives no amount; the payer enters it there.
     */
    fun launchUpi(
        context: Context,
        uri: String = SupportConfig.UPI_PAYMENT_URI,
    ): UpiLaunchResult {
        val payment = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        val matches = runCatching {
            queryActivities(context, payment).distinctBy {
                ComponentName(it.activityInfo.packageName, it.activityInfo.name)
            }
        }.getOrElse { return UpiLaunchResult.Failed(it) }

        val targets = matches.map {
            Intent(payment).setComponent(
                ComponentName(it.activityInfo.packageName, it.activityInfo.name),
            )
        }
        val intent = when {
            // Single handler: skip the chooser and target the exact activity
            // that answered the query.
            targets.size == 1 -> targets.first()
            // No query result: try the implicit intent and let the launch
            // decide whether a handler exists at all.
            targets.isEmpty() -> payment
            // Explicit first target + remaining targets as initial intents.
            // An implicit base would resolve the same activities again and
            // duplicate every entry in the chooser.
            else -> Intent.createChooser(targets.first(), "Pay with UPI").apply {
                putExtra(Intent.EXTRA_INITIAL_INTENTS, targets.drop(1).toTypedArray())
            }
        }
        return runCatching {
            start(context, intent)
            UpiLaunchResult.Launched
        }.getOrElse { e ->
            if (e is ActivityNotFoundException) {
                UpiLaunchResult.NoHandler
            } else {
                UpiLaunchResult.Failed(e)
            }
        }
    }

    /**
     * Uses explicit package targets so Android 11+ package-visibility rules do
     * not silently hide an installed handler from the chooser. If only one
     * handler exists, the chooser is skipped.
     */
    private fun chooserIntent(
        context: Context,
        base: Intent,
        title: String,
    ): Intent? {
        val matches = queryActivities(context, base)
            .distinctBy { it.activityInfo.packageName }
        if (matches.isEmpty()) return null
        if (matches.size == 1) {
            return Intent(base).setPackage(matches.first().activityInfo.packageName)
        }
        val targets = matches.map { Intent(base).setPackage(it.activityInfo.packageName) }
        return Intent.createChooser(targets.first(), title).apply {
            putExtra(Intent.EXTRA_INITIAL_INTENTS, targets.drop(1).toTypedArray())
        }
    }

    private fun queryActivities(context: Context, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.queryIntentActivities(intent, 0)
        }

    private fun start(context: Context, intent: Intent) {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
