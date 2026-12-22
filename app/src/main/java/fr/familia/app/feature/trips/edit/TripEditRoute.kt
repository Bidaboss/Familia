package fr.familia.app.feature.trips.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.BuildConfig
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.TripLandscape
import fr.familia.app.core.place.Place
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.feature.trips.PlaceCover
import fr.familia.app.feature.trips.map.GeoPoint
import fr.familia.app.feature.trips.map.TripMapBackdrop
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Connects the trip form to its ViewModel. [onSaved] gets the trip to show (a new one opens at
 * once) and the name of its destination when one was chosen, [onDeleted] closes the trip too,
 * [onBack] leaves without saving. A new trip starts
 * with the question of its destination (récit 95).
 */
@Composable
fun TripEditRoute(
    container: AppContainer?,
    currentMember: Member,
    tripId: String?,
    onSaved: (tripId: String, firstPlace: String?) -> Unit,
    onDeleted: () -> Unit,
    onBack: () -> Unit,
) {
    val viewModel: TripEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                TripEditViewModel(
                    container?.tripRepository,
                    container?.memberRepository,
                    currentMember.id,
                    tripId,
                    savedState = createSavedStateHandle(),
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Plusieurs familles (DEV-9): who of the creator's other families may follow the trip.
    val editing = state is TripEditUiState.Editing
    LaunchedEffect(container, currentMember.email, editing) {
        if (!editing) return@LaunchedEffect
        val groups = loadGuestGroups(container, currentMember)
        // Those ticked before they had the app wait apart from the trip: read only if there is a choice.
        val pending = if (groups.isEmpty() || tripId == null) emptyList() else container?.tripRepository?.pendingGuests(tripId).orEmpty()
        viewModel.setGuestChoices(groups, pending)
    }
    var asking by rememberSaveable { mutableStateOf(tripId == null) }
    var query by rememberSaveable { mutableStateOf("") }
    var chosen by rememberSaveable(stateSaver = PlaceSaver) { mutableStateOf<Place?>(null) }
    var search by remember { mutableStateOf<DestinationSearch>(DestinationSearch.Idle) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    LaunchedEffect(state) {
        val done = state as? TripEditUiState.Done ?: return@LaunchedEffect
        if (done.deleted) {
            AppMessages.say(context.getString(R.string.trip_deleted))
            onDeleted()
        } else done.tripId?.let { onSaved(it, chosen?.let(::destinationName)) }
    }
    // DESIGN-103 A: the places come while the member types, after a short pause; a new letter cancels the question.
    LaunchedEffect(query, asking) {
        if (!asking) return@LaunchedEffect
        val typed = suggestionQuery(query, chosen) ?: run {
            // Back under three letters (erased): the old places go away.
            if (chosen == null && search !is DestinationSearch.Idle && query.trim().length < SUGGEST_MIN_CHARS) search = DestinationSearch.Idle
            return@LaunchedEffect
        }
        delay(SUGGEST_PAUSE_MS)
        search = DestinationSearch.Searching
        val places = container?.placeLocator?.suggest(typed).orEmpty()
        // A late answer for an older text is dropped, as for the « Chercher » button.
        if (query.trim() == typed) {
            search = if (places.isEmpty()) DestinationSearch.NothingFound else DestinationSearch.Found(places)
        }
    }
    if (asking && state is TripEditUiState.Editing) {
        TripDestinationScreen(
            query = query,
            search = search,
            chosen = chosen,
            onQueryChange = { query = it; chosen = null; search = DestinationSearch.Idle },
            onSearch = {
                val typed = query.trim()
                if (typed.isNotEmpty()) {
                    search = DestinationSearch.Searching
                    scope.launch {
                        val places = container?.placeLocator?.suggest(typed).orEmpty()
                        // The member typed again meanwhile: that answer is for another text.
                        if (query.trim() == typed) {
                            search = if (places.isEmpty()) DestinationSearch.NothingFound else DestinationSearch.Found(places)
                        }
                    }
                }
            },
            onPick = { chosen = it },
            onContinue = {
                chosen?.let { place -> viewModel.update { form -> if (form.title.isBlank()) form.copy(title = destinationName(place)) else form } }
                asking = false
            },
            onTypeAName = { chosen = null; asking = false },
            globeToken = fr.familia.app.BuildConfig.MAPBOX_PUBLIC_TOKEN,
            onBack = onBack,
        )
        return
    }
    // The image of the place (règle 12): the destination chosen for a new trip, the first placed step of a trip.
    val steps by remember(tripId) {
        tripId?.let { id -> container?.tripRepository?.observeSteps(id) }
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val trip by remember(tripId) {
        tripId?.let { id -> container?.tripRepository?.observeTrip(id) }
            ?.catch { e -> if (e is CancellationException) throw e else emit(null) }
            ?: flowOf(null)
    }.collectAsStateWithLifecycle(null)
    val firstStep = steps.firstOrNull { it.hasPosition } ?: steps.firstOrNull()
    val coverPlace = chosen?.let(::destinationName) ?: firstStep?.place?.substringBefore(',')?.trim()
    val coverPoint = chosen?.let { GeoPoint(it.lat, it.lng) } ?: firstStep?.takeIf { it.hasPosition }?.let { GeoPoint(it.lat!!, it.lng!!) }
    val landscape = (state as? TripEditUiState.Editing)?.form?.landscape ?: TripLandscape.Dunes
    // Changing a trip keeps its map open above the form (règles 4, 6, 9), and « Modifier » plays the arrival of the
    // reference video (récit 111); a new trip has no step yet: the form alone.
    TripMapBackdrop(token = BuildConfig.MAPBOX_PUBLIC_TOKEN, trip = trip, steps = steps, focusId = null, arrival = tripId != null) { inSheet ->
        TripEditScreen(
            state = state,
            onChange = viewModel::update,
            // The destination chosen first becomes the first step of the new trip (retour du 25/11 soir).
            onSave = { viewModel.save(if (tripId == null) chosen?.let { fr.familia.app.feature.trips.step.choiceOf(it) } else null) },
            onDelete = viewModel::delete,
            onBack = onBack,
            cover = { modifier ->
                // No photo is looked for (demande du 29/11 soir): the chosen landscape.
                PlaceCover(coverPlace, coverPoint, landscape, null, modifier)
            },
            inSheet = inSheet,
        )
    }
}

/** Keeps the chosen destination when Android recreates the screen. */
private val PlaceSaver = listSaver<Place?, Any?>(
    save = { place -> if (place == null) emptyList() else listOf(place.lat, place.lng, place.name, place.address) },
    restore = { saved ->
        if (saved.isEmpty()) null else Place(saved[0] as Double, saved[1] as Double, saved[2] as String?, saved[3] as String?)
    },
)

/**
 * The members of each other family of [me] (never [me]), by family, with the app or not yet: one
 * without it waits under pendingGuestId and follows the trip at their first sign-in. Empty for a
 * member of one family, or when a family cannot be read.
 */
private suspend fun loadGuestGroups(container: AppContainer?, me: Member): List<GuestGroup> {
    val (_, others) = fr.familia.app.core.family.otherFamiliesOf(container, me) ?: return emptyList()
    // Someone in both families (same id) already follows as a member of this one.
    val here = try {
        container?.memberRepository?.observeFamily()?.first()?.members.orEmpty().map { it.id }.toSet()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        emptySet()
    }
    return others.mapNotNull { other ->
        val family = try {
            other.container.memberRepository?.observeFamily()?.first()
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        } ?: return@mapNotNull null
        val people = family.members.filter { it.id != other.meId && it.id !in here && !it.email.equals(me.email, ignoreCase = true) }
        if (people.isEmpty()) {
            null
        } else {
            GuestGroup(
                other.tag,
                people.map { GuestChoice(it.id, it.uid?.takeIf { uid -> uid.isNotEmpty() } ?: fr.familia.app.core.model.pendingGuestId(it.id), it.firstName, other.tag.id) },
                people,
                // By household, as the creator's own family; one without a household under the family's name.
                fr.familia.app.core.ui.pickGroups(people, family, othersName = other.tag.name),
            )
        }
    }
}
