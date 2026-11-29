package fr.familia.app.feature.polls

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate

/**
 * What the Planning already holds on [days] (récit 127), to show under each proposed date: only the
 * events [meId] may see (the rules already keep the others away), never someone else's own event.
 * Read only; offline or on an error, nothing is shown rather than a wrong « Rien de prévu ».
 */
@Composable
fun rememberPlanned(container: AppContainer?, meId: String, days: List<LocalDate>): Map<LocalDate, List<Event>> {
    val repo = container?.eventRepository
    val flow = remember(repo, days) {
        if (repo == null || days.isEmpty()) flowOf(null) else repo.observeOnDays(days).catch { emit(emptyList()) }
    }
    val events by flow.collectAsStateWithLifecycle(initialValue = null)
    return remember(events, days, meId) { events?.let { plannedByDay(it, days, meId) } ?: emptyMap() }
}

/** Each day of [days] with its events that may be shown to [meId], by hour (a day-long one first). */
internal fun plannedByDay(events: List<Event>, days: List<LocalDate>, meId: String): Map<LocalDate, List<Event>> =
    days.distinct().associateWith { day ->
        events.filter { it.date == day && shareable(it, meId) }.sortedWith(compareBy(nullsFirst()) { it.time })
    }

/** Someone else's own event (« pour moi ») stays private, even to the author of a poll. */
private fun shareable(event: Event, meId: String): Boolean {
    val target = event.target
    return !(target is EventTarget.ForSelf && target.memberId != meId)
}
