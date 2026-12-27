package com.lumo.store.viewmodel

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lumo.store.data.ApkVariant
import com.lumo.store.data.AppInfo
import com.lumo.store.data.StorePreferences
import com.lumo.store.data.selectBestVariant
import com.lumo.store.platform.ApkBundleHelper
import com.lumo.store.platform.LumoHaptics
import com.lumo.store.platform.SessionInstall
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class DownloadStatus {
    Idle,
    Queued,
    Downloading,
    Paused,
    Completed,
    Failed,
    Cancelled,
    Installing
}

data class PendingInstallPrompt(
    val eventId: String,
    val taskId: String,
    val app: AppInfo,
    val fileName: String,
    val sourceRoute: String = ""
)

data class DownloadState(
    val app: AppInfo? = null,
    val variant: ApkVariant? = null,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Int = 0,
    val status: DownloadStatus = DownloadStatus.Idle,
    val isDownloading: Boolean = false,
    val isCompleted: Boolean = false,
    val isInstalled: Boolean = false,
    val errorMessage: String? = null,
    val queuedCount: Int = 0,
    val supportsRange: Boolean = false,
    val activeTaskId: String = ""
)

data class DownloadTaskItem(
    val taskId: String,
    val app: AppInfo,
    val variant: ApkVariant? = null,
    val fileName: String,
    val downloadUrl: String,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Int = 0,
    val status: DownloadStatus = DownloadStatus.Queued,
    val isInstalled: Boolean = false,
    val errorMessage: String? = null,
    val supportsRange: Boolean = false,
    val sourceRoute: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

class DownloadViewModel : ViewModel() {

    private val _downloadState = MutableStateFlow(DownloadState())
    val downloadState: StateFlow<DownloadState> = _downloadState

    private val _downloadTasks = MutableStateFlow<List<DownloadTaskItem>>(emptyList())
    val downloadTasks: StateFlow<List<DownloadTaskItem>> = _downloadTasks

    private val _activeDialogTaskId = MutableStateFlow<String?>(null)
    val activeDialogTaskId: StateFlow<String?> = _activeDialogTaskId

    private val _pendingInstallPrompt = MutableStateFlow<PendingInstallPrompt?>(null)
    val pendingInstallPrompt: StateFlow<PendingInstallPrompt?> = _pendingInstallPrompt

    private val _permissionRequiredTask = MutableStateFlow<DownloadTaskItem?>(null)
    val permissionRequiredTask: StateFlow<DownloadTaskItem?> = _permissionRequiredTask

    private val _installedAppEvents = MutableSharedFlow<AppInfo>(extraBufferCapacity = 8)
    val installedAppEvents: SharedFlow<AppInfo> = _installedAppEvents

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val handledCompletionIds = ConcurrentHashMap.newKeySet<String>()
    private val installInFlightTaskIds = ConcurrentHashMap.newKeySet<String>()
    private var lastRequest: Pair<AppInfo, ApkVariant?>? = null
    private var barDismissed = false

    fun isOnWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
    }

    private fun resolveDownloadsDir(context: Context): File =
        context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.applicationContext.filesDir

    fun getLocalApkFile(context: Context, app: AppInfo, variant: ApkVariant? = null): File? {
        val chosen = variant ?: selectBestVariant(
            app.variants,
            Build.SUPPORTED_ABIS?.toList().orEmpty(),
            StorePreferences.getPreferredArch(context, app.id)
        )
        val fileName = chosen?.filename?.ifBlank { null } ?: getFileName(app)
        val f = File(resolveDownloadsDir(context), fileName)
        return f.takeIf { it.exists() && it.length() > 0 }
    }

    fun taskForApp(appId: String): DownloadTaskItem? =
        _downloadTasks.value.firstOrNull { it.app.id == appId && it.status != DownloadStatus.Cancelled }

    fun openDownloadDialog(taskId: String) {
        if (_downloadTasks.value.any { it.taskId == taskId }) {
            _activeDialogTaskId.value = taskId
        }
    }

    fun dismissDownloadDialog() {
        _activeDialogTaskId.value = null
    }

    fun consumePendingInstallPrompt(eventId: String) {
        val current = _pendingInstallPrompt.value ?: return
        if (current.eventId == eventId) {
            _pendingInstallPrompt.value = null
        }
    }

    fun clearPermissionPrompt() {
        _permissionRequiredTask.value = null
    }

    fun startDownload(
        context: Context,
        app: AppInfo,
        variant: ApkVariant? = null,
        openDialog: Boolean = true,
        sourceRoute: String = ""
    ) {
        val chosenVariant = variant ?: selectBestVariant(
            app.variants,
            Build.SUPPORTED_ABIS?.toList() ?: emptyList(),
            StorePreferences.getPreferredArch(context, app.id)
        )
        val url = (chosenVariant?.downloadUrl ?: app.downloadUrl).ifBlank {
            Toast.makeText(context, "No downloadable APK URL found for ${app.name}", Toast.LENGTH_SHORT).show()
            return
        }
        val fileName = chosenVariant?.filename?.ifBlank { null } ?: getFileName(app)

        if (StorePreferences.isWifiOnly(context) && !isOnWifi(context)) {
            LumoHaptics.error(context)
            Toast.makeText(context, "Wi-Fi Only Downloads is enabled in Settings", Toast.LENGTH_LONG).show()
            return
        }

        val taskId = "${app.id.ifBlank { app.name }}_${chosenVariant?.arch ?: "default"}"
        lastRequest = app to chosenVariant
        barDismissed = false

        val existing = _downloadTasks.value.firstOrNull { it.taskId == taskId }
        if (existing?.status == DownloadStatus.Downloading) {
            if (openDialog) _activeDialogTaskId.value = taskId
            return
        }
        if (existing?.status == DownloadStatus.Paused) {
            if (openDialog) _activeDialogTaskId.value = taskId
            resumeDownload(context, taskId)
            return
        }

        // Allow fresh completion notification for a newly triggered download
        handledCompletionIds.remove(taskId)
        installInFlightTaskIds.remove(taskId)

        if (existing == null || existing.status == DownloadStatus.Completed || existing.status == DownloadStatus.Failed || existing.status == DownloadStatus.Cancelled) {
            val part = File(resolveDownloadsDir(context), "$fileName.part")
            if (existing?.status != DownloadStatus.Failed && part.exists()) part.delete()
        }

        val newTask = DownloadTaskItem(
            taskId = taskId,
            app = app,
            variant = chosenVariant,
            fileName = fileName,
            downloadUrl = url,
            totalBytes = chosenVariant?.size ?: 0L,
            status = DownloadStatus.Queued,
            isInstalled = false,
            sourceRoute = sourceRoute
        )

        upsertTask(newTask, moveToTop = true)
        if (openDialog) _activeDialogTaskId.value = taskId
        LumoHaptics.downloadStart(context)
        pumpQueue(context.applicationContext)
    }

    fun enqueueAll(context: Context, apps: List<AppInfo>) {
        val eligible = apps.filter { it.downloadUrl.isNotBlank() || it.variants.isNotEmpty() }
        if (eligible.isEmpty()) return
        eligible.forEach { app -> startDownload(context, app, null, openDialog = false) }
    }

    fun pauseDownload(context: Context, taskId: String? = null) {
        val id = taskId ?: _activeDialogTaskId.value ?: _downloadState.value.activeTaskId.takeIf { it.isNotBlank() } ?: return
        activeJobs.remove(id)?.cancel()
        updateTask(id) {
            if (it.status == DownloadStatus.Downloading || it.status == DownloadStatus.Queued) {
                it.copy(status = DownloadStatus.Paused, speedBytesPerSec = 0L, etaSeconds = 0)
            } else it
        }
        LumoHaptics.buttonTap(context)
        pumpQueue(context.applicationContext)
    }

    fun resumeDownload(context: Context, taskId: String? = null) {
        val id = taskId ?: _activeDialogTaskId.value ?: _downloadState.value.activeTaskId.takeIf { it.isNotBlank() } ?: return
        if (StorePreferences.isWifiOnly(context) && !isOnWifi(context)) {
            LumoHaptics.error(context)
            Toast.makeText(context, "Waiting for Wi-Fi connection", Toast.LENGTH_SHORT).show()
            return
        }
        barDismissed = false
        handledCompletionIds.remove(id)
        updateTask(id) {
            if (it.status == DownloadStatus.Paused || it.status == DownloadStatus.Failed || it.status == DownloadStatus.Cancelled) {
                it.copy(status = DownloadStatus.Queued, errorMessage = null)
            } else it
        }
        LumoHaptics.downloadStart(context)
        pumpQueue(context.applicationContext)
    }

    fun pauseAll(context: Context) {
        val ids = _downloadTasks.value
            .filter { it.status == DownloadStatus.Downloading || it.status == DownloadStatus.Queued }
            .map { it.taskId }
        ids.forEach { id ->
            activeJobs.remove(id)?.cancel()
            updateTask(id) { it.copy(status = DownloadStatus.Paused, speedBytesPerSec = 0L, etaSeconds = 0) }
        }
        if (ids.isNotEmpty()) LumoHaptics.buttonTap(context)
    }

    fun resumeAll(context: Context) {
        val ids = _downloadTasks.value
            .filter { it.status == DownloadStatus.Paused }
            .map { it.taskId }
        ids.forEach { id ->
            handledCompletionIds.remove(id)
            updateTask(id) { it.copy(status = DownloadStatus.Queued, errorMessage = null) }
        }
        if (ids.isNotEmpty()) {
            barDismissed = false
            LumoHaptics.downloadStart(context)
            pumpQueue(context.applicationContext)
        }
    }

    fun retryTask(context: Context, taskId: String) {
        barDismissed = false
        handledCompletionIds.remove(taskId)
        installInFlightTaskIds.remove(taskId)
        updateTask(taskId) {
            it.copy(status = DownloadStatus.Queued, errorMessage = null, speedBytesPerSec = 0L, etaSeconds = 0)
        }
        LumoHaptics.downloadStart(context)
        pumpQueue(context.applicationContext)
    }

    fun retryAllFailed(context: Context) {
        val failed = _downloadTasks.value.filter { it.status == DownloadStatus.Failed }
        failed.forEach { task ->
            handledCompletionIds.remove(task.taskId)
            updateTask(task.taskId) { it.copy(status = DownloadStatus.Queued, errorMessage = null) }
        }
        if (failed.isNotEmpty()) {
            barDismissed = false
            LumoHaptics.downloadStart(context)
            pumpQueue(context.applicationContext)
        }
    }

    fun cancelTask(context: Context, taskId: String) {
        activeJobs.remove(taskId)?.cancel()
        installInFlightTaskIds.remove(taskId)
        val removed = _downloadTasks.value.firstOrNull { it.taskId == taskId }
        if (removed != null) {
            val part = File(resolveDownloadsDir(context), "${removed.fileName}.part")
            if (part.exists()) part.delete()
        }
        if (_activeDialogTaskId.value == taskId) {
            _activeDialogTaskId.value = null
        }
        if (_pendingInstallPrompt.value?.taskId == taskId) {
            _pendingInstallPrompt.value = null
        }
        _downloadTasks.value = _downloadTasks.value.map {
            if (it.taskId == taskId) {
                it.copy(status = DownloadStatus.Cancelled, speedBytesPerSec = 0L, etaSeconds = 0, errorMessage = "Cancelled by user")
            } else it
        }
        syncPrimaryBarState()
        pumpQueue(context.applicationContext)
    }

    fun clearCompleted() {
        _downloadTasks.value = _downloadTasks.value.filterNot {
            it.status == DownloadStatus.Completed || it.status == DownloadStatus.Cancelled
        }
        syncPrimaryBarState()
    }

    fun cancelDownload() {
        val activeId = _activeDialogTaskId.value ?: _downloadState.value.activeTaskId
        if (activeId.isNotBlank()) {
            activeJobs.remove(activeId)?.cancel()
            installInFlightTaskIds.remove(activeId)
            _downloadTasks.value = _downloadTasks.value.map {
                if (it.taskId == activeId) {
                    it.copy(status = DownloadStatus.Cancelled, speedBytesPerSec = 0L, etaSeconds = 0, errorMessage = "Cancelled by user")
                } else it
            }
        }
        if (_activeDialogTaskId.value == activeId) {
            _activeDialogTaskId.value = null
        }
        barDismissed = true
        _downloadState.value = DownloadState()
    }

    fun retryLast(context: Context) {
        val activeId = _downloadState.value.activeTaskId
        if (activeId.isNotBlank() && _downloadTasks.value.any { it.taskId == activeId }) {
            retryTask(context, activeId)
            return
        }
        val req = lastRequest ?: return
        startDownload(context, req.first, req.second)
    }

    fun dismiss() {
        barDismissed = true
        _downloadState.value = DownloadState()
    }

    private fun pumpQueue(appContext: Context) {
        val maxConcurrent = StorePreferences.getMaxConcurrentDownloads(appContext)
        val currentActive = _downloadTasks.value.count { it.status == DownloadStatus.Downloading }
        val slots = (maxConcurrent - currentActive).coerceAtLeast(0)
        if (slots == 0) {
            syncPrimaryBarState()
            return
        }

        val candidates = _downloadTasks.value
            .filter { it.status == DownloadStatus.Queued }
            .take(slots)

        candidates.forEach { task ->
            launchTask(appContext, task)
        }
        syncPrimaryBarState()
    }

    private fun launchTask(appContext: Context, initialTask: DownloadTaskItem) {
        if (activeJobs[initialTask.taskId]?.isActive == true) return

        updateTask(initialTask.taskId) { it.copy(status = DownloadStatus.Downloading, errorMessage = null) }

        val dir = resolveDownloadsDir(appContext)
        val partFile = File(dir, "${initialTask.fileName}.part")
        val finalFile = File(dir, initialTask.fileName)

        val job = viewModelScope.launch(Dispatchers.IO) {
            val allowAutoRetry = StorePreferences.isAutoRetryEnabled(appContext)
            var attempt = 0
            while (true) {
                attempt++
                try {
                    val existingBytes = if (partFile.exists()) partFile.length() else 0L
                    val connResult = openRedirectingConnection(initialTask.downloadUrl, existingBytes)
                    val connection = connResult.connection
                    val isResumed = connResult.isPartial
                    val supportsRange = connResult.supportsRange

                    if (!isResumed && partFile.exists() && existingBytes > 0L) {
                        partFile.delete()
                    }

                    val startOffset = if (isResumed) existingBytes else 0L
                    val contentLen = connection.contentLengthLong
                    val totalBytes = when {
                        isResumed && contentLen > 0 -> startOffset + contentLen
                        contentLen > 0 -> contentLen
                        else -> (initialTask.variant?.size ?: 0L)
                    }

                    updateTask(initialTask.taskId) {
                        it.copy(
                            supportsRange = supportsRange,
                            totalBytes = totalBytes,
                            bytesDownloaded = startOffset,
                            progress = if (totalBytes > 0) (startOffset.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
                        )
                    }

                    var lastUpdate = System.currentTimeMillis()
                    var lastBytes = startOffset
                    var totalRead = startOffset

                    connection.inputStream.use { input ->
                        FileOutputStream(partFile, isResumed).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var bytesRead: Int
                            while (input.read(buffer).also { bytesRead = it } != -1) {
                                output.write(buffer, 0, bytesRead)
                                totalRead += bytesRead

                                val now = System.currentTimeMillis()
                                val elapsed = now - lastUpdate
                                if (elapsed >= 200) {
                                    val speed = ((totalRead - lastBytes) * 1000 / elapsed).coerceAtLeast(0L)
                                    lastUpdate = now
                                    lastBytes = totalRead

                                    val progress = if (totalBytes > 0)
                                        (totalRead.toFloat() / totalBytes).coerceIn(0f, 1f)
                                    else 0f
                                    val eta = if (speed > 0 && totalBytes > 0)
                                        ((totalBytes - totalRead) / speed).toInt()
                                    else 0

                                    updateTask(initialTask.taskId) {
                                        it.copy(
                                            progress = progress,
                                            bytesDownloaded = totalRead,
                                            totalBytes = totalBytes,
                                            speedBytesPerSec = speed,
                                            etaSeconds = eta
                                        )
                                    }
                                }
                            }
                        }
                    }
                    connection.disconnect()

                    if (!partFile.exists() || partFile.length() <= 0L) {
                        throw Exception("Downloaded file is empty")
                    }
                    if (totalBytes > 0L && partFile.length() != totalBytes) {
                        throw Exception("Download incomplete (${partFile.length()} of $totalBytes bytes)")
                    }

                    if (finalFile.exists()) finalFile.delete()
                    if (!partFile.renameTo(finalFile)) {
                        partFile.copyTo(finalFile, overwrite = true)
                        partFile.delete()
                    }
                    val finalSize = finalFile.length()

                    // Validate APK / Split APK bundle before reporting completion
                    val validApks = ApkBundleHelper.resolveInstallableApks(appContext, finalFile)
                    if (validApks.isEmpty()) {
                        finalFile.delete()
                        throw Exception("Downloaded file is not a valid Android APK package")
                    }

                    val latestTask = _downloadTasks.value.firstOrNull { it.taskId == initialTask.taskId } ?: initialTask
                    updateTask(initialTask.taskId) {
                        it.copy(
                            progress = 1f,
                            bytesDownloaded = finalSize,
                            totalBytes = if (totalBytes > 0) totalBytes else finalSize,
                            status = DownloadStatus.Completed,
                            isInstalled = false,
                            speedBytesPerSec = 0L,
                            etaSeconds = 0,
                            errorMessage = null
                        )
                    }
                    withContext(Dispatchers.Main) {
                        LumoHaptics.downloadComplete(appContext)
                        if (handledCompletionIds.add(initialTask.taskId)) {
                            _pendingInstallPrompt.value = PendingInstallPrompt(
                                eventId = UUID.randomUUID().toString(),
                                taskId = initialTask.taskId,
                                app = latestTask.app,
                                fileName = latestTask.fileName,
                                sourceRoute = latestTask.sourceRoute
                            )
                        }
                    }
                    // Allow brief completion feedback inside dialog, then auto-dismiss cleanly
                    delay(500)
                    withContext(Dispatchers.Main) {
                        if (_activeDialogTaskId.value == initialTask.taskId) {
                            _activeDialogTaskId.value = null
                        }
                        if (_downloadState.value.activeTaskId == initialTask.taskId &&
                            _downloadState.value.status == DownloadStatus.Completed
                        ) {
                            barDismissed = true
                            syncPrimaryBarState()
                        }
                    }
                    break
                } catch (c: CancellationException) {
                    throw c
                } catch (e: Exception) {
                    if (attempt == 1 && allowAutoRetry && (e.message?.contains("HTTP 404") != true)) {
                        delay(1100)
                        continue
                    }
                    android.util.Log.e("LumoStore", "Download failed: ${e.message}")
                    updateTask(initialTask.taskId) {
                        it.copy(
                            status = DownloadStatus.Failed,
                            speedBytesPerSec = 0L,
                            etaSeconds = 0,
                            errorMessage = explainError(e)
                        )
                    }
                    withContext(Dispatchers.Main) {
                        LumoHaptics.error(appContext)
                    }
                    break
                }
            }

            activeJobs.remove(initialTask.taskId)
            withContext(Dispatchers.Main) {
                pumpQueue(appContext)
            }
        }

        activeJobs[initialTask.taskId] = job
    }

    private fun explainError(e: Exception): String {
        val msg = e.message.orEmpty()
        return when {
            msg.contains("UnknownHost", ignoreCase = true) -> "No internet connection or host unreachable"
            msg.contains("timeout", ignoreCase = true) -> "Server connection timed out"
            msg.contains("HTTP 404") -> "Release file not found (HTTP 404)"
            msg.contains("HTTP 403") -> "Server denied download access (HTTP 403)"
            msg.contains("HTTP 429") -> "Rate-limited by server — try again shortly"
            msg.isNotBlank() -> msg
            else -> "Network download failed"
        }
    }

    fun installTaskApk(context: Context, taskId: String) {
        val task = _downloadTasks.value.firstOrNull { it.taskId == taskId } ?: return
        installFileForApp(context, task.app, task.fileName, task.taskId)
    }

    fun installApk(context: Context, appName: String) {
        val state = _downloadState.value
        val matchingTask = _downloadTasks.value.firstOrNull {
            it.app.name.equals(appName, ignoreCase = true) && it.status == DownloadStatus.Completed
        }
        val currentApp = matchingTask?.app ?: state.app ?: return
        val fileName = matchingTask?.fileName ?: state.variant?.filename?.ifBlank { null } ?: getFileName(currentApp)
        val taskId = matchingTask?.taskId ?: state.activeTaskId
        installFileForApp(context, currentApp, fileName, taskId)
    }

    private fun installFileForApp(context: Context, currentApp: AppInfo, fileName: String, taskId: String) {
        val file = File(resolveDownloadsDir(context), fileName)
        if (!file.exists() || file.length() <= 0L) {
            android.util.Log.e("LumoStore", "APK file not found: $fileName")
            LumoHaptics.error(context)
            if (taskId.isNotBlank()) {
                updateTask(taskId) { it.copy(status = DownloadStatus.Failed, errorMessage = "Downloaded APK file missing") }
            }
            dismiss()
            return
        }

        // Check Android 8+ unknown-sources installation permission before launching installer
        if (!canInstallPackages(context)) {
            val task = _downloadTasks.value.firstOrNull { it.taskId == taskId }
                ?: DownloadTaskItem(
                    taskId = taskId.ifBlank { "${currentApp.id}_perm" },
                    app = currentApp,
                    fileName = fileName,
                    downloadUrl = currentApp.downloadUrl,
                    progress = 1f,
                    status = DownloadStatus.Completed
                )
            _permissionRequiredTask.value = task
            return
        }

        val lockKey = taskId.ifBlank { fileName }
        if (!installInFlightTaskIds.add(lockKey)) return

        if (taskId.isNotBlank()) {
            updateTask(taskId) { it.copy(status = DownloadStatus.Installing, errorMessage = null) }
        }

        viewModelScope.launch {
            try {
                val parts = withContext(Dispatchers.IO) {
                    ApkBundleHelper.resolveInstallableApks(context, file)
                }

                if (parts.isEmpty()) {
                    LumoHaptics.error(context)
                    if (taskId.isNotBlank()) {
                        updateTask(taskId) { it.copy(status = DownloadStatus.Failed, errorMessage = "Invalid or unreadable APK file") }
                    }
                    return@launch
                }

                var handledBySession = false
                val (status, message) = SessionInstall.commit(
                    ctx = context.applicationContext,
                    files = parts,
                    packageName = currentApp.packageName.ifBlank { null }
                )
                if (status == PackageInstaller.STATUS_SUCCESS) {
                    handledBySession = true
                    markInstalledAndCleanup(context, currentApp, file, taskId)
                    LumoHaptics.downloadComplete(context)
                    Toast.makeText(context, "${currentApp.name} installed", Toast.LENGTH_SHORT).show()
                } else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) {
                    handledBySession = true
                    if (taskId.isNotBlank()) {
                        updateTask(taskId) { it.copy(status = DownloadStatus.Completed, isInstalled = false) }
                    }
                    dismiss()
                } else {
                    android.util.Log.w("LumoStore", "Session install fallback ($status): $message")
                }

                if (!handledBySession) {
                    try {
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                        if (taskId.isNotBlank()) {
                            updateTask(taskId) { it.copy(status = DownloadStatus.Completed, isInstalled = false) }
                        }
                    } catch (_: Exception) {
                        LumoHaptics.error(context)
                        if (taskId.isNotBlank()) {
                            updateTask(taskId) { it.copy(status = DownloadStatus.Failed, errorMessage = "Cannot open Android package installer") }
                        }
                    }
                }
            } finally {
                installInFlightTaskIds.remove(lockKey)
            }
        }
    }

    private fun markInstalledAndCleanup(
        context: Context,
        installedApp: AppInfo,
        downloadedFile: File?,
        taskId: String
    ) {
        val dir = resolveDownloadsDir(context)
        val targets = _downloadTasks.value.filter {
            (taskId.isNotBlank() && it.taskId == taskId) ||
                (installedApp.id.isNotBlank() && it.app.id == installedApp.id && it.status == DownloadStatus.Completed) ||
                (installedApp.packageName.isNotBlank() && it.app.packageName.equals(installedApp.packageName, ignoreCase = true) && it.status == DownloadStatus.Completed)
        }
        val filesToDelete = buildSet {
            if (downloadedFile != null) add(downloadedFile)
            targets.forEach { task ->
                add(File(dir, task.fileName))
                add(File(dir, "${task.fileName}.part"))
            }
            add(File(dir, getFileName(installedApp)))
        }
        viewModelScope.launch(Dispatchers.IO) {
            filesToDelete.forEach { f -> runCatching { if (f.exists()) f.delete() } }
        }
        val targetIds = targets.map { it.taskId }.toSet() + setOfNotNull(taskId.takeIf { it.isNotBlank() })
        _downloadTasks.value = _downloadTasks.value.filterNot { it.taskId in targetIds }
        if (_activeDialogTaskId.value in targetIds) _activeDialogTaskId.value = null
        if (_pendingInstallPrompt.value?.taskId in targetIds) _pendingInstallPrompt.value = null
        syncPrimaryBarState()
        _installedAppEvents.tryEmit(installedApp)
    }

    /**
     * Called when Android reports a package install/update via BroadcastReceiver or onResume:
     * deletes any downloaded APK/part files for that package and clears it from active downloads.
     */
    fun cleanupInstalledPackage(context: Context, packageName: String, catalogApps: List<AppInfo>) {
        if (packageName.isBlank()) return
        val matchedApp = catalogApps.firstOrNull { it.packageName.equals(packageName, ignoreCase = true) }
        val completedTasks = _downloadTasks.value.filter { task ->
            val finished = task.status == DownloadStatus.Completed || task.status == DownloadStatus.Installing
            val pkgMatch = task.app.packageName.equals(packageName, ignoreCase = true)
            val catalogMatch = matchedApp != null && (task.app.id == matchedApp.id || task.app.name.equals(matchedApp.name, ignoreCase = true))
            finished && (pkgMatch || catalogMatch)
        }
        val dir = resolveDownloadsDir(context)
        val extraLocal = matchedApp?.let { getLocalApkFile(context, it) }
        if (completedTasks.isNotEmpty() || extraLocal != null) {
            viewModelScope.launch(Dispatchers.IO) {
                completedTasks.forEach { t ->
                    runCatching { File(dir, t.fileName).delete() }
                    runCatching { File(dir, "${t.fileName}.part").delete() }
                }
                if (extraLocal != null) runCatching { if (extraLocal.exists()) extraLocal.delete() }
            }
            val removeIds = completedTasks.map { it.taskId }.toSet()
            _downloadTasks.value = _downloadTasks.value.filterNot { it.taskId in removeIds }
            if (_activeDialogTaskId.value in removeIds) _activeDialogTaskId.value = null
            if (_pendingInstallPrompt.value?.taskId in removeIds) _pendingInstallPrompt.value = null
            syncPrimaryBarState()
        }
    }

    /**
     * Ensures completed tasks whose catalog app is now installed and up-to-date do not linger in Downloads or storage.
     */
    fun cleanupCompletedIfInstalled(context: Context, catalogApps: List<AppInfo>) {
        val upToDateInstalled = catalogApps.filter { it.isInstalled && !it.isUpdateAvailable }
        if (upToDateInstalled.isEmpty()) return
        val tasks = _downloadTasks.value.filter { it.status == DownloadStatus.Completed }
        if (tasks.isEmpty()) return

        val dir = resolveDownloadsDir(context)
        val toRemove = mutableSetOf<String>()
        val toDelete = mutableListOf<File>()
        tasks.forEach { task ->
            val matched = upToDateInstalled.firstOrNull { app ->
                (app.id.isNotBlank() && app.id == task.app.id) ||
                    (app.packageName.isNotBlank() && app.packageName.equals(task.app.packageName, ignoreCase = true)) ||
                    app.name.equals(task.app.name, ignoreCase = true)
            }
            if (matched != null) {
                toRemove += task.taskId
                toDelete += File(dir, task.fileName)
                toDelete += File(dir, "${task.fileName}.part")
            }
        }
        if (toRemove.isNotEmpty()) {
            viewModelScope.launch(Dispatchers.IO) {
                toDelete.forEach { f -> runCatching { if (f.exists()) f.delete() } }
            }
            _downloadTasks.value = _downloadTasks.value.filterNot { it.taskId in toRemove }
            if (_activeDialogTaskId.value in toRemove) _activeDialogTaskId.value = null
            if (_pendingInstallPrompt.value?.taskId in toRemove) _pendingInstallPrompt.value = null
            syncPrimaryBarState()
        }
    }

    fun openApp(context: Context, app: AppInfo) {
        if (app.packageName.isBlank()) {
            Toast.makeText(context, "Package name not available", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent != null) {
            runCatching { context.startActivity(intent) }.onFailure {
                Toast.makeText(context, "Cannot launch ${app.name}", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "${app.name} cannot be launched directly", Toast.LENGTH_SHORT).show()
        }
    }

    fun uninstallApp(context: Context, app: AppInfo) {
        if (app.packageName.isBlank()) return
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Could not launch uninstaller", Toast.LENGTH_SHORT).show()
        }
    }

    fun exportAndShareApk(context: Context, app: AppInfo) {
        if (app.packageName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val exported = ApkBundleHelper.exportInstalledApk(context, app.name, app.packageName)
            withContext(Dispatchers.Main) {
                if (exported != null) {
                    Toast.makeText(context, "Saved ${exported.name}", Toast.LENGTH_SHORT).show()
                    ApkBundleHelper.shareApkFile(context, exported, app.name)
                } else {
                    Toast.makeText(context, "Could not extract APK", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun upsertTask(task: DownloadTaskItem, moveToTop: Boolean = false) {
        val current = _downloadTasks.value.filterNot { it.taskId == task.taskId }
        _downloadTasks.value = if (moveToTop) listOf(task) + current else current + task
        syncPrimaryBarState()
    }

    private fun updateTask(taskId: String, transform: (DownloadTaskItem) -> DownloadTaskItem) {
        _downloadTasks.value = _downloadTasks.value.map {
            if (it.taskId == taskId) transform(it) else it
        }
        syncPrimaryBarState()
    }

    private fun syncPrimaryBarState() {
        if (barDismissed) {
            val hasRunning = _downloadTasks.value.any { it.status == DownloadStatus.Downloading }
            if (!hasRunning) return
            barDismissed = false
        }

        val tasks = _downloadTasks.value.filterNot { it.status == DownloadStatus.Cancelled }
        val queuedCount = tasks.count { it.status == DownloadStatus.Queued }
        val primary = tasks.firstOrNull { it.status == DownloadStatus.Downloading }
            ?: tasks.firstOrNull { it.status == DownloadStatus.Installing }
            ?: tasks.firstOrNull { it.status == DownloadStatus.Paused }
            ?: tasks.firstOrNull { it.status == DownloadStatus.Failed }
            ?: tasks.firstOrNull { it.status == DownloadStatus.Completed && !it.isInstalled }

        _downloadState.value = if (primary == null) {
            DownloadState()
        } else {
            DownloadState(
                app = primary.app,
                variant = primary.variant,
                progress = primary.progress,
                bytesDownloaded = primary.bytesDownloaded,
                totalBytes = primary.totalBytes,
                speedBytesPerSec = primary.speedBytesPerSec,
                etaSeconds = primary.etaSeconds,
                status = primary.status,
                isDownloading = primary.status == DownloadStatus.Downloading,
                isCompleted = primary.status == DownloadStatus.Completed,
                isInstalled = primary.isInstalled,
                errorMessage = primary.errorMessage,
                queuedCount = queuedCount,
                supportsRange = primary.supportsRange,
                activeTaskId = primary.taskId
            )
        }
    }

    private data class RedirectConnectionResult(
        val connection: HttpURLConnection,
        val isPartial: Boolean,
        val supportsRange: Boolean
    )

    private fun openRedirectingConnection(initialUrl: String, rangeOffset: Long): RedirectConnectionResult {
        var currentUrl = initialUrl
        var sendRange = rangeOffset > 0L
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15000
                readTimeout = 30000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "LumoStore-App")
                if (sendRange) {
                    setRequestProperty("Range", "bytes=$rangeOffset-")
                }
            }
            conn.connect()
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) throw Exception("Redirect missing location")
                currentUrl = URL(URL(currentUrl), location).toString()
            } else if (code == 416 && sendRange) {
                conn.disconnect()
                sendRange = false
            } else if (code == 206 || code in 200..299) {
                val acceptRanges = conn.getHeaderField("Accept-Ranges").orEmpty()
                val supportsRange = code == 206 || acceptRanges.equals("bytes", ignoreCase = true)
                return RedirectConnectionResult(conn, isPartial = (code == 206), supportsRange = supportsRange)
            } else {
                conn.disconnect()
                throw Exception("HTTP $code")
            }
        }
        throw Exception("Too many redirects")
    }

    private fun getFileName(app: AppInfo): String {
        val safeName = app.name.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "app" }
        val safeVer = app.version.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "latest" }
        return "${safeName}_v${safeVer}.apk"
    }
}
