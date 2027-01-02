package com.vainve.androidmacnotify.ui.transfer

import com.vainve.androidmacnotify.data.AppConfig
import com.vainve.androidmacnotify.data.AppConfigStore
import com.vainve.androidmacnotify.data.LastSavedMacOutboundFile
import com.vainve.androidmacnotify.data.MacOutboundFileUi
import com.vainve.androidmacnotify.data.MacReachabilityStatus
import com.vainve.androidmacnotify.network.MacOutboundFile
import com.vainve.androidmacnotify.network.MacOutboundFileDownload
import com.vainve.androidmacnotify.network.MacOutboundFileDownloadResult
import com.vainve.androidmacnotify.ui.PairingUiState
import java.io.ByteArrayInputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals("已保存 note.txt", harness.state.fileTransfer.macOutboundStatus)
        assertEquals(
            listOf(MacReachabilityStatus.Reachable, MacReachabilityStatus.Reachable),
            harness.reachabilityUpdates.map { it.first },
        )

        // Subsequent refresh with empty outbox preserves the saved confirmation banner
        coordinator.syncOnce(
            receiveAutomatically = false,
            showChecking = true,
            quietWhenUnavailable = false,
        )
        assertEquals("已保存 note.txt", harness.state.fileTransfer.macOutboundStatus)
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

    @Test
    fun savedConfirmationAutoClearsAfterConfiguredDelay() = runBlocking {
        val client = FakeMacOutboundFileClient()
        client.listResults += Result.success(listOf(outboundFile("out-auto-clear", "photo.jpg")))
        val harness = Harness()
        val coordinator = coordinator(
            client = client,
            harness = harness,
            scope = this,
            savedStatusAutoClearDelayMillis = 40L,
        )

        coordinator.syncOnce(
            receiveAutomatically = true,
            showChecking = false,
            quietWhenUnavailable = true,
        )

        assertEquals("已保存 photo.jpg", harness.state.fileTransfer.macOutboundStatus)
        delay(120L)
        assertNull(harness.state.fileTransfer.macOutboundStatus)
    }

    @Test
    fun multipleMixedFilesRecordDirectoryOpenSummaryWithCount() = runBlocking {
        val client = FakeMacOutboundFileClient()
        client.listResults += Result.success(
            listOf(
                outboundFile("out-a", "photo.jpg"),
                outboundFile("out-b", "report.pdf"),
                outboundFile("out-c", "notes.txt"),
            )
        )
        val harness = Harness()
        val coordinator = coordinator(
            client = client,
            harness = harness,
            scope = this,
            savedStatusAutoClearDelayMillis = null,
        )

        coordinator.syncOnce(
            receiveAutomatically = true,
            showChecking = false,
            quietWhenUnavailable = true,
        )

        assertEquals("已自动保存 3 项", harness.state.fileTransfer.macOutboundStatus)
        val savedSummary = harness.state.fileTransfer.lastSavedMacOutboundFile
        assertEquals(3, savedSummary?.savedCount)
        assertNull(savedSummary?.contentUri)
        assertNull(savedSummary?.mimeType)
    }

    private fun coordinator(
        client: FakeMacOutboundFileClient,
        harness: Harness,
        scope: CoroutineScope,
        savedStatusAutoClearDelayMillis: Long? = null,
    ): MacOutboundFileCoordinator {
        return MacOutboundFileCoordinator(
            client = client,
            saveDownloadedFile = { download ->
                harness.savedFileNames += download.fileName
                "/downloads/${download.fileName}"
            },
            configStore = harness.configStore,
            cacheDir = harness.tempDir,
            scope = scope,
            savedStatusAutoClearDelayMillis = savedStatusAutoClearDelayMillis,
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
        val tempDir = java.io.File.createTempFile("amn_test_cache", "").parentFile!!
        var state = initialState
        val savedFileNames = mutableListOf<String>()
        val reachabilityUpdates = mutableListOf<Pair<MacReachabilityStatus, String?>>()

        val configStore = object : AppConfigStore(android.content.ContextWrapper(null)) {
            private val configFlowMutable = kotlinx.coroutines.flow.MutableStateFlow(
                AppConfig(
                    deviceId = state.deviceId,
                    deviceDisplayName = state.deviceDisplayName,
                    host = state.host,
                    port = state.port.toIntOrNull() ?: 38471,
                    pairingToken = state.pairingToken,
                    deviceToken = state.deviceToken,
                    macDeviceId = state.macDeviceId,
                    macDisplayName = state.macDisplayName,
                    relayEnabled = state.relayEnabled,
                    notificationServiceLastActiveAt = state.notificationServiceLastActiveAt,
                    macReachabilityStatus = state.macReachabilityStatus,
                    macReachabilityCheckedAt = state.macReachabilityCheckedAt,
                    macReachabilityMessage = state.macReachabilityMessage,
                    pendingMacOutboundFiles = state.fileTransfer.pendingMacOutboundFiles,
                    isCheckingMacOutboundFiles = state.fileTransfer.isCheckingMacOutboundFiles,
                    isReceivingMacOutboundFile = state.fileTransfer.isReceivingMacOutboundFile,
                    macOutboundStatus = state.fileTransfer.macOutboundStatus,
                )
            )

            override val configFlow: kotlinx.coroutines.flow.Flow<AppConfig>
                get() = configFlowMutable

            override suspend fun updateMacReachability(
                status: MacReachabilityStatus,
                message: String?,
                checkedAt: Long
            ) {
                reachabilityUpdates += status to message
                state = state.copy(
                    macReachabilityStatus = status,
                    macReachabilityMessage = message,
                    macReachabilityCheckedAt = checkedAt
                )
                configFlowMutable.value = configFlowMutable.value.copy(
                    macReachabilityStatus = status,
                    macReachabilityMessage = message,
                    macReachabilityCheckedAt = checkedAt
                )
            }

            override suspend fun updateMacOutboundFileTransferState(
                pendingFiles: List<MacOutboundFileUi>?,
                isChecking: Boolean?,
                isReceiving: Boolean?,
                status: String?,
                clearStatus: Boolean,
                lastSavedFile: LastSavedMacOutboundFile?,
            ) {
                state = state.copy(
                    fileTransfer = state.fileTransfer.copy(
                        pendingMacOutboundFiles = pendingFiles ?: state.fileTransfer.pendingMacOutboundFiles,
                        isCheckingMacOutboundFiles = isChecking ?: state.fileTransfer.isCheckingMacOutboundFiles,
                        isReceivingMacOutboundFile = isReceiving ?: state.fileTransfer.isReceivingMacOutboundFile,
                        macOutboundStatus = if (clearStatus) null else (status ?: state.fileTransfer.macOutboundStatus),
                        lastSavedMacOutboundFile = if (clearStatus) null else (lastSavedFile ?: state.fileTransfer.lastSavedMacOutboundFile),
                    )
                )
                configFlowMutable.value = configFlowMutable.value.copy(
                    pendingMacOutboundFiles = pendingFiles ?: configFlowMutable.value.pendingMacOutboundFiles,
                    isCheckingMacOutboundFiles = isChecking ?: configFlowMutable.value.isCheckingMacOutboundFiles,
                    isReceivingMacOutboundFile = isReceiving ?: configFlowMutable.value.isReceivingMacOutboundFile,
                    macOutboundStatus = if (clearStatus) null else (status ?: configFlowMutable.value.macOutboundStatus),
                    lastSavedMacOutboundFile = if (clearStatus) null else (lastSavedFile ?: configFlowMutable.value.lastSavedMacOutboundFile),
                )
            }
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
            cacheDir: java.io.File,
            progressCallback: (bytesDownloaded: Long, totalBytes: Long) -> Unit,
            save: (MacOutboundFileDownload) -> String,
        ): Result<MacOutboundFileDownloadResult> {
            downloadedFileIds += file.id
            progressCallback(file.size, file.size)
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
