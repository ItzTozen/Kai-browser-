package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.content.FileProvider
import com.example.model.DownloadItem
import com.example.model.DownloadStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadRepository(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val downloadDir: File by lazy {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        dir
    }

    private val _downloads = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    init {
        loadExistingDownloads()
    }

    private fun loadExistingDownloads() {
        val existing = downloadDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.map { file ->
                val ext = file.extension.lowercase()
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
                    ?: "application/octet-stream"
                DownloadItem(
                    id = "local_${file.name.hashCode()}",
                    fileName = file.name,
                    url = "",
                    mimeType = mime,
                    downloadedBytes = file.length(),
                    totalBytes = file.length(),
                    status = DownloadStatus.COMPLETED,
                    localFilePath = file.absolutePath,
                    createdAtMillis = file.lastModified()
                )
            } ?: emptyList()
        _downloads.value = existing
    }

    fun startDownload(
        url: String,
        contentDisposition: String? = null,
        mimeType: String? = null
    ): DownloadItem {
        val rawName = URLUtil.guessFileName(url, contentDisposition, mimeType)
            .replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF ]"), "_")
            .ifBlank { "download_${System.currentTimeMillis()}" }
        val uniqueFile = resolveUniqueFile(rawName)
        val id = "dl_${UUID.randomUUID().toString().replace("-", "").take(12)}"

        val initialItem = DownloadItem(
            id = id,
            fileName = uniqueFile.name,
            url = url,
            mimeType = mimeType ?: "application/octet-stream",
            downloadedBytes = 0L,
            totalBytes = -1L,
            status = DownloadStatus.DOWNLOADING,
            localFilePath = uniqueFile.absolutePath
        )
        _downloads.update { listOf(initialItem) + it }

        val job = scope.launch {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 15) KaiBrowser/1.0")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        markFailed(id, "HTTP ${response.code}")
                        return@launch
                    }
                    val body = response.body ?: run {
                        markFailed(id, "Empty response")
                        return@launch
                    }
                    val total = body.contentLength()
                    val resolvedMime = response.header("Content-Type") ?: initialItem.mimeType
                    updateItem(id) { it.copy(totalBytes = total, mimeType = resolvedMime) }

                    body.byteStream().use { input ->
                        FileOutputStream(uniqueFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            var lastUiUpdate = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastUiUpdate > 180) {
                                    lastUiUpdate = now
                                    updateItem(id) { it.copy(downloadedBytes = downloaded) }
                                }
                            }
                            output.flush()
                            updateItem(id) {
                                it.copy(
                                    downloadedBytes = downloaded,
                                    totalBytes = if (total > 0) total else downloaded,
                                    status = DownloadStatus.COMPLETED
                                )
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (uniqueFile.exists()) uniqueFile.delete()
                val currentStatus = _downloads.value.firstOrNull { it.id == id }?.status
                if (currentStatus != DownloadStatus.CANCELLED) {
                    markFailed(id, e.localizedMessage ?: "Download failed")
                }
            } finally {
                activeJobs.remove(id)
            }
        }
        activeJobs[id] = job
        return initialItem
    }

    fun cancelDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        updateItem(id) { it.copy(status = DownloadStatus.CANCELLED) }
    }

    fun deleteDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        val item = _downloads.value.firstOrNull { it.id == id }
        if (item != null && item.localFilePath.isNotBlank()) {
            runCatching { File(item.localFilePath).delete() }
        }
        _downloads.update { list -> list.filterNot { it.id == id } }
    }

    fun openDownloadedFile(item: DownloadItem): Boolean {
        val file = File(item.localFilePath)
        if (!file.exists()) return false
        return try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType.substringBefore(";").ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, item.fileName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveUniqueFile(fileName: String): File {
        var candidate = File(downloadDir, fileName)
        if (!candidate.exists()) return candidate
        val dotIdx = fileName.lastIndexOf('.')
        val base = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
        val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
        var count = 1
        while (candidate.exists()) {
            candidate = File(downloadDir, "${base}_($count)$ext")
            count++
        }
        return candidate
    }

    private fun markFailed(id: String, message: String) {
        updateItem(id) { it.copy(status = DownloadStatus.FAILED, errorMessage = message) }
    }

    private fun updateItem(id: String, transform: (DownloadItem) -> DownloadItem) {
        _downloads.update { list ->
            list.map { if (it.id == id) transform(it) else it }
        }
    }
}
