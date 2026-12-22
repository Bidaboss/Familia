package fr.familia.app.feature.trips.place

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.place.FoundPlace
import fr.familia.app.core.place.PlaceSearch
import fr.familia.app.core.place.PlaceSearchAnswer
import fr.familia.app.core.place.SearchFailure
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What the search of a place shows under its field. */
sealed interface PlaceSearchResults {
    data object Loading : PlaceSearchResults

    /** The destination has no point on the map: only a typed name can be added. */
    data object NoPoint : PlaceSearchResults

    /** OpenStreetMap did not answer, and why (retour E-45). */
    data class Failed(val cause: SearchFailure) : PlaceSearchResults

    /** Nearest first; empty when nothing matches. */
    data class Found(val places: List<FoundPlace>) : PlaceSearchResults
}

data class PlaceSearchUiState(
    val kind: TripPlaceKind,
    val text: String = "",
    val results: PlaceSearchResults = PlaceSearchResults.Loading,
    /**
     * A question is on its way (VOB-01). The places found before stay shown, under a thin
     * bar: a key typed never empties the list.
     */
    val searching: Boolean = false,
    /** How long the question has waited: the screen explains past 4 s, offers « Réessayer » past 10 s. */
    val wait: SearchWait = SearchWait.Short,
)

/** How long a search has been waiting (VOB-01). */
enum class SearchWait {
    Short,

    /** Past [SLOW_SEARCH_MS]: « C'est un peu long… ». */
    Long,

    /** Past [STUCK_SEARCH_MS]: « Réessayer », and the way out « Écris le nom puis touche Ajouter ». */
    VeryLong,
}

/** When the screen says the search is long, then offers to try again (VOB-01). */
const val SLOW_SEARCH_MS = 4_000L
const val STUCK_SEARCH_MS = 10_000L

/**
 * The search dedicated to each kind of place (récit 103, règle 20): the named accommodations,
 * restaurants or spots around the point of the destination, then those whose name holds the typed
 * words, a short while after the last key. Nothing is stored; only the point and the words leave
 * the phone.
 */
class PlaceSearchViewModel(
    private val search: PlaceSearch?,
    kind: TripPlaceKind,
    private val lat: Double?,
    private val lng: Double?,
    private val waitMillis: Long = 600,
    /** Keeps the typed words when Android stops the app in the background. */
    private val savedState: SavedStateHandle = SavedStateHandle(),
    /** What was typed while the destination was still read (VOB-103). */
    startText: String = "",
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaceSearchUiState(kind = kind, text = savedState.get<String>(TEXT) ?: startText.take(MAX_PLACE_NAME)))
    val uiState: StateFlow<PlaceSearchUiState> = _uiState.asStateFlow()

    private var job: Job? = null
    private var clock: Job? = null

    init {
        run(wait = false)
    }

    fun type(text: String) {
        val clean = text.take(MAX_PLACE_NAME)
        val before = _uiState.value.text
        if (clean == before) return
        savedState[TEXT] = clean
        _uiState.value = _uiState.value.copy(text = clean)
        // Only the words count: a space added at the end asks nothing new.
        if (clean.trim() != before.trim()) run(wait = true)
    }

    fun retry() = run(wait = false)

    private fun run(wait: Boolean) {
        job?.cancel()
        val service = search
        if (service == null || lat == null || lng == null) {
            _uiState.value = _uiState.value.copy(results = PlaceSearchResults.NoPoint)
            return
        }
        val state = _uiState.value
        // The places already found stay (VOB-01); anything else becomes the skeleton.
        val kept = state.results.takeIf { it is PlaceSearchResults.Found } ?: PlaceSearchResults.Loading
        _uiState.value = state.copy(results = kept, searching = true, wait = SearchWait.Short)
        clock?.cancel()
        clock = viewModelScope.launch {
            delay(SLOW_SEARCH_MS)
            _uiState.value = _uiState.value.copy(wait = SearchWait.Long)
            delay(STUCK_SEARCH_MS - SLOW_SEARCH_MS)
            _uiState.value = _uiState.value.copy(wait = SearchWait.VeryLong)
        }
        job = viewModelScope.launch {
            if (wait) delay(waitMillis)
            val results = when (val answer = service.search(lat, lng, state.kind, state.text.trim(), onNear = ::showNear)) {
                is PlaceSearchAnswer.Found -> PlaceSearchResults.Found(answer.places)
                is PlaceSearchAnswer.Failed -> PlaceSearchResults.Failed(answer.cause)
            }
            clock?.cancel()
            _uiState.value = _uiState.value.copy(results = results, searching = false, wait = SearchWait.Short)
        }
    }

    /** The places close by are shown at once, the search going on further (VOB-104). */
    private fun showNear(places: List<FoundPlace>) {
        _uiState.value = _uiState.value.copy(results = PlaceSearchResults.Found(places))
    }

    private companion object {
        const val TEXT = "place_search_text"
    }
}
