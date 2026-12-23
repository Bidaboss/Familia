package fr.familia.app.feature.feed.publish

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.DefiRepository
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.GazettePostRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.grimace.Grimace
import fr.familia.app.core.grimace.GrimaceOutfit
import fr.familia.app.core.grimace.GrimacePick
import fr.familia.app.core.grimace.GrimaceStudio
import fr.familia.app.core.grimace.GrimaceTarget
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.model.gazetteMentionCandidates
import fr.familia.app.core.photo.PhotoRefusedException
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.place.PlaceLocator
import fr.familia.app.core.ui.pickGroups
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.core.video.VideoNotReadableException
import fr.familia.app.core.video.VideoPublisher
import fr.familia.app.core.video.VideoTooBigException
import fr.familia.app.core.video.VideoTooLongException
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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
    /** « 🗓️ Événement » (Albums v2, Q1): the events of the last days; null: no chip. */
    private val events: EventRepository? = null,
    private val today: LocalDate = LocalDate.now(ZoneId.of("Europe/Paris")),
    /**
     * Publishes with photos in the background (AUDIT-8): the publication arrives even if the app is
     * closed meanwhile. Null (tests, « Voir comme »): sent from this screen, as before.
     */
    private val background: GazetteSender? = null,
    /** Photos shared from another app (récit 146): already in a new publication, as if just picked. */
    private val sharedPhotos: List<String> = emptyList(),
    /** A video shared from the gallery (AUDIT-4): already in, as if just picked; none where videos cannot go. */
    private val sharedVideos: List<String> = emptyList(),
    /** The grimaces on the photos (récit 160); null: not offered (tests, « Voir comme »). */
    private val grimaces: GrimaceStudio? = null,
    /**
     * « Ajouter des grimaces » on a photo of an album (l'admin, 20/12): [sharedPhotos] holds its local
     * copy, the editor opens at once, only the copy with grimaces goes, and nothing of this publication
     * enters an album. The photo of the album is never changed.
     */
    private val fromAlbum: Boolean = false,
    /** The photo of the album in Storage, its file path: removed from the album, its copy goes too (DEV-1). */
    private val albumPhotoPath: String? = null,
) : ViewModel() {

    private val state = MutableStateFlow<PostEditUiState>(PostEditUiState.Loading)
    val uiState: StateFlow<PostEditUiState> = state.asStateFlow()

    private var sending: Job? = null

    /** Kept from one try to the next: the same id, so a retry never makes a second publication. */
    private var pendingId: String? = null
    private val sentPhotos = mutableMapOf<String, String>()

    /** The videos already reduced, by their URI, so a retry does not reduce them again. */
    private val preparedVideos = mutableMapOf<String, PreparedVideo>()

    // Before init: from an album, init opens the editor at once, and it already needs these.
    private val scans = mutableMapOf<String, Job>()

    /** Every copy with grimaces made in this sheet, forgotten when it closes. */
    private val madeCopies = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            state.value = runCatching { initial() }.getOrDefault(PostEditUiState.Unavailable)
            // From an album, the editor of grimaces opens on the photo at once.
            if (fromAlbum) openGrimaces()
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
                .let { if (videos != null && sharedVideos.isNotEmpty()) it.withVideos(sharedVideos) else it }
            val eventOffers = events?.let { repo ->
                withTimeoutOrNull(DEFI_READ_MS) {
                    runCatching { postEventOffers(repo.observeBetween(today.minusDays(POST_EVENT_DAYS_BACK), today).first(), today) }.getOrNull()
                }
            }.orEmpty()
            return PostEditUiState.Editing(
                form, null, me, candidates, groups, defiOffer = offer, eventOffers = eventOffers,
                videosWifiOnly = runCatching { videos?.wifiOnly }.getOrNull() ?: false,
                grimacesHighlighted = grimaces?.let { !it.openedOnce } ?: false,
                keepOriginals = !fromAlbum,
                fromAlbum = fromAlbum,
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

    /**
     * The ✕ of a thumbnail. On a copy with grimaces: the copy only, its grimaces forgotten. On an
     * original: the original and its copy (l'admin, 20/12).
     */
    fun removePhoto(uri: String) = edit { s ->
        val original = originalOf(uri, s.grimaces)
        val work = s.grimaces[original]
        when {
            work?.copy == uri -> {
                grimaces?.forget(uri)
                s.copy(form = s.form.copy(photos = s.form.photos - uri), grimaces = s.grimaces + (original to PhotoGrimaces(scan = work.scan)))
            }
            work != null -> {
                work.copy?.let { grimaces?.forget(it) }
                s.copy(form = s.form.copy(photos = s.form.photos - uri - listOfNotNull(work.copy).toSet()), grimaces = s.grimaces - uri)
            }
            else -> s.copy(form = s.form.copy(photos = s.form.photos - uri))
        }
    }

    /** « Ajouter des grimaces » is offered: a new publication with a photo, on a phone that can. */
    val canGrimace: Boolean get() = grimaces != null


    /**
     * Opens the editor on [photo] (an original or its copy), or on the first photo. Its faces are
     * looked for the first time only, never before the member asks (récit 160).
     */
    fun openGrimaces(photo: String? = null) {
        val studio = grimaces ?: return
        edit { s ->
            val originals = originalsOf(s.form.photos, s.grimaces)
            val target = photo?.let { originalOf(it, s.grimaces) } ?: originals.firstOrNull()
            if (!s.isNew || target == null || target !in originals) return@edit s
            studio.markOpened()
            s.copy(grimaceEditor = GrimaceEditor(target, before = s.grimaces.outfits()), grimacesHighlighted = false)
        }
        scanEditorPhoto()
    }

    /** « Photo 2 sur 3 »: another photo in the editor. */
    fun chooseGrimacePhoto(photo: String) {
        editGrimaces { s, editor ->
            if (photo !in originalsOf(s.form.photos, s.grimaces)) s else s.copy(grimaceEditor = GrimaceEditor(photo, before = editor.before))
        }
        scanEditorPhoto()
    }

    private fun scanEditorPhoto() {
        val studio = grimaces ?: return
        val s = state.value as? PostEditUiState.Editing ?: return
        val photo = s.grimaceEditor?.photo ?: return
        if (s.grimaces[photo]?.scan != null || scans[photo]?.isActive == true) return
        scans[photo] = viewModelScope.launch {
            val scan = studio.scan(photo)
            state.update { current ->
                if (current !is PostEditUiState.Editing) return@update current
                val work = current.grimaces[photo] ?: PhotoGrimaces()
                current.copy(grimaces = current.grimaces + (photo to work.copy(scan = scan)))
            }
        }
    }

    /**
     * « Publier aussi la photo d'origine »: off, only the copies with grimaces go, not their originals.
     * Back on only while the originals fit in the 20 photos.
     */
    fun keepOriginals(keep: Boolean) = edit { s ->
        if (!s.isNew || (keep && !s.canKeepOriginals)) s else s.copy(keepOriginals = keep)
    }

    /** « Tout le monde » or one face, from its number or from a touch on the photo. */
    fun chooseGrimaceTarget(target: GrimaceTarget) = editGrimaces { s, editor -> s.copy(grimaceEditor = editor.copy(target = target)) }

    /**
     * A tile: put on the target, or taken off when it already wears it. Without a face found, it goes
     * « À la main » in the middle of the photo, ready to be moved (PR 3).
     */
    fun toggleGrimace(grimace: Grimace) = editGrimaces { s, editor ->
        val work = s.grimaces[editor.photo] ?: return@editGrimaces s
        val scan = work.scan ?: return@editGrimaces s
        val faces = scan.faces.size
        val target = effectiveTarget(editor.target, faces)
        val outfit = work.outfit.toggled(grimace, target, faces, GrimaceOutfit.handPlacement(scan))
        val picked = when {
            target != GrimaceTarget.ByHand -> editor.picked?.takeIf { outfit.grimaceOf(it) != null }
            grimace in outfit.free -> GrimacePick.Free(grimace)
            else -> editor.picked?.takeIf { it != GrimacePick.Free(grimace) }
        }
        s.copy(grimaces = s.grimaces + (editor.photo to work.copy(outfit = outfit)), grimaceEditor = editor.copy(undo = null, picked = picked))
    }

    /** A touch on a grimace of the photo (or on nothing: [pick] null). */
    fun pickGrimace(pick: GrimacePick?) = editGrimaces { s, editor -> s.copy(grimaceEditor = editor.copy(picked = pick)) }

    /** Moves the grimace touched by ([dx], [dy]) and multiplies its size by [scale], in the pixels of the scan. */
    fun adjustGrimace(dx: Float, dy: Float, scale: Float) = editOutfit { work, editor ->
        val pick = editor.picked ?: return@editOutfit work
        work.copy(outfit = work.outfit.adjusted(pick, dx, dy, scale))
    }

    /** One step of the arrows ◀ ▲ ▼ ▶ (3 % of the photo) or of − ＋ (WCAG 2.5.7: never the drag alone). */
    fun nudgeGrimace(stepX: Int, stepY: Int, grow: Int) {
        val s = state.value as? PostEditUiState.Editing ?: return
        val scan = s.grimaceEditor?.let { s.grimaces[it.photo]?.scan } ?: return
        val step = maxOf(scan.width, scan.height) * NUDGE
        val scale = when {
            grow > 0 -> RESIZE
            grow < 0 -> 1f / RESIZE
            else -> 1f
        }
        adjustGrimace(stepX * step, stepY * step, scale)
    }

    /** « Retirer nez rouge »: the grimace touched leaves the photo. */
    fun removePickedGrimace() = editGrimaces { s, editor ->
        val pick = editor.picked ?: return@editGrimaces s
        val work = s.grimaces[editor.photo] ?: return@editGrimaces s
        s.copy(grimaces = s.grimaces + (editor.photo to work.copy(outfit = work.outfit.without(pick))), grimaceEditor = editor.copy(picked = null, undo = null))
    }

    /** « Retirer les grimaces du visage n ». */
    fun removeFaceGrimaces(index: Int) = editOutfit { work, _ -> work.copy(outfit = work.outfit.withoutFace(index)) }

    /** « Tout enlever »: no confirmation, an « Annuler » of 6 s instead. */
    fun clearGrimaces() = editGrimaces { s, editor ->
        val work = s.grimaces[editor.photo] ?: return@editGrimaces s
        if (work.outfit.isEmpty) return@editGrimaces s
        s.copy(
            grimaces = s.grimaces + (editor.photo to work.copy(outfit = work.outfit.cleared())),
            grimaceEditor = editor.copy(undo = work.outfit, target = GrimaceTarget.Everyone, picked = null),
        )
    }

    fun undoClearGrimaces() = editGrimaces { s, editor ->
        val undo = editor.undo ?: return@editGrimaces s
        val work = s.grimaces[editor.photo] ?: PhotoGrimaces()
        s.copy(grimaces = s.grimaces + (editor.photo to work.copy(outfit = undo)), grimaceEditor = editor.copy(undo = null))
    }

    /** The 6 s of « Annuler » are over. */
    fun forgetGrimacesUndo() = editGrimaces { s, editor -> s.copy(grimaceEditor = editor.copy(undo = null)) }

    /** « Ne pas garder »: each photo wears again what it wore when the editor opened. */
    fun dropGrimaces() = editGrimaces { s, editor ->
        s.copy(
            grimaces = s.grimaces.mapValues { (photo, work) -> work.copy(outfit = editor.before[photo] ?: GrimaceOutfit()) },
            grimaceEditor = null,
        )
    }

    /**
     * « Terminé », or « ‹ » and « retour » with nothing changed: back to « Publier », keeping what is on. Each original wearing
     * grimaces gets its copy just after it (drawn again only when its grimaces changed); one with none
     * left loses its copy. New copies are added in the order of the photos while there is room (20
     * photos at most); the others wait.
     */
    fun finishGrimaces() {
        val studio = grimaces ?: return
        val start = state.value as? PostEditUiState.Editing ?: return
        val editor = start.grimaceEditor ?: return
        if (editor.finishing) return
        val fit = copiesThatFit(start.form.photos, start.form.videos.size, start.grimaces, start.keepOriginals)
        state.update { if (it is PostEditUiState.Editing) it.copy(grimaceEditor = editor.copy(finishing = true)) else it }
        viewModelScope.launch {
            val before = state.value as? PostEditUiState.Editing ?: return@launch
            val originals = originalsOf(before.form.photos, before.grimaces)
            val next = before.grimaces.toMutableMap()
            for (original in originals) {
                val work = next[original] ?: continue
                if (work.outfit == work.copiedOutfit && (work.copy != null || work.outfit.isEmpty)) continue
                if (work.outfit.isEmpty) {
                    work.copy?.let(studio::forget)
                    next[original] = work.copy(copy = null, copiedOutfit = null)
                    continue
                }
                // A new copy only where there is room; those already there are drawn again.
                if (work.copy == null && original !in fit) continue
                val scan = work.scan ?: continue
                val made = studio.makeCopy(original, scan, work.outfit) ?: continue
                madeCopies += made
                work.copy?.let(studio::forget)
                next[original] = work.copy(copy = made, copiedOutfit = work.outfit)
            }
            state.update { current ->
                if (current !is PostEditUiState.Editing) return@update current
                val kept = originalsOf(current.form.photos, current.grimaces)
                current.copy(form = current.form.copy(photos = withCopies(kept, next)), grimaces = next, grimaceEditor = null)
            }
        }
    }

    private fun editGrimaces(change: (PostEditUiState.Editing, GrimaceEditor) -> PostEditUiState.Editing) = edit { s ->
        val editor = s.grimaceEditor
        if (editor == null || editor.finishing) s else change(s, editor)
    }

    private fun editOutfit(change: (PhotoGrimaces, GrimaceEditor) -> PhotoGrimaces) = editGrimaces { s, editor ->
        val work = s.grimaces[editor.photo] ?: return@editGrimaces s
        if (work.scan == null) return@editGrimaces s
        val changed = change(work, editor)
        // The grimace touched is let go once it leaves the photo.
        val picked = editor.picked?.takeIf { changed.outfit.grimaceOf(it) != null }
        s.copy(grimaces = s.grimaces + (editor.photo to changed), grimaceEditor = editor.copy(undo = null, picked = picked))
    }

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

    /** « 🗓️ Événement »: the event whose album takes the photos, or none (Moments). */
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
        // Without « Publier aussi la photo d'origine », an original with grimaces stays on the phone.
        val photos = s.photosToSend
        val upload = uploader
        if (photos.isNotEmpty() && upload == null) return s.copy(failure = PostFailure.Failed)
        val publisher = videos
        if (s.form.videos.isNotEmpty() && publisher == null) return s.copy(failure = PostFailure.Failed)
        val id = pendingId ?: repo.newId().also { pendingId = it }
        var draft = GazettePost(
            id = id,
            authorId = s.me.id,
            authorName = s.me.firstName,
            text = s.form.text.trim(),
            // A photo not fully sent gets a new id: Storage never replaces a file.
            photoIds = photos.map { uri -> sentPhotos[uri] ?: repo.newId() },
            mentionIds = mentionsOf(s),
            place = s.form.place,
            defi = s.form.defi?.takeIf { it == s.defiOffer?.month }?.toString(),
            videoIds = s.form.videos.map { repo.newId() },
            // Only with photos: a word alone has nothing to put in an album.
            eventId = s.form.eventId?.takeIf { id -> photos.isNotEmpty() && s.eventOffers.any { it.id == id } },
        )
        // The copies with grimaces stay in the gazette (l'admin, 20/12), and from an album nothing goes back to one.
        val copies = s.grimaces.copies()
        val ids = photos.zip(draft.photoIds).toMap()
        // DEV-1 (l'admin, 20/12): each copy names the file of its original in an album, so the server
        // takes the copy away when the original leaves the album. An original not published has none.
        val grimaceOf = copies.mapNotNull { copy ->
            val copyId = ids[copy] ?: return@mapNotNull null
            val original = originalOf(copy, s.grimaces)
            val origin = when {
                fromAlbum && original in sharedPhotos -> albumPhotoPath
                original in ids && !fromAlbum -> draft.photoPath(ids.getValue(original))
                else -> null
            }
            origin?.let { copyId to it }
        }.toMap()
        draft = draft.copy(
            gazetteOnly = photos.zip(draft.photoIds).filter { (uri, _) -> uri in copies || (fromAlbum && uri in sharedPhotos) }.map { it.second },
            grimaceOf = grimaceOf,
        )
        val total = photos.size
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
                photos.zip(draft.photoIds).forEach { (uri, photoId) -> sentPhotos[uri] = photoId }
                state.value = sendingState(s, 1, 0f)
                sender.start(draft, photos.zip(draft.photoIds), prepared) { ready ->
                    state.update { cur ->
                        // Cancelled meanwhile: the window stays as it is.
                        if (cur is PostEditUiState.Editing && cur.isSaving) cur.copy(sendingPhoto = minOf(ready + 1, total), progress = ready.toFloat() / total) else cur
                    }
                }
                // The reduced videos are the work's now: they leave the phone once sent, even if this screen goes.
                preparedVideos.clear()
                // The window closes at once (l'admin, 12/12): the gazette shows the publication on its way.
                return PostEditUiState.Done
            }
            photos.zip(draft.photoIds).forEachIndexed { index, (uri, photoId) ->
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

    /** Closed without publishing: the videos reduced for nothing leave the phone, and so do the copies with grimaces. */
    override fun onCleared() {
        // Published, the copies were already read (the background sender keeps its own encoded files),
        // so they leave the phone in every case: no photo of faces stays behind (note C1 of #1084).
        // The local copy of the photo of the album goes too (the album keeps its own).
        if (fromAlbum) sharedPhotos.forEach { grimaces?.forget(it) }
        madeCopies.forEach { copy -> grimaces?.forget(copy) }
        madeCopies.clear()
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
        /** A step of the arrows of the grimaces: 3 % of the longer side of the photo. */
        const val NUDGE = 0.03f

        /** A step of − ＋ of the grimaces. */
        const val RESIZE = 1.15f

        const val WRITE_TIMEOUT_MS = 10_000L
        const val DEFI_READ_MS = 3_000L
        const val ONLINE_RETRIES = 2
        const val RETRY_DELAY_MS = 3_000L
    }
}
