package fr.familia.app.core.photo

import android.content.Context
import android.net.Uri
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.await
import fr.familia.app.FamiliaApplication
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Capsule
import fr.familia.app.core.model.GoodNews
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItFace
import fr.familia.app.core.model.WhoIsItName
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.viewas.ViewAsContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** One photo to send: chosen on the phone ([source], a content URI), and where it goes in Storage. */
data class PhotoToSend(val source: String, val photoPath: String, val thumbnailPath: String)

/**
 * What is written once the photos are in Storage, so nobody sees a record whose photo is missing.
 * Kept in the data of the work (10 Ko at most), so it is written even after the app was closed.
 */
sealed interface PhotoSendFinish {
    /** The record of one photo of an album (a recipe, an event, a trip), in its place. */
    data class AlbumPhoto(
        val folder: String,
        val slot: Int,
        val memberId: String,
        val memberName: String,
        val takenAt: Instant? = null,
        val stepId: String? = null,
    ) : PhotoSendFinish

    data class NewGoodNews(val news: GoodNews) : PhotoSendFinish

    data class NewWhoIsIt(val post: WhoIsItPost, val answer: WhoIsItAnswer) : PhotoSendFinish

    data class NewCapsule(val capsule: Capsule) : PhotoSendFinish
}

/**
 * Sends photos in the background (AUDIT-8): reduced on the phone at once (the access to a photo of
 * the gallery may not outlive the app), kept in files/photo-sends/{id}/, then sent by a work of
 * WorkManager that writes [PhotoSendFinish] at the end, even if the app was closed meanwhile.
 * An interface, so the ViewModels stay testable on the JVM.
 */
interface BackgroundPhotoSender {
    /** Returns the id of the send, for [state] and [cancel]. Throws [java.io.IOException] for a photo the phone cannot read. */
    suspend fun start(photos: List<PhotoToSend>, finish: PhotoSendFinish): String

    /** Where the send [sendId] stands; null while it is not known yet. */
    fun state(sendId: String): Flow<BackgroundSendState?>

    fun cancel(sendId: String)

    /**
     * The places of the album [folder] that sends of [memberId] still hold, even started before the
     * app was closed: a new choice never takes one of them.
     */
    fun pendingAlbumSlots(folder: String, memberId: String): Flow<Set<Int>> = flowOf(emptySet())
}

/** Follows a send until it is over, telling [onEach] how it goes: its last state, Done or Failed. */
suspend fun BackgroundPhotoSender.follow(sendId: String, onEach: suspend (BackgroundSendState) -> Unit = {}): BackgroundSendState =
    state(sendId)
        .onEach { st -> st?.let { onEach(it) } }
        .first { it is BackgroundSendState.Done || it is BackgroundSendState.Failed }!!

/** The photo (1 to [total]) a bar at [progress] stands on, for « Envoi de la photo n ». */
fun photoShown(progress: Float, total: Int): Int = ((progress * total).toInt() + 1).coerceIn(1, total.coerceAtLeast(1))

class WorkManagerPhotoSender(context: Context) : BackgroundPhotoSender {
    private val app = context.applicationContext
    private val encoder = PhotoEncoder(app)

    override suspend fun start(photos: List<PhotoToSend>, finish: PhotoSendFinish): String {
        val id = UUID.randomUUID()
        val folder = photoSendFolder(app, id.toString()).apply { mkdirs() }
        try {
            photos.forEachIndexed { index, photo ->
                val (big, small) = encoder.encodeForUpload(Uri.parse(photo.source))
                File(folder, "$index-thumb.jpg").writeBytes(small)
                File(folder, "$index.jpg").writeBytes(big)
            }
        } catch (e: Exception) {
            folder.deleteRecursively()
            throw e
        }
        val input = withSendFamily(app, PhotoSendData.of(photos, finish))
        val tags = (finish as? PhotoSendFinish.AlbumPhoto)?.let { listOf(albumTag(it.folder, it.memberId) + it.slot) }.orEmpty()
        val request = BackgroundSends.request<PhotoSendWorker>(input, TAG, id, tags)
        WorkManager.getInstance(app).enqueueUniqueWork(id.toString(), ExistingWorkPolicy.KEEP, request).await()
        return id.toString()
    }

    override fun state(sendId: String): Flow<BackgroundSendState?> =
        WorkManager.getInstance(app).getWorkInfoByIdFlow(UUID.fromString(sendId)).map { info -> info?.let(BackgroundSends::stateOf) }

    override fun cancel(sendId: String) {
        WorkManager.getInstance(app).cancelWorkById(UUID.fromString(sendId))
    }

    override fun pendingAlbumSlots(folder: String, memberId: String): Flow<Set<Int>> =
        WorkManager.getInstance(app).getWorkInfosByTagFlow(TAG).map { infos -> albumSlots(infos.filter { !it.state.isFinished }.map { it.tags }, folder, memberId) }

    companion object {
        const val TAG = "photo-send"
    }
}

/** None in « Voir comme » (nothing is written there) nor without Firebase (previews, tests). */
fun backgroundPhotoSender(container: AppContainer?, context: Context): BackgroundPhotoSender? =
    container?.photoStorage?.takeIf { container !is ViewAsContainer }?.let { WorkManagerPhotoSender(context) }

/** The tag of a send to an album, before its place: « album|{folder}|{member}|{slot} ». */
internal fun albumTag(folder: String, memberId: String) = "album|$folder|$memberId|"

/** The places of [folder] held by the sends of [memberId], from the tags of the live sends. Pure, tested on the JVM. */
internal fun albumSlots(tagsOfSends: List<Set<String>>, folder: String, memberId: String): Set<Int> {
    val prefix = albumTag(folder, memberId)
    return tagsOfSends.flatten().filter { it.startsWith(prefix) }.mapNotNull { it.removePrefix(prefix).toIntOrNull() }.toSet()
}

internal fun photoSendFolder(context: Context, sendId: String): File = File(context.filesDir, "photo-sends/$sendId")

/**
 * Sends each thumbnail then each photo kept on the phone (one already in Storage is not sent again,
 * Storage never replaces a file; each file of the phone is removed once sent, so a new try goes on
 * from there), then writes the record.
 */
class PhotoSendWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val finish = PhotoSendData.finish(inputData) ?: return Result.failure()
        val paths = PhotoSendData.paths(inputData)
        // The family the send was started in, even if another one is open now.
        val container = (applicationContext as? FamiliaApplication)?.container?.forSend(inputData) ?: return Result.failure()
        val storage = container.photoStorage ?: return Result.failure()
        val folder = photoSendFolder(applicationContext, id.toString())
        val files = paths.flatMapIndexed { index, (photoPath, thumbnailPath) ->
            listOf(File(folder, "$index-thumb.jpg") to thumbnailPath, File(folder, "$index.jpg") to photoPath)
        }
        val total = files.sumOf { (local, _) -> local.length() }.coerceAtLeast(1).toFloat()
        var sent = 0L
        return try {
            for ((local, path) in files) {
                if (!local.exists()) continue
                val bytes = local.readBytes()
                if (!storage.exists(path)) {
                    storage.upload(path, bytes) { part -> setProgressAsync(BackgroundSends.progress((sent + part * bytes.size) / total)) }
                }
                sent += bytes.size
                local.delete()
                setProgress(BackgroundSends.progress(sent / total))
            }
            write(finish, container)
            folder.deleteRecursively()
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: PhotoRefusedException) {
            folder.deleteRecursively()
            Result.failure(BackgroundSends.failure(BackgroundSendFailure.Refused))
        } catch (e: Exception) {
            if (runAttemptCount + 1 >= BackgroundSends.MAX_ATTEMPTS) {
                folder.deleteRecursively()
                Result.failure(BackgroundSends.failure(BackgroundSendFailure.Failed))
            } else {
                Result.retry()
            }
        }
    }

    /** The write reaches the local cache at once; past the wait it is queued and goes later. */
    private suspend fun write(finish: PhotoSendFinish, container: AppContainer) {
        when (finish) {
            is PhotoSendFinish.AlbumPhoto -> {
                val repo = container.albumPhotoRepository ?: return
                val me = Member(finish.memberId, finish.memberName, null, null, "", MemberProfile.Adult, false, emptyList(), null)
                withTimeoutOrNull(WRITE_TIMEOUT_MS) { repo.addPhoto(finish.folder, finish.slot, me, finish.takenAt, finish.stepId) }
            }
            is PhotoSendFinish.NewGoodNews -> container.goodNewsRepository?.let { repo -> withTimeoutOrNull(WRITE_TIMEOUT_MS) { repo.publish(finish.news) } }
            // These two wait for the server: their screens asked for the network, as before.
            is PhotoSendFinish.NewWhoIsIt -> container.whoIsItRepository?.publish(finish.post, finish.answer)
            is PhotoSendFinish.NewCapsule -> container.capsuleRepository?.createCapsule(finish.capsule)
        }
    }

    private companion object {
        const val WRITE_TIMEOUT_MS = 10_000L
    }
}

/** The data of a [PhotoSendWorker]: the paths of the photos, then what to write. Pure, tested on the JVM. */
internal object PhotoSendData {
    private const val PHOTO_PATHS = "photoPaths"
    private const val THUMB_PATHS = "thumbPaths"
    private const val KIND = "kind"
    private const val FOLDER = "folder"
    private const val SLOT = "slot"
    private const val MEMBER = "memberId"
    private const val MEMBER_NAME = "memberName"
    private const val TAKEN_AT = "takenAt"
    private const val STEP = "stepId"
    private const val ID = "id"
    private const val TEXT = "text"
    private const val PHOTO_IDS = "photoIds"
    private const val AUTHOR = "authorId"
    private const val AUTHOR_NAME = "authorName"
    private const val FOR_MEMBER = "forMemberId"
    private const val HOUSEHOLD = "householdId"
    private const val MENTIONS = "mentionIds"
    private const val FOR_CHALLENGE = "forChallenge"
    private const val LITTLE_ONES = "littleOnes"
    private const val HINT = "hint"
    private const val REVEAL_AT = "revealAt"
    private const val REVEAL_EARLY = "revealEarly"
    private const val WHO = "who"
    private const val YEAR = "year"
    private const val PERSON = "personId"
    private const val PHOTO_COUNT = "photoCount"
    private const val RECIPIENTS = "recipientIds"
    private const val OPEN_AT = "openAt"

    private const val ALBUM = "album"
    private const val GOOD_NEWS = "goodNews"
    private const val WHO_IS_IT = "whoIsIt"
    private const val FACES = "faces"
    private const val FACE_NAMES = "faceNames"
    private const val FACE_PEOPLE = "facePeople"
    private const val CAPSULE = "capsule"

    fun of(photos: List<PhotoToSend>, finish: PhotoSendFinish): Data = Data.Builder()
        .putStringArray(PHOTO_PATHS, photos.map { it.photoPath }.toTypedArray())
        .putStringArray(THUMB_PATHS, photos.map { it.thumbnailPath }.toTypedArray())
        .apply {
            when (finish) {
                is PhotoSendFinish.AlbumPhoto -> {
                    putString(KIND, ALBUM)
                    putString(FOLDER, finish.folder)
                    putInt(SLOT, finish.slot)
                    putString(MEMBER, finish.memberId)
                    putString(MEMBER_NAME, finish.memberName)
                    finish.takenAt?.let { putLong(TAKEN_AT, it.epochSecond) }
                    putString(STEP, finish.stepId)
                }
                is PhotoSendFinish.NewGoodNews -> {
                    val n = finish.news
                    putString(KIND, GOOD_NEWS)
                    putString(ID, n.id)
                    putString(TEXT, n.text)
                    putStringArray(PHOTO_IDS, n.photoIds.toTypedArray())
                    putString(AUTHOR, n.authorId)
                    putString(AUTHOR_NAME, n.authorName)
                    putString(FOR_MEMBER, n.forMemberId)
                    putString(HOUSEHOLD, n.householdId)
                    putStringArray(MENTIONS, n.mentionIds.toTypedArray())
                    putString(FOR_CHALLENGE, n.forChallenge)
                    putBoolean(LITTLE_ONES, n.littleOnes)
                }
                is PhotoSendFinish.NewWhoIsIt -> {
                    val p = finish.post
                    putString(KIND, WHO_IS_IT)
                    putString(ID, p.id)
                    putString(AUTHOR, p.authorId)
                    putString(AUTHOR_NAME, p.authorName)
                    putString(HINT, p.hint)
                    p.revealAt?.let { putLong(REVEAL_AT, it.toEpochMilli()) }
                    putBoolean(REVEAL_EARLY, p.revealEarly)
                    putString(WHO, finish.answer.who)
                    finish.answer.year?.let { putInt(YEAR, it) }
                    putString(PERSON, finish.answer.personId)
                    putDoubleArray(FACES, p.faces.flatMap { listOf(it.x, it.y) }.toDoubleArray())
                    putStringArray(FACE_NAMES, finish.answer.names.map { it.name }.toTypedArray())
                    putStringArray(FACE_PEOPLE, finish.answer.names.map { it.personId.orEmpty() }.toTypedArray())
                }
                is PhotoSendFinish.NewCapsule -> {
                    val c = finish.capsule
                    putString(KIND, CAPSULE)
                    putString(ID, c.id)
                    putString(TEXT, c.text)
                    putInt(PHOTO_COUNT, c.photoCount)
                    putStringArray(RECIPIENTS, c.recipientIds.toTypedArray())
                    putString(OPEN_AT, c.openAt.toString())
                    putString(AUTHOR, c.authorId)
                    putString(AUTHOR_NAME, c.authorName)
                }
            }
        }
        .build()

    /** (photo path, thumbnail path) of each photo, in order. */
    fun paths(data: Data): List<Pair<String, String>> {
        val photos = data.getStringArray(PHOTO_PATHS).orEmpty()
        val thumbs = data.getStringArray(THUMB_PATHS).orEmpty()
        return photos.indices.filter { it < thumbs.size }.map { photos[it] to thumbs[it] }
    }

    fun finish(data: Data): PhotoSendFinish? {
        fun has(key: String, type: Class<*>) = data.hasKeyWithValueOfType(key, type)
        return when (data.getString(KIND)) {
            ALBUM -> PhotoSendFinish.AlbumPhoto(
                folder = data.getString(FOLDER) ?: return null,
                slot = data.getInt(SLOT, 0).takeIf { it > 0 } ?: return null,
                memberId = data.getString(MEMBER) ?: return null,
                memberName = data.getString(MEMBER_NAME).orEmpty(),
                takenAt = if (has(TAKEN_AT, Long::class.javaObjectType)) Instant.ofEpochSecond(data.getLong(TAKEN_AT, 0)) else null,
                stepId = data.getString(STEP),
            )
            GOOD_NEWS -> PhotoSendFinish.NewGoodNews(
                GoodNews(
                    id = data.getString(ID) ?: return null,
                    text = data.getString(TEXT).orEmpty(),
                    photoIds = data.getStringArray(PHOTO_IDS)?.toList().orEmpty(),
                    authorId = data.getString(AUTHOR) ?: return null,
                    authorName = data.getString(AUTHOR_NAME).orEmpty(),
                    forMemberId = data.getString(FOR_MEMBER) ?: return null,
                    householdId = data.getString(HOUSEHOLD).orEmpty(),
                    mentionIds = data.getStringArray(MENTIONS)?.toList().orEmpty(),
                    forChallenge = data.getString(FOR_CHALLENGE),
                    littleOnes = data.getBoolean(LITTLE_ONES, false),
                ),
            )
            WHO_IS_IT -> PhotoSendFinish.NewWhoIsIt(
                WhoIsItPost(
                    id = data.getString(ID) ?: return null,
                    authorId = data.getString(AUTHOR) ?: return null,
                    authorName = data.getString(AUTHOR_NAME).orEmpty(),
                    hint = data.getString(HINT).orEmpty(),
                    createdAt = null,
                    revealAt = if (has(REVEAL_AT, Long::class.javaObjectType)) Instant.ofEpochMilli(data.getLong(REVEAL_AT, 0)) else null,
                    revealEarly = data.getBoolean(REVEAL_EARLY, true),
                    faces = data.getDoubleArray(FACES)?.toList().orEmpty().chunked(2).map { (x, y) -> WhoIsItFace(x, y) },
                ),
                WhoIsItAnswer(
                    who = data.getString(WHO).orEmpty(),
                    year = if (has(YEAR, Int::class.javaObjectType)) data.getInt(YEAR, 0) else null,
                    personId = data.getString(PERSON),
                    names = data.getStringArray(FACE_NAMES).orEmpty().zip(data.getStringArray(FACE_PEOPLE).orEmpty()) { name, person ->
                        WhoIsItName(name, person.takeIf { it.isNotEmpty() })
                    },
                ),
            )
            CAPSULE -> PhotoSendFinish.NewCapsule(
                Capsule(
                    id = data.getString(ID) ?: return null,
                    text = data.getString(TEXT).orEmpty(),
                    photoCount = data.getInt(PHOTO_COUNT, 0),
                    recipientIds = data.getStringArray(RECIPIENTS)?.toList().orEmpty(),
                    openAt = data.getString(OPEN_AT)?.let(LocalDate::parse) ?: return null,
                    openedFor = emptyList(),
                    openedAt = null,
                    authorId = data.getString(AUTHOR) ?: return null,
                    authorName = data.getString(AUTHOR_NAME).orEmpty(),
                    createdAt = null,
                ),
            )
            else -> null
        }
    }
}

/**
 * The folders of sends left on the phone by a work that will never run again (cancelled and never
 * tried again, or given up): removed at the start of the app, away from it (note C de #925).
 */
object PhotoSendSweep {
    fun sweep(context: Context) {
        val sends = File(context.filesDir, "photo-sends").listFiles().orEmpty()
        val gazette = File(context.filesDir, "gazette-sends").listFiles().orEmpty()
        // Nothing left on the phone (the usual case): WorkManager is not even woken at the start.
        if (sends.isEmpty() && gazette.isEmpty()) return
        val manager = WorkManager.getInstance(context)
        val live = setOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.BLOCKED)
        sends.forEach { folder ->
            val id = runCatching { UUID.fromString(folder.name) }.getOrNull()
            val info = id?.let { runCatching { manager.getWorkInfoById(it).get() }.getOrNull() }
            if (info == null || info.state !in live) folder.deleteRecursively()
        }
        gazette.forEach { folder ->
            val infos = runCatching { manager.getWorkInfosForUniqueWork("gazette:${folder.name}").get() }.getOrNull() ?: return@forEach
            if (infos.none { it.state in live }) folder.deleteRecursively()
        }
    }
}
