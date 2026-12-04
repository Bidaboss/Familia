package fr.familia.app.feature.goodnews.edit

import fr.familia.app.core.ui.pickGroups
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.GoodNewsRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TreeRepository
import fr.familia.app.core.model.GoodNews
import fr.familia.app.core.model.MonthChallenge
import fr.familia.app.core.photo.BackgroundPhotoSender
import fr.familia.app.core.photo.BackgroundSendState
import fr.familia.app.core.photo.PhotoRefusedException
import fr.familia.app.core.photo.PhotoSendFinish
import fr.familia.app.core.photo.PhotoToSend
import fr.familia.app.core.photo.PhotoUploader
import fr.familia.app.core.photo.follow
import fr.familia.app.core.photo.photoShown
import fr.familia.app.feature.goodnews.goodNewsTargets
import fr.familia.app.feature.goodnews.mentionCandidates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.time.YearMonth
import java.time.ZoneId

/**
 * « Publier une Bonne nouvelle », or change one's own ([postId]). The photos go to Storage first,
 * then the document is written, so nobody ever sees a good news whose photos are missing.
 */
class GoodNewsEditViewModel(
    private val goodNews: GoodNewsRepository?,
    private val members: MemberRepository?,
    private val uploader: PhotoUploader?,
    private val currentMemberId: String,
    private val postId: String?,
    private val isOnline: Flow<Boolean> = flowOf(true),
    /** The challenge of the month: a foyer's one lets the good news count for it (récit 35 bis). */
    private val tree: TreeRepository? = null,
    private val month: YearMonth = YearMonth.now(ZoneId.of("Europe/Paris")),
    /** Opened from « Participer au défi »: linked from the start. */
    private val linkToChallenge: Boolean = false,
    /** Sends the photos then writes the good news in the background, even if the app is closed (AUDIT-8). */
    private val background: BackgroundPhotoSender? = null,
) : ViewModel() {

    private val state = MutableStateFlow<GoodNewsEditUiState>(GoodNewsEditUiState.Loading)
    val uiState: StateFlow<GoodNewsEditUiState> = state.asStateFlow()

    /** The send in progress, which « Annuler l'envoi » stops. */
    private var sending: Job? = null

    /**
     * Kept from one try to the next: the same id, so a retry never makes a second good news, and
     * the photos already sent (by their content URI) are not sent again.
     */
    private var pendingId: String? = null
    private val sentPhotos = mutableMapOf<String, String>()

    /** The send handed to the background, which « Annuler l'envoi » stops too. */
    private var backgroundSend: String? = null

    init {
        viewModelScope.launch {
            state.value = runCatching { initial() }.getOrDefault(GoodNewsEditUiState.Unavailable)
            isOnline.catch { }.collect { online ->
                state.update { if (it is GoodNewsEditUiState.Editing) it.copy(offline = !online) else it }
            }
        }
    }

    private suspend fun initial(): GoodNewsEditUiState {
        val family = members?.observeFamily()?.first() ?: return GoodNewsEditUiState.Unavailable
        val me = family.members.firstOrNull { it.id == currentMemberId } ?: return GoodNewsEditUiState.Unavailable
        val targets = goodNewsTargets(me, family)
        val candidates = mentionCandidates(me, family)
        val groups = pickGroups(candidates, family, me.householdId)
        if (postId == null) {
            val challenge = linkableChallenge()
            val form = GoodNewsForm(forMemberId = me.id, forChallenge = linkToChallenge && challenge != null)
            return GoodNewsEditUiState.Editing(form, null, targets, candidates, groups, challenge = challenge)
        }
        val news = goodNews?.observePost(postId)?.first()
        if (news == null || news.authorId != me.id) return GoodNewsEditUiState.Unavailable
        val form = GoodNewsForm(text = news.text, forMemberId = news.forMemberId, mentionIds = news.mentionIds.toSet())
        return GoodNewsEditUiState.Editing(form, news, targets, candidates, groups)
    }

    private suspend fun linkableChallenge(): MonthChallenge? = try {
        withTimeoutOrNull(3_000) { tree?.observeChallenge(month)?.first() }
            ?.takeIf { it.countsLinkedNews && !it.achieved }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private fun edit(change: (GoodNewsEditUiState.Editing) -> GoodNewsEditUiState.Editing) {
        state.update { current -> if (current is GoodNewsEditUiState.Editing && !current.isSaving) change(current) else current }
    }

    fun setText(text: String) = edit { it.copy(form = it.form.copy(text = text), errors = it.errors - GoodNewsFormError.TextMissing) }

    fun addPhotos(uris: List<String>) = edit {
        if (!it.isNew) it else it.copy(form = it.form.withPhotos(uris), errors = it.errors - GoodNewsFormError.NoPhoto)
    }

    fun removePhoto(uri: String) = edit { it.copy(form = it.form.copy(photos = it.form.photos - uri)) }

    fun setFor(memberId: String) = edit { s ->
        when {
            !s.isNew || s.targets.none { it.id == memberId } -> s
            // Back to « Pour moi »: « Les petits » no longer applies.
            memberId == s.targets.first().id -> s.copy(form = s.form.copy(forMemberId = memberId, littleOnes = false))
            else -> s.copy(form = s.form.copy(forMemberId = memberId))
        }
    }

    /** Who is named, as the picker by household gives them. */
    fun setMentions(ids: Set<String>) = edit { it.copy(form = it.form.copy(mentionIds = ids)) }

    fun toggleMention(memberId: String) = edit {
        val ids = it.form.mentionIds
        it.copy(form = it.form.copy(mentionIds = if (memberId in ids) ids - memberId else ids + memberId))
    }

    fun setForChallenge(linked: Boolean) = edit {
        if (!it.isNew || it.challenge == null) it else it.copy(form = it.form.copy(forChallenge = linked))
    }

    /** « Les petits »: only on a new good news for a child of the household. */
    fun setLittleOnes(on: Boolean) = edit {
        if (!it.isNew || it.form.forMemberId == it.targets.first().id) it else it.copy(form = it.form.copy(littleOnes = on))
    }

    fun dismissFailure() = edit { it.copy(failure = null) }

    fun save() {
        val current = state.value as? GoodNewsEditUiState.Editing ?: return
        if (current.isSaving) return
        val errors = current.form.validate(current.isNew)
        if (errors.isNotEmpty()) {
            state.value = current.copy(errors = errors)
            return
        }
        sending = viewModelScope.launch {
            val existing = current.existing
            val result = if (existing == null) publish(current) else change(existing, current.form)
            state.value = result
        }
    }

    /** « Annuler l'envoi »: the form stays as it was; what was already sent is kept for the next try. */
    fun cancelSending() {
        val current = state.value as? GoodNewsEditUiState.Editing ?: return
        // Once the photos are sent, the write is already on its way: too late to stop it.
        if (!current.isNew || (current.sendingPhoto ?: 0) == 0) return
        sending?.cancel()
        sending = null
        backgroundSend?.let { background?.cancel(it) }
        backgroundSend = null
        state.value = current.copy(sendingPhoto = null, progress = null, failure = null)
    }

    /** The state while sending, keeping what the network collector has seen meanwhile. */
    private fun sendingState(s: GoodNewsEditUiState.Editing, photo: Int, progress: Float?): GoodNewsEditUiState.Editing =
        (state.value as? GoodNewsEditUiState.Editing ?: s).copy(sendingPhoto = photo, progress = progress, failure = null)

    /**
     * Sends one photo. Without network it waits for it to come back, then sends again on its own;
     * with network, a failure is tried again [ONLINE_RETRIES] times before the screen says so.
     */
    private suspend fun sendPhoto(
        s: GoodNewsEditUiState.Editing,
        index: Int,
        total: Int,
        send: suspend (onProgress: (Float) -> Unit) -> Unit,
    ) {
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
                        if (cur is GoodNewsEditUiState.Editing && cur.sendingPhoto == index + 1) cur.copy(progress = (index + part) / total) else cur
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
                // Cut meanwhile: wait for the network at the top of the loop, as often as it takes.
                if (!isOnline.first()) continue
                if (++failures > ONLINE_RETRIES) throw e
                delay(RETRY_DELAY_MS * failures)
            }
        }
    }

    private suspend fun publish(s: GoodNewsEditUiState.Editing): GoodNewsEditUiState {
        val repo = goodNews ?: return s.copy(failure = PublishFailure.Failed)
        val upload = uploader ?: return s.copy(failure = PublishFailure.Failed)
        val me = s.targets.first()
        val forMember = s.targets.firstOrNull { it.id == s.form.forMemberId } ?: me
        val newsId = pendingId ?: repo.newId().also { pendingId = it }
        val draft = GoodNews(
            id = newsId,
            text = s.form.text.trim(),
            // A photo not fully sent gets a new id: Storage never replaces a file half sent before.
            // In the background, a photo keeps its id from one try to the next: one already in Storage is skipped.
            photoIds = s.form.photos.map { uri -> sentPhotos[uri] ?: repo.newId().also { if (background != null) sentPhotos[uri] = it } },
            authorId = me.id,
            authorName = me.firstName,
            forMemberId = forMember.id,
            householdId = forMember.householdId,
            mentionIds = s.form.mentionIds.filter { id -> s.candidates.any { it.id == id } }.sorted(),
            forChallenge = if (s.form.forChallenge && s.challenge != null) s.challenge.month.toString() else null,
            littleOnes = s.form.littleOnes && forMember.id != me.id,
        )
        val total = s.form.photos.size
        if (background != null && total > 0) return publishInBackground(s, background, draft)
        return try {
            s.form.photos.zip(draft.photoIds).forEachIndexed { index, (uri, photoId) ->
                if (sentPhotos[uri] == photoId) return@forEachIndexed
                sendPhoto(s, index, total) { onProgress ->
                    upload.upload(uri, draft.photoPath(photoId), draft.thumbnailPath(photoId), onProgress)
                }
                sentPhotos[uri] = photoId
            }
            state.value = sendingState(s, 0, 1f)
            // The write reaches the local cache at once; past 10 s it is queued and goes later.
            withTimeoutOrNull(WRITE_TIMEOUT_MS) { repo.publish(draft) }
            GoodNewsEditUiState.Done
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            (state.value as? GoodNewsEditUiState.Editing ?: s).copy(sendingPhoto = null, progress = null, failure = PublishFailure.PhotoUnreadable)
        } catch (e: Exception) {
            (state.value as? GoodNewsEditUiState.Editing ?: s).copy(sendingPhoto = null, progress = null, failure = PublishFailure.Failed)
        }
    }

    /** The photos and the good news go to a work of WorkManager; the bar follows it while the screen is open. */
    private suspend fun publishInBackground(s: GoodNewsEditUiState.Editing, sender: BackgroundPhotoSender, draft: GoodNews): GoodNewsEditUiState {
        val total = s.form.photos.size
        return try {
            state.value = sendingState(s, 1, 0f)
            val photos = s.form.photos.zip(draft.photoIds).map { (uri, id) -> PhotoToSend(uri, draft.photoPath(id), draft.thumbnailPath(id)) }
            val sendId = sender.start(photos, PhotoSendFinish.NewGoodNews(draft)).also { backgroundSend = it }
            val end = sender.follow(sendId) { st ->
                if (st is BackgroundSendState.Sending) state.value = sendingState(s, photoShown(st.progress, total), st.progress)
            }
            backgroundSend = null
            if (end is BackgroundSendState.Failed) {
                (state.value as? GoodNewsEditUiState.Editing ?: s).copy(sendingPhoto = null, progress = null, failure = PublishFailure.Failed)
            } else {
                GoodNewsEditUiState.Done
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            (state.value as? GoodNewsEditUiState.Editing ?: s).copy(sendingPhoto = null, progress = null, failure = PublishFailure.PhotoUnreadable)
        } catch (e: Exception) {
            (state.value as? GoodNewsEditUiState.Editing ?: s).copy(sendingPhoto = null, progress = null, failure = PublishFailure.Failed)
        }
    }

    private suspend fun change(existing: GoodNews, form: GoodNewsForm): GoodNewsEditUiState {
        val current = state.value as GoodNewsEditUiState.Editing
        val repo = goodNews ?: return current.copy(failure = PublishFailure.Failed)
        return try {
            state.value = current.copy(sendingPhoto = 0)
            withTimeoutOrNull(WRITE_TIMEOUT_MS) { repo.edit(existing.id, form.text.trim(), form.mentionIds.sorted()) }
            GoodNewsEditUiState.Done
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            current.copy(sendingPhoto = null, failure = PublishFailure.Failed)
        }
    }

    private companion object {
        const val WRITE_TIMEOUT_MS = 10_000L
        const val ONLINE_RETRIES = 2
        const val RETRY_DELAY_MS = 3_000L
    }
}
