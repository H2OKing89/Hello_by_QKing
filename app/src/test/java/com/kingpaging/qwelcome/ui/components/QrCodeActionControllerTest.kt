package com.kingpaging.qwelcome.ui.components

import android.content.Context
import android.database.sqlite.SQLiteFullException
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.QrCodeImageService
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.testutil.FakeHapticFeedback
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException

/** What the technician is told about the sign, whatever happens to the sheet or the gallery meanwhile. */
@OptIn(ExperimentalCoroutinesApi::class)
class QrCodeActionControllerTest {
    private val request = WifiQrImageRequest(ssid = "Example-Home-5G", password = "fiber-demo-2026")
    private val imageService = mockk<QrCodeImageService>()
    private val app = mockk<Context>(relaxed = true)
    private val activity = mockk<Context>(relaxed = true) { every { applicationContext } returns app }
    private val toast = mockk<Toast>(relaxed = true)
    private val messages = mutableListOf<Int>()
    private val haptic = FakeHapticFeedback()

    @Before
    fun setUp() {
        mockkStatic(Toast::class)
        // Only the app itself is sure to be there when a save ends.
        every { Toast.makeText(app, any<Int>(), any()) } answers {
            messages += secondArg<Int>()
            toast
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(Toast::class)
    }

    @Test
    fun `closing the sheet right after Save still shows saved exactly once`() =
        runTest {
            val writing = CompletableDeferred<Unit>()
            coEvery { imageService.saveToGallery(request) } coAnswers { writing.await() }
            val sheet = openSheet()

            controller(sheet).save(request)
            sheet.cancel()
            writing.complete(Unit)
            advanceUntilIdle()

            assertShown(R.string.toast_qr_saved)
        }

    @Test
    fun `a save that fails after the sheet was closed is reported too`() =
        runTest {
            val writing = CompletableDeferred<Unit>()
            coEvery { imageService.saveToGallery(request) } coAnswers { writing.await() }
            val sheet = openSheet()

            controller(sheet).save(request)
            sheet.cancel()
            writing.completeExceptionally(IOException("No space left on device"))
            advanceUntilIdle()

            assertShown(R.string.toast_qr_save_failed)
        }

    @Test
    fun `an unusual error from the gallery shows the message and leaves the app open`() =
        runTest {
            for (error in listOf(SQLiteFullException(), UnsupportedOperationException())) {
                coEvery { imageService.saveToGallery(request) } throws error

                controller(openSheet()).save(request)
                advanceUntilIdle()
            }

            assertShown(R.string.toast_qr_save_failed, R.string.toast_qr_save_failed)
        }

    @Test
    fun `a gallery that refuses the picture is named as missing permission`() =
        runTest {
            coEvery { imageService.saveToGallery(request) } throws SecurityException()

            controller(openSheet()).save(request)
            advanceUntilIdle()

            assertShown(R.string.toast_permission_denied)
        }

    @Test
    fun `a second tap during a save stores no second picture`() =
        runTest {
            val writing = CompletableDeferred<Unit>()
            coEvery { imageService.saveToGallery(request) } coAnswers { writing.await() }
            val controller = controller(openSheet())

            repeat(2) { controller.save(request) }
            writing.complete(Unit)
            advanceUntilIdle()

            coVerify(exactly = 1) { imageService.saveToGallery(request) }
            assertEquals(listOf(HapticFeedbackType.Confirm), haptic.buzzes)
        }

    @Test
    fun `an open sheet says saved itself and is ready for the next tap meanwhile`() =
        runTest {
            coEvery { imageService.saveToGallery(request) } returns Unit
            every { activity.getString(R.string.toast_qr_saved) } returns "Saved"
            val controller = controller(openSheet())

            controller.save(request)
            advanceUntilIdle()

            val message = controller.messages.currentSnackbarData?.visuals as IconMessage
            assertEquals("Saved", message.message)
            assertEquals(LineIcon.CHECK, message.icon)
            assertFalse(controller.isBusy)
            assertEquals("nothing of Android on top of the buttons", emptyList<Int>(), messages)
        }

    @Test
    fun `a sheet closed before its message could be read leaves it to Android`() =
        runTest {
            coEvery { imageService.saveToGallery(request) } returns Unit
            val sheet = openSheet()

            controller(sheet).save(request)
            runCurrent()
            sheet.cancel()
            advanceUntilIdle()

            assertShown(R.string.toast_qr_saved)
        }

    @Test
    fun `a message that was read is not repeated when the sheet closes`() =
        runTest {
            coEvery { imageService.saveToGallery(request) } returns Unit
            val sheet = openSheet()

            controller(sheet).save(request)
            advanceTimeBy(2_000)
            sheet.cancel()
            advanceUntilIdle()

            assertEquals(emptyList<Int>(), messages)
        }

    @Test
    fun `a PDF selection survives rotation and writes the chosen sign once`() =
        runTest {
            val choice = PendingWifiQrPdf()
            val originalScope = openSheet()
            val original = QrCodeActionController(activity, imageService, originalScope, haptic, choice)
            val destination = mockk<Uri>()
            val launches = mutableListOf<String>()
            every { activity.getString(R.string.qr_print_document_title) } returns "Wi-Fi sign"
            every { activity.getString(R.string.qr_pdf_saved) } returns "PDF saved"
            coEvery { imageService.savePdf(request, destination) } returns Unit
            repeat(2) { original.choosePdf(request) { launches += it } }
            assertEquals(listOf("Wi-Fi sign.pdf"), launches)
            assertTrue(original.isBusy)
            originalScope.cancel()

            val rotated = QrCodeActionController(activity, imageService, openSheet(), haptic, choice)
            assertTrue(rotated.isSavingPdf)
            repeat(2) { rotated.onPdfDestination(destination, request.copy()) { true } }
            advanceUntilIdle()

            coVerify(exactly = 1) { imageService.savePdf(request, destination) }
            assertFalse(rotated.isBusy)
            val confirmation = rotated.messages.currentSnackbarData?.visuals
            assertEquals("PDF saved", confirmation?.message)
        }

    @Test
    fun `a cancelled expired or replaced PDF choice cannot write a file`() =
        runTest {
            val sheet = controller(openSheet())
            val destination = mockk<Uri>()
            sheet.choosePdf(request) {}
            sheet.onPdfDestination(null, request) { true }
            assertFalse(sheet.isBusy)
            sheet.choosePdf(request) {}
            sheet.onPdfDestination(destination, request) { false }
            sheet.choosePdf(request) {}
            sheet.onPdfDestination(destination, request.copy(ssid = "Guest")) { true }
            // After process loss a restored form must not supply a new sign for an old result.
            controller(openSheet()).onPdfDestination(destination, request) { true }
            advanceUntilIdle()

            assertFalse(sheet.isBusy)
            coVerify(exactly = 0) { imageService.savePdf(any(), any()) }
            coVerify(exactly = 0) { imageService.saveToGallery(any()) }
            assertEquals(emptyList<Int>(), messages)
        }

    @Test
    fun `a missing PDF picker or a failed write allows another attempt`() =
        runTest {
            val sheet = controller(openSheet())
            val destination = mockk<Uri>()
            sheet.choosePdf(request) { throw IllegalStateException("No picker") }
            assertFalse(sheet.isBusy)
            coEvery { imageService.savePdf(request, destination) } throws IOException("No space")
            sheet.choosePdf(request) {}
            sheet.onPdfDestination(destination, request) { true }
            advanceUntilIdle()
            assertFalse(sheet.isBusy)
            assertShown(R.string.qr_pdf_failed, R.string.qr_pdf_failed)
            sheet.choosePdf(request) {}
            assertTrue(sheet.isSavingPdf)
        }

    @Test
    fun `the QR sheet omits credentials from diagnostics`() {
        val network =
            QrCodeNetworkDetails(request.ssid, request.isOpen, request.effectiveSecurityType, request.password)

        assertEquals("QrCodeNetworkDetails(<redacted>)", network.toString())
    }

    @Test
    fun `a sharing failure logs only the kind of error even when it quotes the sign`() =
        runTest {
            mockkStatic(Log::class)
            try {
                every { Log.e(any(), any()) } returns 0
                every { Log.e(any(), any(), any()) } returns 0
                coEvery { imageService.prepareShare(request, any()) } throws IOException(request.payload())

                controller(openSheet()).share(request)
                advanceUntilIdle()

                assertShown(R.string.toast_qr_share_failed)
                verify(exactly = 1) { Log.e("QrCodeBottomSheet", "QR image action failed: IOException") }
                verify(exactly = 0) { Log.e(any(), any(), any()) }
            } finally {
                unmockkStatic(Log::class)
            }
        }

    @Test
    fun `a focus change cancels QR sharing without cancelling the sheet or reporting an error`() =
        runTest {
            val stopped = CompletableDeferred<Unit>()
            coEvery { imageService.prepareShare(request, any()) } coAnswers {
                try {
                    awaitCancellation()
                } finally {
                    stopped.complete(Unit)
                }
            }
            val controller = controller(openSheet())
            controller.share(request)
            runCurrent()
            controller.cancelPendingShare()
            advanceUntilIdle()

            assertEquals(true, stopped.isCompleted)
            assertFalse(controller.isBusy)
            verify(exactly = 0) { activity.startActivity(any()) }
            assertShown()
            coEvery { imageService.saveToGallery(request) } returns Unit
            controller.save(request)
            advanceUntilIdle()
            coVerify(exactly = 1) { imageService.saveToGallery(request) }
        }

    @Test
    fun `closing the sheet ends sharing without a message`() =
        runTest {
            coEvery { imageService.prepareShare(request, any()) } coAnswers { awaitCancellation() }
            val sheet = openSheet()

            controller(sheet).share(request)
            runCurrent()
            sheet.cancel()
            advanceUntilIdle()

            assertShown()
        }

    /** Closing the sheet or turning the phone cancels this scope. */
    private fun TestScope.openSheet() = CoroutineScope(StandardTestDispatcher(testScheduler))

    private fun controller(sheet: CoroutineScope) = QrCodeActionController(activity, imageService, sheet, haptic)

    private fun assertShown(vararg expected: Int) {
        assertEquals(expected.toList(), messages)
        val buzzes =
            expected.map {
                if (it == R.string.toast_qr_saved) HapticFeedbackType.Confirm else HapticFeedbackType.Reject
            }
        assertEquals("one buzz for each message", buzzes, haptic.buzzes)
        verify(exactly = expected.size) { toast.show() }
    }
}
