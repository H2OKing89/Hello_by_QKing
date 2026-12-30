package com.kingpaging.qwelcome.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import com.kingpaging.qwelcome.viewmodel.CustomerIntakeViewModel
import com.kingpaging.qwelcome.viewmodel.UiEvent
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** Break the read below SettingsStore so a fallback in one of its flows cannot hide the failure. */
class SettingsSnapshotTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val resources = FakeResourceProvider()
    private val template =
        Template(
            name = "Repair",
            content = "Ready, {{ customer_name }}. {{ ssid }} / {{ tech_signature }}",
        )
    private val preferences =
        UserPreferences
            .newBuilder()
            .addTemplates(template.toProto())
            .setActiveTemplateId(template.id)
            .setTechProfile(TechProfile(dept = "Example Fiber").toProto())
            .build()

    private fun store(read: () -> UserPreferences): SettingsStore {
        val context =
            mockk<Context> {
                every { getString(R.string.welcome_template) } returns
                    "Hello {{ customer_name }}. {{ ssid }} / {{ password }} / {{ account_number }}"
            }
        val dataStore = mockk<DataStore<UserPreferences>> { every { data } returns flow { emit(read()) } }
        return SettingsStore(context, dataStore = dataStore)
    }

    private fun intake(store: SettingsStore) =
        CustomerIntakeViewModel(
            SavedStateHandle(),
            store,
            resources,
            FakeTimeProvider(10_000L),
            enableForegroundInactivityTimer = false,
        ).apply {
            onCustomerNameChanged("Jordan Example")
            onCustomerPhoneChanged("5025550123")
            onSsidChanged("Example-Home-5G")
            onPasswordChanged("demo-password")
            onAccountNumberChanged("EX-001")
        }

    @Test
    fun `Text and Share preserve the form on read failure and retry with the chosen message`() =
        runTest {
            var unavailable = true
            val store =
                store {
                    if (unavailable) throw IOException("unavailable")
                    preferences
                }
            val vm = intake(store)
            val form = vm.uiState.value
            val navigator = FakeNavigator()

            vm.uiEvent.test {
                vm.onSmsClicked(navigator).join()
                vm.onShareClicked(navigator).join()
                repeat(2) {
                    assertEquals(UiEvent.ActionFailed, awaitItem())
                    val error = resources.getString(R.string.error_message_action_failed)
                    assertEquals(UiEvent.ShowToast(error), awaitItem())
                }
                assertTrue(navigator.smsCalls.isEmpty() && navigator.shareCalls.isEmpty())
                assertEquals(form, vm.uiState.value)
                unavailable = false
                vm.onSmsClicked(navigator).join()
                vm.onShareClicked(navigator).join()
                val expected = "Ready, Jordan Example. Example-Home-5G / Example Fiber"
                assertEquals(expected, navigator.smsCalls.single().message)
                assertEquals(expected, navigator.shareCalls.single().message)
                expectNoEvents()
            }
        }

    @Test
    fun `template and signature come from the same read`() =
        runTest {
            var reads = 0
            val store = store { if (++reads == 1) preferences else UserPreferences.getDefaultInstance() }
            val navigator = FakeNavigator()
            intake(store).onShareClicked(navigator).join()

            assertEquals(1, reads)
            val message = navigator.shareCalls.single().message
            assertEquals("Ready, Jordan Example. Example-Home-5G / Example Fiber", message)
        }

    @Test
    fun `empty settings use the default but a missing selection cannot silently replace the message`() =
        runTest {
            val empty = UserPreferences.getDefaultInstance()
            assertEquals(DEFAULT_TEMPLATE_ID, store { empty }.getMessageSettings().template.id)
            val missing = store { preferences.toBuilder().clearTemplates().build() }
            val navigator = FakeNavigator()
            intake(missing).onShareClicked(navigator).join()
            assertTrue(navigator.shareCalls.isEmpty())
        }

    @Test
    fun `a profile read error is distinct from a stored empty profile`() =
        runTest {
            val unavailable = store { throw IOException("unavailable") }
            unavailable.techProfileFlow.test { assertTrue(awaitError() is IOException) }
            assertTrue(runCatching { unavailable.getTechProfile() }.exceptionOrNull() is IOException)
            assertEquals(TechProfile(), store { UserPreferences.getDefaultInstance() }.getTechProfile())
        }

    @Test
    fun `a read error cannot create a successful empty backup and keeps screen protection on`() =
        runTest {
            val store = store { throw IOException("unavailable") }
            val repository = ImportExportRepository(store, resources, StandardTestDispatcher(testScheduler))

            assertTrue(repository.exportFullBackup() is ExportResult.Error)
            assertTrue(store.privacySettingsFlow.first().screenCaptureProtectionEnabled)
        }

    @Test
    fun `a backup reads the templates selection and signature together`() =
        runTest {
            var reads = 0
            val store = store { if (++reads == 1) preferences else UserPreferences.getDefaultInstance() }
            val repository = ImportExportRepository(store, resources, StandardTestDispatcher(testScheduler))

            val result = repository.exportFullBackup() as ExportResult.Success
            val backup = Json.decodeFromString<FullBackup>(result.json)
            assertEquals(1, reads)
            assertEquals(template.id, backup.templates.single().id)
            assertEquals(template.id, backup.defaults.defaultTemplateId)
            assertEquals("Example Fiber", backup.techProfile.dept)
        }
}
