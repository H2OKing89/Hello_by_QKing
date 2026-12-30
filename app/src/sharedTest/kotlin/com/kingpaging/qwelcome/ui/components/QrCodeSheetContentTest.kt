package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import com.kingpaging.qwelcome.util.WifiQrGenerator
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class QrCodeSheetContentTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun saveAction_invokesCallback() {
        val saveRequested = AtomicBoolean(false)

        composeRule.setContent {
            CyberpunkTheme {
                Column {
                    QrCodeScrollableContent(
                        qrPainter = ColorPainter(Color.Black),
                        network =
                            QrCodeNetworkDetails(
                                ssid = "Technician WiFi",
                                isOpenNetwork = false,
                                securityType = WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL,
                            ),
                        isSaving = false,
                        isSharing = false,
                        actions =
                            QrCodeSheetActions(
                                onSave = { saveRequested.set(true) },
                                onShare = {},
                            ),
                    )
                }
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule
            .onNodeWithText(context.getString(R.string.qr_save_image))
            .performClick()

        assertTrue(saveRequested.get())
    }

    /** The customer aims the camera at once, so the light has to stay around the sign. */
    @Test
    fun theSign_looksTheSameWhileItIsGreeted() {
        onlyOnAPhone("compares pictures")
        var theme by mutableStateOf(HelloTheme.LAVENDER)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            key(theme) {
                CyberpunkTheme(theme = theme) {
                    Column { ReadySheet(ColorPainter(Color.Black)) }
                }
            }
        }
        for (next in listOf(HelloTheme.LAVENDER, HelloTheme.SYNTHWAVE, HelloTheme.MATRIX)) {
            composeRule.runOnUiThread { theme = next }
            repeat(MOMENTS) {
                composeRule.mainClock.advanceTimeBy(NEXT_MOMENT)
                val sign = composeRule.onNodeWithContentDescription("Wi-Fi QR code").captureToImage()
                val pixels = sign.toPixelMap()
                // The edge itself belongs to the frame of the sign.
                val inside = EDGE until pixels.width - EDGE
                for (y in EDGE until pixels.height - EDGE step 7) {
                    assertTrue("$next covers the sign", inside.all { pixels[it, y] == Color.Black })
                }
            }
        }
    }

    @Test
    fun compactHeightWithLargeFontsKeepsActionsReachable() {
        val saveRequested = AtomicBoolean(false)
        val printRequested = AtomicBoolean(false)
        val pdfRequested = AtomicBoolean(false)
        composeRule.setContent {
            CyberpunkTheme {
                val density = LocalDensity.current.density
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale = 2f)) {
                    QrCodeScrollableContent(
                        qrPainter = ColorPainter(Color.Black),
                        network =
                            QrCodeNetworkDetails(
                                "Office WiFi",
                                false,
                                WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL,
                            ),
                        isSaving = false,
                        isSharing = false,
                        actions =
                            QrCodeSheetActions(
                                onSave = { saveRequested.set(true) },
                                onShare = {},
                                onPrint = { printRequested.set(true) },
                                onSavePdf = { pdfRequested.set(true) },
                            ),
                        modifier = Modifier.width(320.dp).height(280.dp),
                    )
                }
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule
            .onNodeWithText(context.getString(R.string.qr_save_image))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(saveRequested.get())
        composeRule
            .onNodeWithText(context.getString(R.string.action_share))
            .performScrollTo()
            .assertIsDisplayed()
        composeRule
            .onNodeWithText(context.getString(R.string.qr_save_pdf))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(pdfRequested.get())
        assertTrue(!printRequested.get())
        composeRule
            .onNodeWithText(context.getString(R.string.qr_print_action))
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assertTrue(printRequested.get())
    }

    @Test
    fun savingSharingOrPrinting_disablesAllOutputActions() {
        val busyAction = mutableStateOf(0)
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeScrollableContent(
                    qrPainter = ColorPainter(Color.White),
                    network = QrCodeNetworkDetails("Guest WiFi", true, WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL),
                    isSaving = busyAction.value == 0,
                    isSharing = busyAction.value == 1,
                    actions = QrCodeSheetActions({}, {}, {}),
                    isPrinting = busyAction.value == 2,
                    isSavingPdf = busyAction.value == 3,
                )
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        repeat(4) { action ->
            composeRule.runOnIdle { busyAction.value = action }
            listOf(R.string.qr_save_image, R.string.action_share, R.string.qr_print_action, R.string.qr_save_pdf).forEach { label ->
                composeRule.onNodeWithText(context.getString(label)).assertIsNotEnabled()
            }
        }
    }

    @Test
    fun protectedWpa3Network_showsAndAnnouncesCredentialsAsText() {
        composeRule.setContent {
            CyberpunkTheme {
                Column {
                    QrCodeScrollableContent(
                        qrPainter = ColorPainter(Color.Black),
                        network =
                            QrCodeNetworkDetails(
                                ssid = "Technician WiFi",
                                isOpenNetwork = false,
                                securityType = WifiQrGenerator.SecurityType.WPA3_SAE,
                                password = "CaseSensitive | p@ss 42!",
                            ),
                        isSaving = false,
                        isSharing = false,
                        actions =
                            QrCodeSheetActions(
                                onSave = {},
                                onShare = {},
                            ),
                    )
                }
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText(context.getString(R.string.security_wpa3_sae)).assertIsDisplayed()
        composeRule.onNodeWithText("Technician WiFi").assertIsDisplayed()
        composeRule.onNodeWithText("CaseSensitive | p@ss 42!").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Technician WiFi", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("********").assertDoesNotExist()
    }

    @Test
    fun protectedNetwork_warnsAboutThePasswordAboveTheButtons() {
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeScrollableContent(
                    qrPainter = ColorPainter(Color.White),
                    network =
                        QrCodeNetworkDetails(
                            ssid = "Example-Home-5G",
                            isOpenNetwork = false,
                            securityType = WifiQrGenerator.DEFAULT_SECURITY_TYPE,
                            password = "fiber-demo-2026",
                        ),
                    isSaving = false,
                    isSharing = false,
                    actions = QrCodeSheetActions({}, {}),
                )
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val note = composeRule.onNodeWithText(context.getString(R.string.strings_qr_artwork_password_note))
        val save = composeRule.onNodeWithText(context.getString(R.string.qr_save_image))
        note.assertIsDisplayed()
        // A screen reader goes from top to bottom, so it reads the note first as well.
        assertTrue(note.getBoundsInRoot().bottom <= save.getBoundsInRoot().top)
    }

    @Test
    fun securitySummaryShowsEverySelectedModeAndEnumOpenHidesStalePassword() {
        val selected = mutableStateOf(WifiQrGenerator.DEFAULT_SECURITY_TYPE)
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeScrollableContent(
                    qrPainter = ColorPainter(Color.White),
                    network =
                        QrCodeNetworkDetails(
                            ssid = "Mode test",
                            isOpenNetwork = false,
                            securityType = selected.value,
                            password = "password123",
                        ),
                    isSaving = false,
                    isSharing = false,
                    actions = QrCodeSheetActions({}, {}),
                )
            }
        }
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val expected =
            mapOf(
                WifiQrGenerator.SecurityType.OPEN to R.string.qr_phone_open,
                WifiQrGenerator.SecurityType.WPA3_SAE to R.string.security_wpa3_sae,
                WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL to R.string.security_wpa2_wpa3_personal,
            )
        composeRule
            .onNodeWithText(context.getString(R.string.security_wpa2_wpa3_personal))
            .performScrollTo()
            .assertIsDisplayed()
        expected.forEach { (mode, label) ->
            composeRule.runOnIdle { selected.value = mode }
            composeRule.onNodeWithText(context.getString(label)).performScrollTo().assertIsDisplayed()
        }
        composeRule.runOnIdle { selected.value = WifiQrGenerator.SecurityType.OPEN }
        composeRule.onNodeWithText("Mode test").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.strings_qr_artwork_open_password)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Mode test", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("password123").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("password123", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.strings_qr_artwork_password_note)).assertDoesNotExist()
    }

    @Test
    fun sheetOmitsRemovedInstructionsAndPrintHint() {
        composeRule.setContent {
            CyberpunkTheme {
                QrCodeScrollableContent(
                    qrPainter = ColorPainter(Color.White),
                    network = QrCodeNetworkDetails("Guest WiFi", true, WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL),
                    isSaving = false,
                    isSharing = false,
                    actions = QrCodeSheetActions({}, {}),
                )
            }
        }

        composeRule.onNodeWithText("Scan to connect automatically").assertDoesNotExist()
        composeRule.onNodeWithText("High-resolution PNG · A3 / 11×17 print quality").assertDoesNotExist()
    }

    @Test
    fun openNetwork_showsNoPassword() {
        composeRule.setContent {
            CyberpunkTheme {
                Column {
                    QrCodeScrollableContent(
                        qrPainter = ColorPainter(Color.White),
                        network =
                            QrCodeNetworkDetails(
                                "Guest WiFi",
                                true,
                                WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL,
                            ),
                        isSaving = false,
                        isSharing = false,
                        actions = QrCodeSheetActions({}, {}),
                    )
                }
            }
        }

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        composeRule.onNodeWithText("Guest WiFi").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.strings_qr_artwork_open_password)).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Guest WiFi", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.qr_phone_open)).assertIsDisplayed()
        composeRule.onNodeWithText("********").assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.strings_qr_artwork_password_note)).assertDoesNotExist()
    }

    @Composable
    private fun ColumnScope.ReadySheet(sign: Painter) =
        QrCodeScrollableContent(
            qrPainter = sign,
            network =
                QrCodeNetworkDetails(
                    ssid = "Example-Home-5G",
                    isOpenNetwork = false,
                    securityType = WifiQrGenerator.SecurityType.WPA2_WPA3_PERSONAL,
                ),
            isSaving = false,
            isSharing = false,
            actions = QrCodeSheetActions(onSave = {}, onShare = {}),
        )

    private companion object {
        const val MOMENTS = 12
        const val NEXT_MOMENT = 150L
        const val EDGE = 60
    }
}
