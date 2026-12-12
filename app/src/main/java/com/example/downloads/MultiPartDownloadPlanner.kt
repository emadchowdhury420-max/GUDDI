package com.example.downloads

import kotlin.math.min

data class DownloadPartState(
    val partIndex: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long = 0L
) {
    val totalBytes: Long
        get() = if (endByte >= startByte) (endByte - startByte + 1L) else 0L

    val isComplete: Boolean
        get() = totalBytes > 0L && downloadedBytes >= totalBytes

    val nextOffsetByte: Long
        get() = (startByte + downloadedBytes).coerceAtMost(endByte + 1L)

    val progressFraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

data class MultiPartCheckpoint(
    val totalBytes: Long,
    val partCount: Int,
    val parts: List<DownloadPartState>
) {
    val totalDownloadedBytes: Long
        get() = parts.sumOf { it.downloadedBytes.coerceIn(0L, it.totalBytes) }

    val isAllComplete: Boolean
        get() = parts.isNotEmpty() && parts.all { it.isComplete }
}

data class MultiPartProgressSnapshot(
    val downloadId: String,
    val partCount: Int,
    val isMultiPart: Boolean,
    val partFractions: List<Float>
)

object MultiPartDownloadPlanner {
    const val DEFAULT_PART_COUNT = 4
    const val MAX_PART_COUNT = 8
    const val MIN_MULTIPART_BYTES = 1024L * 1024L // 1 MB threshold
    const val LARGE_FILE_500MB_BYTES = 500L * 1024L * 1024L
    const val HUGE_FILE_4GB_BYTES = 4L * 1024L * 1024L * 1024L
    const val STORAGE_SAFETY_BUFFER_BYTES = 50L * 1024L * 1024L
    const val MAX_CONCURRENT_FILES = 3
    private const val CHECKPOINT_HEADER = "GUDDI_MP_V1"

    fun shouldUseMultiPart(totalBytes: Long, supportsByteRanges: Boolean): Boolean {
        return supportsByteRanges && totalBytes >= MIN_MULTIPART_BYTES
    }

    fun recommendedPartCount(totalBytes: Long): Int {
        return when {
            totalBytes < MIN_MULTIPART_BYTES -> 1
            totalBytes < LARGE_FILE_500MB_BYTES -> DEFAULT_PART_COUNT
            totalBytes < HUGE_FILE_4GB_BYTES -> 6
            else -> MAX_PART_COUNT
        }
    }

    fun calculateRemainingRequiredBytes(
        totalBytes: Long,
        alreadyDownloadedBytes: Long,
        safetyBufferBytes: Long = STORAGE_SAFETY_BUFFER_BYTES
    ): Long {
        if (totalBytes <= 0L) return safetyBufferBytes.coerceAtLeast(0L)
        val clampedDone = alreadyDownloadedBytes.coerceIn(0L, totalBytes)
        val remaining = (totalBytes - clampedDone).coerceAtLeast(0L)
        return remaining + safetyBufferBytes.coerceAtLeast(0L)
    }

    fun createParts(
        totalBytes: Long,
        partCount: Int = DEFAULT_PART_COUNT
    ): List<DownloadPartState> {
        if (totalBytes <= 0L) return emptyList()
        val safeParts = partCount.coerceIn(1, MAX_PART_COUNT)
        if (totalBytes < safeParts) {
            return listOf(DownloadPartState(partIndex = 0, startByte = 0L, endByte = totalBytes - 1L))
        }

        val baseChunk = totalBytes / safeParts
        val remainder = totalBytes % safeParts
        val result = ArrayList<DownloadPartState>(safeParts)
        var cursor = 0L
        for (idx in 0 until safeParts) {
            val size = baseChunk + if (idx < remainder) 1L else 0L
            val end = min(cursor + size - 1L, totalBytes - 1L)
            result.add(
                DownloadPartState(
                    partIndex = idx,
                    startByte = cursor,
                    endByte = end,
                    downloadedBytes = 0L
                )
            )
            cursor = end + 1L
        }
        return result
    }

    fun parseContentRangeTotal(contentRangeHeader: String?): Long? {
        if (contentRangeHeader.isNullOrBlank()) return null
        val slashIndex = contentRangeHeader.lastIndexOf('/')
        if (slashIndex == -1 || slashIndex == contentRangeHeader.lastIndex) return null
        val totalToken = contentRangeHeader.substring(slashIndex + 1).trim()
        if (totalToken == "*") return null
        return totalToken.toLongOrNull()?.takeIf { it > 0L }
    }

    fun supportsAcceptRanges(acceptRangesHeader: String?, responseCode: Int): Boolean {
        if (responseCode == 206) return true
        return acceptRangesHeader?.trim()?.equals("bytes", ignoreCase = true) == true
    }

    fun serializeCheckpoint(checkpoint: MultiPartCheckpoint): String {
        val sb = StringBuilder()
        sb.append(CHECKPOINT_HEADER)
            .append('|')
            .append(checkpoint.totalBytes)
            .append('|')
            .append(checkpoint.partCount)
            .append('\n')
        checkpoint.parts.forEach { part ->
            sb.append(part.partIndex)
                .append(':')
                .append(part.startByte)
                .append(':')
                .append(part.endByte)
                .append(':')
                .append(part.downloadedBytes.coerceIn(0L, part.totalBytes))
                .append('\n')
        }
        return sb.toString()
    }

    fun deserializeCheckpoint(raw: String?, expectedTotalBytes: Long): MultiPartCheckpoint? {
        if (raw.isNullOrBlank() || expectedTotalBytes <= 0L) return null
        val lines = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (lines.size < 2) return null

        val headerTokens = lines[0].split('|')
        if (headerTokens.size != 3 || headerTokens[0] != CHECKPOINT_HEADER) return null
        val total = headerTokens[1].toLongOrNull() ?: return null
        val partCount = headerTokens[2].toIntOrNull() ?: return null
        if (total != expectedTotalBytes || partCount !in 1..8) return null

        val parsedParts = ArrayList<DownloadPartState>(partCount)
        for (i in 1 until lines.size) {
            val tokens = lines[i].split(':')
            if (tokens.size != 4) return null
            val idx = tokens[0].toIntOrNull() ?: return null
            val start = tokens[1].toLongOrNull() ?: return null
            val end = tokens[2].toLongOrNull() ?: return null
            val downloaded = tokens[3].toLongOrNull() ?: return null
            if (start < 0L || end < start || end >= total) return null
            val maxLen = end - start + 1L
            parsedParts.add(
                DownloadPartState(
                    partIndex = idx,
                    startByte = start,
                    endByte = end,
                    downloadedBytes = downloaded.coerceIn(0L, maxLen)
                )
            )
        }
        if (parsedParts.size != partCount) return null
        return MultiPartCheckpoint(totalBytes = total, partCount = partCount, parts = parsedParts)
    }
}
