package fr.familia.app.feature.feed

import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.TripEndFilm
import fr.familia.app.core.data.TripEndFilmRepository
import fr.familia.app.core.data.TripEndFilms
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Trip
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.trips.tripAudience
import fr.familia.app.feature.trips.word.filmDurationText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.time.Instant
import java.time.LocalDate

/** A film of a trip is looked for up to this many days after its return. */
const val END_FILM_DAYS = 60L

/**
 * The trips whose film may be in the gazette: read by the whole [tripAudience] (as the stories
 * and the words: a trip hidden from someone never shows), over by [today], back since at most
 * [END_FILM_DAYS] days before [since].
 */
fun endFilmTrips(trips: List<Trip>, family: Family, since: LocalDate, today: LocalDate): List<Trip> {
    val audience = tripAudience(family)
    val from = since.minusDays(END_FILM_DAYS)
    return trips
        .filter { t -> audience.all { it.id in t.readerIds } && t.endDate.isBefore(today) && !t.endDate.isBefore(from) }
        .sortedWith(compareByDescending<Trip> { it.endDate }.thenBy { it.id })
        .take(FEED_WORDS_MAX)
}

/** The cards of the films published since [since], newest first; a film with no server time yet waits. */
fun endFilmCards(trips: List<Trip>, films: List<TripEndFilm?>, since: Instant): List<EndFilmFeedCard> =
    trips.indices.mapNotNull { i ->
        val film = films.getOrNull(i) ?: return@mapNotNull null
        val at = film.createdAt ?: return@mapNotNull null
        if (at.isBefore(since)) null else EndFilmFeedCard(trips[i].id, trips[i].title, film)
    }.sortedWith(compareByDescending<EndFilmFeedCard> { it.at }.thenBy { it.key })

/**
 * Le film du voyage (récit 142, règle 10): published by the creator of the trip once it is over,
 * it arrives in the gazette with a ▶. J'aime and comments on its thread.
 */
class EndFilmFeedSource(
    private val trips: TripRepository?,
    private val films: TripEndFilmRepository?,
    private val family: Family,
    private val meId: String,
    private val today: LocalDate,
) : FeedSource {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        val repository = trips
        val filmRepository = films
        if (repository == null || filmRepository == null) return flowOf(emptyList())
        val sinceDay = window.since.atZone(FAMILY_ZONE).toLocalDate()
        return repository.observeFollowedTrips(meId).catch { emit(emptyList()) }
            .distinctUntilChanged()
            .flatMapLatest { followed ->
                val list = endFilmTrips(followed, family, sinceDay, today)
                if (list.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    val perTrip = list.map { trip ->
                        filmRepository.observe(trip.id).catch { e -> if (e is CancellationException) throw e else emit(null) }
                    }
                    combine(perTrip) { found -> endFilmCards(list, found.toList(), window.since).take(window.limit) }
                }
            }
    }
}

class EndFilmFeedCard(
    val tripId: String,
    val tripTitle: String,
    val film: TripEndFilm,
) : FeedCard {
    override val key: String = TripEndFilms.threadKey(tripId)
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_end_film, dark = true)
    override val at: Instant = film.createdAt ?: Instant.EPOCH
    override val authorId: String = film.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val author = context.member(film.authorId)
        // The « ticket » v2 (spec-tuiles-gazette-v2 §2): the film of the trip in blue.
        GazetteMemberTicket(
            member = author,
            name = author?.firstName ?: film.authorName,
            subtitle = stringResource(R.string.feed_action_end_film) + " · " + formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
            emoji = "🎬",
            band = GazetteBand.Auto,
            // The trip, where the film plays (« Le film du voyage »).
            onOpen = { navigation.onOpenTrip(tripId) },
        ) {
            Text(tripTitle, style = GazettePostStyle.copy(fontWeight = FontWeight.Bold), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(
                    R.string.feed_end_film_text,
                    filmDurationText(film.seconds.toDouble()),
                    pluralStringResource(R.plurals.story_end_film_stories, film.storyCount, film.storyCount),
                ),
                color = LocalGazettePalette.current.softText,
                fontSize = FamSize.Text,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
