package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.ResultMetadataType
import com.google.zxing.common.HybridBinarizer
import com.kingpaging.qwelcome.data.WifiQrImageRequest
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import com.kingpaging.qwelcome.util.WifiQrGenerator
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Decode pixels from the phone screen, independently of the tests for exported signs. */
@RunWith(AndroidJUnit4::class)
class WifiQrPhoneScanTest {
    @get:Rule
    val ui = createComposeRule()

    @Test
    fun changingTheNetworkUpdatesBothTheScannedPayloadAndTheVisibleCredentials() {
        val first = WifiQrImageRequest("Example-Home-5G", "fiber-demo-2026")
        var network by mutableStateOf(first)
        ui.setContent {
            CyberpunkTheme {
                QrCodeBottomSheet(
                    network.ssid,
                    network.password,
                    network.isOpenNetwork,
                    network.securityType,
                    network.isHiddenNetwork,
                    onDismiss = {},
                )
            }
        }
        val hidden =
            WifiQrImageRequest(
                "Example;Office",
                "I1l0O->!=:42",
                securityType = WifiQrGenerator.SecurityType.WPA3_SAE,
                isHiddenNetwork = true,
            )
        val guest = hidden.copy(isOpenNetwork = true)
        for (request in listOf(first, hidden, guest, first)) {
            ui.runOnIdle { network = request }
            ui.waitUntilExactlyOneExists(hasContentDescription("Wi-Fi QR code"), timeoutMillis = 5_000)
            assertDecoded(request)
            ui.onNodeWithText(request.ssid).assertIsDisplayed()
            if (request.isOpen) {
                ui.onNodeWithText(request.password).assertDoesNotExist()
                ui.onNodeWithText("No password").assertIsDisplayed()
            } else {
                ui.onNodeWithText(request.password).assertIsDisplayed()
            }
        }
    }

    @Test
    fun aDenseCodeAtDoubleTextSizeScansInEveryThemeAndAppearance() {
        val request = WifiQrImageRequest("Example-Home-Upstairs-Office-5G", "I1l0O->!= " + "x".repeat(53))
        var theme by mutableStateOf(HelloTheme.LAVENDER)
        var dark by mutableStateOf(false)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                CyberpunkTheme(theme = theme, darkTheme = dark) {
                    QrCodeScrollableContent(
                        qrPainter = remember { WifiQrPhonePainter(request.payload()) },
                        network = QrCodeNetworkDetails(request.ssid, false, request.securityType, request.password),
                        isSaving = false,
                        isSharing = false,
                        actions = QrCodeSheetActions({}, {}),
                        modifier = Modifier.width(320.dp).height(456.dp),
                    )
                }
            }
        }
        for (look in HelloTheme.entries) {
            for (night in listOf(false, true)) {
                ui.runOnIdle {
                    theme = look
                    dark = night
                }
                assertDecoded(request)
            }
        }
    }

    private fun assertDecoded(request: WifiQrImageRequest) {
        val code = ui.onNodeWithContentDescription("Wi-Fi QR code").assertIsDisplayed()
        val image = code.captureToImage().asAndroidBitmap()
        assertEquals(image.width, image.height)
        val pixels = IntArray(image.width * image.height)
        image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
        val source = RGBLuminanceSource(image.width, image.height, pixels)
        val decoded =
            MultiFormatReader().decode(
                BinaryBitmap(HybridBinarizer(source)),
                mapOf(DecodeHintType.TRY_HARDER to true),
            )
        assertEquals("M", decoded.resultMetadata[ResultMetadataType.ERROR_CORRECTION_LEVEL])
        assertEquals(request.payload(), decoded.text)
    }
}
