package com.vainve.androidmacnotify.ui.transfer

import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.MacOutboundFile
import com.vainve.androidmacnotify.network.MacOutboundFileDownload
import com.vainve.androidmacnotify.network.MacOutboundFileDownloadResult
import com.vainve.androidmacnotify.ui.PairingUiState
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MacOutboundFileCoordinatorTest {
    @Test
    fun automaticSyncDownloadsAcksAndClearsPendingFiles() = runBlocking {
        val client = FakeMacOutboundFileClient()
        client.listResults += Result.success(listOf(outboundFile("out-1", "note.txt")))
        val harness = Harness()
        val coordinator = coordinator(client = client, harness = harness, scope = this)

        coordinator.syncOnce(
            receiveAutomatically = true,
            showChecking = false,
            quietWhenUnavailable = true,
        )

        assertEquals(listOf("out-1"), client.downloadedFileIds)
        assertEquals(listOf("out-1"), client.ackedFileIds)
        assertEquals(listOf("note.txt"), harness.savedFileNames)
        assertTrue(harness.state.fileTransfer.pendingMacOutboundFiles.isEmpty())
        assertEquals(false, harness.state.fileTransfer.isReceivingMacOutboundFile)
        assertEquals("已自动保存 1 项", harness.state.fileTransfer.macOutboundStatus)
        assertEquals(
            listOf(MacReachabilityStatus.Reachable, MacReachabilityStatus.Reachable),
            harness.reachabilityUpdates.map { it.first },
        )
    }

    @Test
    fun manualRefreshListsPendingFilesWithoutDownloading() = runBlocking {
        val client = FakeMacOutboundFileClient()
        client.listResults += Result.success(listOf(outboundFile("out-2", "photo.png")))
        val harness = Harness()
        val coordinator = coordinator(client = client, harness = harness, scope = this)

        coordinator.syncOnce(
            receiveAutomatically = false,
            showChecking = true,
            quietWhenUnavailable = false,
        )

        assertTrue(client.downloadedFileIds.isEmpty())
        assertEquals(listOf("out-2"), harness.state.fileTransfer.pendingMacOutboundFiles.map { it.id })
        assertEquals(false, harness.state.fileTransfer.isCheckingMacOutboundFiles)
        assertEquals("待接收 1 项", harness.state.fileTransfer.macOutboundStatus)
    }

    @Test
    fun quietAutomaticSyncWithoutPairingDoesNotShowManualError() = runBlocking {
        val client = FakeMacOutboundFileClient()
        val harness = Harness(initialState = PairingUiState())
        val coordinator = coordinator(client = client, harness = harness, scope = this)

        coordinator.syncOnce(
            receiveAutomatically = true,
            showChecking = false,
            quietWhenUnavailable = true,
        )

        assertEquals(0, client.listCallCount)
        assertEquals(null, harness.state.fileTransfer.macOutboundStatus)
    }

    private fun coordinator(
        client: FakeMacOutboundFileClient,
        harness: Harness,
        scope: CoroutineScope,
    ): MacOutboundFileCoordinator {
        return MacOutboundFileCoordinator(
            client = client,
            saveDownloadedFile = { download ->
                harness.savedFileNames += download.fileName
                "/downloads/${download.fileName}"
            },
            scope = scope,
            readState = { harness.state },
            updateState = { reducer -> harness.state = reducer(harness.state) },
            onMacReachabilityChanged = harness::updateReachability,
        )
    }

    private class Harness(
        initialState: PairingUiState = PairingUiState(
            host = "192.168.1.2",
            port = "38471",
            deviceToken = "device-token",
            deviceId = "android-device",
        ),
    ) {
        var state = initialState
        val savedFileNames = mutableListOf<String>()
        val reachabilityUpdates = mutableListOf<Pair<MacReachabilityStatus, String?>>()

        fun updateReachability(status: MacReachabilityStatus, message: String?) {
            reachabilityUpdates += status to message
        }
    }

    private class FakeMacOutboundFileClient : MacOutboundFileClient {
        val listResults = ArrayDeque<Result<List<MacOutboundFile>>>()
        val downloadedFileIds = mutableListOf<String>()
        val ackedFileIds = mutableListOf<String>()
        var listCallCount = 0

        override fun listMacOutboundFiles(
            host: String,
            port: Int,
            deviceToken: String,
        ): Result<List<MacOutboundFile>> {
            listCallCount += 1
            return listResults.removeFirstOrNull() ?: Result.success(emptyList())
        }

        override fun downloadMacOutboundFile(
            host: String,
            port: Int,
            deviceToken: String,
            file: MacOutboundFile,
            save: (MacOutboundFileDownload) -> String,
        ): Result<MacOutboundFileDownloadResult> {
            downloadedFileIds += file.id
            val savedPath = save(
                MacOutboundFileDownload(
                    fileId = file.id,
                    fileName = file.fileName,
                    mimeType = file.mimeType,
                    size = file.size,
                    inputStream = ByteArrayInputStream(ByteArray(file.size.toInt().coerceAtMost(16))),
                )
            )
            return Result.success(
                MacOutboundFileDownloadResult(
                    fileId = file.id,
                    fileName = file.fileName,
                    savedPath = savedPath,
                    size = file.size,
                )
            )
        }

        override fun ackMacOutboundFile(
            host: String,
            port: Int,
            deviceToken: String,
            deviceId: String,
            fileId: String,
            savedPath: String,
        ): Result<Unit> {
            ackedFileIds += fileId
            return Result.success(Unit)
        }
    }

    private fun outboundFile(
        id: String,
        fileName: String,
    ): MacOutboundFile {
        return MacOutboundFile(
            id = id,
            fileName = fileName,
            size = 8,
            mimeType = "text/plain",
            createdAt = 123L,
        )
    }
}
