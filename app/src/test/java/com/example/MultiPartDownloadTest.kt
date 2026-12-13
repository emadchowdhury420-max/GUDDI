package com.example

import com.example.downloads.DownloadPartState
import com.example.downloads.MultiPartCheckpoint
import com.example.downloads.MultiPartDownloadPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiPartDownloadTest {

    @Test
    fun `shouldUseMultiPart requires byte ranges and at least 1 MB file size`() {
        assertFalse(MultiPartDownloadPlanner.shouldUseMultiPart(0L, true))
        assertFalse(MultiPartDownloadPlanner.shouldUseMultiPart(1024L * 1024L - 1L, true))
        assertFalse(MultiPartDownloadPlanner.shouldUseMultiPart(10L * 1024L * 1024L, false))
        assertTrue(MultiPartDownloadPlanner.shouldUseMultiPart(1024L * 1024L, true))
        assertTrue(MultiPartDownloadPlanner.shouldUseMultiPart(500L * 1024L * 1024L, true))
    }

    @Test
    fun `createParts splits even and uneven sizes into exact contiguous disjoint ranges`() {
        val total = 10_000_003L // Not divisible by 4
        val parts = MultiPartDownloadPlanner.createParts(total, MultiPartDownloadPlanner.DEFAULT_PART_COUNT)

        assertEquals(4, parts.size)
        assertEquals(0L, parts.first().startByte)
        assertEquals(total - 1L, parts.last().endByte)
        assertEquals(total, parts.sumOf { it.totalBytes })

        for (i in 0 until parts.lastIndex) {
            assertEquals(parts[i].endByte + 1L, parts[i + 1].startByte)
            assertTrue(parts[i].totalBytes > 0L)
        }
    }

    @Test
    fun `createParts handles zero and tiny files safely`() {
        assertTrue(MultiPartDownloadPlanner.createParts(0L).isEmpty())

        val tinyParts = MultiPartDownloadPlanner.createParts(3L, 4)
        assertEquals(1, tinyParts.size)
        assertEquals(0L, tinyParts[0].startByte)
        assertEquals(2L, tinyParts[0].endByte)
        assertEquals(3L, tinyParts[0].totalBytes)
    }

    @Test
    fun `parseContentRangeTotal and supportsAcceptRanges parse standard HTTP headers`() {
        assertEquals(10485760L, MultiPartDownloadPlanner.parseContentRangeTotal("bytes 0-0/10485760"))
        assertEquals(512000L, MultiPartDownloadPlanner.parseContentRangeTotal("bytes 100-199/512000"))
        assertNull(MultiPartDownloadPlanner.parseContentRangeTotal("bytes 0-0/*"))
        assertNull(MultiPartDownloadPlanner.parseContentRangeTotal(null))
        assertNull(MultiPartDownloadPlanner.parseContentRangeTotal("invalid"))

        assertTrue(MultiPartDownloadPlanner.supportsAcceptRanges("bytes", 200))
        assertTrue(MultiPartDownloadPlanner.supportsAcceptRanges(" BYTES ", 200))
        assertTrue(MultiPartDownloadPlanner.supportsAcceptRanges(null, 206))
        assertFalse(MultiPartDownloadPlanner.supportsAcceptRanges("none", 200))
        assertFalse(MultiPartDownloadPlanner.supportsAcceptRanges(null, 200))
    }

    @Test
    fun `checkpoint serialization round-trips pause and resume offsets accurately`() {
        val total = 4_000_000L
        val parts = MultiPartDownloadPlanner.createParts(total, 4).mapIndexed { index, part ->
            when (index) {
                0 -> part.copy(downloadedBytes = part.totalBytes) // completed part
                1 -> part.copy(downloadedBytes = 250_000L)       // partially downloaded
                else -> part
            }
        }
        val checkpoint = MultiPartCheckpoint(
            totalBytes = total,
            partCount = 4,
            parts = parts
        )

        val serialized = MultiPartDownloadPlanner.serializeCheckpoint(checkpoint)
        val restored = MultiPartDownloadPlanner.deserializeCheckpoint(serialized, total)

        assertNotNull(restored)
        restored!!
        assertEquals(total, restored.totalBytes)
        assertEquals(4, restored.partCount)
        assertTrue(restored.parts[0].isComplete)
        assertFalse(restored.parts[1].isComplete)
        assertEquals(restored.parts[1].startByte + 250_000L, restored.parts[1].nextOffsetByte)
        assertEquals(1_250_000L, restored.totalDownloadedBytes)
        assertFalse(restored.isAllComplete)

        // Mismatched totalBytes or corrupted header is rejected cleanly
        assertNull(MultiPartDownloadPlanner.deserializeCheckpoint(serialized, total + 1L))
        assertNull(MultiPartDownloadPlanner.deserializeCheckpoint("BAD_HEADER|4000000|4\n", total))
    }

    @Test
    fun `DownloadPartState clamps invalid or completed fractions cleanly`() {
        val part = DownloadPartState(partIndex = 0, startByte = 100L, endByte = 199L, downloadedBytes = 50L)
        assertEquals(100L, part.totalBytes)
        assertEquals(150L, part.nextOffsetByte)
        assertEquals(0.5f, part.progressFraction, 0.0001f)
        assertFalse(part.isComplete)
    }

    @Test
    fun `recommendedPartCount scales adaptively from 4 to 8 parts for 1GB to 15GB movies`() {
        assertEquals(1, MultiPartDownloadPlanner.recommendedPartCount(512L * 1024L)) // 512 KB
        assertEquals(4, MultiPartDownloadPlanner.recommendedPartCount(250L * 1024L * 1024L)) // 250 MB
        assertEquals(6, MultiPartDownloadPlanner.recommendedPartCount(1L * 1024L * 1024L * 1024L)) // 1 GB
        assertEquals(6, MultiPartDownloadPlanner.recommendedPartCount(3L * 1024L * 1024L * 1024L)) // 3 GB
        assertEquals(8, MultiPartDownloadPlanner.recommendedPartCount(5L * 1024L * 1024L * 1024L)) // 5 GB
        assertEquals(8, MultiPartDownloadPlanner.recommendedPartCount(7L * 1024L * 1024L * 1024L)) // 7 GB
        assertEquals(8, MultiPartDownloadPlanner.recommendedPartCount(15L * 1024L * 1024L * 1024L)) // 15 GB
    }

    @Test
    fun `multi-GB range planning for 15GB file preserves exact 64-bit byte offsets without overflow`() {
        val fifteenGb = 15L * 1024L * 1024L * 1024L + 7L // ~15 GB odd byte total
        val partCount = MultiPartDownloadPlanner.recommendedPartCount(fifteenGb)
        assertEquals(8, partCount)

        val parts = MultiPartDownloadPlanner.createParts(fifteenGb, partCount)
        assertEquals(8, parts.size)
        assertEquals(0L, parts.first().startByte)
        assertEquals(fifteenGb - 1L, parts.last().endByte)
        assertEquals(fifteenGb, parts.sumOf { it.totalBytes })

        for (i in 0 until parts.lastIndex) {
            assertEquals(parts[i].endByte + 1L, parts[i + 1].startByte)
            assertTrue(parts[i].endByte > 0L)
        }

        val resumedCheckpoint = MultiPartCheckpoint(
            totalBytes = fifteenGb,
            partCount = 8,
            parts = parts.mapIndexed { idx, p ->
                if (idx == 0) p.copy(downloadedBytes = p.totalBytes)
                else if (idx == 7) p.copy(downloadedBytes = 123_456_789L)
                else p
            }
        )
        val restored = MultiPartDownloadPlanner.deserializeCheckpoint(
            MultiPartDownloadPlanner.serializeCheckpoint(resumedCheckpoint),
            fifteenGb
        )
        assertNotNull(restored)
        assertEquals(fifteenGb, restored!!.totalBytes)
        assertEquals(8, restored.partCount)
        assertTrue(restored.parts[0].isComplete)
        assertEquals(parts[7].startByte + 123_456_789L, restored.parts[7].nextOffsetByte)
    }

    @Test
    fun `calculateRemainingRequiredBytes accounts for already downloaded chunks plus safety buffer`() {
        val sevenGb = 7L * 1024L * 1024L * 1024L
        val twoGb = 2L * 1024L * 1024L * 1024L
        val buffer = 50L * 1024L * 1024L

        assertEquals(sevenGb + buffer, MultiPartDownloadPlanner.calculateRemainingRequiredBytes(sevenGb, 0L, buffer))
        assertEquals((sevenGb - twoGb) + buffer, MultiPartDownloadPlanner.calculateRemainingRequiredBytes(sevenGb, twoGb, buffer))
        assertEquals(buffer, MultiPartDownloadPlanner.calculateRemainingRequiredBytes(sevenGb, sevenGb, buffer))
    }

    @Test
    fun `VideoPlayerUrlValidator allows MediaStore Phone Storage URIs for offline playback and blocks traversal`() {
        assertTrue(com.example.player.VideoPlayerUrlValidator.isSafeMediaStoreUri("content://media/external/downloads/1042"))
        assertTrue(com.example.player.VideoPlayerUrlValidator.isSafeMediaStoreUri("content://media/external_primary/downloads/999"))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isSafeMediaStoreUri("content://media/external/../secret/1"))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isSafeMediaStoreUri("file:///sdcard/Download/movie.mp4"))
        assertFalse(com.example.player.VideoPlayerUrlValidator.isSafeMediaStoreUri("content://other.provider/file/1"))
        // Remote stream validator continues rejecting content:// schemes
        assertFalse(com.example.player.VideoPlayerUrlValidator.isValidRemoteStreamUrl("content://media/external/downloads/1042"))
    }
}
