package com.kingpaging.qwelcome.viewmodel.settings

import android.database.sqlite.SQLiteFullException
import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import com.kingpaging.qwelcome.R
import com.kingpaging.qwelcome.data.AppUpdater
import com.kingpaging.qwelcome.data.Appearance
import com.kingpaging.qwelcome.data.AppearanceMode
import com.kingpaging.qwelcome.data.DownloadEnqueueResult
import com.kingpaging.qwelcome.data.DownloadStatus
import com.kingpaging.qwelcome.data.PendingUpdateDownload
import com.kingpaging.qwelcome.data.PrivacySettings
import com.kingpaging.qwelcome.data.ProfileEdits
import com.kingpaging.qwelcome.data.SettingsStore
import com.kingpaging.qwelcome.data.TechProfile
import com.kingpaging.qwelcome.data.UpdateCheckResult
import com.kingpaging.qwelcome.data.UpdateProblem
import com.kingpaging.qwelcome.data.VerificationResult
import com.kingpaging.qwelcome.testutil.FakeAppUpdater
import com.kingpaging.qwelcome.testutil.FakeResourceProvider
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mockStore = mockk<SettingsStore>(relaxed = true)
    private val fakeResourceProvider = FakeResourceProvider()
    private lateinit var fakeAppUpdater: FakeAppUpdater
    private lateinit var vm: SettingsViewModel

    private val testProfile = TechProfile(name = "Jordan Example", title = "Technician", dept = "Example Fiber")
    private val edits = ProfileEdits(title = "Lead technician")

    @Before
    fun setup() {
        every { mockStore.techProfileFlow } returns flowOf(testProfile)
        every { mockStore.privacySettingsFlow } returns flowOf(PrivacySettings())
        every { mockStore.appearanceFlow } returns flowOf(Appearance())

        fakeAppUpdater = FakeAppUpdater()
        vm = viewModel(fakeAppUpdater)
    }

    @Test
    fun `profile needs a fresh read after Settings stops observing it`() =
        runTest {
            val observer = vm.profileState.launchIn(backgroundScope)
            runCurrent()
            assertEquals(ProfileReadState.Ready(testProfile), vm.profileState.value)

            observer.cancel()
            runCurrent()
            advanceUntilIdle()
            assertEquals(ProfileReadState.Loading, vm.profileState.value)
            vm.save(edits)
            runCurrent()
            coVerify(exactly = 0) { mockStore.updateTechProfile(any()) }
        }

    @Test
    fun `a failed read and a pending retry block saves until a real empty profile arrives`() =
        runTest {
            val retry = CompletableDeferred<TechProfile>()
            var available = false
            every { mockStore.techProfileFlow } returns
                flow {
                    if (!available) throw IOException("unavailable")
                    emit(retry.await())
                }
            vm = viewModel(fakeAppUpdater)
            vm.profileState.launchIn(backgroundScope)
            runCurrent()
            assertEquals(ProfileReadState.Failed, vm.profileState.value)
            vm.save(edits)

            available = true
            vm.retryLoadingProfile()
            runCurrent()
            assertEquals(ProfileReadState.Loading, vm.profileState.value)
            vm.save(edits)
            runCurrent()
            coVerify(exactly = 0) { mockStore.updateTechProfile(any()) }

            retry.complete(TechProfile())
            runCurrent()
            assertEquals(ProfileReadState.Ready(TechProfile()), vm.profileState.value)
            vm.save(edits)
            runCurrent()
            coVerify(exactly = 1) { mockStore.updateTechProfile(edits) }
        }

    @Test
    fun `save sends only the edited fields`() =
        runTest {
            observeLoadedProfile()
            vm.save(edits)
            advanceUntilIdle()

            coVerify { mockStore.updateTechProfile(edits) }
        }

    @Test
    fun `save emits one profile saved event without replay`() =
        runTest {
            observeLoadedProfile()
            vm.settingsEvents.test {
                vm.save(edits)
                assertEquals(SettingsEvent.ProfileSaved, awaitItem())
                expectNoEvents()
            }

            vm.settingsEvents.test {
                expectNoEvents()
            }
        }

    @Test
    fun `setScreenCaptureProtectionEnabled saves updated privacy settings`() =
        runTest {
            var storedSettings = PrivacySettings(screenCaptureProtectionEnabled = false)
            coEvery { mockStore.updatePrivacySettings(any()) } coAnswers {
                @Suppress("UNCHECKED_CAST")
                val transform = invocation.args[0] as (PrivacySettings) -> PrivacySettings
                storedSettings = transform(storedSettings)
            }

            vm.setScreenCaptureProtectionEnabled(true)
            advanceUntilIdle()

            assertEquals(true, storedSettings.screenCaptureProtectionEnabled)
        }

    @Test
    fun `theme and mode are saved without touching each other`() =
        runTest {
            var stored = Appearance()
            coEvery { mockStore.updateAppearance(any()) } coAnswers {
                @Suppress("UNCHECKED_CAST")
                val transform = invocation.args[0] as (Appearance) -> Appearance
                stored = transform(stored)
            }

            vm.setTheme("teal")
            vm.setMode(AppearanceMode.LIGHT)
            advanceUntilIdle()

            assertEquals(Appearance(themeId = "teal", mode = AppearanceMode.LIGHT), stored)
        }

    @Test
    fun `save error emits settings error event`() =
        runTest {
            observeLoadedProfile()
            coEvery { mockStore.updateTechProfile(any()) } throws RuntimeException("DB error")

            vm.settingsEvents.test {
                vm.save(edits)
                val event = awaitItem()
                assertTrue(event is SettingsEvent.ShowToastError)
                assertEquals(
                    fakeResourceProvider.getString(R.string.toast_failed_save_profile),
                    (event as SettingsEvent.ShowToastError).message,
                )
            }
        }

    @Test
    fun `checkForUpdate with available update sets Available state with metadata`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://example.com/app.apk",
                    releaseNotes = "New features",
                    assetName = "app-v3.apk",
                    assetSizeBytes = 100L,
                    sha256Hex = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                )

            vm.checkForUpdate()
            advanceUntilIdle()

            val state = vm.updateState.value
            assertTrue(state is UpdateState.Available)
            state as UpdateState.Available
            assertEquals("3.0.0", state.version)
            assertEquals("app-v3.apk", state.assetName)
            assertEquals(100L, state.assetSizeBytes)
        }

    @Test
    fun `checkForUpdate when up to date sets UpToDate state`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult = UpdateCheckResult.UpToDate

            vm.checkForUpdate()
            advanceUntilIdle()

            assertTrue(vm.updateState.value is UpdateState.UpToDate)
        }

    @Test
    fun `checkForUpdate sets Checking then resolves and calls updater once`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult = UpdateCheckResult.UpToDate

            vm.checkForUpdate()
            advanceUntilIdle()

            assertTrue(vm.updateState.value is UpdateState.UpToDate)
            assertEquals(1, fakeAppUpdater.checkCallCount)
        }

    @Test
    fun `download flow emits queued downloading verifying and ready states`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://example.com/app.apk",
                    releaseNotes = "Notes",
                    assetName = "app-v3.apk",
                    assetSizeBytes = 200L,
                    sha256Hex = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb",
                )
            fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Started(42L, "/tmp/app.apk")
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.InProgress(20L, 100L))
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
            fakeAppUpdater.verificationResult = VerificationResult.Success("/tmp/app.apk")

            vm.checkForUpdate()
            advanceUntilIdle()

            vm.startUpdateDownload()
            advanceUntilIdle()

            assertTrue(vm.updateState.value is UpdateState.ReadyToInstall)
            assertEquals("/tmp/app.apk", fakeAppUpdater.lastVerifiedApkPath)
        }

    @Test
    fun `retryInstallAfterPermission emits launch intent when install is allowed`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://example.com/app.apk",
                    releaseNotes = "Notes",
                    assetName = "app-v3.apk",
                    assetSizeBytes = 200L,
                    sha256Hex = "cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc",
                )
            fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Started(42L, "/tmp/app.apk")
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
            fakeAppUpdater.verificationResult = VerificationResult.Success("/tmp/app.apk")

            vm.checkForUpdate()
            advanceUntilIdle()
            vm.startUpdateDownload()
            advanceUntilIdle()

            vm.settingsEvents.test {
                vm.retryInstallAfterPermission()
                val event = awaitItem()
                assertTrue(event is SettingsEvent.LaunchIntent)
                assertTrue(vm.updateState.value is UpdateState.Installing)
            }
        }

    @Test
    fun `retryInstallAfterPermission retains APK when install intent unavailable`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://example.com/app.apk",
                    releaseNotes = "Notes",
                    assetName = "app-v3.apk",
                    assetSizeBytes = 200L,
                    sha256Hex = "abababababababababababababababababababababababababababababababab",
                )
            fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Started(42L, "/tmp/app.apk")
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
            fakeAppUpdater.verificationResult = VerificationResult.Success("/tmp/app.apk")
            fakeAppUpdater.installIntent = null

            vm.checkForUpdate()
            advanceUntilIdle()
            vm.startUpdateDownload()
            advanceUntilIdle()

            vm.settingsEvents.test {
                vm.retryInstallAfterPermission()
                advanceUntilIdle()

                val state = vm.updateState.value as UpdateState.ReadyToInstall
                assertEquals("/tmp/app.apk", state.download.apkPath)
                val event = awaitItem() as SettingsEvent.ShowToastError
                assertEquals(
                    fakeResourceProvider.getString(R.string.error_update_install_unavailable),
                    event.message,
                )
            }
        }

    @Test
    fun `retryInstallAfterPermission moves to PermissionRequired when install permission disabled`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult =
                UpdateCheckResult.UpdateAvailable(
                    latestVersion = "3.0.0",
                    downloadUrl = "https://example.com/app.apk",
                    releaseNotes = "Notes",
                    assetName = "app-v3.apk",
                    assetSizeBytes = 200L,
                    sha256Hex = "dddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddddd",
                )
            fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Started(42L, "/tmp/app.apk")
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
            fakeAppUpdater.verificationResult = VerificationResult.Success("/tmp/app.apk")
            fakeAppUpdater.canRequestPackageInstallsValue = false

            vm.checkForUpdate()
            advanceUntilIdle()
            vm.startUpdateDownload()
            advanceUntilIdle()

            vm.retryInstallAfterPermission()
            advanceUntilIdle()

            assertTrue(vm.updateState.value is UpdateState.PermissionRequired)
            val intent = vm.openUnknownSourcesSettingsIntent()
            assertNotNull(intent)
        }

    @Test
    fun `installer cancellation preserves verified APK and allows retry`() =
        runTest {
            prepareDownloadedUpdate()

            vm.settingsEvents.test {
                vm.retryInstallAfterPermission()
                assertTrue(awaitItem() is SettingsEvent.LaunchIntent)
                vm.onInstallerReturned()

                val ready = vm.updateState.value as UpdateState.ReadyToInstall
                assertEquals("/tmp/app.apk", ready.download.apkPath)
                vm.retryInstallAfterPermission()
                assertTrue(awaitItem() is SettingsEvent.LaunchIntent)
            }
            assertEquals(2, fakeAppUpdater.createInstallIntentCallCount)
            assertEquals(1, fakeAppUpdater.enqueueCallCount)
        }

    @Test
    fun `failed installer launch restores ready state and reports error`() =
        runTest {
            prepareDownloadedUpdate()
            vm.settingsEvents.test {
                vm.retryInstallAfterPermission()
                assertTrue(awaitItem() is SettingsEvent.LaunchIntent)

                vm.onInstallerLaunchFailed()
                assertTrue(awaitItem() is SettingsEvent.ShowToastError)
                assertEquals("/tmp/app.apk", (vm.updateState.value as UpdateState.ReadyToInstall).download.apkPath)
            }
        }

    @Test
    fun `update that fails the check is never offered for installation`() =
        runTest {
            prepareDownloadedUpdate(VerificationResult.Failed("check failed"))

            assertEquals(
                UpdateState.Error(fakeResourceProvider.getString(R.string.error_update_unsafe_file)),
                vm.updateState.value,
            )
            vm.retryInstallAfterPermission()
            advanceUntilIdle()
            assertEquals(0, fakeAppUpdater.createInstallIntentCallCount)
            assertEquals(42L, fakeAppUpdater.lastForgottenDownloadId)
        }

    @Test
    fun `file that changed after the check is not installed and can be downloaded again`() =
        runTest {
            prepareDownloadedUpdate()
            fakeAppUpdater.verificationResult = VerificationResult.Failed("changed")

            vm.settingsEvents.test {
                vm.retryInstallAfterPermission()

                assertTrue(awaitItem() is SettingsEvent.ShowToastError)
                expectNoEvents()
            }
            assertEquals("3.0.0", (vm.updateState.value as UpdateState.Available).version)
            assertEquals(42L, fakeAppUpdater.lastForgottenDownloadId)
        }

    @Test
    fun `file that cannot be read before installing is not installed`() =
        runTest {
            var readable = true
            vm =
                viewModel(
                    object : AppUpdater by fakeAppUpdater {
                        override suspend fun verifyDownloadedApk(
                            apkPath: String,
                            update: UpdateCheckResult.UpdateAvailable,
                        ): VerificationResult =
                            if (readable) VerificationResult.Success(apkPath) else throw IOException("unreadable")
                    },
                )
            prepareDownloadedUpdate()
            readable = false

            vm.settingsEvents.test {
                vm.retryInstallAfterPermission()

                assertTrue(awaitItem() is SettingsEvent.ShowToastError)
                expectNoEvents()
            }
            assertTrue(vm.updateState.value is UpdateState.Available)
        }

    @Test
    fun `restoration reconnects to completed download and verifies again`() =
        runTest {
            val update = availableUpdate()
            fakeAppUpdater.pendingDownload = PendingUpdateDownload(42L, "/tmp/app.apk", update)
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.InProgress(10L, 100L))
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
            fakeAppUpdater.verificationResult = VerificationResult.Success("/tmp/app.apk")

            vm.restorePendingUpdate()
            advanceUntilIdle()

            assertEquals(0, fakeAppUpdater.enqueueCallCount)
            assertEquals(update, fakeAppUpdater.lastVerifiedUpdate)
            assertEquals("/tmp/app.apk", (vm.updateState.value as UpdateState.ReadyToInstall).download.apkPath)
            vm.restorePendingUpdate()
            assertEquals(1, fakeAppUpdater.restoredDownloadCount)
        }

    @Test
    fun `a stale check cannot interrupt an active download`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult = availableUpdate()
            fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Started(42L, "/tmp/app.apk")
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.InProgress(10L, 100L))
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
            fakeAppUpdater.verificationResult = VerificationResult.Success("/tmp/app.apk")
            vm.checkForUpdate()
            advanceUntilIdle()
            vm.startUpdateDownload()
            runCurrent()

            vm.checkForUpdate()

            assertTrue(vm.updateState.value is UpdateState.Downloading)
            assertEquals(1, fakeAppUpdater.checkCallCount)
            advanceUntilIdle()
            assertTrue(vm.updateState.value is UpdateState.ReadyToInstall)
        }

    @Test
    fun `failed restored download is discarded`() =
        runTest {
            fakeAppUpdater.pendingDownload = PendingUpdateDownload(42L, "/tmp/app.apk", availableUpdate())
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Failed(UpdateProblem.DOWNLOAD_FAILED))

            vm.restorePendingUpdate()
            advanceUntilIdle()

            assertEquals("3.0.0", (vm.updateState.value as UpdateState.Available).version)
            assertEquals(42L, fakeAppUpdater.lastForgottenDownloadId)
        }

    @Test
    fun `any error while restoring a download is shown and does not close the app`() =
        runTest {
            listOf(SQLiteFullException("disk full"), UnsupportedOperationException("unknown")).forEach { error ->
                vm =
                    viewModel(
                        object : AppUpdater by fakeAppUpdater {
                            override suspend fun restorePendingDownload(currentVersionName: String) = throw error
                        },
                    )

                vm.restorePendingUpdate()
                advanceUntilIdle()

                assertTrue("$error", vm.updateState.value is UpdateState.Error)
            }
        }

    @Test
    fun `leaving while a download is being restored is not an error`() =
        runTest {
            vm =
                viewModel(
                    object : AppUpdater by fakeAppUpdater {
                        override suspend fun restorePendingDownload(currentVersionName: String) = awaitCancellation()
                    },
                )

            vm.restorePendingUpdate()
            vm.viewModelScope.cancel()
            advanceUntilIdle()

            assertEquals(UpdateState.Checking, vm.updateState.value)
        }

    private fun viewModel(appUpdater: AppUpdater) = SettingsViewModel(mockStore, fakeResourceProvider, appUpdater)

    private fun TestScope.observeLoadedProfile() {
        vm.profileState.launchIn(backgroundScope)
        runCurrent()
        assertEquals(ProfileReadState.Ready(testProfile), vm.profileState.value)
    }

    private fun TestScope.prepareDownloadedUpdate(
        checkResult: VerificationResult = VerificationResult.Success("/tmp/app.apk"),
    ) {
        fakeAppUpdater.checkForUpdateResult = availableUpdate()
        fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Started(42L, "/tmp/app.apk")
        fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
        fakeAppUpdater.verificationResult = checkResult
        vm.checkForUpdate()
        advanceUntilIdle()
        vm.startUpdateDownload()
        advanceUntilIdle()
    }

    private fun availableUpdate() =
        UpdateCheckResult.UpdateAvailable(
            latestVersion = "3.0.0",
            downloadUrl = "https://github.com/H2OKing89/QWelcome/releases/download/v3.0.0/QWelcome.apk",
            releaseNotes = "notes",
            assetName = "QWelcome.apk",
            assetSizeBytes = 1000L,
            sha256Hex = "a".repeat(64),
        )

    @Test
    fun `a failed check says why in plain words and the next one goes out at once`() =
        runTest {
            val problems =
                mapOf(
                    UpdateProblem.NO_CONNECTION to R.string.error_update_no_connection,
                    UpdateProblem.GITHUB_BUSY to R.string.error_update_github_busy,
                    UpdateProblem.CHECK_FAILED to R.string.error_update_check_failed,
                )
            problems.forEach { (problem, text) ->
                fakeAppUpdater.checkForUpdateResult = UpdateCheckResult.Error(problem)
                vm.checkForUpdate()
                advanceUntilIdle()
                assertEquals(UpdateState.Error(fakeResourceProvider.getString(text)), vm.updateState.value)
            }
            assertEquals(problems.size, fakeAppUpdater.checkCallCount)
        }

    @Test
    fun `a failed download goes back to the offer and one tap starts it again`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult = availableUpdate()
            fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Started(42L, "/tmp/app.apk")
            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Failed(UpdateProblem.NO_SPACE))
            vm.checkForUpdate()
            advanceUntilIdle()
            assertNull((vm.updateState.value as UpdateState.Available).downloadProblem)

            vm.startUpdateDownload()
            advanceUntilIdle()
            val offer = vm.updateState.value as UpdateState.Available
            assertEquals(fakeResourceProvider.getString(R.string.error_update_no_space), offer.downloadProblem)
            assertEquals(42L, fakeAppUpdater.lastForgottenDownloadId)

            fakeAppUpdater.downloadStatusQueue.add(DownloadStatus.Succeeded("/tmp/app.apk"))
            fakeAppUpdater.verificationResult = VerificationResult.Success("/tmp/app.apk")
            vm.startUpdateDownload()
            advanceUntilIdle()
            assertTrue(vm.updateState.value is UpdateState.ReadyToInstall)
            assertEquals(2, fakeAppUpdater.enqueueCallCount)
        }

    @Test
    fun `a download that cannot start goes back to the offer`() =
        runTest {
            fakeAppUpdater.checkForUpdateResult = availableUpdate()
            fakeAppUpdater.enqueueResult = DownloadEnqueueResult.Failed(UpdateProblem.DOWNLOAD_FAILED)
            vm.checkForUpdate()
            advanceUntilIdle()
            vm.startUpdateDownload()
            advanceUntilIdle()

            assertEquals(
                fakeResourceProvider.getString(R.string.error_update_download_failed),
                (vm.updateState.value as UpdateState.Available).downloadProblem,
            )
        }
}
