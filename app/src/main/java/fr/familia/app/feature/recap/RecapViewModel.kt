package fr.familia.app.feature.recap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.GoodNewsRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TreeRepository
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.model.GoodNews
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MonthChallenge
import fr.familia.app.core.model.Trip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

sealed interface RecapUiState {
    data object Loading : RecapUiState
    data class Ready(val recap: WeekRecap, val today: LocalDate) : RecapUiState

    /** Nothing to show because the parts could not be read (REG-15): not « Une semaine calme ». */
    data object Error : RecapUiState
}

/** Which parts of the week show: each follows its own module. */
data class RecapParts(val goodNews: Boolean, val trips: Boolean, val tree: Boolean)

/**
 * « La semaine de la famille » (récit 36). Each part is read on its own: one that fails or whose
 * module is off is left out, and the rest still shows.
 */
class RecapViewModel(
    goodNews: GoodNewsRepository?,
    members: MemberRepository?,
    trips: TripRepository?,
    tree: TreeRepository?,
    memberId: String,
    parts: RecapParts,
    today: LocalDate,
    clock: () -> Instant = Instant::now,
) : ViewModel() {

    /** A part and whether it could not be read: alone, it is left out and the rest shows. */
    private class Part<T>(val value: T, val failed: Boolean = false)

    private fun <T> Flow<T>.orElse(value: T): Flow<Part<T>> =
        map { Part(it) }.catch { e -> if (e is CancellationException) throw e else emit(Part(value, failed = true)) }

    private val news: Flow<Part<List<GoodNews>>> =
        if (parts.goodNews && goodNews != null) goodNews.observeLatest(READ).orElse(emptyList()) else flowOf(Part(emptyList()))
    private val family: Flow<Part<List<Member>>> =
        members?.observeFamily()?.map { it.members }?.orElse(emptyList()) ?: flowOf(Part(emptyList()))
    private val followed: Flow<Part<List<Trip>>> =
        if (parts.trips && trips != null) trips.observeFollowedTrips(memberId).orElse(emptyList()) else flowOf(Part(emptyList()))
    private val challenge: Flow<Part<MonthChallenge?>> =
        if (parts.tree && tree != null) tree.observeChallenge(YearMonth.from(today)).orElse(null) else flowOf(Part(null))

    /** « Réessayer »: every part is read again. */
    private val tries = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<RecapUiState> = tries.flatMapLatest { attempt ->
        combine(news, family, followed, challenge) { n, f, t, c ->
            val recap = WeekRecap(
                photos = WeekRecap.photos(n.value, memberId, clock()),
                birthdays = WeekRecap.birthdays(f.value, today),
                challenge = c.value,
                trips = WeekRecap.tripsUnderWay(t.value, today),
            )
            // Empty because something failed: the error and « Réessayer », never « Une semaine calme ».
            if (recap.isEmpty && (n.failed || f.failed || t.failed || c.failed)) RecapUiState.Error else RecapUiState.Ready(recap, today)
        }.onStart { if (attempt > 0) emit(RecapUiState.Loading) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecapUiState.Loading)

    fun retry() {
        tries.value++
    }

    private companion object {
        /** More than a week of good news, in a family of 13. */
        const val READ = 40
    }
}
