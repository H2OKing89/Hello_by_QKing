package com.kingpaging.qwelcome.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingpaging.qwelcome.testutil.onlyOnAPhone
import com.kingpaging.qwelcome.ui.theme.CyberpunkTheme
import com.kingpaging.qwelcome.ui.theme.HelloTheme
import com.kingpaging.qwelcome.util.WifiQrGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WifiQrPhoneLayoutTest {
    @get:Rule
    val ui = createComposeRule()

    private val network =
        QrCodeNetworkDetails("Example-Home-5G", false, WifiQrGenerator.DEFAULT_SECURITY_TYPE, "fiber-demo-2026")
    private val long = network.copy(ssid = "Example-Home-Upstairs-Office-5G", password = "I1l0O->!= " + "x".repeat(53))
    private var height by mutableStateOf(576.dp)
    private var scale by mutableStateOf(1f)
    private var failed by mutableStateOf(false)
    private var ready by mutableStateOf(true)
    private var theme by mutableStateOf(HelloTheme.LAVENDER)

    @Test
    fun codeIsSquareAndTheLastActionFitsOnAShortPhone() {
        show()
        val code = assertWholeCode()
        val details = ui.onNodeWithText(network.ssid).assertIsDisplayed().getBoundsInRoot()
        assertTrue(details.top >= code.bottom)
        val print = ui.onNodeWithText("Print").assertIsDisplayed().fetchSemanticsNode()
        assertEquals(print.size.height.toFloat(), print.boundsInRoot.height, 0.5f)
    }

    @Test
    fun longCredentialsAndTheActionsAreStillReachableAtDoubleTextSize() {
        height = 456.dp
        scale = 2f
        show(long, width = 320.dp)
        ui.onNodeWithContentDescription("Wi-Fi QR code").assertIsDisplayed()
        for (value in listOf(long.ssid, long.password)) {
            val layout = credentialLayout(value)
            assertEquals(value, layout.layoutInput.text.text)
            assertEquals(18.sp, layout.layoutInput.style.fontSize)
            assertEquals(Hyphens.None, layout.layoutInput.style.hyphens)
        }
        for (action in listOf("Save image", "Share", "Save PDF", "Print")) {
            ui
                .onNodeWithText(action)
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
        }
    }

    @Test
    fun largerSystemTextEnlargesTheCredentialsAndLeavesTheCodeScannable() {
        onlyOnAPhone("Measures the height of the rendered network name.")
        show()
        val name = ui.onNodeWithText(network.ssid, useUnmergedTree = true)
        val original = name.fetchSemanticsNode().size.height
        ui.runOnIdle { scale = 1.6f }
        assertTrue(name.fetchSemanticsNode().size.height > original)
        assertWholeCode()
    }

    @Test
    fun longNamesAndPasswordsWrapWithoutEllipsesOrClipping() {
        onlyOnAPhone("Robolectric does not measure font wrapping.")
        height = 456.dp
        scale = 2f
        show(long, width = 320.dp)
        for (value in listOf(long.ssid, long.password)) {
            val layout = credentialLayout(value)
            assertTrue(layout.lineCount > 1)
            assertFalse(layout.hasVisualOverflow)
            assertEquals(value.length, layout.getLineEnd(layout.lineCount - 1))
        }
    }

    @Test
    fun loadingAndFailureLeaveManualEntryAvailableWithoutAPhantomCode() {
        ready = false
        show()
        ui.onNodeWithText("Preparing the QR code…").assertIsDisplayed()
        ui.onNodeWithContentDescription("Wi-Fi QR code").assertDoesNotExist()
        ui.runOnIdle { failed = true }
        ui.onNodeWithText("Enter the Wi-Fi details below.", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Scan with your camera", substring = true).assertDoesNotExist()
        ui.onNodeWithText(network.ssid).assertIsDisplayed()
        ui.onNodeWithText(network.password).assertIsDisplayed()
        ui.onNodeWithText("Save image").assertIsEnabled()
        ui.onNodeWithContentDescription("Wi-Fi QR code").assertDoesNotExist()
        ui.runOnIdle {
            failed = false
            ready = true
        }
        ui.onNodeWithContentDescription("Wi-Fi QR code").assertIsDisplayed()
    }

    @Test
    fun failureMessageFitsAtDoubleSizeAcrossAllThemeFonts() {
        onlyOnAPhone("Measures actual line wrapping with every theme font.")
        ready = false
        failed = true
        scale = 2f
        height = 456.dp
        show(width = 320.dp)
        for (look in HelloTheme.entries) {
            ui.runOnIdle { theme = look }
            val failure = ui.onNodeWithText("Enter the Wi-Fi details below.", substring = true)
            val text = mutableListOf<TextLayoutResult>()
            failure.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(text)) }
            assertFalse("Clipped in $look", text.single().hasVisualOverflow)
        }
    }

    private fun credentialLayout(value: String): TextLayoutResult {
        val node = ui.onNodeWithText(value, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        val text = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { assertTrue(it(text)) }
        return text.single()
    }

    private fun assertWholeCode(): DpRect {
        val image = ui.onNodeWithContentDescription("Wi-Fi QR code").assertIsDisplayed()
        val node = image.fetchSemanticsNode()
        val side = node.size.width
        assertEquals(side, node.size.height)
        assertTrue("QR side is $side pixels", side >= with(ui.density) { 216.dp.roundToPx() })
        assertEquals(side.toFloat(), node.boundsInRoot.width, 0.5f)
        assertEquals(side.toFloat(), node.boundsInRoot.height, 0.5f)
        return image.getBoundsInRoot()
    }

    private fun show(
        details: QrCodeNetworkDetails = network,
        width: Dp = 360.dp,
    ) {
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = scale)) {
                CyberpunkTheme(theme = theme) {
                    QrCodeScrollableContent(
                        qrPainter = if (ready) ColorPainter(Color.Black) else null,
                        network = details,
                        isSaving = false,
                        isSharing = false,
                        actions = QrCodeSheetActions({}, {}),
                        modifier = Modifier.width(width).height(height),
                        previewFailed = failed,
                    )
                }
            }
        }
    }
}
