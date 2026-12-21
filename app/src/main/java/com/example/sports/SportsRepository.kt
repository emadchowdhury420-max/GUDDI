package com.example.sports

import android.content.Context
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Shared Cloud Firestore repository for /sports_matches and /sports_highlights.
 * - Normal users read visible matches & highlights with ZERO login required.
 * - Owner/Admin CRUD validates URLs, multi-server priority items, and preserves createdAt on updates.
 */
class SportsRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    fun observeVisibleMatches(): Flow<List<SportsMatch>> {
        return db.collection(COLLECTION_MATCHES)
            .whereEqualTo("isVisible", true)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToMatch(it) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException } ?: error
                handleFirestoreError(firestoreErr, OperationType.LIST, COLLECTION_MATCHES)
                emit(emptyList())
            }
    }

    fun observeAllMatchesForAdmin(): Flow<List<SportsMatch>> {
        return db.collection(COLLECTION_MATCHES)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { docToMatch(it) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: it.startTimeEpochMs }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException } ?: error
                handleFirestoreError(firestoreErr, OperationType.LIST, COLLECTION_MATCHES)
                emit(emptyList())
            }
    }

    fun observeVisibleHighlights(): Flow<List<SportsHighlight>> {
        return db.collection(COLLECTION_HIGHLIGHTS)
            .whereEqualTo("isVisible", true)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents.mapNotNull { docToHighlight(it) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException } ?: error
                handleFirestoreError(firestoreErr, OperationType.LIST, COLLECTION_HIGHLIGHTS)
                emit(emptyList())
            }
    }

    fun observeAllHighlightsForAdmin(): Flow<List<SportsHighlight>> {
        return db.collection(COLLECTION_HIGHLIGHTS)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { docToHighlight(it) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException } ?: error
                handleFirestoreError(firestoreErr, OperationType.LIST, COLLECTION_HIGHLIGHTS)
                emit(emptyList())
            }
    }

    suspend fun saveMatch(match: SportsMatch): Result<SportsMatch> {
        val cleanTournament = match.tournamentName.trim()
        val cleanTeamA = match.teamAName.trim()
        val cleanTeamB = match.teamBName.trim()
        val cleanStreamUrl = match.liveStreamUrl.trim()
        val cleanLogoA = match.teamALogoUrl.trim()
        val cleanLogoB = match.teamBLogoUrl.trim()
        val cleanBanner = match.matchBannerUrl.trim()

        if (cleanTournament.isEmpty() || cleanTournament.length > 160) {
            return Result.failure(IllegalArgumentException("Tournament name must be 1–160 characters."))
        }
        if (cleanTeamA.isEmpty() || cleanTeamA.length > 100 || cleanTeamB.isEmpty() || cleanTeamB.length > 100) {
            return Result.failure(IllegalArgumentException("Both team names are required (1–100 characters each)."))
        }
        if (!SportsHelper.isValidOptionalUrl(cleanStreamUrl)) {
            return Result.failure(IllegalArgumentException("Primary live stream URL must start with https:// or http://."))
        }
        if (!SportsHelper.isValidOptionalUrl(cleanLogoA) || !SportsHelper.isValidOptionalUrl(cleanLogoB) || !SportsHelper.isValidOptionalUrl(cleanBanner)) {
            return Result.failure(IllegalArgumentException("Logo and banner URLs must start with https:// or http://."))
        }

        val cleanedServers = match.streamServers
            .take(10)
            .mapIndexedNotNull { idx, srv ->
                val url = srv.url.trim()
                val label = srv.label.trim().ifBlank { "Server ${idx + 1}" }.take(100)
                if (!SportsHelper.isValidMediaUrl(url)) return@mapIndexedNotNull null
                if (srv.sourceTypeEnum == StreamSourceType.EMBED && !SportsHelper.isValidEmbedUrl(url)) {
                    return Result.failure(IllegalArgumentException("Authorized embed server '$label' must use https://."))
                }
                val sid = srv.serverId.trim().takeIf { SportsHelper.isValidFirestoreId(it) }
                    ?: "srv_${idx + 1}_${System.currentTimeMillis() % 10_000L}"
                mapOf(
                    "serverId" to sid.take(80),
                    "label" to label,
                    "url" to url.take(2000),
                    "sourceType" to srv.sourceTypeEnum.name,
                    "priority" to srv.priority.coerceIn(1, 100),
                    "isEnabled" to srv.isEnabled,
                    "embedAllowed" to srv.embedAllowed
                )
            }

        // Sync primary legacy field from highest-priority enabled server if empty
        val effectivePrimaryUrl = cleanStreamUrl.ifBlank {
            match.streamServers
                .filter { it.isEnabled && SportsHelper.isValidMediaUrl(it.url) }
                .minByOrNull { it.priority }?.url?.trim().orEmpty()
        }
        val effectivePrimaryLabel = match.streamSourceLabel.trim().ifBlank {
            match.streamServers
                .filter { it.isEnabled && SportsHelper.isValidMediaUrl(it.url) }
                .minByOrNull { it.priority }?.label?.trim().orEmpty()
        }

        val finalId = match.matchId.trim().takeIf { SportsHelper.isValidFirestoreId(it) }
            ?: SportsHelper.generateId("match", "${cleanTeamA}_vs_${cleanTeamB}")
        val isExisting = match.matchId.isNotBlank()
        val path = "$COLLECTION_MATCHES/$finalId"

        return try {
            val docRef = db.collection(COLLECTION_MATCHES).document(finalId)
            val payload = hashMapOf<String, Any?>(
                "matchId" to finalId,
                "sport" to match.categoryEnum.name,
                "tournamentName" to cleanTournament,
                "teamAName" to cleanTeamA,
                "teamALogoUrl" to cleanLogoA.take(1500),
                "teamBName" to cleanTeamB,
                "teamBLogoUrl" to cleanLogoB.take(1500),
                "scoreText" to match.scoreText.trim().take(80),
                "status" to match.storedStatusEnum.name,
                "startTimeEpochMs" to match.startTimeEpochMs.coerceAtLeast(0L),
                "endTimeEpochMs" to match.endTimeEpochMs?.takeIf { it > 0L },
                "venue" to match.venue.trim().take(160),
                "matchBannerUrl" to cleanBanner.take(1500),
                "liveStreamUrl" to effectivePrimaryUrl.take(2000),
                "streamSourceLabel" to effectivePrimaryLabel.take(120),
                "streamServers" to cleanedServers,
                "isVisible" to match.isVisible,
                "isFeatured" to match.isFeatured,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isExisting) {
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(payload.filterValues { it != null }).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(payload.filterValues { it != null }).await()
                }
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload.filterValues { it != null }).await()
            }
            Result.success(match.copy(matchId = finalId, tournamentName = cleanTournament, teamAName = cleanTeamA, teamBName = cleanTeamB))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMatchVisibility(match: SportsMatch): Result<Unit> {
        if (!SportsHelper.isValidFirestoreId(match.matchId)) {
            return Result.failure(IllegalArgumentException("Invalid match ID."))
        }
        val path = "$COLLECTION_MATCHES/${match.matchId}"
        return try {
            db.collection(COLLECTION_MATCHES).document(match.matchId)
                .update(
                    mapOf(
                        "isVisible" to !match.isVisible,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateMatchStatus(match: SportsMatch, newStatus: MatchStatus): Result<Unit> {
        if (!SportsHelper.isValidFirestoreId(match.matchId)) {
            return Result.failure(IllegalArgumentException("Invalid match ID."))
        }
        val path = "$COLLECTION_MATCHES/${match.matchId}"
        return try {
            db.collection(COLLECTION_MATCHES).document(match.matchId)
                .update(
                    mapOf(
                        "status" to newStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMatch(matchId: String): Result<Unit> {
        if (!SportsHelper.isValidFirestoreId(matchId)) {
            return Result.failure(IllegalArgumentException("Invalid match ID."))
        }
        val path = "$COLLECTION_MATCHES/$matchId"
        return try {
            db.collection(COLLECTION_MATCHES).document(matchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveHighlight(highlight: SportsHighlight): Result<SportsHighlight> {
        val cleanTitle = highlight.title.trim()
        val cleanVideoUrl = highlight.videoUrl.trim()
        val cleanThumb = highlight.thumbnailUrl.trim()

        if (cleanTitle.isEmpty() || cleanTitle.length > 200) {
            return Result.failure(IllegalArgumentException("Highlight title must be 1–200 characters."))
        }
        if (!SportsHelper.isValidMediaUrl(cleanVideoUrl)) {
            return Result.failure(IllegalArgumentException("Authorized video URL must start with https:// or http://."))
        }
        if (highlight.sourceTypeEnum == StreamSourceType.EMBED && !SportsHelper.isValidEmbedUrl(cleanVideoUrl)) {
            return Result.failure(IllegalArgumentException("Authorized embedded highlight URL must use https://."))
        }
        if (!SportsHelper.isValidOptionalUrl(cleanThumb)) {
            return Result.failure(IllegalArgumentException("Thumbnail URL must start with https:// or http://."))
        }

        val finalId = highlight.highlightId.trim().takeIf { SportsHelper.isValidFirestoreId(it) }
            ?: SportsHelper.generateId("hl", cleanTitle)
        val isExisting = highlight.highlightId.isNotBlank()
        val path = "$COLLECTION_HIGHLIGHTS/$finalId"

        return try {
            val docRef = db.collection(COLLECTION_HIGHLIGHTS).document(finalId)
            val payload = hashMapOf<String, Any?>(
                "highlightId" to finalId,
                "sport" to highlight.categoryEnum.name,
                "title" to cleanTitle,
                "tournamentName" to highlight.tournamentName.trim().take(160),
                "matchId" to highlight.matchId.trim().take(128),
                "thumbnailUrl" to cleanThumb.take(1500),
                "videoUrl" to cleanVideoUrl.take(2000),
                "sourceType" to highlight.sourceTypeEnum.name,
                "embedAllowed" to highlight.embedAllowed,
                "durationSeconds" to highlight.durationSeconds.coerceIn(0, 86400),
                "releaseDate" to highlight.releaseDate.trim().take(40),
                "sourceLabel" to highlight.sourceLabel.trim().take(120),
                "isVisible" to highlight.isVisible,
                "isFeatured" to highlight.isFeatured,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isExisting) {
                val snap = docRef.get().await()
                if (snap.exists()) {
                    docRef.update(payload.filterValues { it != null }).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(payload.filterValues { it != null }).await()
                }
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload.filterValues { it != null }).await()
            }
            Result.success(highlight.copy(highlightId = finalId, title = cleanTitle, videoUrl = cleanVideoUrl))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleHighlightVisibility(highlight: SportsHighlight): Result<Unit> {
        if (!SportsHelper.isValidFirestoreId(highlight.highlightId)) {
            return Result.failure(IllegalArgumentException("Invalid highlight ID."))
        }
        val path = "$COLLECTION_HIGHLIGHTS/${highlight.highlightId}"
        return try {
            db.collection(COLLECTION_HIGHLIGHTS).document(highlight.highlightId)
                .update(
                    mapOf(
                        "isVisible" to !highlight.isVisible,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteHighlight(highlightId: String): Result<Unit> {
        if (!SportsHelper.isValidFirestoreId(highlightId)) {
            return Result.failure(IllegalArgumentException("Invalid highlight ID."))
        }
        val path = "$COLLECTION_HIGHLIGHTS/$highlightId"
        return try {
            db.collection(COLLECTION_HIGHLIGHTS).document(highlightId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_MATCHES = "sports_matches"
        const val COLLECTION_HIGHLIGHTS = "sports_highlights"

        @Suppress("UNCHECKED_CAST")
        fun docToMatch(doc: DocumentSnapshot): SportsMatch? {
            if (!doc.exists()) return null
            val data = doc.data ?: return null
            val teamA = (data["teamAName"] as? String)?.trim().orEmpty()
            val teamB = (data["teamBName"] as? String)?.trim().orEmpty()
            if (teamA.isEmpty() || teamB.isEmpty()) return null

            val rawServers = data["streamServers"] as? List<*>
            val parsedServers = rawServers?.mapIndexedNotNull { idx, entry ->
                val map = entry as? Map<String, Any?> ?: return@mapIndexedNotNull null
                val url = (map["url"] as? String)?.trim().orEmpty()
                if (url.isEmpty()) return@mapIndexedNotNull null
                SportsStreamServer(
                    serverId = (map["serverId"] as? String)?.ifBlank { "srv_${idx + 1}" } ?: "srv_${idx + 1}",
                    label = (map["label"] as? String)?.ifBlank { "Server ${idx + 1}" } ?: "Server ${idx + 1}",
                    url = url,
                    sourceType = (map["sourceType"] as? String)?.ifBlank { StreamSourceType.DIRECT.name }
                        ?: StreamSourceType.DIRECT.name,
                    priority = ((map["priority"] as? Number)?.toInt() ?: (idx + 1)).coerceIn(1, 100),
                    isEnabled = (map["isEnabled"] as? Boolean) ?: true,
                    embedAllowed = (map["embedAllowed"] as? Boolean) ?: true
                )
            } ?: emptyList()

            return SportsMatch(
                matchId = (data["matchId"] as? String)?.ifBlank { doc.id } ?: doc.id,
                sport = (data["sport"] as? String).orEmpty().ifBlank { SportCategory.FOOTBALL.name },
                tournamentName = (data["tournamentName"] as? String).orEmpty(),
                teamAName = teamA,
                teamALogoUrl = (data["teamALogoUrl"] as? String).orEmpty(),
                teamBName = teamB,
                teamBLogoUrl = (data["teamBLogoUrl"] as? String).orEmpty(),
                scoreText = (data["scoreText"] as? String).orEmpty(),
                status = (data["status"] as? String).orEmpty().ifBlank { MatchStatus.UPCOMING.name },
                startTimeEpochMs = (data["startTimeEpochMs"] as? Number)?.toLong() ?: 0L,
                endTimeEpochMs = (data["endTimeEpochMs"] as? Number)?.toLong(),
                venue = (data["venue"] as? String).orEmpty(),
                matchBannerUrl = (data["matchBannerUrl"] as? String).orEmpty(),
                liveStreamUrl = (data["liveStreamUrl"] as? String).orEmpty(),
                streamSourceLabel = (data["streamSourceLabel"] as? String).orEmpty(),
                streamServers = parsedServers,
                isVisible = (data["isVisible"] as? Boolean) ?: true,
                isFeatured = (data["isFeatured"] as? Boolean) ?: false,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }

        fun docToHighlight(doc: DocumentSnapshot): SportsHighlight? {
            if (!doc.exists()) return null
            val data = doc.data ?: return null
            val title = (data["title"] as? String)?.trim().orEmpty()
            val videoUrl = (data["videoUrl"] as? String)?.trim().orEmpty()
            if (title.isEmpty() || videoUrl.isEmpty()) return null
            return SportsHighlight(
                highlightId = (data["highlightId"] as? String)?.ifBlank { doc.id } ?: doc.id,
                sport = (data["sport"] as? String).orEmpty().ifBlank { SportCategory.FOOTBALL.name },
                title = title,
                tournamentName = (data["tournamentName"] as? String).orEmpty(),
                matchId = (data["matchId"] as? String).orEmpty(),
                thumbnailUrl = (data["thumbnailUrl"] as? String).orEmpty(),
                videoUrl = videoUrl,
                sourceType = (data["sourceType"] as? String).orEmpty().ifBlank { StreamSourceType.DIRECT.name },
                embedAllowed = (data["embedAllowed"] as? Boolean) ?: true,
                durationSeconds = (data["durationSeconds"] as? Number)?.toInt() ?: 0,
                releaseDate = (data["releaseDate"] as? String).orEmpty(),
                sourceLabel = (data["sourceLabel"] as? String).orEmpty(),
                isVisible = (data["isVisible"] as? Boolean) ?: true,
                isFeatured = (data["isFeatured"] as? Boolean) ?: false,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}
