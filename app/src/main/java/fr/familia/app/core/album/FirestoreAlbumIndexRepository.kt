package fr.familia.app.core.album

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.YearMonth

/**
 * `albums` and `albumPhotos` (Albums v2, récit 130). Every query names who sees what it reads,
 * so the rules can prove it: `visibility == 'family'`, or `visibility == 'trip'` with
 * `readerIds array-contains` me (a trip, an event « pour quelques membres »).
 */
class FirestoreAlbumIndexRepository(private val db: FamilyRoot) : AlbumIndexRepository {

    override fun observeAlbums(memberId: String): Flow<List<IndexedAlbum>> {
        val albums = db.collection(ALBUMS)
        val family = albums.whereEqualTo(VISIBILITY, FAMILY).orderBy(MONTH, Query.Direction.DESCENDING)
        val mine = albums.whereEqualTo(VISIBILITY, READERS).whereArrayContains(READER_IDS, memberId)
            .orderBy(MONTH, Query.Direction.DESCENDING)
        return combine(listen(family), listen(mine)) { a, b -> (a + b).distinctBy { it.key } }
    }

    override fun observeAlbum(albumKey: String): Flow<IndexedAlbum?> = callbackFlow {
        val registration = db.collection(ALBUMS).document(albumKey).meteredListener("FirestoreAlbumIndexRepository:34") { snapshot, error ->
            when {
                // Not mine to see (any more): as if it were gone.
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(null)
                error != null -> close(error)
                else -> trySend(snapshot?.takeIf { it.exists() }?.toAlbum())
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun photoPage(album: IndexedAlbum, memberId: String, after: Any?, size: Int): AlbumPhotoPage {
        var query = db.collection(ALBUM_PHOTOS).whereEqualTo(ALBUM_KEY, album.key)
        query = if (album.restricted) {
            query.whereArrayContains(READER_IDS, memberId).whereEqualTo(VISIBILITY, READERS)
        } else {
            query.whereEqualTo(VISIBILITY, FAMILY)
        }
        query = query.orderBy(SHOT_AT, Query.Direction.DESCENDING).limit(size.toLong())
        (after as? DocumentSnapshot)?.let { query = query.startAfter(it) }
        val docs = query.get().metered("FirestoreAlbumIndexRepository:54").await().documents
        return AlbumPhotoPage(docs.mapNotNull { it.toPhoto() }, docs.lastOrNull()?.takeIf { docs.size >= size })
    }

    override suspend fun movePhotos(moves: Map<String, String>, memberId: String) {
        if (moves.isEmpty()) return
        // Firestore takes 500 writes at most in one batch; a selection stays far below.
        moves.entries.chunked(BATCH_MAX).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (key, albumKey) ->
                batch.update(
                    db.collection(ALBUM_PHOTOS).document(key),
                    mapOf(ALBUM_KEY to albumKey, "movedBy" to memberId, "movedAt" to FieldValue.serverTimestamp()),
                )
            }
            batch.commit().await()
        }
    }

    override suspend fun createAlbum(title: String, memberId: String, today: LocalDate): String {
        val ref = db.collection(ALBUMS).document("custom:" + db.collection(ALBUMS).document().id)
        val day = today.toString()
        // Not awaited: offline it waits in the queue, and the photos moved into it right after
        // follow it there, in the same order, so the rules find the album first.
        ref.set(
            mapOf(
                "kind" to "custom",
                "refId" to ref.id.substringAfter(':'),
                "title" to title.trim(),
                "date" to day,
                MONTH to day.take(7),
                "photoCount" to 0,
                VISIBILITY to FAMILY,
                "movable" to true,
                "creatorId" to memberId,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        )
        return ref.id
    }

    override suspend fun renameAlbum(albumKey: String, title: String) {
        db.collection(ALBUMS).document(albumKey).update("title", title.trim()).await()
    }

    override suspend fun setCover(albumKey: String, photoKey: String?) {
        db.collection(ALBUMS).document(albumKey).update("coverPhotoKey", photoKey ?: FieldValue.delete()).await()
    }

    override suspend fun deleteAlbum(albumKey: String) {
        db.collection(ALBUMS).document(albumKey).delete().await()
    }

    override suspend fun deletePhotos(photos: List<IndexedPhoto>) {
        photos.filter { it.source.removable }.chunked(BATCH_MAX).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { photo ->
                val ref = if (photo.source == PhotoSource.Post) db.collection(ALBUM_PHOTOS).document(photo.key) else db.document(photo.sourcePath)
                batch.delete(ref)
            }
            batch.commit().await()
        }
    }

    private fun listen(query: Query): Flow<List<IndexedAlbum>> = callbackFlow {
        val registration = query.meteredListener("FirestoreAlbumIndexRepository:119") { snapshot, error ->
            when {
                error?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> trySend(emptyList())
                error != null -> close(error)
                snapshot != null -> trySend(snapshot.documents.mapNotNull { it.toAlbum() })
            }
        }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toAlbum(): IndexedAlbum? {
        val kind = AlbumKind.ofKey(id) ?: return null
        val month = getString(MONTH)?.let { runCatching { YearMonth.parse(it) }.getOrNull() } ?: return null
        val cover = get("cover") as? Map<*, *>
        return IndexedAlbum(
            key = id,
            kind = kind,
            refId = getString("refId") ?: id.substringAfter(':'),
            title = getString("title").orEmpty(),
            date = getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            month = month,
            photoCount = getLong("photoCount")?.toInt() ?: 0,
            coverThumb = cover?.get("thumbPath") as? String,
            coverAuthor = (cover?.get("authorName") as? String)?.takeIf { it.isNotBlank() },
            restricted = getString(VISIBILITY) != FAMILY,
            movable = getBoolean("movable") ?: false,
            creatorId = getString("creatorId"),
            coverPhotoKey = getString("coverPhotoKey"),
            updatedAt = getTimestamp("updatedAt")?.toDate()?.toInstant(),
        )
    }

    private fun DocumentSnapshot.toPhoto(): IndexedPhoto? {
        val path = getString("path") ?: return null
        val thumb = getString("thumbPath") ?: return null
        return IndexedPhoto(
            key = id,
            albumKey = getString(ALBUM_KEY).orEmpty(),
            path = path,
            thumbPath = thumb,
            authorId = getString("authorId").orEmpty(),
            authorName = getString("authorName").orEmpty(),
            shotAt = getTimestamp(SHOT_AT)?.toDate()?.toInstant(),
            threadId = getString("threadId").orEmpty(),
            source = PhotoSource.of(getString("source")),
            sourcePath = getString("sourcePath").orEmpty(),
            movable = getBoolean("movable") ?: false,
            videoMs = getLong("videoMs"),
            createdAt = getTimestamp("createdAt")?.toDate()?.toInstant(),
        )
    }

    private companion object {
        const val ALBUMS = "albums"
        const val ALBUM_PHOTOS = "albumPhotos"
        const val ALBUM_KEY = "albumKey"
        const val VISIBILITY = "visibility"
        const val READER_IDS = "readerIds"
        const val MONTH = "month"
        const val SHOT_AT = "shotAt"
        const val FAMILY = "family"
        const val BATCH_MAX = 400

        /** « Only its readers »: a trip, an event « pour quelques membres ». */
        const val READERS = "trip"
    }
}
