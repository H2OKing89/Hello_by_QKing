package com.kingpaging.qwelcome.navigation

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import com.kingpaging.qwelcome.R

/**
 * Abstraction for navigation and intent-based actions.
 *
 * This interface decouples the ViewModel from Android's Context-dependent
 * operations, improving testability and following clean architecture principles.
 *
 * In production, use [AndroidNavigator] which delegates to the actual Android APIs.
 * In tests, provide a mock implementation to verify behavior without side effects.
 */
interface Navigator {
    /**
     * Opens the SMS app with a pre-filled message.
     * @param phoneNumber The recipient's phone number (E.164 format recommended)
     * @param message The message body to pre-fill
     * @return true if a messaging app was opened. If not, the technician has already been told.
     */
    fun openSms(
        phoneNumber: String,
        message: String,
    ): Boolean

    /**
     * Opens the system share sheet with the given text content.
     * @param message The text content to share
     * @param chooserTitle The title shown on the share chooser dialog
     * @return true if Android opened the chooser. If not, the technician has already been told.
     */
    fun shareText(
        message: String,
        chooserTitle: String = "Share via...",
    ): Boolean

    /** Opens the system share sheet for a file. Only the chosen app may read it. */
    fun shareFile(
        uri: Uri,
        mimeType: String,
        fileName: String,
        subject: String,
    )
}

private const val TAG = "AndroidNavigator"

/**
 * Production implementation of [Navigator] that uses Android APIs.
 *
 * @param context Application context for starting activities and accessing system services.
 *                Using application context avoids memory leaks.
 */
class AndroidNavigator(
    private val context: Context,
) : Navigator {
    override fun openSms(
        phoneNumber: String,
        message: String,
    ): Boolean {
        val smsUri = Uri.fromParts("smsto", phoneNumber, null)
        val intent =
            Intent(Intent.ACTION_SENDTO, smsUri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        // Started without a chooser: Android opens a chooser even if there is no app to choose from.
        return launch(intent, R.string.toast_no_messaging_app, R.string.toast_unable_open_messaging)
    }

    override fun shareText(
        message: String,
        chooserTitle: String,
    ): Boolean {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        return openShareSheet(intent, chooserTitle)
    }

    override fun shareFile(
        uri: Uri,
        mimeType: String,
        fileName: String,
        subject: String,
    ) {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, subject)
                // Shows the file name in the share sheet, and carries the permission to read the file.
                clipData = ClipData.newRawUri(fileName, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        openShareSheet(intent, null)
    }

    private fun openShareSheet(
        intent: Intent,
        title: String?,
    ): Boolean {
        val chooser = Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return launch(chooser, R.string.toast_no_share_app, R.string.toast_unable_share)
    }

    private fun launch(
        intent: Intent,
        @StringRes noApp: Int,
        @StringRes failed: Int,
    ): Boolean =
        try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            // The exception can contain the intent, including the customer's phone number.
            Log.e(TAG, "Failed to open ${intent.action}: ${e.javaClass.simpleName}")
            val problem = if (e is ActivityNotFoundException) noApp else failed
            Toast.makeText(context, problem, Toast.LENGTH_SHORT).show()
            false
        }
}
