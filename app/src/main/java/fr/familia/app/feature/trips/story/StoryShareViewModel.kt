package fr.familia.app.feature.trips.story

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.StoryShare
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripStories
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.data.TripStoryRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.video.PreparedVideo
import fr.familia.app.core.video.VideoPublisher
import fr.familia.app.core.video.VideoTooBigException
import fr.familia.app.core.video.VideoTooLongException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

/** A video chosen « Du téléphone » for the story, reduced on the phone, not sent yet. */
data class StoryVideoDraft(val id: String, val prepared: PreparedVideo) {
    val video: StoryVideo get() = StoryVideo(id, null, StoryDay.seconds(prepared.durationMs))
}

/** Why « Ma story » says no. */
enum class StoryShareProblem { Failed, Full, VideoTooLong, VideoTooBig, VideoUnreadable }

data class StoryShareUiState(
    /** The photos of the album left out (touched once); every other one offered is in the story. */
    val unticked: Set<String> = emptySet(),
    val caption: String = "",
    val videos: List<StoryVideoDraft> = emptyList(),
    /** A video being reduced, its progress from 0 to 1. */
    val preparing: Float? = null,
    val publishing: Boolean = false,
    val problem: StoryShareProblem? = null,
    /** Set once shared: the screen closes. */
    val done: StoryShare? = null,
) {
    /** Something would be lost by leaving; while it is being sent, leaving loses nothing. */
    val dirty: Boolean
        get() = !publishing && (caption.isNotBlank() || unticked.isNotEmpty() || videos.isNotEmpty() || preparing != null)
}

/**
 * « Ma story » (récit 142, écrans B et E): the photos of the day ticked, the videos « Du téléphone »,
 * the word of the first one who shares. The photos come from the album (the page adds them there
 * first); the videos are reduced here and sent after the story names them (VideoUploads).
 */
class StoryShareViewModel(
    private val stories: TripStoryRepository?,
    private val videos: VideoPublisher?,
    private val tripId: String,
    private val me: Member,
) : ViewModel() {
    private val _uiState = MutableStateFlow(StoryShareUiState())
    val uiState: StateFlow<StoryShareUiState> = _uiState.asStateFlow()

    /** The video being reduced. */
    private var preparation: Job? = null

    val canAddVideos: Boolean get() = videos != null

    fun toggle(photoId: String) = _uiState.update { s ->
        s.copy(unticked = if (photoId in s.unticked) s.unticked - photoId else s.unticked + photoId, problem = null)
    }

    fun setCaption(text: String) = _uiState.update { it.copy(caption = text.take(TripStories.MAX_CAPTION)) }

    fun removeVideo(id: String) = _uiState.update { s -> s.copy(videos = s.videos.filterNot { it.id == id }, problem = null) }

    /** After a share: a new « Ma story » starts empty. */
    fun reset() = _uiState.update { StoryShareUiState() }

    /**
     * Left without sharing: the next « Ma story » starts empty, and a video still being reduced does
     * not come back into it. While it is being sent nothing changes: a failure keeps the word and the
     * choice, and the story cannot be sent twice.
     */
    fun abandon() {
        if (_uiState.value.publishing) return
        preparation?.cancel()
        reset()
    }

    fun dismissProblem() = _uiState.update { it.copy(problem = null) }

    /** Reduces the video [source] on the phone; it joins the story once ready. */
    fun addVideo(source: String) {
        val publisher = videos ?: return
        if (_uiState.value.preparing != null) return
        _uiState.update { it.copy(preparing = 0f, problem = null) }
        preparation = viewModelScope.launch {
            val problem = try {
                val prepared = publisher.prepare(source) { p -> if (isActive) _uiState.update { it.copy(preparing = p) } }
                ensureActive()
                _uiState.update { it.copy(videos = it.videos + StoryVideoDraft(StoryDay.newVideoId(), prepared)) }
                null
            } catch (e: CancellationException) {
                throw e
            } catch (e: VideoTooLongException) {
                StoryShareProblem.VideoTooLong
            } catch (e: VideoTooBigException) {
                StoryShareProblem.VideoTooBig
            } catch (e: Exception) {
                StoryShareProblem.VideoUnreadable
            }
            _uiState.update { it.copy(preparing = null, problem = problem) }
        }
    }

    /** What goes in: the photos [offered] still ticked, and the videos ready. */
    fun chosen(offered: List<String>): List<String> = offered.filterNot { it in _uiState.value.unticked }

    /** True when [count] new elements, [videoCount] of them videos, fit in [story]. */
    fun fits(story: TripStory?, count: Int, videoCount: Int): Boolean =
        count + (story?.size ?: 0) <= TripStories.MAX_ELEMENTS && videoCount + (story?.videoCount ?: 0) <= TripStories.MAX_VIDEOS

    /**
     * Shares the photos [offered] still ticked and the videos for [day]: creates the story with the
     * word when there is none, adds to it otherwise. The videos go once the story names them.
     */
    fun share(day: LocalDate, offered: List<String>, story: TripStory?) {
        val repository = stories ?: return
        val state = _uiState.value
        if (state.publishing || state.preparing != null) return
        val photos = chosen(offered)
        val drafts = state.videos
        if (photos.isEmpty() && drafts.isEmpty()) return
        if (!fits(story, photos.size + drafts.size, drafts.size)) {
            _uiState.update { it.copy(problem = StoryShareProblem.Full) }
            return
        }
        _uiState.update { it.copy(publishing = true, problem = null) }
        viewModelScope.launch {
            val result = try {
                repository.share(tripId, me, day, state.caption, photos, drafts.map { it.video })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (result == StoryShare.Created || result == StoryShare.Added) {
                val publisher = videos
                if (publisher != null) {
                    drafts.forEach { draft ->
                        publisher.send(
                            draft.prepared,
                            TripStories.videoPath(tripId, me.id, draft.id),
                            TripStories.thumbnailPath(tripId, me.id, draft.id),
                            "trips/$tripId/stories/$day",
                        )
                    }
                }
            }
            _uiState.update {
                when (result) {
                    null -> it.copy(publishing = false, problem = StoryShareProblem.Failed)
                    StoryShare.Full -> it.copy(publishing = false, problem = StoryShareProblem.Full)
                    else -> it.copy(publishing = false, done = result)
                }
            }
        }
    }
}
