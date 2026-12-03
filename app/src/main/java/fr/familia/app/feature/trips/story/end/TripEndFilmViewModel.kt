package fr.familia.app.feature.trips.story.end

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.album.FilmState
import fr.familia.app.core.data.FilmPublication
import fr.familia.app.core.data.TripEndFilmRepository
import fr.familia.app.core.data.TripEndFilms
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.PhotoStorage
import fr.familia.app.core.video.FilmStyle
import fr.familia.app.core.video.PhotoFilmMaker
import fr.familia.app.feature.trips.photos.TripFilmPlan
import fr.familia.app.feature.trips.photos.TripFilmShot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.ceil

/** Where the publication of the film of the trip stands. */
sealed interface EndFilmPublish {
    data object Idle : EndFilmPublish
    data object Working : EndFilmPublish

    /** [alreadyThere]: published by someone else first; theirs stays. */
    data class Done(val alreadyThere: Boolean) : EndFilmPublish

    /** [tooBig]: over the 20 Mo the rules allow. */
    data class Failed(val tooBig: Boolean = false) : EndFilmPublish
}

/**
 * The film of the trip made of its stories (écran F): made on this phone to watch or save, then
 * published once by the creator of the trip. The file made for « Voir » is the one sent.
 */
class TripEndFilmViewModel(
    private val storage: PhotoStorage?,
    private val maker: PhotoFilmMaker?,
    private val films: TripEndFilmRepository?,
    private val tripId: String,
    private val filmsDir: File,
    /** Writes the card of a day and gives its address; on Android, writeTitleCard. */
    private val titleCard: (TripFilmShot.Title, File) -> File,
) : ViewModel() {
    private val film = MutableStateFlow<FilmState>(FilmState.Idle)
    val filmState: StateFlow<FilmState> = film.asStateFlow()
    private val publishing = MutableStateFlow<EndFilmPublish>(EndFilmPublish.Idle)
    val publishState: StateFlow<EndFilmPublish> = publishing.asStateFlow()
    private var job: Job? = null
    private var madeOf: TripFilmPlan? = null

    val canPublish: Boolean get() = storage != null && maker != null && films != null

    /** Makes the film of [plan] on the phone, unless it is made already. */
    fun make(plan: TripFilmPlan?) {
        if (plan == null || film.value == FilmState.Making) return
        if (film.value is FilmState.Ready && madeOf == plan) return
        job = viewModelScope.launch { film.value = makeNow(plan)?.let { FilmState.Ready(it.absolutePath) } ?: FilmState.Failed }
    }

    /** The plan changed (a story completed or retouched): the film is made again at the next « Voir ». */
    fun keepFor(plan: TripFilmPlan?) {
        if (film.value is FilmState.Ready && plan != madeOf) film.value = FilmState.Idle
    }

    fun cancel() {
        job?.cancel()
        film.value = FilmState.Idle
        if (publishing.value == EndFilmPublish.Working) publishing.value = EndFilmPublish.Idle
    }

    /** « Publier le film dans la gazette »: the film made (or made now), sent once for all. */
    fun publish(me: Member, plan: TripFilmPlan?) {
        val repository = films ?: return
        if (plan == null || publishing.value == EndFilmPublish.Working) return
        publishing.value = EndFilmPublish.Working
        job = viewModelScope.launch {
            publishing.value = try {
                val ready = (film.value as? FilmState.Ready)?.takeIf { madeOf == plan }?.let { File(it.path) }
                val file = ready ?: makeNow(plan)?.also { film.value = FilmState.Ready(it.absolutePath) }
                when {
                    file == null -> EndFilmPublish.Failed()
                    file.length() > TripEndFilms.MAX_BYTES -> EndFilmPublish.Failed(tooBig = true)
                    else -> {
                        val seconds = ceil(plan.seconds).toInt().coerceIn(1, TripEndFilms.MAX_SECONDS)
                        val stories = plan.storyCount().coerceIn(1, TripEndFilms.MAX_STORIES)
                        EndFilmPublish.Done(alreadyThere = repository.publish(tripId, me, file, seconds, stories) == FilmPublication.AlreadyThere)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                EndFilmPublish.Failed()
            }
        }
    }

    private suspend fun makeNow(plan: TripFilmPlan): File? {
        val files = storage ?: return null
        val made = maker ?: return null
        film.value = FilmState.Making
        madeOf = plan
        return try {
            val cards = File(filmsDir, "jours-$tripId")
            val urls = plan.shots.map { shot ->
                when (shot) {
                    is TripFilmShot.Title -> withContext(Dispatchers.IO) { titleCard(shot, cards).toURI().toString() }
                    is TripFilmShot.Photo -> files.downloadUrl(shot.photo.photoPath)
                    is TripFilmShot.Image -> files.downloadUrl(shot.path)
                }
            }
            val output = File(filmsDir, "voyage-stories-$tripId.mp4")
            made.make(urls, plan.secondsPerShot, output, FilmStyle.Trip)
            output
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }
}
