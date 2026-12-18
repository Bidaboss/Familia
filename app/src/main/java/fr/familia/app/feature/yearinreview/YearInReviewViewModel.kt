package fr.familia.app.feature.yearinreview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.GoodNewsRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.GoodNews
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class YearInReviewUiState(
    val loading: Boolean = true,
    val pages: List<ReviewPage> = emptyList(),
    /** The family, or every part of the year, could not be read (REG-15): the error, not an empty story. */
    val failed: Boolean = false,
)

/**
 * The story of [year] for [currentMemberId], read live from what they can already see. Nothing is
 * written and no task runs on the server. A part that cannot be read is left out, never the story.
 */
class YearInReviewViewModel(
    members: MemberRepository?,
    goodNews: GoodNewsRepository?,
    events: EventRepository?,
    trips: TripRepository?,
    currentMemberId: String,
    year: Int,
    today: LocalDate,
    now: Instant = Instant.now(),
    zone: ZoneId = FAMILY_ZONE,
) : ViewModel() {

    /** « Réessayer »: everything is read again. */
    private val tries = MutableStateFlow(0)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<YearInReviewUiState> =
        if (members == null) {
            MutableStateFlow(YearInReviewUiState(loading = false, pages = listOf(ReviewPage.Intro(year), ReviewPage.Thanks)))
        } else tries.flatMapLatest {
            val start = LocalDate.of(year, 1, 1)
            val from = start.atStartOfDay(zone).toInstant()
            val to = start.plusYears(1).atStartOfDay(zone).toInstant()
            val zoneYear = { i: Instant -> i.atZone(zone).year }
            val ofYear = combine(
                goodNews?.observeBetween(from, to).part(),
                events?.observeBetween(start, start.withDayOfYear(start.lengthOfYear())).part(),
                trips?.observeFollowedTrips(currentMemberId).part(),
            ) { n, e, t -> Parts(n.items, e.items, t.items, allFailed = n.failed && e.failed && t.failed) }
            combine(members.observeFamily(), ofYear) { family, parts ->
                val me = family.members.firstOrNull { it.id == currentMemberId }
                    ?: return@combine YearInReviewUiState(loading = false, pages = listOf(ReviewPage.Intro(year), ReviewPage.Thanks))
                if (parts.allFailed) return@combine YearInReviewUiState(loading = false, failed = true)
                val review = buildYearInReview(year, me, today, now, parts.news, parts.events, parts.trips, family, zone)
                YearInReviewUiState(loading = false, pages = reviewPages(review))
            }
                .onStart { emit(YearInReviewUiState()) }
                .catch { e -> if (e is CancellationException) throw e else emit(YearInReviewUiState(loading = false, failed = true)) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YearInReviewUiState())

    fun retry() {
        tries.value++
    }

    private data class Parts(
        val news: List<GoodNews>,
        val events: List<Event>,
        val trips: List<Trip>,
        val allFailed: Boolean,
    )
}

/** A part of the year and whether it could not be read: alone, it counts as empty. */
private class Part<T>(val items: List<T>, val failed: Boolean = false)

private fun <T> Flow<List<T>>?.part(): Flow<Part<T>> =
    this?.map { Part(it) }?.catch { e -> if (e is CancellationException) throw e else emit(Part(emptyList(), failed = true)) }
        ?: flowOf(Part(emptyList()))

/** A part that cannot be read (rules, offline) counts as empty. */

