package com.example.bhoot

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class BhootRepository(
    private val firestore: FirebaseFirestore
) {

    private fun sanitizeDocId(raw: String, prefix: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return if (cleaned.isNotEmpty()) cleaned.take(128) else "${prefix}_${System.currentTimeMillis()}"
    }

    fun observePublishedStories(): Flow<List<BhootAudioStory>> = callbackFlow {
        val listener = firestore.collection("bhoot_audio_stories")
            .whereEqualTo("isPublished", true)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    com.example.data.handleFirestoreError(err, com.example.data.OperationType.LIST, "bhoot_audio_stories")
                    trySend(sampleStories)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    parseStory(doc)
                } ?: emptyList()
                trySend(if (list.isNotEmpty()) list else sampleStories)
            }
        awaitClose { listener.remove() }
    }

    fun observeAllStoriesAdmin(): Flow<List<BhootAudioStory>> = callbackFlow {
        val listener = firestore.collection("bhoot_audio_stories")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    com.example.data.handleFirestoreError(err, com.example.data.OperationType.LIST, "bhoot_audio_stories")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    parseStory(doc)
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    fun observeArtists(): Flow<List<BhootArtist>> = callbackFlow {
        val listener = firestore.collection("bhoot_artists")
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    com.example.data.handleFirestoreError(err, com.example.data.OperationType.LIST, "bhoot_artists")
                    trySend(sampleArtists)
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    if (!doc.exists()) return@mapNotNull null
                    BhootArtist(
                        artistId = doc.getString("artistId") ?: doc.id,
                        name = doc.getString("name") ?: "",
                        imageUrl = doc.getString("imageUrl") ?: "",
                        bio = doc.getString("bio") ?: "",
                        createdAt = doc.get("createdAt") as? Timestamp,
                        updatedAt = doc.get("updatedAt") as? Timestamp
                    )
                } ?: emptyList()
                trySend(if (list.isNotEmpty()) list else sampleArtists)
            }
        awaitClose { listener.remove() }
    }

    suspend fun saveArtist(
        artistId: String,
        name: String,
        imageUrl: String,
        bio: String
    ): Result<Unit> {
        val id = sanitizeDocId(artistId, "art")
        val path = "bhoot_artists/$id"
        val ref = firestore.collection("bhoot_artists").document(id)
        return try {
            val now = FieldValue.serverTimestamp()
            val existing = ref.get().await()
            val fields = mutableMapOf<String, Any>(
                "artistId" to id,
                "name" to name.trim().take(120),
                "imageUrl" to imageUrl.trim().take(1000),
                "bio" to bio.trim().take(1000),
                "updatedAt" to now
            )
            if (existing.exists()) {
                ref.update(fields).await()
            } else {
                fields["createdAt"] = now
                ref.set(fields).await()
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteArtist(artistId: String): Result<Unit> {
        val id = sanitizeDocId(artistId, "art")
        val path = "bhoot_artists/$id"
        return try {
            firestore.collection("bhoot_artists").document(id).delete().await()
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAudioStory(
        storyId: String,
        title: String,
        synopsis: String,
        artistName: String,
        artistAvatarUrl: String,
        coverUrl: String,
        audioUrl: String,
        durationSeconds: Int,
        releaseDate: String,
        copyrightInfo: String,
        isFeatured: Boolean,
        isPublished: Boolean
    ): Result<Unit> {
        val id = sanitizeDocId(storyId, "story")
        val path = "bhoot_audio_stories/$id"
        val ref = firestore.collection("bhoot_audio_stories").document(id)
        return try {
            val now = FieldValue.serverTimestamp()
            val existing = ref.get().await()
            val fields = mutableMapOf<String, Any>(
                "storyId" to id,
                "title" to title.trim().take(200),
                "synopsis" to synopsis.trim().take(4000),
                "artistName" to artistName.trim().take(120),
                "artistAvatarUrl" to artistAvatarUrl.trim().take(1000),
                "coverUrl" to coverUrl.trim().take(1000),
                "audioUrl" to audioUrl.trim().take(1500),
                "durationSeconds" to durationSeconds.coerceIn(1, 86400),
                "releaseDate" to releaseDate.trim().take(40),
                "copyrightInfo" to copyrightInfo.trim().take(300),
                "isFeatured" to isFeatured,
                "isPublished" to isPublished,
                "updatedAt" to now
            )
            if (existing.exists()) {
                ref.update(fields).await()
            } else {
                fields["createdAt"] = now
                ref.set(fields).await()
            }
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAudioStory(storyId: String): Result<Unit> {
        val id = sanitizeDocId(storyId, "story")
        val path = "bhoot_audio_stories/$id"
        return try {
            firestore.collection("bhoot_audio_stories").document(id).delete().await()
            Result.success(Unit)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.data.handleFirestoreError(e, com.example.data.OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun detectAudioDurationSeconds(context: Context, audioUri: Uri): Int {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, audioUri)
            val timeStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()
            val ms = timeStr?.toLongOrNull() ?: 0L
            (ms / 1000).toInt().coerceAtLeast(1)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to extract audio duration", e)
            180 // default 3 min fallback
        }
    }

    private fun parseStory(doc: com.google.firebase.firestore.DocumentSnapshot): BhootAudioStory? {
        if (!doc.exists()) return null
        val title = doc.getString("title")?.trim().orEmpty()
        if (title.isBlank()) return null
        return BhootAudioStory(
            storyId = doc.getString("storyId")?.takeIf { it.isNotBlank() } ?: doc.id,
            title = title,
            synopsis = doc.getString("synopsis") ?: "",
            artistName = doc.getString("artistName") ?: "",
            artistAvatarUrl = doc.getString("artistAvatarUrl") ?: "",
            coverUrl = doc.getString("coverUrl") ?: "",
            audioUrl = doc.getString("audioUrl")?.trim() ?: "",
            durationSeconds = ((doc.get("durationSeconds") as? Number)?.toInt() ?: 180).coerceAtLeast(1),
            releaseDate = doc.getString("releaseDate") ?: "2026",
            copyrightInfo = doc.getString("copyrightInfo") ?: "© Bhoot.com & GUDDI OTT",
            isFeatured = doc.getBoolean("isFeatured") ?: false,
            isPublished = doc.getBoolean("isPublished") ?: true,
            viewCount = doc.getString("viewCount") ?: "12.5K",
            createdAt = doc.get("createdAt") as? Timestamp,
            updatedAt = doc.get("updatedAt") as? Timestamp
        )
    }

    companion object {
        private const val TAG = "BhootRepository"

        val sampleArtists = listOf(
            BhootArtist("art_1", "আর্য সেন (Arya Sen)", "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400&auto=format&fit=crop&q=80", "Master of eerie midnight narration and psychological chillers."),
            BhootArtist("art_2", "দেবাশীষ রায় (Debashis Roy)", "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400&auto=format&fit=crop&q=80", "Voice behind legendary Bengal supernatural folklore and haunted mansion mysteries."),
            BhootArtist("art_3", "সৌমিলি ঘোষ (Soumili Ghosh)", "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400&auto=format&fit=crop&q=80", "Specialist in spine-chilling audio dramas and paranormal investigations.")
        )

        val sampleStories = listOf(
            BhootAudioStory(
                storyId = "bhoot_1",
                title = "নিশিরাতের শ্মশানঘাট (Nishirater Smasanghat)",
                synopsis = "এক অমাবস্যার রাতে গ্রামের শ্মশানে গাড়ি খারাপ হয়ে যাওয়ায় যে ভয়ানক অভিজ্ঞতার মুখোমুখি হতে হয় প্রদীপ্তকে, তা আজও রক্ত হিম করে দেয়।",
                artistName = "আর্য সেন (Arya Sen)",
                artistAvatarUrl = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?w=400&auto=format&fit=crop&q=80",
                coverUrl = "https://images.unsplash.com/photo-1509198397868-475647b2a1e5?w=800&auto=format&fit=crop&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                durationSeconds = 620,
                releaseDate = "2026-12-05",
                copyrightInfo = "© Bhoot.com Official Audio Archive. Licensed for GUDDI.",
                isFeatured = true,
                isPublished = true,
                viewCount = "45.2K"
            ),
            BhootAudioStory(
                storyId = "bhoot_2",
                title = "পুরনো রাজবাড়ির রহস্যময় ছায়া (Old Palace Mystery)",
                synopsis = "মুর্শিদাবাদের তিনশো বছরের এক পরিত্যক্ত প্রাসাদে রেকর্ড করতে গিয়ে রেডিও জকি শুনলেন এমন এক কণ্ঠ যা কারোরই নয়।",
                artistName = "দেবাশীষ রায় (Debashis Roy)",
                artistAvatarUrl = "https://images.unsplash.com/photo-1507003211169-0a1dd7228f2d?w=400&auto=format&fit=crop&q=80",
                coverUrl = "https://images.unsplash.com/photo-1518709268805-4e9042af9f23?w=800&auto=format&fit=crop&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                durationSeconds = 840,
                releaseDate = "2026-12-04",
                copyrightInfo = "© Bhoot.com Official Audio Archive. Licensed for GUDDI.",
                isFeatured = true,
                isPublished = true,
                viewCount = "38.9K"
            ),
            BhootAudioStory(
                storyId = "bhoot_3",
                title = "হলুদ কম্বলের মেয়েটি (The Girl in Yellow Blanket)",
                synopsis = "কলকাতার এক বৃষ্টিভেজা ফাঁকা ট্রামে শেষ রাতে ওঠা এক রহস্যময়ী যাত্রী আর ট্রাম কন্ডাক্টরের বুক কাঁপা কথোপকথন।",
                artistName = "সৌমিলি ঘোষ (Soumili Ghosh)",
                artistAvatarUrl = "https://images.unsplash.com/photo-1517841905240-472988babdf9?w=400&auto=format&fit=crop&q=80",
                coverUrl = "https://images.unsplash.com/photo-1536440136628-849c177e76a1?w=800&auto=format&fit=crop&q=80",
                audioUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                durationSeconds = 510,
                releaseDate = "2026-12-03",
                copyrightInfo = "© Bhoot.com Official Audio Archive. Licensed for GUDDI.",
                isFeatured = false,
                isPublished = true,
                viewCount = "29.1K"
            )
        )
    }
}
