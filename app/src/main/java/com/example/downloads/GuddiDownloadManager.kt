package com.example.downloads

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.StatFs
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
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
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

class GuddiDownloadManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val dao = GuddiDatabase.getInstance(appContext).downloadDao()
    private val firestoreRepo by lazy { GuddiFirestoreRepository(appContext) }
    private val referralRepo by lazy { com.example.referral.ReferralRepository(appContext) }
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

    fun getStorageSummary(userId: String): StorageSummary {
        val dir = userDownloadsDir(userId)
        val (total, avail) = runCatching {
            val statFs = StatFs(appContext.filesDir.absolutePath)
            statFs.totalBytes to statFs.availableBytes
        }.getOrDefault(0L to 0L)
        val appUsed = runCatching {
            dir.walkTopDown()
                .filter { it.isFile && !it.name.endsWith(CHECKPOINT_SUFFIX) }
                .sumOf { it.length() }
        }.getOrDefault(0L)
        return StorageSummary(
            totalDeviceBytes = total,
            availableBytes = avail,
            guddiDownloadsBytes = appUsed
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

        val availableBytes = runCatching {
            StatFs(appContext.filesDir.absolutePath).availableBytes
        }.getOrDefault(Long.MAX_VALUE)
        if (availableBytes < 100L * 1024L * 1024L) {
            return EnqueueDownloadResult.Rejected("Insufficient internal storage space (less than 100 MB free).")
        }

        val existingForTitle = dao.findExisting(userId, contentId, episodeId)
        if (existingForTitle != null) {
            when (existingForTitle.downloadStatus) {
                DownloadStatus.COMPLETED -> {
                    val file = File(existingForTitle.localFilePath)
                    if (file.exists() && file.length() > 0L) {
                        return EnqueueDownloadResult.Duplicate("Already downloaded in ${existingForTitle.quality}.")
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
                    // Replace failed attempt below
                }
            }
        }

        val downloadId = buildDownloadId(userId, contentId, episodeId, quality)
        val isDramaOrSeries = com.example.referral.ReferralQualificationEvaluator.isDramaOrSeriesContent(
            contentTypeTag = contentTypeTag,
            seasonsCount = seasonsCount,
            episodeId = episodeId
        )
        prefs.edit().putBoolean("drama_$downloadId", isDramaOrSeries).apply()

        val file = targetFile(userId, contentId, episodeId, quality)
        val metaFile = checkpointFile(file)
        if (file.exists()) file.delete()
        if (metaFile.exists()) metaFile.delete()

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
            localFilePath = file.absolutePath,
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
        val updated = existing.copy(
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
        val file = File(existing.localFilePath)
        val metaFile = checkpointFile(file)
        if (existing.downloadedBytes == 0L) {
            if (file.exists()) file.delete()
            if (metaFile.exists()) metaFile.delete()
        }
        resumeDownload(downloadId)
    }

    suspend fun cancelAndDelete(downloadId: String) {
        activeJobs.remove(downloadId)?.cancel()
        removeSnapshot(downloadId)
        val existing = dao.getById(downloadId)
        if (existing != null && existing.localFilePath.isNotBlank()) {
            val file = File(existing.localFilePath)
            if (isWithinDownloadsRoot(file)) {
                runCatching { file.delete() }
                runCatching { checkpointFile(file).delete() }
            }
        }
        prefs.edit().remove("drama_$downloadId").apply()
        dao.deleteById(downloadId)
    }

    suspend fun clearAllForUser(userId: String) {
        val all = dao.getAllForUserSync(userId)
        val editor = prefs.edit()
        all.forEach { entity ->
            activeJobs.remove(entity.downloadId)?.cancel()
            removeSnapshot(entity.downloadId)
            editor.remove("drama_${entity.downloadId}")
            if (entity.localFilePath.isNotBlank()) {
                val file = File(entity.localFilePath)
                if (isWithinDownloadsRoot(file)) {
                    runCatching { file.delete() }
                    runCatching { checkpointFile(file).delete() }
                }
            }
        }
        editor.apply()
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
        val target = File(initialEntity.localFilePath)
        if (!isWithinDownloadsRoot(target)) {
            dao.updateStatus(downloadId, DownloadStatus.FAILED.name, "Invalid offline storage destination.")
            return
        }
        target.parentFile?.mkdirs()

        try {
            val probe = probeRemoteFile(initialEntity.videoUrl)
            if (probe.totalBytes > 0L) {
                val metaFile = checkpointFile(target)
                val existingCheckpoint = if (target.exists() && target.length() == probe.totalBytes && metaFile.exists()) {
                    MultiPartDownloadPlanner.deserializeCheckpoint(runCatching { metaFile.readText() }.getOrNull(), probe.totalBytes)
                } else {
                    null
                }
                val alreadyWritten = existingCheckpoint?.totalDownloadedBytes
                    ?: if (target.exists() && target.length() < probe.totalBytes) target.length() else 0L
                val requiredBytes = MultiPartDownloadPlanner.calculateRemainingRequiredBytes(
                    totalBytes = probe.totalBytes,
                    alreadyDownloadedBytes = alreadyWritten
                )
                val freeBytes = runCatching {
                    StatFs(downloadsRootDir().absolutePath).availableBytes
                }.getOrDefault(Long.MAX_VALUE)
                if (freeBytes < requiredBytes) {
                    throw IllegalStateException(
                        "Not enough storage space. Need ${formatBytes(requiredBytes)} free (${formatBytes(freeBytes)} available)."
                    )
                }
            }

            if (MultiPartDownloadPlanner.shouldUseMultiPart(probe.totalBytes, probe.supportsByteRanges)) {
                try {
                    executeMultiPartDownload(initialEntity, target, probe.totalBytes)
                } catch (_: MultiPartRangeRejectedException) {
                    runCatching { target.delete() }
                    runCatching { checkpointFile(target).delete() }
                    removeSnapshot(downloadId)
                    executeSingleStreamDownload(initialEntity, target, probe.copy(supportsByteRanges = false))
                }
            } else {
                executeSingleStreamDownload(initialEntity, target, probe)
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
        // 1. Try lightweight HEAD probe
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

        // 2. Fallback 1-byte Range GET probe (handles servers blocking HEAD or omitting Content-Length on HEAD)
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
        target: File,
        totalBytes: Long
    ) = coroutineScope {
        val downloadId = initialEntity.downloadId
        val metaFile = checkpointFile(target)

        val savedCheckpoint = if (target.exists() && target.length() == totalBytes && metaFile.exists()) {
            MultiPartDownloadPlanner.deserializeCheckpoint(runCatching { metaFile.readText() }.getOrNull(), totalBytes)
        } else {
            null
        }

        val targetPartCount = MultiPartDownloadPlanner.recommendedPartCount(totalBytes)
        val checkpoint = savedCheckpoint ?: run {
            if (target.exists()) target.delete()
            if (metaFile.exists()) metaFile.delete()
            RandomAccessFile(target, "rw").use { raf ->
                raf.setLength(totalBytes)
            }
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

        // Background progress reporter aggregating all 4 parallel streams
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

                                RandomAccessFile(target, "rw").use { raf ->
                                    raf.seek(part.startByte + currentPartDone)
                                    body.byteStream().use { input ->
                                        while (isActive && currentPartDone < maxForPart) {
                                            val status = dao.getById(downloadId)?.downloadStatus
                                            if (status == DownloadStatus.PAUSED) {
                                                return@use
                                            }
                                            val allowedToRead = minOf(buffer.size.toLong(), maxForPart - currentPartDone).toInt()
                                            val read = input.read(buffer, 0, allowedToRead)
                                            if (read == -1) break
                                            raf.write(buffer, 0, read)
                                            currentPartDone += read
                                            partDownloaded.set(part.partIndex, currentPartDone)
                                        }
                                    }
                                }
                            }

                            val statusAfter = dao.getById(downloadId)?.downloadStatus
                            if (statusAfter == DownloadStatus.PAUSED || !isActive || currentPartDone >= maxForPart) {
                                return@async
                            }
                            throw java.io.IOException("Stream ended early on part ${part.partIndex} ($currentPartDone/$maxForPart bytes)")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: MultiPartRangeRejectedException) {
                            throw e
                        } catch (e: java.io.IOException) {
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
        recordReferralDownloadBestEffort(completedEntity)
    }

    private suspend fun executeSingleStreamDownload(
        initialEntity: DownloadEntity,
        target: File,
        probe: RemoteFileProbe
    ) {
        val downloadId = initialEntity.downloadId
        var existingBytes = if (target.exists() && probe.supportsByteRanges) target.length() else 0L
        if (!probe.supportsByteRanges && target.exists()) {
            target.delete()
            existingBytes = 0L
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
                recordReferralDownloadBestEffort(finalEntity)
                return
            }

            val isPartial = response.code == 206
            if (!isPartial && existingBytes > 0L) {
                existingBytes = 0L
                target.delete()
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
                FileOutputStream(target, isPartial).use { output ->
                    while (true) {
                        val currentStatus = dao.getById(downloadId)?.downloadStatus
                        if (currentStatus == DownloadStatus.PAUSED) {
                            return
                        }
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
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
                    output.flush()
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
            dao.upsert(completedEntity)
            syncFirestoreBestEffort(completedEntity, "COMPLETED", downloaded / (1024.0 * 1024.0))
            recordReferralDownloadBestEffort(completedEntity)
        }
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

    private fun checkpointFile(target: File): File {
        return File(target.parentFile, "${target.name}$CHECKPOINT_SUFFIX")
    }

    private fun recordReferralDownloadBestEffort(entity: DownloadEntity) {
        val isDramaOrSeries = prefs.getBoolean("drama_${entity.downloadId}", false) ||
            !entity.episodeId.isNullOrBlank()
        if (!isDramaOrSeries) return
        scope.launch {
            runCatching {
                referralRepo.recordDramaOrSeriesActivity(
                    userId = entity.userId,
                    contentTitle = entity.title,
                    contentTypeTag = "SERIES",
                    seasonsCount = 1,
                    episodeId = entity.episodeId
                )
            }
        }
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

    private fun isWithinDownloadsRoot(file: File): Boolean {
        return runCatching {
            val rootPath = downloadsRootDir().canonicalFile.path
            val targetPath = file.canonicalFile.path
            targetPath.startsWith("$rootPath${File.separator}")
        }.getOrDefault(false)
    }

    private fun userDownloadsDir(userId: String): File {
        val safeUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "guest" }
        return File(downloadsRootDir(), safeUser).apply { mkdirs() }
    }

    private fun targetFile(userId: String, contentId: String, episodeId: String?, quality: String): File {
        val safeContent = contentId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        val safeEp = episodeId?.takeIf { it.isNotBlank() }?.replace(Regex("[^a-zA-Z0-9_\\-]"), "_") ?: "movie"
        val safeQual = quality.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return File(userDownloadsDir(userId), "${safeContent}_${safeEp}_$safeQual.mp4")
    }

    companion object {
        private const val TAG = "GuddiDownloadManager"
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
