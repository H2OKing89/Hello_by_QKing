package com.kingpaging.qwelcome.viewmodel.export

import android.content.ContentResolver
import android.net.Uri
import app.cash.turbine.test
import com.kingpaging.qwelcome.data.ExportResult
import com.kingpaging.qwelcome.data.ImportExportRepository
import com.kingpaging.qwelcome.data.SharedFiles
import com.kingpaging.qwelcome.testutil.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val mockRepo = mockk<ImportExportRepository>(relaxed = true)
    private val mockFiles = mockk<SharedFiles>()
    private val mockContentResolver = mockk<ContentResolver>(relaxed = true)
    private lateinit var vm: ExportViewModel

    @Before
    fun setup() {
        vm = ExportViewModel(mockRepo, mockFiles, mockContentResolver)
    }

    @Test
    fun `save reads one snapshot on demand and opens the picker without a prepare step`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returns ExportResult.Success("{}", 0)
            assertEquals(ExportUiState.IDLE, vm.uiState.value)
            coVerify(exactly = 0) { mockRepo.exportFullBackup() }

            vm.onSaveToFileRequested()
            advanceUntilIdle()

            coVerify(exactly = 1) { mockRepo.exportFullBackup() }
            val event = vm.events.replayCache.single() as ExportEvent.RequestFileSave
            assertTrue(event.suggestedName.startsWith("Hello-by-QKing-backup_"))
            assertTrue(event.suggestedName.endsWith(".json"))
        }

    @Test
    fun `share reads its own snapshot after a cancelled save`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returnsMany
                listOf(ExportResult.Success("first", 1), ExportResult.Success("changed", 2))
            val uri = mockk<Uri>()
            coEvery { mockFiles.write(any(), "changed") } returns uri

            vm.onSaveToFileRequested()
            advanceUntilIdle()
            vm.onEventHandled(vm.events.replayCache.single())
            vm.onFileSaveCancelled()
            assertTrue(vm.events.replayCache.isEmpty())
            vm.onShareRequested()
            advanceUntilIdle()

            coVerify(exactly = 2) { mockRepo.exportFullBackup() }
            coVerify(exactly = 1) { mockFiles.write(any(), "changed") }
            val event = vm.events.replayCache.single() as ExportEvent.ShareReady
            assertEquals(uri, event.uri)
            assertTrue(event.fileName.startsWith("Hello-by-QKing-backup_"))
        }

    @Test
    fun `a fresh destination cannot write a previous pending backup`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returns ExportResult.Success("first", 1)
            vm.onSaveToFileRequested()
            advanceUntilIdle()
            assertEquals(ExportUiState.SAVING, vm.uiState.value)

            val restored = ExportViewModel(mockRepo, mockFiles, mockContentResolver)
            assertEquals(ExportUiState.IDLE, restored.uiState.value)
            assertTrue(restored.events.replayCache.isEmpty())
            restored.events.test {
                restored.savePendingFileExport(mockk())
                assertEquals(ExportEvent.FileSaveFailed, awaitItem())
            }
            coVerify(exactly = 1) { mockRepo.exportFullBackup() }
            verify(exactly = 0) { mockContentResolver.openOutputStream(any(), any()) }
        }

    @Test
    fun `overlapping taps during preparation and the picker keep the original snapshot`() =
        runTest {
            val snapshot = CompletableDeferred<ExportResult>()
            coEvery { mockRepo.exportFullBackup() } coAnswers { snapshot.await() }
            val uri = mockk<Uri>()
            val output = ByteArrayOutputStream()
            every { mockContentResolver.openOutputStream(uri, "wt") } returns output

            vm.events.test {
                vm.onSaveToFileRequested()
                vm.onSaveToFileRequested()
                vm.onShareRequested()
                advanceUntilIdle()
                assertEquals(ExportUiState.SAVING, vm.uiState.value)
                expectNoEvents()

                snapshot.complete(ExportResult.Success("first 🎉", 1))
                val picker = awaitItem()
                assertTrue(picker is ExportEvent.RequestFileSave)
                vm.onEventHandled(picker)
                assertTrue(vm.events.replayCache.isEmpty())
                vm.onSaveToFileRequested()
                vm.onShareRequested()
                advanceUntilIdle()
                expectNoEvents()

                vm.savePendingFileExport(uri)
                assertEquals(ExportEvent.FileSaved, awaitItem())
                assertEquals("first 🎉", output.toString(Charsets.UTF_8.name()))
                assertEquals(ExportUiState.IDLE, vm.uiState.value)
            }
            coVerify(exactly = 1) { mockRepo.exportFullBackup() }
            coVerify(exactly = 0) { mockFiles.write(any(), any()) }
        }

    @Test
    fun `a cancelled save can be retried with a fresh snapshot`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returnsMany
                listOf(ExportResult.Success("first", 1), ExportResult.Success("changed", 2))
            val uri = mockk<Uri>()
            val output = ByteArrayOutputStream()
            every { mockContentResolver.openOutputStream(uri, "wt") } returns output

            vm.events.test {
                vm.onSaveToFileRequested()
                vm.onEventHandled(awaitItem() as ExportEvent.RequestFileSave)
                vm.onFileSaveCancelled()
                assertEquals(ExportUiState.IDLE, vm.uiState.value)
                expectNoEvents()

                vm.onSaveToFileRequested()
                vm.onEventHandled(awaitItem() as ExportEvent.RequestFileSave)
                vm.savePendingFileExport(uri)
                assertEquals(ExportEvent.FileSaved, awaitItem())
                assertEquals("changed", output.toString(Charsets.UTF_8.name()))
            }
        }

    @Test
    fun `sharing waits for one handoff and a later share reads again`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returnsMany
                listOf(ExportResult.Success("first", 1), ExportResult.Success("changed", 2))
            val uri = mockk<Uri>()
            coEvery { mockFiles.write(any(), any()) } returns uri

            vm.events.test {
                vm.onShareRequested()
                val ready = awaitItem() as ExportEvent.ShareReady
                assertEquals(ExportUiState.SHARING, vm.uiState.value)
                vm.onShareRequested()
                vm.onSaveToFileRequested()
                advanceUntilIdle()
                expectNoEvents()

                vm.onEventHandled(ready)
                assertEquals(ExportUiState.IDLE, vm.uiState.value)
                assertTrue(vm.events.replayCache.isEmpty())
                vm.onShareRequested()
                val next = awaitItem() as ExportEvent.ShareReady
                coVerify(exactly = 1) { mockFiles.write(ready.fileName, "first") }
                coVerify(exactly = 1) { mockFiles.write(next.fileName, "changed") }
                vm.onEventHandled(next)
            }
            coVerify(exactly = 2) { mockRepo.exportFullBackup() }
        }

    @Test
    fun `a failed read cannot open the picker or share a previous backup`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returnsMany
                listOf(
                    ExportResult.Success("first", 1),
                    ExportResult.Error("Try again"),
                    ExportResult.Error("Try again"),
                )

            vm.events.test {
                vm.onSaveToFileRequested()
                vm.onEventHandled(awaitItem() as ExportEvent.RequestFileSave)
                vm.onFileSaveCancelled()

                vm.onShareRequested()
                assertEquals(ExportEvent.ExportError("Try again"), awaitItem())
                assertEquals(ExportUiState.IDLE, vm.uiState.value)
                vm.onSaveToFileRequested()
                assertEquals(ExportEvent.ExportError("Try again"), awaitItem())
                assertEquals(ExportUiState.IDLE, vm.uiState.value)
            }
            coVerify(exactly = 0) { mockFiles.write(any(), any()) }
        }

    @Test
    fun `a full phone is reported without sharing and a later action can proceed`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returns ExportResult.Success("{}", 1)
            coEvery { mockFiles.write(any(), any()) } throws IOException("disk full")

            vm.events.test {
                vm.onShareRequested()
                assertEquals(ExportEvent.ExportError(), awaitItem())
                assertEquals(ExportUiState.IDLE, vm.uiState.value)
                vm.onSaveToFileRequested()
                assertTrue(awaitItem() is ExportEvent.RequestFileSave)
            }
        }

    @Test
    fun `storage app that refuses the file is reported as not saved and can be tried again`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returns ExportResult.Success("{}", 1)
            val uri = mockk<Uri>()
            val refusals =
                listOf(
                    UnsupportedOperationException("Unknown mode"),
                    IllegalArgumentException(),
                    SecurityException(),
                    FileNotFoundException(),
                )

            vm.events.test {
                refusals.forEach { refusal ->
                    every { mockContentResolver.openOutputStream(uri, any()) } throws refusal
                    vm.onSaveToFileRequested()
                    vm.onEventHandled(awaitItem() as ExportEvent.RequestFileSave)
                    vm.savePendingFileExport(uri)
                    assertEquals(ExportEvent.FileSaveFailed, awaitItem())
                    assertEquals(ExportUiState.IDLE, vm.uiState.value)
                }
            }
        }

    @Test
    fun `save stays busy through close and a failed close never reports success`() =
        runTest {
            coEvery { mockRepo.exportFullBackup() } returns ExportResult.Success("{}", 0)
            val uri = mockk<Uri>()
            val closing = CountDownLatch(1)
            val finish = CountDownLatch(1)
            val output =
                object : ByteArrayOutputStream() {
                    override fun close() {
                        closing.countDown()
                        check(finish.await(5, TimeUnit.SECONDS))
                        throw IOException("close failed")
                    }
                }
            every { mockContentResolver.openOutputStream(uri, "wt") } returns output

            vm.events.test {
                vm.onSaveToFileRequested()
                vm.onEventHandled(awaitItem() as ExportEvent.RequestFileSave)
                vm.savePendingFileExport(uri)
                try {
                    assertTrue(closing.await(5, TimeUnit.SECONDS))
                    assertEquals(ExportUiState.SAVING, vm.uiState.value)
                    vm.onShareRequested()
                    vm.onSaveToFileRequested()
                    expectNoEvents()
                } finally {
                    finish.countDown()
                }
                assertEquals(ExportEvent.FileSaveFailed, awaitItem())
                assertEquals(ExportUiState.IDLE, vm.uiState.value)
                coVerify(exactly = 1) { mockRepo.exportFullBackup() }
            }
        }
}
