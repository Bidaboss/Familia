package fr.familia.app.feature.feed.publish

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.DefiRepository
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.GazettePostRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.gazetteMentionCandidates
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.PhotoRefusedException
import fr.familia.app.core.place.PlaceLocator
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.ui.pickGroups
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.core.video.VideoNotReadableException
import fr.familia.app.core.video.VideoPublisher
import fr.familia.app.core.video.VideoTooBigException
import fr.familia.app.core.video.VideoTooLongException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * « Publier dans la gazette » (récit 117, fiche M1), or « Modifier le texte » of one's own
 * publication ([postId], fiche R4). The photos go to Storage first, then the document is written,
 * so nobody ever sees a publication whose photos are missing. A video (récit 120) is reduced on the
 * phone before the photos, then sent in the background once the document is written: it shows when
 * it has arrived.
 */
class PostEditViewModel(
    private val posts: GazettePostRepository?,
    private val members: MemberRepository?,
    private val uploader: PhotoUploader?,
    private val currentMemberId: String,
    private val postId: String?,
    private val isOnline: Flow<Boolean> = flowOf(true),
    private val locator: PlaceLocator? = null,
    /** Les défis du mois (récit 35 ter): the chip « 🏆 Défi » of a new publication. */
    private val defis: DefiRepository? = null,
    /** Opened from the card of the défi: the chip is on from the start. */
    private val withDefi: Boolean = false,
    private val month: YearMonth = YearMonth.now(ZoneId.of("Europe/Paris")),
    /** Les vidéos (récit 120); null: none on this phone (« Voir comme », tests). */
    private val videos: VideoPublisher? = null,
    /** « 📅 Événement » (Albums v2, Q1): the events of the last days; null: no chip. */
    private val events: EventRepository? = null,
    private val today: LocalDate = LocalDate.now(ZoneId.of("Europe/Paris")),
    /**
     * Publishes with photos in the background (AUDIT-8): the publication arrives even if the app is
     * closed meanwhile. Null (tests, « Voir comme »): sent from this screen, as before.
     */
    private val background: GazetteSender? = null,
    /** Photos shared from another app (récit 146): already in a new publication, as if just picked. */
    private val sharedPhotos: List<String> = emptyList(),
) : ViewModel() {

    private val state = MutableStateFlow<PostEditUiState>(PostEditUiState.Loading)
    val uiState: StateFlow<PostEditUiState> = state.asStateFlow()

    private var sending: Job? = null

    /** Kept from one try to the next: the same id, so a retry never makes a second publication. */
    private var pendingId: String? = null
    private val sentPhotos = mutableMapOf<String, String>()

    /** The videos already reduced, by their URI, so a retry does not reduce them again. */
    private val preparedVideos = mutableMapOf<String, PreparedVideo>()

    /** The send in the background being followed, for « Annuler l'envoi ». */
    private var backgroundSend: String? = null

    init {
        viewModelScope.launch {
            state.value = runCatching { initial() }.getOrDefault(PostEditUiState.Unavailable)
            isOnline.catch { }.collect { online ->
                state.update { if (it is PostEditUiState.Editing) it.copy(offline = !online) else it }
            }
        }
    }

    private suspend fun initial(): PostEditUiState {
        val family = members?.observeFamily()?.first() ?: return PostEditUiState.Unavailable
        val me = family.members.firstOrNull { it.id == currentMemberId } ?: return PostEditUiState.Unavailable
        val candidates = gazetteMentionCandidates(me, family)
        val groups = pickGroups(candidates, family, me.householdId)
        // The défi of the month, if the server launched it and it is not over: read once, from the cache at worst.
        suspend fun defiInProgress(): fr.familia.app.core.model.MonthDefi? =
            defis?.let { repo -> withTimeoutOrNull(DEFI_READ_MS) { runCatching { repo.observeDefi(month).first() }.getOrNull() } }
                ?.takeIf { !it.ended }
        if (postId == null) {
            val offer = defiInProgress()
            // Récit 150: while a défi is in progress, « 🏆 Défi » is ticked from the start (members forgot
            // it, nobody counted); it is unticked only for a publication that has nothing to do with it.
            val form = PostForm(defi = offer?.month).withPhotos(sharedPhotos)
            val eventOffers = events?.let { repo ->
                withTimeoutOrNull(DEFI_READ_MS) {
                    runCatching { postEventOffers(repo.observeBetween(today.minusDays(POST_EVENT_DAYS_BACK), today).first(), today) }.getOrNull()
                }
            }.orEmpty()
            return PostEditUiState.Editing(
                form, null, me, candidates, groups, defiOffer = offer, eventOffers = eventOffers,
                videosWifiOnly = runCatching { videos?.wifiOnly }.getOrNull() ?: false,
            )
        }
        val post = posts?.observePost(postId)?.first()
        if (post == null || post.authorId != me.id) return PostEditUiState.Unavailable
        // « 🏆 Défi » can be ticked or unticked on an existing publication too (l'admin, 06/12).
        val offer = defiInProgress()
        val form = PostForm(
            text = post.text,
            mentionIds = post.mentionIds.toSet(),
            defi = post.defi?.let { runCatching { YearMonth.parse(it) }.getOrNull() },
        )
        return PostEditUiState.Editing(form, post, me, candidates, groups, defiOffer = offer)
    }

    private fun edit(change: (PostEditUiState.Editing) -> PostEditUiState.Editing) {
        state.update { current -> if (current is PostEditUiState.Editing && !current.isSaving) change(current) else current }
    }

    fun setText(text: String) = edit { it.copy(form = it.form.copy(text = text), errors = emptySet()) }

    fun addPhotos(uris: List<String>) = edit { if (!it.isNew) it else it.copy(form = it.form.withPhotos(uris), errors = emptySet()) }

    fun removePhoto(uri: String) = edit { it.copy(form = it.form.copy(photos = it.form.photos - uri)) }

    /** « 🎬 Ajouter une vidéo » (récit 120): only where this phone can make and send one. */
    val canPublishVideos: Boolean get() = videos != null

    fun addVideos(uris: List<String>) = edit { if (!it.isNew || videos == null) it else it.copy(form = it.form.withVideos(uris), errors = emptySet()) }

    fun removeVideo(uri: String) = edit { it.copy(form = it.form.copy(videos = it.form.videos - uri)) }

    /** « Envoyer les vidéos seulement en Wi-Fi »: kept on the phone, for the next videos too. */
    fun setVideosWifiOnly(on: Boolean) {
        val publisher = videos ?: return
        publisher.wifiOnly = on
        state.update { if (it is PostEditUiState.Editing) it.copy(videosWifiOnly = on) else it }
    }

    fun setMentions(ids: Set<String>) = edit { it.copy(form = it.form.copy(mentionIds = ids)) }

    fun dismissFailure() = edit { it.copy(failure = null) }

    /** « 🏆 Défi · … »: on or off, for a new publication while a défi is in progress. */
    fun toggleDefi() = edit { s ->
        val offer = s.defiOffer
        if (offer == null || !s.defiToggleable()) s else s.copy(form = s.form.copy(defi = if (s.form.defi == null) offer.month else null))
    }

    /** « 📅 Événement »: the event whose album takes the photos, or none (Moments). */
    fun chooseEvent(id: String?) = edit { s ->
        if (!s.isNew || (id != null && s.eventOffers.none { it.id == id })) s else s.copy(form = s.form.copy(eventId = id))
    }

    private var locating: Job? = null

    /** « 📍 Dire où je suis » (récit 117): the position of the moment, once, and its town. */
    fun locate() {
        val current = state.value as? PostEditUiState.Editing ?: return
        val place = locator
        if (!current.isNew || current.isSaving || place == null) return
        locating?.cancel()
        state.value = current.copy(locating = true, placeProblem = null)
        locating = viewModelScope.launch {
            val point = runCatching { place.currentPosition() }.getOrNull()
            val found = point?.let { (lat, lng) ->
                val town = runCatching { place.townOf(lat, lng) }.getOrNull()?.trim()?.take(PostPlace.LABEL_MAX)
                PostPlace(town?.takeIf { it.isNotEmpty() } ?: placeFallback, lat, lng)
            }
            state.update { s ->
                if (s !is PostEditUiState.Editing) {
                    s
                } else if (found == null) {
                    s.copy(locating = false, placeProblem = PlaceProblem.NoPosition)
                } else {
                    s.copy(locating = false, form = s.form.copy(place = found), errors = emptySet())
                }
            }
        }
    }

    /** The permission was refused: the screen says how to allow it. */
    fun locationRefused() = edit { it.copy(locating = false, placeProblem = PlaceProblem.NoPermission) }

    /** « Retirer » the position before publishing. */
    fun removePlace() {
        locating?.cancel()
        edit { it.copy(form = it.form.copy(place = null), locating = false, placeProblem = null) }
    }

    /** The name of a place the phone could not name (the app speaks French only). */
    private val placeFallback: String = "Ma position"

    fun save() {
        val current = state.value as? PostEditUiState.Editing ?: return
        if (current.isSaving) return
        val errors = current.form.validate(
            hasPhotos = current.form.photos.isNotEmpty() || current.form.videos.isNotEmpty() ||
                current.existing?.photoIds?.isNotEmpty() == true || current.existing?.videoIds?.isNotEmpty() == true,
            hasPlace = current.form.place != null || current.existing?.place != null,
        )
        if (errors.isNotEmpty()) {
            state.value = current.copy(errors = errors)
            return
        }
        sending = viewModelScope.launch {
            val existing = current.existing
            state.value = if (existing == null) publish(current) else change(existing, current)
        }
    }

    /** « Annuler l'envoi »: the form stays; what was already sent is kept for the next try. */
    fun cancelSending() {
        val current = state.value as? PostEditUiState.Editing ?: return
        if (!current.isNew || (current.preparingVideo == null && (current.sendingPhoto ?: 0) == 0)) return
        sending?.cancel()
        sending = null
        backgroundSend?.let { background?.cancel(it) }
        backgroundSend = null
        state.value = current.copy(sendingPhoto = null, preparingVideo = null, progress = null, failure = null)
    }

    private fun sendingState(s: PostEditUiState.Editing, photo: Int, progress: Float?): PostEditUiState.Editing =
        (state.value as? PostEditUiState.Editing ?: s).copy(sendingPhoto = photo, preparingVideo = null, progress = progress, failure = null)

    /** Sends one photo; without network it waits, with network it tries again [ONLINE_RETRIES] times. */
    private suspend fun sendPhoto(s: PostEditUiState.Editing, index: Int, total: Int, send: suspend (onProgress: (Float) -> Unit) -> Unit) {
        var failures = 0
        while (true) {
            if (!isOnline.first()) {
                state.value = sendingState(s, index + 1, index.toFloat() / total).copy(offline = true)
                isOnline.first { it }
            }
            state.value = sendingState(s, index + 1, index.toFloat() / total)
            try {
                send { done ->
                    val part = done.coerceIn(0f, 1f)
                    state.update { cur ->
                        if (cur is PostEditUiState.Editing && cur.sendingPhoto == index + 1) cur.copy(progress = (index + part) / total) else cur
                    }
                }
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                throw e
            } catch (e: PhotoRefusedException) {
                throw e
            } catch (e: Exception) {
                if (!isOnline.first()) continue
                if (++failures > ONLINE_RETRIES) throw e
                delay(RETRY_DELAY_MS * failures)
            }
        }
    }

    private suspend fun publish(s: PostEditUiState.Editing): PostEditUiState {
        val repo = posts ?: return s.copy(failure = PostFailure.Failed)
        val upload = uploader
        if (s.form.photos.isNotEmpty() && upload == null) return s.copy(failure = PostFailure.Failed)
        val publisher = videos
        if (s.form.videos.isNotEmpty() && publisher == null) return s.copy(failure = PostFailure.Failed)
        val id = pendingId ?: repo.newId().also { pendingId = it }
        val draft = GazettePost(
            id = id,
            authorId = s.me.id,
            authorName = s.me.firstName,
            text = s.form.text.trim(),
            // A photo not fully sent gets a new id: Storage never replaces a file.
            photoIds = s.form.photos.map { uri -> sentPhotos[uri] ?: repo.newId() },
            mentionIds = mentionsOf(s),
            place = s.form.place,
            defi = s.form.defi?.takeIf { it == s.defiOffer?.month }?.toString(),
            videoIds = s.form.videos.map { repo.newId() },
            // Only with photos: a word alone has nothing to put in an album.
            eventId = s.form.eventId?.takeIf { id -> s.form.photos.isNotEmpty() && s.eventOffers.any { it.id == id } },
        )
        val total = s.form.photos.size
        return try {
            // The videos first: a video too long is told before any photo is sent.
            val prepared = s.form.videos.mapIndexed { index, uri ->
                preparedVideos[uri] ?: run {
                    state.value = (state.value as? PostEditUiState.Editing ?: s).copy(preparingVideo = index + 1, progress = 0f, failure = null)
                    publisher!!.prepare(uri) { done ->
                        state.update { cur ->
                            if (cur is PostEditUiState.Editing && cur.preparingVideo == index + 1) cur.copy(progress = done.coerceIn(0f, 1f)) else cur
                        }
                    }.also { preparedVideos[uri] = it }
                }
            }
            val sender = background
            if (sender != null && total > 0) {
                // The same ids at the next try: what already arrived is not sent again.
                s.form.photos.zip(draft.photoIds).forEach { (uri, photoId) -> sentPhotos[uri] = photoId }
                state.value = sendingState(s, 1, 0f)
                val sendId = sender.start(draft, s.form.photos.zip(draft.photoIds), prepared).also { backgroundSend = it }
                // The reduced videos are the work's now: they leave the phone once sent, even if this screen goes.
                preparedVideos.clear()
                return followBackground(s, sender, sendId, total)
            }
            s.form.photos.zip(draft.photoIds).forEachIndexed { index, (uri, photoId) ->
                if (sentPhotos[uri] == photoId) return@forEachIndexed
                sendPhoto(s, index, total) { onProgress -> upload!!.upload(uri, draft.photoPath(photoId), draft.thumbnailPath(photoId), onProgress) }
                sentPhotos[uri] = photoId
            }
            state.value = sendingState(s, 0, 1f)
            // The write reaches the local cache at once; past 10 s it is queued and goes later.
            withTimeoutOrNull(WRITE_TIMEOUT_MS) { repo.publish(draft) }
            // The document is there (or queued): each video goes in the background, from where it stops.
            prepared.zip(draft.videoIds).forEach { (video, videoId) ->
                publisher!!.send(video, draft.videoPath(videoId), draft.thumbnailPath(videoId), "gazettePosts/${draft.id}")
            }
            preparedVideos.clear()
            PostEditUiState.Done
        } catch (e: CancellationException) {
            throw e
        } catch (e: VideoTooLongException) {
            failed(s, PostFailure.VideoTooLong)
        } catch (e: VideoTooBigException) {
            failed(s, PostFailure.VideoTooBig)
        } catch (e: VideoNotReadableException) {
            failed(s, PostFailure.VideoUnreadable)
        } catch (e: IOException) {
            failed(s, PostFailure.PhotoUnreadable)
        } catch (e: Exception) {
            failed(s, PostFailure.Failed)
        }
    }

    /**
     * Shows the bar of a publication sent in the background until it has arrived. Leaving the screen
     * or closing the app never stops it: the work goes on, and writes the publication at the end.
     */
    private suspend fun followBackground(s: PostEditUiState.Editing, sender: GazetteSender, sendId: String, total: Int): PostEditUiState {
        val end = sender.state(sendId)
            .onEach { st ->
                when (st) {
                    is BackgroundSendState.Sending -> state.value = sendingState(s, photoShown(st.progress, total), st.progress)
                    BackgroundSendState.Waiting -> {
                        val current = state.value as? PostEditUiState.Editing ?: s
                        state.value = sendingState(s, current.sendingPhoto ?: 1, current.progress).copy(offline = !isOnline.first())
                    }
                    else -> Unit
                }
            }
            .first { it is BackgroundSendState.Done || it is BackgroundSendState.Failed }
        backgroundSend = null
        return if (end is BackgroundSendState.Done) {
            PostEditUiState.Done
        } else {
            failed(s, PostFailure.Failed)
        }
    }

    private suspend fun change(existing: GazettePost, s: PostEditUiState.Editing): PostEditUiState {
        val repo = posts ?: return s.copy(failure = PostFailure.Failed)
        return try {
            state.value = s.copy(sendingPhoto = 0)
            // The défi: what the box says when it can be changed, else what the publication already had.
            val defi = if (s.defiToggleable()) s.form.defi?.takeIf { it == s.defiOffer?.month }?.toString() else existing.defi
            withTimeoutOrNull(WRITE_TIMEOUT_MS) { repo.edit(existing.id, s.form.text.trim(), mentionsOf(s), defi) }
            PostEditUiState.Done
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            s.copy(sendingPhoto = null, failure = PostFailure.Failed)
        }
    }

    /** Closed without publishing: the videos reduced for nothing leave the phone. */
    override fun onCleared() {
        preparedVideos.values.forEach { video ->
            java.io.File(video.video).delete()
            java.io.File(video.thumbnail).delete()
        }
        preparedVideos.clear()
    }

    private fun failed(s: PostEditUiState.Editing, failure: PostFailure): PostEditUiState =
        (state.value as? PostEditUiState.Editing ?: s).copy(sendingPhoto = null, preparingVideo = null, progress = null, failure = failure)

    /** Only those who may be named, 20 at most (the rules count them). */
    private fun mentionsOf(s: PostEditUiState.Editing): List<String> =
        s.form.mentionIds.filter { id -> s.candidates.any { it.id == id } }.sorted().take(GazettePost.MENTIONS_MAX)

    internal companion object {
        /** The photo « n sur total » the bar names, for [progress] of all the photos. */
        fun photoShown(progress: Float, total: Int): Int = ((progress * total).toInt() + 1).coerceIn(1, total.coerceAtLeast(1))

        const val WRITE_TIMEOUT_MS = 10_000L
        const val DEFI_READ_MS = 3_000L
        const val ONLINE_RETRIES = 2
        const val RETRY_DELAY_MS = 3_000L
    }
}
