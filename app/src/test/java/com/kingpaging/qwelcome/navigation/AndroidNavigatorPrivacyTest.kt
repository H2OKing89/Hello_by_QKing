package com.kingpaging.qwelcome.navigation

import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowToast

@RunWith(AndroidJUnit4::class)
class AndroidNavigatorPrivacyTest {
    @Test
    fun aRejectedLaunchKeepsTheExceptionAndCustomerDetailsOutOfLogsAndToasts() {
        val phone = "+15025550123"
        val message = "Jordan Example"
        val fileName = "Example-Home-5G.json"
        val context =
            object : ContextWrapper(ApplicationProvider.getApplicationContext()) {
                override fun startActivity(intent: Intent): Unit =
                    throw SecurityException("Denied: $phone $message $fileName")
            }
        val navigator = AndroidNavigator(context)

        assertFalse(navigator.openSms(phone, message))
        assertEquals(context.getString(R.string.toast_unable_open_messaging), ShadowToast.getTextOfLatestToast())
        assertFalse(navigator.shareText(message))
        assertEquals(context.getString(R.string.toast_unable_share), ShadowToast.getTextOfLatestToast())
        navigator.shareFile(Uri.parse("content://example/$fileName"), "application/json", fileName, message)
        assertEquals(context.getString(R.string.toast_unable_share), ShadowToast.getTextOfLatestToast())

        val entries = ShadowLog.getLogsForTag("AndroidNavigator")
        assertEquals(3, entries.size)
        entries.forEach { entry ->
            assertNull(entry.throwable)
            assertFalse(entry.msg.contains(phone))
            assertFalse(entry.msg.contains(message))
            assertFalse(entry.msg.contains(fileName))
        }
    }
}
