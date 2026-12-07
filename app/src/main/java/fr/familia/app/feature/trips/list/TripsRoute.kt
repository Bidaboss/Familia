package fr.familia.app.feature.trips.list

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import androidx.compose.ui.platform.LocalContext
import androidx.core.os.bundleOf
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.openInFamily
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.notifications.FamiliaMessagingService
import fr.familia.app.core.model.Member
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf

/** Connects the trip list to its ViewModel. */
@Composable
fun TripsRoute(
    container: AppContainer?,
    currentMember: Member,
    onOpenTrip: (tripId: String) -> Unit,
    onAddTrip: () -> Unit,
    onBack: (() -> Unit)?,
    onOpenAlbums: (() -> Unit)? = null,
    globeToken: String = "",
    onOpenCarnet: (() -> Unit)? = null,
    onAccount: (() -> Unit)? = null,
    /** Plusieurs familles (DEV-9): a trip of another family followed as a guest. */
    onOpenGuestTrip: (familyId: String, tripId: String) -> Unit = { _, _ -> },
) {
    val viewModel: TripsViewModel = viewModel(
        factory = viewModelFactory {
            initializer { TripsViewModel(container?.tripRepository, container?.memberRepository, currentMember.id) }
        },
    )
    // Plusieurs familles (récit 145): the trips followed in the member's other families too.
    LaunchedEffect(container, currentMember.email) {
        otherFamiliesOf(container, currentMember)?.let { (open, others) ->
            val sources = others.mapNotNull { other ->
                val trips = other.container.tripRepository ?: return@mapNotNull null
                val members = other.container.memberRepository ?: return@mapNotNull null
                TripsSource(other.tag, trips, members, other.meId)
            }
            if (sources.isNotEmpty()) viewModel.setOtherFamilies(open, sources)
        }
    }
    // Plusieurs familles (DEV-9): the trips of other families shared with this account.
    val sharedLabel = stringResource(R.string.guest_trip_mark)
    LaunchedEffect(container, currentMember.uid) {
        val uid = currentMember.uid ?: return@LaunchedEffect
        val repo = container?.tripRepository ?: return@LaunchedEffect
        val mine = try {
            currentMember.email?.let { container.memberRepository?.familiesOf(it) }.orEmpty().toSet()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptySet()
        } + container.openFamilyId
        repo.observeGuestTrips(uid)
            .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            .collect { list ->
                // A trip of a family the member belongs to shows as theirs, never twice.
                viewModel.setGuestTrips(
                    list.filter { it.familyId !in mine }.map { shared ->
                        TripSummary(shared.trip, listOf(shared.trip.creatorName), family = fr.familia.app.core.family.FamilyTag(shared.familyId, sharedLabel, 7))
                    },
                )
            }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val elsewhere = (state as? TripsUiState.Success)?.let { s ->
        (s.ongoing + s.upcoming + s.past).mapNotNull { t -> t.family?.id?.takeIf { it != container?.openFamilyId }?.let { t.trip.id to it } }.toMap()
    }.orEmpty()
    val guestOf = (state as? TripsUiState.Success)?.let { s ->
        val mine = (s.ongoing + s.upcoming + s.past).filter { it.family?.name == sharedLabel }
        mine.associate { it.trip.id to it.family!!.id }
    }.orEmpty()
    val openTrip: (String) -> Unit = { id ->
        val guestFamily = guestOf[id]
        val familyId = elsewhere[id]
        when {
            guestFamily != null -> onOpenGuestTrip(guestFamily, id)
            familyId == null -> onOpenTrip(id)
            else -> openInFamily(context, container, familyId, bundleOf(FamiliaMessagingService.EXTRA_TRIP_ID to id))
        }
    }
    // The destinations added by hand to the carnet (récit 107): in Souvenirs and on the globe.
    val handAdded by remember(currentMember.id) {
        container?.travelPlaceRepository?.observePlaces(currentMember.id)
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    TripsScreen(state = state, onRetry = viewModel::retry, onOpenTrip = openTrip, onAddTrip = onAddTrip, onBack = onBack, onOpenAlbums = onOpenAlbums, globeToken = globeToken, onOpenCarnet = onOpenCarnet, handAdded = handAdded, account = currentMember, onAccount = onAccount)
}
