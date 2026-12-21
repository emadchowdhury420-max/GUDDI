package com.example.audio

import android.content.Context
import com.example.data.FirestoreProvider
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Shared Cloud Firestore repository for /bhoot_audio_stories and /bhoot_artists.
 * - Normal users read published stories and narrators with zero login required.
 * - Admin CRUD enforces schema parity with firestore.rules and preserves createdAt on updates.
 */
class BhootAudioRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(FirestoreProvider.getDatabase(context))

    fun observePublishedStories(): Flow<List<BhootAudioStory>> {
        return db.collection(COLLECTION_STORIES)
            .whereEqualTo("isPublished", true)
            .snapshots(com.google.firebase.firestore.MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { docToStory(it) }
                    .sortedWith(
                        compareByDescending<BhootAudioStory> { it.isFeatured }
                            .thenByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                    )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException } ?: error
                handleFirestoreError(firestoreErr, OperationType.LIST, COLLECTION_STORIES)
                emit(emptyList())
            }
    }

    fun observeAllStoriesForAdmin(): Flow<List<BhootAudioStory>> {
        return db.collection(COLLECTION_STORIES)
            .snapshots(com.google.firebase.firestore.MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { docToStory(it) }
                    .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException } ?: error
                handleFirestoreError(firestoreErr, OperationType.LIST, COLLECTION_STORIES)
                emit(emptyList())
            }
    }

    fun observeArtists(): Flow<List<BhootArtist>> {
        return db.collection(COLLECTION_ARTISTS)
            .snapshots(com.google.firebase.firestore.MetadataChanges.EXCLUDE)
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { docToArtist(it) }
                    .sortedBy { it.name.lowercase() }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                val firestoreErr = generateSequence(error) { it.cause }
                    .firstOrNull { it is FirebaseFirestoreException } ?: error
                handleFirestoreError(firestoreErr, OperationType.LIST, COLLECTION_ARTISTS)
                emit(emptyList())
            }
    }

    suspend fun saveStory(story: BhootAudioStory): Result<BhootAudioStory> {
        val cleanTitle = story.title.trim()
        val cleanAudioUrl = story.audioUrl.trim()
        if (cleanTitle.isEmpty() || cleanTitle.length > 200) {
            return Result.failure(IllegalArgumentException("Story title must be 1–200 characters."))
        }
        if (!BhootAudioHelper.isValidStreamUrl(cleanAudioUrl)) {
            return Result.failure(IllegalArgumentException("Audio URL must be a valid https:// or http:// stream link."))
        }
        val finalId = story.storyId.trim().takeIf { BhootAudioHelper.isValidFirestoreId(it) }
            ?: BhootAudioHelper.generateId("story", cleanTitle)

        val isExisting = story.storyId.isNotBlank()
        val path = "$COLLECTION_STORIES/$finalId"
        return try {
            val docRef = db.collection(COLLECTION_STORIES).document(finalId)
            val payload = hashMapOf<String, Any?>(
                "storyId" to finalId,
                "title" to cleanTitle,
                "synopsis" to story.synopsis.trim().take(3000),
                "artistName" to story.artistName.trim().take(160),
                "artistAvatarUrl" to story.artistAvatarUrl.trim().take(1500),
                "coverUrl" to story.coverUrl.trim().take(1500),
                "audioUrl" to cleanAudioUrl.take(2000),
                "durationSeconds" to story.durationSeconds.coerceIn(0, 86400),
                "releaseDate" to story.releaseDate.trim().take(40),
                "copyrightInfo" to story.copyrightInfo.trim().ifBlank { "© Bhoot.com & GUDDI" }.take(300),
                "isFeatured" to story.isFeatured,
                "isPublished" to story.isPublished,
                "viewCount" to story.viewCount.trim().take(40),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isExisting) {
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) {
                    docRef.update(payload.filterValues { it != null }).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(payload.filterValues { it != null }).await()
                }
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload.filterValues { it != null }).await()
            }
            Result.success(story.copy(storyId = finalId, title = cleanTitle, audioUrl = cleanAudioUrl))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePublishStory(story: BhootAudioStory): Result<Unit> {
        if (!BhootAudioHelper.isValidFirestoreId(story.storyId)) {
            return Result.failure(IllegalArgumentException("Invalid story ID."))
        }
        val path = "$COLLECTION_STORIES/${story.storyId}"
        return try {
            db.collection(COLLECTION_STORIES).document(story.storyId)
                .update(
                    mapOf(
                        "isPublished" to !story.isPublished,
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

    suspend fun deleteStory(storyId: String): Result<Unit> {
        if (!BhootAudioHelper.isValidFirestoreId(storyId)) {
            return Result.failure(IllegalArgumentException("Invalid story ID."))
        }
        val path = "$COLLECTION_STORIES/$storyId"
        return try {
            db.collection(COLLECTION_STORIES).document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveArtist(artist: BhootArtist): Result<BhootArtist> {
        val cleanName = artist.name.trim()
        if (cleanName.isEmpty() || cleanName.length > 160) {
            return Result.failure(IllegalArgumentException("Narrator name must be 1–160 characters."))
        }
        val finalId = artist.artistId.trim().takeIf { BhootAudioHelper.isValidFirestoreId(it) }
            ?: BhootAudioHelper.generateId("artist", cleanName)
        val isExisting = artist.artistId.isNotBlank()
        val path = "$COLLECTION_ARTISTS/$finalId"
        return try {
            val docRef = db.collection(COLLECTION_ARTISTS).document(finalId)
            val payload = hashMapOf<String, Any?>(
                "artistId" to finalId,
                "name" to cleanName,
                "imageUrl" to artist.imageUrl.trim().take(1500),
                "bio" to artist.bio.trim().take(2000),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isExisting) {
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) {
                    docRef.update(payload.filterValues { it != null }).await()
                } else {
                    payload["createdAt"] = FieldValue.serverTimestamp()
                    docRef.set(payload.filterValues { it != null }).await()
                }
            } else {
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload.filterValues { it != null }).await()
            }
            Result.success(artist.copy(artistId = finalId, name = cleanName))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isExisting) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteArtist(artistId: String): Result<Unit> {
        if (!BhootAudioHelper.isValidFirestoreId(artistId)) {
            return Result.failure(IllegalArgumentException("Invalid narrator ID."))
        }
        val path = "$COLLECTION_ARTISTS/$artistId"
        return try {
            db.collection(COLLECTION_ARTISTS).document(artistId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val COLLECTION_STORIES = "bhoot_audio_stories"
        const val COLLECTION_ARTISTS = "bhoot_artists"

        fun docToStory(doc: DocumentSnapshot): BhootAudioStory? {
            if (!doc.exists()) return null
            val data = doc.data ?: return null
            val title = (data["title"] as? String)?.trim().orEmpty()
            val audioUrl = (data["audioUrl"] as? String)?.trim().orEmpty()
            if (title.isEmpty() || audioUrl.isEmpty()) return null
            return BhootAudioStory(
                storyId = (data["storyId"] as? String)?.ifBlank { doc.id } ?: doc.id,
                title = title,
                synopsis = (data["synopsis"] as? String).orEmpty(),
                artistName = (data["artistName"] as? String).orEmpty(),
                artistAvatarUrl = (data["artistAvatarUrl"] as? String).orEmpty(),
                coverUrl = (data["coverUrl"] as? String).orEmpty(),
                audioUrl = audioUrl,
                durationSeconds = (data["durationSeconds"] as? Number)?.toInt() ?: 0,
                releaseDate = (data["releaseDate"] as? String).orEmpty(),
                copyrightInfo = (data["copyrightInfo"] as? String)?.ifBlank { "© Bhoot.com & GUDDI" }
                    ?: "© Bhoot.com & GUDDI",
                isFeatured = (data["isFeatured"] as? Boolean) ?: false,
                isPublished = (data["isPublished"] as? Boolean) ?: false,
                viewCount = (data["viewCount"] as? String).orEmpty(),
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }

        fun docToArtist(doc: DocumentSnapshot): BhootArtist? {
            if (!doc.exists()) return null
            val data = doc.data ?: return null
            val name = (data["name"] as? String)?.trim().orEmpty()
            if (name.isEmpty()) return null
            return BhootArtist(
                artistId = (data["artistId"] as? String)?.ifBlank { doc.id } ?: doc.id,
                name = name,
                imageUrl = (data["imageUrl"] as? String).orEmpty(),
                bio = (data["bio"] as? String).orEmpty(),
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }
}
