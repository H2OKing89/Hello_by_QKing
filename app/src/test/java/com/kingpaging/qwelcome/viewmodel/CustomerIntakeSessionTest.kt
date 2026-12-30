package com.kingpaging.qwelcome.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.kingpaging.qwelcome.data.MessageSettings
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.Template
import com.kingpaging.qwelcome.data.TemplateProblems
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import com.kingpaging.qwelcome.ui.CustomerIntakeUiState
import com.kingpaging.qwelcome.ui.IntakeField
import com.kingpaging.qwelcome.util.TimeProvider
import com.kingpaging.qwelcome.util.WifiQrGenerator
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine

private const val TEN_MINUTES = 600_000L

/** Exercise the real ViewModel boundary where the privacy clock, Undo and asynchronous drafts meet. */
@OptIn(ExperimentalCoroutinesApi::class)
class CustomerIntakeSessionTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val handle = SavedStateHandle()
    private val saved = SavedIntakeForm(handle)
    private val navigator = FakeNavigator()
    private val template = Template(name = "Visit", content = "{{ customer_name }} / {{ ssid }} / {{ password }}")
    private val settings = MessageSettings(template, TechProfile())
    private val store = mockk<SettingsStore> { coEvery { getMessageSettings() } returns settings }

    @Test
    fun leavingIntakeCancelsBothDraftsButKeepsTheOriginalPrivacyDeadline() =
        runTest {
            val vm = intake()
            val read = CompletableDeferred<MessageSettings>()
            coEvery { store.getMessageSettings() } coAnswers { read.await() }
            val original = vm.uiState.value
            val text = vm.onSmsClicked(navigator)
            val share = vm.onShareClicked(navigator)
            runCurrent()
            advanceTimeBy(TEN_MINUTES - 1)
            vm.cancelPendingMessageActions()
            read.complete(settings)
            runCurrent()

            assertTrue(text.isCancelled && share.isCancelled)
            assertNoLaunch()
            assertEquals(original, vm.uiState.value)
            assertEquals(original, saved.read())
            assertEquals(0L, saved.lastActivityAt)
            advanceTimeBy(1)
            runCurrent()
            assertExpired(vm)
        }

    @Test
    fun anOpenQrKeepsItsLongerDeadlineAndExpiryCancelsPendingDrafts() =
        runTest {
            val vm = intake()
            vm.onShowQrClicked()
            val read = CompletableDeferred<MessageSettings>()
            coEvery { store.getMessageSettings() } coAnswers { read.await() }
            val text = vm.onSmsClicked(navigator)
            val share = vm.onShareClicked(navigator)
            advanceTimeBy(3 * TEN_MINUTES - 1)
            assertTrue(vm.uiState.value.showQrSheet && text.isActive && share.isActive)

            advanceTimeBy(1)
            runCurrent()
            assertExpired(vm)
            assertTrue(text.isCancelled && share.isCancelled)
            read.complete(settings)
            runCurrent()
            assertNoLaunch()
        }

    @Test
    fun finalSignRequiresTheOriginalQrVisitAndDoesNotExtendItsDeadline() =
        runTest {
            val vm = intake()
            val visit = vm.formNumber.value
            assertFalse(vm.isQrVisitActive(visit))
            vm.onShowQrClicked()
            advanceTimeBy(3 * TEN_MINUTES - 1)
            assertTrue(vm.isQrVisitActive(visit))
            assertEquals(0L, saved.lastActivityAt)
            // No runCurrent. A suspended app can get a print request before the timer runs.
            advanceTimeBy(1)
            assertFalse(vm.isQrVisitActive(visit))
            assertExpired(vm)
            fill(vm)
            vm.onShowQrClicked()
            assertFalse(vm.isQrVisitActive(visit))
            assertTrue(vm.isQrVisitActive(vm.formNumber.value))
            vm.setShowQrSheet(false)
            assertFalse(vm.isQrVisitActive(vm.formNumber.value))
        }

    @Test
    fun undoOfAnOpenQrRestoresTheHiddenFormWithoutTheQrOrItsLongerDeadline() =
        runTest {
            val vm = intake()
            vm.onShowQrClicked()
            val token = checkNotNull(vm.clearFormWithUndo())
            assertEquals(CustomerIntakeUiState(), saved.read())
            assertNull(saved.lastActivityAt)
            vm.onPasswordVisibilityToggled()
            advanceTimeBy(500)
            assertTrue(vm.undoClearForm(token))
            assertFalse(vm.undoClearForm(token))
            assertFalse(vm.uiState.value.isPasswordVisible)
            assertFalse(vm.uiState.value.showQrSheet)
            assertEquals(500L, saved.lastActivityAt)
            assertEquals(vm.uiState.value, saved.read())

            advanceTimeBy(TEN_MINUTES - 1)
            assertTrue(vm.uiState.value.hasCustomerData)
            advanceTimeBy(1)
            runCurrent()
            assertExpired(vm, resets = 2)
        }

    @Test
    fun lateResultsFromUncooperativeReadsCannotLaunchReportErrorsOrClearANewForm() =
        runTest {
            val vm = intake()
            val reads = mutableListOf<Continuation<MessageSettings>>()
            // This fake finishes even after cancellation, like a blocking read that was already running.
            coEvery { store.getMessageSettings() } coAnswers { suspendCoroutine { reads += it } }
            vm.uiEvent.test {
                val text = vm.onSmsClicked(navigator)
                val share = vm.onShareClicked(navigator)
                runCurrent()
                assertEquals(2, reads.size)
                vm.clearFormWithUndo()
                fill(vm)
                vm.onSsidChanged("Example-Guest")
                val next = vm.uiState.value
                reads.first().resume(settings)
                reads.last().resumeWithException(IOException("unavailable"))
                runCurrent()

                assertTrue(text.isCancelled && share.isCancelled)
                assertNoLaunch()
                assertEquals(next, vm.uiState.value)
                expectNoEvents()

                coEvery { store.getMessageSettings() } returns settings
                vm.onShareClicked(navigator).join()
                val message = navigator.shareCalls.single().message
                assertTrue(message.contains("Example-Guest"))
            }
        }

    @Test
    fun clearingTheViewModelCancelsEveryDraftWithItsParentScope() =
        runTest {
            val vm = intake()
            val read = CompletableDeferred<MessageSettings>()
            coEvery { store.getMessageSettings() } coAnswers { read.await() }
            val text = vm.onSmsClicked(navigator)
            val share = vm.onShareClicked(navigator)
            runCurrent()
            vm.viewModelScope.cancel()
            read.complete(settings)
            runCurrent()
            assertTrue(text.isCancelled && share.isCancelled)
            assertNoLaunch()
        }

    @Test
    fun aChangedThenBrokenTemplateStopsBeforeFieldErrorsAndAllowsImmediateRetry() =
        runTest {
            val vm = intake()
            vm.onCustomerPhoneChanged("")
            val before = vm.uiState.value
            val broken = template.copy(content = "{{ customer_name }} / {{ ssid }} / {{ pasword }}")
            coEvery { store.getMessageSettings() } returns MessageSettings(broken, TechProfile())
            vm.uiEvent.test {
                vm.onSmsClicked(navigator) { it == template }.join()
                assertEquals(UiEvent.TemplateChanged, awaitItem())
                vm.onSmsClicked(navigator).join()
                assertEquals(UiEvent.TemplateBlocked(broken, TemplateProblems.of(broken.content)), awaitItem())
                assertEquals(before, vm.uiState.value)
                assertNoLaunch()
                coEvery { store.getMessageSettings() } returns settings
                vm.onSmsClicked(navigator).join()
                assertEquals(UiEvent.ValidationFailed, awaitItem())
                vm.onShareClicked(navigator).join()
                assertNull(vm.uiState.value.customerPhoneError)
                assertEquals(1, navigator.shareCalls.size)
                expectNoEvents()
            }
        }

    @Test
    fun repeatWindowIsPerActionAndRunsFromTheSuccessfulLaunchEvenAfterFormatting() =
        runTest {
            val vm = intake()
            vm.onSmsClicked(navigator).join()
            advanceTimeBy(500)
            vm.onShareClicked(navigator).join()
            vm.onFieldLeft(IntakeField.CUSTOMER_PHONE)
            vm.onPasswordVisibilityToggled()
            advanceTimeBy(1_499)
            vm.onSmsClicked(navigator).join()
            assertEquals(1, navigator.smsCalls.size)
            advanceTimeBy(1)
            vm.onSmsClicked(navigator).join()
            vm.onShareClicked(navigator).join()
            assertEquals(2, navigator.smsCalls.size)
            assertEquals(1, navigator.shareCalls.size)
            advanceTimeBy(500)
            vm.onShareClicked(navigator).join()
            assertEquals(2, navigator.shareCalls.size)
        }

    @Test
    fun aDelayedOpenNetworkDraftNeverUsesThePasswordFromTheEditedForm() =
        runTest {
            val vm = intake()
            val read = CompletableDeferred<MessageSettings>()
            coEvery { store.getMessageSettings() } coAnswers { read.await() }
            vm.onSecurityTypeChanged(WifiQrGenerator.SecurityType.OPEN)
            val share = vm.onShareClicked(navigator)
            runCurrent()
            vm.onSecurityTypeChanged(WifiQrGenerator.DEFAULT_SECURITY_TYPE)
            vm.onPasswordChanged("short")
            vm.onShowQrClicked()
            val edited = vm.uiState.value
            read.complete(settings)
            share.join()

            assertEquals("Jordan Example / Example-Home-5G / none needed", navigator.shareCalls.single().message)
            assertTrue(edited.passwordNeededForQr)
            assertEquals(edited, vm.uiState.value)
        }

    private fun TestScope.intake(): CustomerIntakeViewModel {
        val clock =
            object : TimeProvider {
                override fun elapsedRealtime() = testScheduler.currentTime
            }
        return CustomerIntakeViewModel(handle, store, FakeResourceProvider(), clock).also(::fill)
    }

    private fun fill(vm: CustomerIntakeViewModel) {
        vm.onCustomerNameChanged("Jordan Example")
        vm.onCustomerPhoneChanged("5025550123")
        vm.onSsidChanged("Example-Home-5G")
        vm.onPasswordChanged("example-only")
    }

    private fun assertNoLaunch() {
        assertTrue(navigator.smsCalls.isEmpty() && navigator.shareCalls.isEmpty())
    }

    private fun assertExpired(
        vm: CustomerIntakeViewModel,
        resets: Int = 1,
    ) {
        val empty = CustomerIntakeUiState(clearedForPrivacy = true)
        assertEquals(empty, vm.uiState.value)
        assertEquals(empty, saved.read())
        assertNull(saved.lastActivityAt)
        assertEquals(resets, vm.formNumber.value)
    }
}
