package fr.familia.app.feature.yearinreview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.GoodNewsRepository
import fr.familia.app.core.data.HelpRequestRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.GoodNews
import fr.familia.app.core.model.HelpRequest
import fr.familia.app.core.model.Trip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class YearInReviewUiState(val loading: Boolean = true, val pages: List<ReviewPage> = emptyList())

/**
 * The story of [year] for [currentMemberId], read live from what they can already see. Nothing is
 * written and no task runs on the server. A part that cannot be read is left out, never the story.
 */
class YearInReviewViewModel(
    members: MemberRepository?,
    goodNews: GoodNewsRepository?,
    events: EventRepository?,
    helps: HelpRequestRepository?,
    trips: TripRepository?,
    currentMemberId: String,
    year: Int,
    today: LocalDate,
    now: Instant = Instant.now(),
    zone: ZoneId = FAMILY_ZONE,
) : ViewModel() {

    val uiState: StateFlow<YearInReviewUiState> =
        if (members == null) {
            MutableStateFlow(YearInReviewUiState(loading = false, pages = listOf(ReviewPage.Intro(year), ReviewPage.Thanks)))
        } else {
            val start = LocalDate.of(year, 1, 1)
            val from = start.atStartOfDay(zone).toInstant()
            val to = start.plusYears(1).atStartOfDay(zone).toInstant()
            val zoneYear = { i: Instant -> i.atZone(zone).year }
            val ofYear = combine(
                goodNews?.observeBetween(from, to).orEmpty(),
                events?.observeBetween(start, start.withDayOfYear(start.lengthOfYear())).orEmpty(),
                helps?.observeMine(currentMemberId).orEmpty(),
                trips?.observeFollowedTrips(currentMemberId).orEmpty(),
            ) { n, e, h, t -> Parts(n, e, h, t) }
            combine(members.observeFamily(), ofYear) { family, parts ->
                val me = family.members.firstOrNull { it.id == currentMemberId }
                    ?: return@combine YearInReviewUiState(loading = false, pages = listOf(ReviewPage.Intro(year), ReviewPage.Thanks))
                val review = buildYearInReview(year, me, today, now, parts.news, parts.events, parts.helps, parts.trips, family, zone)
                YearInReviewUiState(loading = false, pages = reviewPages(review))
            }
                .catch { e -> if (e is CancellationException) throw e else emit(YearInReviewUiState(loading = false, pages = listOf(ReviewPage.Intro(year), ReviewPage.Thanks))) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), YearInReviewUiState())
        }

    private data class Parts(
        val news: List<GoodNews>,
        val events: List<Event>,
        val helps: List<HelpRequest>,
        val trips: List<Trip>,
    )
}

/** A part that cannot be read (rules, offline) counts as empty. */
private fun <T> Flow<List<T>>.safe(): Flow<List<T>> = catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }

private fun <T> Flow<List<T>>?.orEmpty(): Flow<List<T>> = this?.safe() ?: flowOf(emptyList())
