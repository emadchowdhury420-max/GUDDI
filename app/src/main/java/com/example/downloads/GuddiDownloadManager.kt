package com.example.downloads

import android.content.ContentValues
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.provider.MediaStore
import android.system.Os
import android.util.Log
import com.example.data.GuddiFirestoreRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLongArray

data class StorageSummary(
    val totalDeviceBytes: Long,
    val availableBytes: Long,
    val guddiDownloadsBytes: Long
) {
    val usedRatio: Float
        get() = if (totalDeviceBytes > 0L) {
            ((totalDeviceBytes - availableBytes).toFloat() / totalDeviceBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

sealed class EnqueueDownloadResult {
    data class Started(val downloadId: String) : EnqueueDownloadResult()
    data class Duplicate(val message: String) : EnqueueDownloadResult()
    data class Rejected(val message: String) : EnqueueDownloadResult()
}

private data class RemoteFileProbe(
    val totalBytes: Long,
    val supportsByteRanges: Boolean
)

private class MultiPartRangeRejectedException(code: Int) :
    IllegalStateException("Server did not honor multi-part range (HTTP $code)")

private interface DownloadByteSink : Closeable {
    fun preallocate(totalBytes: Long)
    fun writeAt(offset: Long, buffer: ByteArray, length: Int)
    fun currentLength(): Long
}

private class FileChannelByteSink(
    private val channel: FileChannel,
    private val closeAction: () -> Unit,
    private val preallocateAction: (Long) -> Unit,
    private val lengthAction: () -> Long
) : DownloadByteSink {
    override fun preallocate(totalBytes: Long) = preallocateAction(totalBytes)

    override fun writeAt(offset: Long, buffer: ByteArray, length: Int) {
        val bb = ByteBuffer.wrap(buffer, 0, length)
        var pos = offset
        while (bb.hasRemaining()) {
            val written = channel.write(bb, pos)
            if (written <= 0) {
                throw IOException("Failed to write bytes to phone storage at offset $pos")
            }
            pos += written
        }
    }

    override fun currentLength(): Long = lengthAction()

    override fun close() {
        runCatching { channel.force(false) }
        runCatching { channel.close() }
        closeAction()
    }
}

class GuddiDownloadManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val dao = GuddiDatabase.getInstance(appContext).downloadDao()
    private val firestoreRepo by lazy { GuddiFirestoreRepository(appContext) }
    private val prefs by lazy {
        appContext.getSharedPreferences("guddi_download_prefs", Context.MODE_PRIVATE)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val fileConcurrencySemaphore = Semaphore(MultiPartDownloadPlanner.MAX_CONCURRENT_FILES)

    private val _multiPartProgressFlow = MutableStateFlow<Map<String, MultiPartProgressSnapshot>>(emptyMap())
    val multiPartProgressFlow: StateFlow<Map<String, MultiPartProgressSnapshot>> = _multiPartProgressFlow.asStateFlow()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(24, 3, TimeUnit.MINUTES))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .build()

    init {
        scope.launch {
            reconcileInterruptedDownloads()
        }
    }

    suspend fun reconcileInterruptedDownloads() {
        runCatching {
            if (activeJobs.isEmpty()) {
                dao.pauseOrphanedDownloads()
            }
        }.onFailure { err ->
            Log.w(TAG, "Unable to reconcile interrupted downloads: ${err.message}")
        }
    }

    fun observeDownloads(userId: String): Flow<List<DownloadEntity>> {
        return dao.observeDownloadsForUser(userId)
    }

    fun isSmartDownloadsWifiOnly(): Boolean = prefs.getBoolean("smart_wifi_only", true)

    fun setSmartDownloadsWifiOnly(enabled: Boolean) {
        prefs.edit().putBoolean("smart_wifi_only", enabled).apply()
    }

    suspend fun getStorageSummary(userId: String): StorageSummary {
        val (total, avail) = queryPhoneStorageStats()
        val trackedBytes = runCatching {
            dao.getAllForUserSync(userId).sumOf { entity ->
                when {
                    entity.totalBytes > 0L && entity.downloadStatus == DownloadStatus.COMPLETED -> entity.totalBytes
                    entity.downloadedBytes > 0L -> entity.downloadedBytes
                    else -> 0L
                }
            }
        }.getOrDefault(0L)
        return StorageSummary(
            totalDeviceBytes = total,
            availableBytes = avail,
            guddiDownloadsBytes = trackedBytes
        )
    }

    suspend fun enqueueDownload(
        userId: String,
        contentId: String,
        episodeId: String?,
        title: String,
        subtitle: String,
        posterUrl: String,
        videoUrl: String,
        quality: String,
        contentTypeTag: String = "",
        seasonsCount: Int? = null
    ): EnqueueDownloadResult {
        val trimmedUrl = videoUrl.trim()
        if (!com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl(trimmedUrl)) {
            return EnqueueDownloadResult.Rejected(
                "No downloadable stream URL is configured for this title yet. Assign a valid MP4/stream URL in Admin CMS."
            )
        }

        if (!isNetworkConnected()) {
            return EnqueueDownloadResult.Rejected("No internet connection available.")
        }

        val (_, availableBytes) = queryPhoneStorageStats()
        if (availableBytes in 1L until (100L * 1024L * 1024L)) {
            return EnqueueDownloadResult.Rejected("Insufficient phone storage space (less than 100 MB free).")
        }

        val existingForTitle = dao.findExisting(userId, contentId, episodeId)
        if (existingForTitle != null) {
            when (existingForTitle.downloadStatus) {
                DownloadStatus.COMPLETED -> {
                    if (isOfflineArtifactPresent(existingForTitle.localFilePath)) {
                        return EnqueueDownloadResult.Duplicate("Already saved to Phone Storage in ${existingForTitle.quality}.")
                    }
                }
                DownloadStatus.DOWNLOADING -> {
                    return EnqueueDownloadResult.Duplicate("Already downloading ($quality).")
                }
                DownloadStatus.PAUSED -> {
                    resumeDownload(existingForTitle.downloadId)
                    return EnqueueDownloadResult.Started(existingForTitle.downloadId)
                }
                DownloadStatus.FAILED -> {
                    // Delete previous stale destination before re-enqueueing
                    deleteOfflineArtifact(existingForTitle.localFilePath)
                }
            }
        }

        val downloadId = buildDownloadId(userId, contentId, episodeId, quality)
        val metaFile = checkpointFile(downloadId)
        if (metaFile.exists()) metaFile.delete()

        val destinationPath = createNewPhoneStorageDestination(
            userId = userId,
            contentId = contentId,
            episodeId = episodeId,
            title = title,
            quality = quality
        ) ?: return EnqueueDownloadResult.Rejected("Unable to access Phone Storage (Downloads/GUDDI).")

        val entity = DownloadEntity(
            downloadId = downloadId,
            userId = userId,
            contentId = contentId,
            episodeId = episodeId,
            title = title,
            subtitle = subtitle,
            posterUrl = posterUrl,
            videoUrl = trimmedUrl,
            quality = quality,
            localFilePath = destinationPath,
            status = DownloadStatus.DOWNLOADING.name,
            downloadedBytes = 0L,
            totalBytes = 0L,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
            errorMessage = null
        )
        dao.upsert(entity)
        startDownloadJob(entity)
        syncFirestoreBestEffort(entity, "DOWNLOADING", 0.0)
        return EnqueueDownloadResult.Started(downloadId)
    }

    suspend fun pauseDownload(downloadId: String) {
        val existing = dao.getById(downloadId) ?: return
        if (existing.downloadStatus == DownloadStatus.DOWNLOADING) {
            dao.updateStatus(downloadId, DownloadStatus.PAUSED.name, null)
            activeJobs.remove(downloadId)?.cancel()
            syncFirestoreBestEffort(existing, "PAUSED", existing.downloadedBytes / (1024.0 * 1024.0))
        } else {
            activeJobs.remove(downloadId)?.cancel()
        }
    }

    suspend fun resumeDownload(downloadId: String) {
        val existing = dao.getById(downloadId) ?: return
        if (existing.downloadStatus == DownloadStatus.COMPLETED) return
        val ensuredPath = if (isSupportedOfflinePath(existing.localFilePath) && isOfflineArtifactWritable(existing.localFilePath)) {
            existing.localFilePath
        } else {
            checkpointFile(downloadId).delete()
            createNewPhoneStorageDestination(
                userId = existing.userId,
                contentId = existing.contentId,
                episodeId = existing.episodeId,
                title = existing.title,
                quality = existing.quality
            ) ?: existing.localFilePath
        }
        val updated = existing.copy(
            localFilePath = ensuredPath,
            status = DownloadStatus.DOWNLOADING.name,
            errorMessage = null,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(updated)
        startDownloadJob(updated)
        syncFirestoreBestEffort(updated, "DOWNLOADING", updated.downloadedBytes / (1024.0 * 1024.0))
    }

    suspend fun retryDownload(downloadId: String) {
        val existing = dao.getById(downloadId) ?: return
        if (existing.downloadedBytes == 0L) {
            runCatching { checkpointFile(downloadId).delete() }
        }
        resumeDownload(downloadId)
    }

    suspend fun cancelAndDelete(downloadId: String) {
        activeJobs.remove(downloadId)?.cancel()
        removeSnapshot(downloadId)
        val existing = dao.getById(downloadId)
        if (existing != null && existing.localFilePath.isNotBlank()) {
            deleteOfflineArtifact(existing.localFilePath)
        }
        runCatching { checkpointFile(downloadId).delete() }
        dao.deleteById(downloadId)
    }

    suspend fun clearAllForUser(userId: String) {
        val all = dao.getAllForUserSync(userId)
        all.forEach { entity ->
            activeJobs.remove(entity.downloadId)?.cancel()
            removeSnapshot(entity.downloadId)
            if (entity.localFilePath.isNotBlank()) {
                deleteOfflineArtifact(entity.localFilePath)
            }
            runCatching { checkpointFile(entity.downloadId).delete() }
        }
        dao.clearForUser(userId)
    }

    suspend fun saveOfflineResumePosition(downloadId: String, positionMs: Long) {
        if (downloadId.isBlank()) return
        dao.updateResumePosition(downloadId, positionMs.coerceAtLeast(0L))
    }

    private fun startDownloadJob(entity: DownloadEntity) {
        activeJobs.remove(entity.downloadId)?.cancel()
        val job = scope.launch {
            fileConcurrencySemaphore.withPermit {
                executeDownload(entity)
            }
        }
        activeJobs[entity.downloadId] = job
    }

    private suspend fun executeDownload(initialEntity: DownloadEntity) {
        val downloadId = initialEntity.downloadId
        val localPath = initialEntity.localFilePath
        if (!isSupportedOfflinePath(localPath)) {
            dao.updateStatus(downloadId, DownloadStatus.FAILED.name, "Invalid phone storage destination.")
            return
        }

        try {
            val probe = probeRemoteFile(initialEntity.videoUrl)
            if (probe.totalBytes > 0L) {
                val metaFile = checkpointFile(downloadId)
                val existingCheckpoint = if (metaFile.exists()) {
                    MultiPartDownloadPlanner.deserializeCheckpoint(runCatching { metaFile.readText() }.getOrNull(), probe.totalBytes)
                } else {
                    null
                }
                val alreadyWritten = existingCheckpoint?.totalDownloadedBytes
                    ?: initialEntity.downloadedBytes.coerceIn(0L, probe.totalBytes)
                val requiredBytes = MultiPartDownloadPlanner.calculateRemainingRequiredBytes(
                    totalBytes = probe.totalBytes,
                    alreadyDownloadedBytes = alreadyWritten
                )
                val (_, freeBytes) = queryPhoneStorageStats()
                if (freeBytes > 0L && freeBytes < requiredBytes) {
                    throw IllegalStateException(
                        "Not enough phone storage. Need ${formatBytes(requiredBytes)} free (${formatBytes(freeBytes)} available)."
                    )
                }
            }

            if (MultiPartDownloadPlanner.shouldUseMultiPart(probe.totalBytes, probe.supportsByteRanges)) {
                try {
                    executeMultiPartDownload(initialEntity, localPath, probe.totalBytes)
                } catch (_: MultiPartRangeRejectedException) {
                    runCatching { checkpointFile(downloadId).delete() }
                    resetOfflineArtifactForFreshStream(localPath)
                    removeSnapshot(downloadId)
                    executeSingleStreamDownload(initialEntity, localPath, probe.copy(supportsByteRanges = false))
                }
            } else {
                executeSingleStreamDownload(initialEntity, localPath, probe)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Download failed for $downloadId", e)
            val latest = dao.getById(downloadId)
            if (latest != null && latest.downloadStatus != DownloadStatus.PAUSED) {
                dao.updateStatus(
                    downloadId = downloadId,
                    status = DownloadStatus.FAILED.name,
                    errorMessage = e.localizedMessage ?: "Download interrupted. Check connection and retry."
                )
                syncFirestoreBestEffort(latest, "FAILED", latest.downloadedBytes / (1024.0 * 1024.0))
            }
        } finally {
            activeJobs.remove(downloadId)
        }
    }

    private fun probeRemoteFile(url: String): RemoteFileProbe {
        runCatching {
            val headReq = Request.Builder().url(url).head().build()
            client.newCall(headReq).execute().use { resp ->
                val scheme = resp.request.url.scheme.lowercase(Locale.US)
                if (scheme != "http" && scheme != "https") {
                    throw IllegalStateException("Unsupported redirect protocol.")
                }
                if (resp.isSuccessful) {
                    val contentLength = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    val acceptsRanges = MultiPartDownloadPlanner.supportsAcceptRanges(
                        resp.header("Accept-Ranges"),
                        resp.code
                    )
                    if (contentLength > 0L) {
                        return RemoteFileProbe(contentLength, acceptsRanges)
                    }
                }
            }
        }

        val rangeReq = Request.Builder()
            .url(url)
            .addHeader("Range", "bytes=0-0")
            .build()
        client.newCall(rangeReq).execute().use { resp ->
            val scheme = resp.request.url.scheme.lowercase(Locale.US)
            if (scheme != "http" && scheme != "https") {
                throw IllegalStateException("Unsupported redirect protocol.")
            }
            if (!resp.isSuccessful && resp.code != 206) {
                throw IllegalStateException("Server returned HTTP ${resp.code}")
            }
            val acceptsRanges = MultiPartDownloadPlanner.supportsAcceptRanges(
                resp.header("Accept-Ranges"),
                resp.code
            )
            val rangeTotal = MultiPartDownloadPlanner.parseContentRangeTotal(resp.header("Content-Range"))
            val bodyLen = resp.body?.contentLength() ?: -1L
            val total = rangeTotal ?: if (bodyLen > 0L) bodyLen else 0L
            return RemoteFileProbe(total, acceptsRanges)
        }
    }

    private suspend fun executeMultiPartDownload(
        initialEntity: DownloadEntity,
        destinationPath: String,
        totalBytes: Long
    ) = coroutineScope {
        val downloadId = initialEntity.downloadId
        val metaFile = checkpointFile(downloadId)

        val sink = openByteSink(destinationPath)
            ?: throw IllegalStateException("Cannot open phone storage destination for writing.")

        val targetPartCount = MultiPartDownloadPlanner.recommendedPartCount(totalBytes)
        val savedCheckpoint = if (metaFile.exists()) {
            MultiPartDownloadPlanner.deserializeCheckpoint(runCatching { metaFile.readText() }.getOrNull(), totalBytes)
        } else {
            null
        }

        val checkpoint = savedCheckpoint ?: run {
            if (metaFile.exists()) metaFile.delete()
            sink.preallocate(totalBytes)
            MultiPartCheckpoint(
                totalBytes = totalBytes,
                partCount = targetPartCount,
                parts = MultiPartDownloadPlanner.createParts(totalBytes, targetPartCount)
            )
        }

        val partDownloaded = AtomicLongArray(checkpoint.partCount)
        checkpoint.parts.forEach { part ->
            partDownloaded.set(part.partIndex, part.downloadedBytes)
        }

        fun buildCurrentCheckpoint(): MultiPartCheckpoint {
            val updatedParts = checkpoint.parts.map { part ->
                part.copy(downloadedBytes = partDownloaded.get(part.partIndex))
            }
            return checkpoint.copy(parts = updatedParts)
        }

        fun persistCheckpointSync() {
            runCatching {
                metaFile.parentFile?.mkdirs()
                metaFile.writeText(MultiPartDownloadPlanner.serializeCheckpoint(buildCurrentCheckpoint()))
            }
        }

        fun publishProgressSnapshot() {
            val fractions = checkpoint.parts.map { part ->
                val done = partDownloaded.get(part.partIndex)
                if (part.totalBytes > 0L) (done.toFloat() / part.totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
            }
            updateSnapshot(
                MultiPartProgressSnapshot(
                    downloadId = downloadId,
                    partCount = checkpoint.partCount,
                    isMultiPart = true,
                    partFractions = fractions
                )
            )
        }

        publishProgressSnapshot()
        persistCheckpointSync()

        val tickerJob = launch {
            var lastTickTime = System.currentTimeMillis()
            var lastTickBytes = buildCurrentCheckpoint().totalDownloadedBytes
            while (isActive) {
                delay(450L)
                val currentStatus = dao.getById(downloadId)?.downloadStatus
                if (currentStatus != DownloadStatus.DOWNLOADING) break

                val snapCheckpoint = buildCurrentCheckpoint()
                val totalDone = snapCheckpoint.totalDownloadedBytes
                val now = System.currentTimeMillis()
                val elapsedMs = (now - lastTickTime).coerceAtLeast(1L)
                val deltaBytes = (totalDone - lastTickBytes).coerceAtLeast(0L)
                val speed = (deltaBytes * 1000L) / elapsedMs
                val remaining = (totalBytes - totalDone).coerceAtLeast(0L)
                val eta = if (speed > 0L) remaining / speed else -1L

                dao.updateProgress(
                    downloadId = downloadId,
                    downloadedBytes = totalDone,
                    totalBytes = totalBytes,
                    speedBytesPerSec = speed,
                    etaSeconds = eta,
                    updatedAt = now
                )
                publishProgressSnapshot()
                persistCheckpointSync()

                lastTickTime = now
                lastTickBytes = totalDone
            }
        }

        try {
            val pendingParts = checkpoint.parts.filter { !it.isComplete }
            pendingParts.map { part ->
                async(Dispatchers.IO) {
                    var attempt = 0
                    val maxRetries = MAX_PART_RETRIES
                    val maxForPart = part.totalBytes

                    while (isActive) {
                        var currentPartDone = partDownloaded.get(part.partIndex)
                        if (currentPartDone >= maxForPart) return@async

                        val startOffset = (part.startByte + currentPartDone).coerceAtMost(part.endByte + 1L)
                        if (startOffset > part.endByte) return@async

                        try {
                            val req = Request.Builder()
                                .url(initialEntity.videoUrl)
                                .addHeader("Range", "bytes=$startOffset-${part.endByte}")
                                .build()

                            client.newCall(req).execute().use { response ->
                                if (response.code != 206) {
                                    throw MultiPartRangeRejectedException(response.code)
                                }
                                val body = response.body ?: throw IllegalStateException("Empty body for part ${part.partIndex}")
                                val buffer = ByteArray(IO_BUFFER_SIZE)

                                body.byteStream().use { input ->
                                    while (isActive && currentPartDone < maxForPart) {
                                        val status = dao.getById(downloadId)?.downloadStatus
                                        if (status == DownloadStatus.PAUSED) {
                                            return@use
                                        }
                                        val allowedToRead = minOf(buffer.size.toLong(), maxForPart - currentPartDone).toInt()
                                        val read = input.read(buffer, 0, allowedToRead)
                                        if (read == -1) break
                                        sink.writeAt(part.startByte + currentPartDone, buffer, read)
                                        currentPartDone += read
                                        partDownloaded.set(part.partIndex, currentPartDone)
                                    }
                                }
                            }

                            val statusAfter = dao.getById(downloadId)?.downloadStatus
                            if (statusAfter == DownloadStatus.PAUSED || !isActive || currentPartDone >= maxForPart) {
                                return@async
                            }
                            throw IOException("Stream ended early on part ${part.partIndex} ($currentPartDone/$maxForPart bytes)")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: MultiPartRangeRejectedException) {
                            throw e
                        } catch (e: IOException) {
                            val statusNow = dao.getById(downloadId)?.downloadStatus
                            if (statusNow == DownloadStatus.PAUSED || !isActive) return@async
                            attempt++
                            if (attempt > maxRetries) throw e
                            persistCheckpointSync()
                            delay((attempt * 1500L).coerceAtMost(10_000L))
                        }
                    }
                }
            }.awaitAll()
        } finally {
            tickerJob.cancel()
            persistCheckpointSync()
            runCatching { sink.close() }
        }

        val currentStatus = dao.getById(downloadId)?.downloadStatus
        if (currentStatus == DownloadStatus.PAUSED || !isActive) {
            val snap = buildCurrentCheckpoint()
            dao.updateProgress(
                downloadId = downloadId,
                downloadedBytes = snap.totalDownloadedBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
                updatedAt = System.currentTimeMillis()
            )
            publishProgressSnapshot()
            return@coroutineScope
        }

        val finalCheckpoint = buildCurrentCheckpoint()
        if (!finalCheckpoint.isAllComplete) {
            throw IllegalStateException("Incomplete multi-part transfer (${finalCheckpoint.totalDownloadedBytes}/$totalBytes bytes)")
        }

        publishPhoneStorageFile(destinationPath)
        runCatching { metaFile.delete() }
        removeSnapshot(downloadId)

        val completedEntity = initialEntity.copy(
            status = DownloadStatus.COMPLETED.name,
            downloadedBytes = totalBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = 0L,
            etaSeconds = 0L,
            errorMessage = null,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsert(completedEntity)
        syncFirestoreBestEffort(completedEntity, "COMPLETED", totalBytes / (1024.0 * 1024.0))
    }

    private suspend fun executeSingleStreamDownload(
        initialEntity: DownloadEntity,
        destinationPath: String,
        probe: RemoteFileProbe
    ) {
        val downloadId = initialEntity.downloadId
        val sink = openByteSink(destinationPath)
            ?: throw IllegalStateException("Cannot open phone storage destination for writing.")

        sink.use {
            var existingBytes = if (probe.supportsByteRanges) {
                initialEntity.downloadedBytes.coerceAtLeast(0L).coerceAtMost(sink.currentLength().coerceAtLeast(0L))
            } else {
                0L
            }

            val requestBuilder = Request.Builder().url(initialEntity.videoUrl)
            if (existingBytes > 0L && probe.supportsByteRanges) {
                requestBuilder.addHeader("Range", "bytes=$existingBytes-")
            }

            client.newCall(requestBuilder.build()).execute().use { response ->
                val resolvedScheme = response.request.url.scheme.lowercase(Locale.US)
                if (resolvedScheme != "http" && resolvedScheme != "https") {
                    throw IllegalStateException("Unsupported redirect protocol.")
                }
                if (!response.isSuccessful && response.code != 416) {
                    throw IllegalStateException("Server returned HTTP ${response.code}")
                }

                if (response.code == 416 && existingBytes > 0L) {
                    publishPhoneStorageFile(destinationPath)
                    removeSnapshot(downloadId)
                    val finalEntity = initialEntity.copy(
                        status = DownloadStatus.COMPLETED.name,
                        downloadedBytes = existingBytes,
                        totalBytes = existingBytes,
                        speedBytesPerSec = 0L,
                        etaSeconds = 0L,
                        errorMessage = null,
                        updatedAt = System.currentTimeMillis()
                    )
                    dao.upsert(finalEntity)
                    syncFirestoreBestEffort(finalEntity, "COMPLETED", existingBytes / (1024.0 * 1024.0))
                    return
                }

                val isPartial = response.code == 206
                if (!isPartial && existingBytes > 0L) {
                    existingBytes = 0L
                }

                val body = response.body ?: throw IllegalStateException("Empty response body from server")
                val contentLength = body.contentLength()
                val totalBytes = when {
                    contentLength > 0L -> existingBytes + contentLength
                    probe.totalBytes > existingBytes -> probe.totalBytes
                    initialEntity.totalBytes > existingBytes -> initialEntity.totalBytes
                    else -> 0L
                }

                var downloaded = existingBytes
                val buffer = ByteArray(IO_BUFFER_SIZE)
                var lastUiUpdateMs = System.currentTimeMillis()
                var bytesSinceLastTick = 0L

                updateSnapshot(
                    MultiPartProgressSnapshot(
                        downloadId = downloadId,
                        partCount = 1,
                        isMultiPart = false,
                        partFractions = listOf(if (totalBytes > 0L) (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f)
                    )
                )

                body.byteStream().use { input ->
                    while (true) {
                        val currentStatus = dao.getById(downloadId)?.downloadStatus
                        if (currentStatus == DownloadStatus.PAUSED) {
                            return
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        sink.writeAt(downloaded, buffer, read)
                        downloaded += read
                        bytesSinceLastTick += read

                        val now = System.currentTimeMillis()
                        val elapsedMs = now - lastUiUpdateMs
                        if (elapsedMs >= 500L) {
                            val speed = ((bytesSinceLastTick * 1000L) / elapsedMs.coerceAtLeast(1L))
                            val remainingBytes = (totalBytes - downloaded).coerceAtLeast(0L)
                            val eta = if (totalBytes > 0L && speed > 0L) remainingBytes / speed else -1L
                            dao.updateProgress(
                                downloadId = downloadId,
                                downloadedBytes = downloaded,
                                totalBytes = totalBytes,
                                speedBytesPerSec = speed,
                                etaSeconds = eta,
                                updatedAt = now
                            )
                            updateSnapshot(
                                MultiPartProgressSnapshot(
                                    downloadId = downloadId,
                                    partCount = 1,
                                    isMultiPart = false,
                                    partFractions = listOf(if (totalBytes > 0L) (downloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f)
                                )
                            )
                            lastUiUpdateMs = now
                            bytesSinceLastTick = 0L
                        }
                    }
                }

                removeSnapshot(downloadId)
                val finalTotal = if (totalBytes > 0L) totalBytes else downloaded
                val completedEntity = initialEntity.copy(
                    status = DownloadStatus.COMPLETED.name,
                    downloadedBytes = downloaded,
                    totalBytes = finalTotal,
                    speedBytesPerSec = 0L,
                    etaSeconds = 0L,
                    errorMessage = null,
                    updatedAt = System.currentTimeMillis()
                )
                // Close happens right after loop/use block, so finalize MediaStore after closing
                dao.upsert(completedEntity)
                syncFirestoreBestEffort(completedEntity, "COMPLETED", downloaded / (1024.0 * 1024.0))
            }
        }
        publishPhoneStorageFile(destinationPath)
    }

    private fun createNewPhoneStorageDestination(
        userId: String,
        contentId: String,
        episodeId: String?,
        title: String,
        quality: String
    ): String? {
        val displayName = buildDisplayFilename(title, contentId, episodeId, quality)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$PUBLIC_FOLDER_NAME")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = runCatching {
                appContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            }.getOrNull()
            if (uri != null) {
                return uri.toString()
            }
        }

        // External app-owned phone storage fallback (Android 7–9 or OEM MediaStore fallback, zero permissions required)
        val extRoot = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val folder = if (extRoot != null) {
            File(extRoot, PUBLIC_FOLDER_NAME).apply { mkdirs() }
        } else {
            userDownloadsDir(userId)
        }
        return File(folder, displayName).absolutePath
    }

    private fun openByteSink(destinationPath: String): DownloadByteSink? {
        if (destinationPath.startsWith("content://")) {
            val uri = Uri.parse(destinationPath)
            val pfd: ParcelFileDescriptor = runCatching {
                appContext.contentResolver.openFileDescriptor(uri, "rw")
            }.getOrNull() ?: return null
            val fos = FileOutputStream(pfd.fileDescriptor)
            val channel = fos.channel
            return FileChannelByteSink(
                channel = channel,
                closeAction = {
                    runCatching { fos.close() }
                    runCatching { pfd.close() }
                },
                preallocateAction = { totalBytes ->
                    runCatching { Os.ftruncate(pfd.fileDescriptor, totalBytes) }
                },
                lengthAction = {
                    pfd.statSize.takeIf { it >= 0L } ?: runCatching { channel.size() }.getOrDefault(0L)
                }
            )
        }

        val file = File(destinationPath)
        if (!isWithinAllowedFileRoots(file)) return null
        file.parentFile?.mkdirs()
        val raf = RandomAccessFile(file, "rw")
        val channel = raf.channel
        return FileChannelByteSink(
            channel = channel,
            closeAction = { runCatching { raf.close() } },
            preallocateAction = { totalBytes -> raf.setLength(totalBytes) },
            lengthAction = { file.length() }
        )
    }

    private fun publishPhoneStorageFile(destinationPath: String) {
        if (!destinationPath.startsWith("content://")) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                appContext.contentResolver.update(Uri.parse(destinationPath), values, null, null)
            }
        }
    }

    private fun resetOfflineArtifactForFreshStream(destinationPath: String) {
        if (destinationPath.startsWith("content://")) {
            runCatching {
                appContext.contentResolver.openFileDescriptor(Uri.parse(destinationPath), "rw")?.use { pfd ->
                    Os.ftruncate(pfd.fileDescriptor, 0L)
                }
            }
        } else {
            val file = File(destinationPath)
            if (isWithinAllowedFileRoots(file)) {
                runCatching { file.delete() }
            }
        }
    }

    private fun deleteOfflineArtifact(destinationPath: String) {
        if (destinationPath.startsWith("content://")) {
            runCatching {
                appContext.contentResolver.delete(Uri.parse(destinationPath), null, null)
            }
        } else {
            val file = File(destinationPath)
            if (isWithinAllowedFileRoots(file)) {
                runCatching { file.delete() }
            }
        }
    }

    private fun isOfflineArtifactPresent(destinationPath: String): Boolean {
        if (destinationPath.isBlank()) return false
        if (destinationPath.startsWith("content://")) {
            return runCatching {
                appContext.contentResolver.openAssetFileDescriptor(Uri.parse(destinationPath), "r")?.use { afd ->
                    afd.length > 0L || afd.parcelFileDescriptor.statSize > 0L
                } ?: false
            }.getOrDefault(false)
        }
        val file = File(destinationPath)
        return isWithinAllowedFileRoots(file) && file.exists() && file.length() > 0L
    }

    private fun isOfflineArtifactWritable(destinationPath: String): Boolean {
        if (destinationPath.isBlank()) return false
        if (destinationPath.startsWith("content://")) {
            return runCatching {
                appContext.contentResolver.openFileDescriptor(Uri.parse(destinationPath), "rw")?.use { true } ?: false
            }.getOrDefault(false)
        }
        val file = File(destinationPath)
        return isWithinAllowedFileRoots(file)
    }

    private fun queryPhoneStorageStats(): Pair<Long, Long> {
        val targetDir = runCatching {
            appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: appContext.filesDir
        }.getOrDefault(appContext.filesDir)
        return runCatching {
            val statFs = StatFs(targetDir.absolutePath)
            statFs.totalBytes to statFs.availableBytes
        }.getOrDefault(0L to 0L)
    }

    private fun updateSnapshot(snapshot: MultiPartProgressSnapshot) {
        _multiPartProgressFlow.update { current ->
            current + (snapshot.downloadId to snapshot)
        }
    }

    private fun removeSnapshot(downloadId: String) {
        _multiPartProgressFlow.update { current ->
            current - downloadId
        }
    }

    private fun metadataDir(): File {
        return File(appContext.filesDir, "guddi_downloads_meta").apply { mkdirs() }
    }

    private fun checkpointFile(downloadId: String): File {
        val safeId = downloadId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(metadataDir(), "$safeId$CHECKPOINT_SUFFIX")
    }

    private fun syncFirestoreBestEffort(entity: DownloadEntity, status: String, sizeMb: Double) {
        scope.launch {
            runCatching {
                firestoreRepo.syncDownloadMetadata(
                    contentId = entity.contentId,
                    episodeId = entity.episodeId,
                    title = entity.title,
                    quality = entity.quality,
                    status = status,
                    fileSizeMb = sizeMb
                )
            }
        }
    }

    private fun isNetworkConnected(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun downloadsRootDir(): File {
        return File(appContext.filesDir, "guddi_downloads").apply { mkdirs() }
    }

    private fun isWithinAllowedFileRoots(file: File): Boolean {
        return runCatching {
            val targetPath = file.canonicalFile.path
            val internalRoot = "${downloadsRootDir().canonicalFile.path}${File.separator}"
            val extRoot = appContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.canonicalFile?.path?.let {
                "$it${File.separator}"
            }
            targetPath.startsWith(internalRoot) || (extRoot != null && targetPath.startsWith(extRoot))
        }.getOrDefault(false)
    }

    private fun isSupportedOfflinePath(path: String): Boolean {
        if (path.isBlank()) return false
        if (com.example.player.VideoPlayerUrlValidator.isSafeMediaStoreUri(path)) return true
        return isWithinAllowedFileRoots(File(path))
    }

    private fun userDownloadsDir(userId: String): File {
        val safeUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "guest" }
        return File(downloadsRootDir(), safeUser).apply { mkdirs() }
    }

    private fun buildDisplayFilename(title: String, contentId: String, episodeId: String?, quality: String): String {
        val baseTitle = title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifBlank { contentId }
        val safeEp = episodeId?.takeIf { it.isNotBlank() }?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")?.let { "_$it" } ?: ""
        val safeQual = quality.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "HD" }
        return "${baseTitle}${safeEp}_${safeQual}.mp4"
    }

    companion object {
        private const val TAG = "GuddiDownloadManager"
        private const val PUBLIC_FOLDER_NAME = "GUDDI"
        private const val CHECKPOINT_SUFFIX = ".parts.meta"
        private const val IO_BUFFER_SIZE = 64 * 1024
        private const val MAX_PART_RETRIES = 4

        @Volatile
        private var INSTANCE: GuddiDownloadManager? = null

        fun getInstance(context: Context): GuddiDownloadManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: GuddiDownloadManager(context.applicationContext).also { INSTANCE = it }
            }
        }

        fun buildDownloadId(userId: String, contentId: String, episodeId: String?, quality: String): String {
            val ep = episodeId?.takeIf { it.isNotBlank() } ?: "movie"
            return "${userId}_${contentId}_${ep}_$quality"
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 MB"
            val gb = bytes / (1024.0 * 1024.0 * 1024.0)
            return if (gb >= 1.0) {
                String.format(Locale.US, "%.2f GB", gb)
            } else {
                val mb = bytes / (1024.0 * 1024.0)
                String.format(Locale.US, "%.1f MB", mb)
            }
        }

        fun formatEta(seconds: Long): String {
            if (seconds < 0L) return "--"
            val mins = seconds / 60
            val secs = seconds % 60
            return if (mins > 0) "${mins}m ${secs}s left" else "${secs}s left"
        }
    }
}
