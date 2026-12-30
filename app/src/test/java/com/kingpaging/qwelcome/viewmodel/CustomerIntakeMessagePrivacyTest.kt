package com.kingpaging.qwelcome.viewmodel

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.UserPreferences
import com.kingpaging.qwelcome.testutil.FakeNavigator
import com.kingpaging.qwelcome.testutil.FakeTimeProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import com.kingpaging.qwelcome.util.AndroidResourceProvider
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowLog
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class CustomerIntakeMessagePrivacyTest {
    @get:Rule
    val dispatcher = MainDispatcherRule()

    @Test
    fun draftReadFailuresLeaveTheFormAloneAndKeepPrivateDetailsOutOfFeedbackAndLogs() =
        runTest {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val details = listOf("Jordan Example", "5025550123", "Example-Home-5G", "example-only")
            val store =
                object : DataStore<UserPreferences> {
                    override val data = flow<UserPreferences> { throw IOException(details.joinToString()) }

                    override suspend fun updateData(transform: suspend (UserPreferences) -> UserPreferences) =
                        error("Preparing a draft must never write settings")
                }
            val handle = SavedStateHandle()
            val vm =
                CustomerIntakeViewModel(
                    handle,
                    SettingsStore(context, store),
                    AndroidResourceProvider(context),
                    FakeTimeProvider(),
                    enableForegroundInactivityTimer = false,
                )
            val navigator = FakeNavigator()
            vm.onCustomerNameChanged(details[0])
            vm.onCustomerPhoneChanged(details[1])
            vm.onSsidChanged(details[2])
            vm.onPasswordChanged(details[3])
            val before = vm.uiState.value
            val saved = handle.keys().associateWith { handle.get<Any?>(it) }
            val message = context.getString(R.string.error_message_action_failed)
            val logStart = ShadowLog.getLogs().size

            vm.uiEvent.test {
                vm.onSmsClicked(navigator).join()
                assertEquals(UiEvent.ActionFailed, awaitItem())
                assertEquals(UiEvent.ShowToast(message), awaitItem())
                vm.onShareClicked(navigator).join()
                assertEquals(UiEvent.ActionFailed, awaitItem())
                assertEquals(UiEvent.ShowToast(message), awaitItem())
                expectNoEvents()
            }

            assertTrue(navigator.smsCalls.isEmpty() && navigator.shareCalls.isEmpty())
            assertEquals(before, vm.uiState.value)
            assertEquals(saved, handle.keys().associateWith { handle.get<Any?>(it) })
            val logs = ShadowLog.getLogs().drop(logStart)
            assertEquals(2, logs.count { it.msg.contains("Message settings unavailable") })
            for (entry in logs) {
                assertFalse(details.any(entry.msg::contains))
                if (entry.msg.contains("Message settings unavailable")) assertNull(entry.throwable)
            }
        }
}
