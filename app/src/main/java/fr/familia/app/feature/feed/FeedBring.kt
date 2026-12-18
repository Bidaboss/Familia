package fr.familia.app.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.BringRepository
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.RsvpRepository
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.BringList
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.events.bring.BRING_CARD_LINES
import fr.familia.app.feature.events.bring.BringAccess
import fr.familia.app.feature.events.bring.BringActions
import fr.familia.app.feature.events.bring.BringPanel
import fr.familia.app.feature.events.bring.BringProgress
import fr.familia.app.feature.events.bring.bringAccess
import fr.familia.app.feature.events.bring.bringCareChildren
import fr.familia.app.feature.events.bring.bringRows
import fr.familia.app.feature.events.bring.bringTaken
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * « À apporter » dans la gazette (récit 155): one card per event that has a list, born with its first
 * line (bringLists, written by the functions), until the day of the event. It stands where the list
 * was born and its lines change live inside it; it comes back up once, at J-2, when something is
 * still free (règle 3, resurfacedAt).
 */
class BringFeedSource(
    private val bring: BringRepository,
    private val events: EventRepository,
    private val rsvps: RsvpRepository?,
    private val meId: String,
    /** Whether an event concerns me (its audience, a surprise): a list only shows to those it concerns. */
    private val concernsMe: (Event) -> Boolean,
) : FeedSource {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        val today = window.now.atZone(FAMILY_ZONE).toLocalDate()
        return bring.observeLists(today).catch { emit(emptyList()) }.flatMapLatest { lists ->
            if (lists.isEmpty()) {
                flowOf(emptyList())
            } else {
                combine(lists.map { list -> events.observeEvent(list.eventId).catch { emit(null) }.map { event -> event?.let { list to it } } }) { pairs ->
                    bringListsForMe(pairs.filterNotNull(), meId, window.since, concernsMe)
                        .map { (list, event) -> BringFeedCard(list, event, bring, rsvps) }
                }
            }
        }
    }
}

/**
 * The lists that show in my gazette: their event concerns me (named in a « coup de main », in its
 * audience: relecture renfort C1 of #1016), and was born in the window.
 */
fun bringListsForMe(pairs: List<Pair<BringList, Event>>, meId: String, since: Instant, concernsMe: (Event) -> Boolean): List<Pair<BringList, Event>> =
    pairs.filter { (list, event) -> isForMe(event, meId) && concernsMe(event) && !list.at.isBefore(since) }

/**
 * The card (maquette a-apporter-v1, DESIGN-1 du 17/12): the light terracotta band « À apporter », the
 * date in yellow, 🧺; green « Tout est prévu » ✅ once everything is taken. The title of the event, its
 * time, place and how many come, the bar, the lines, « ＋ Je rajoute… ». Foot: « 📅 Voir l'événement »
 * and « 🧺 3 / 7 ». No J'aime nor comment: they live in the event.
 */
class BringFeedCard(
    val list: BringList,
    val event: Event,
    private val bring: BringRepository,
    private val rsvps: RsvpRepository?,
) : FeedCard {
    override val key: String = "bring:${event.id}"
    override val at: Instant = list.at
    override val authorId: String = event.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val open = { navigation.onOpenEvent(event.id) }
        val itemsFlow = remember(event.id, bring) { bring.observe(event.id).catch { emit(emptyList()) } }
        val items by itemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        val rsvpFlow = remember(event.id, rsvps) { rsvps?.observeRsvps(event.id)?.catch { emit(emptyList()) } ?: flowOf(emptyList<Rsvp>()) }
        val answers by rsvpFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        val me = context.me
        val members = remember(context.family) { context.family.members.associateBy { it.id } }
        val careChildren = bringCareChildren(me, context.family, answers)
        val isOrganizer = event.authorId == me.id
        val access = bringAccess(answers.firstOrNull { it.memberId == me.id }?.status, isOrganizer, context.readOnly || rsvps == null)
        val rows = bringRows(items, me.id, canManage = false, careIds = careChildren.map { it.id }.toSet())
        val taken = bringTaken(items)
        val total = items.size.takeIf { it > 0 } ?: list.lines
        val shownTaken = if (items.isEmpty()) list.taken else taken
        val done = total > 0 && shownTaken == total
        var expanded by rememberSaveable(event.id) { mutableStateOf(false) }
        var busy by remember(event.id) { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val failed = stringResource(R.string.feed_social_failed)
        fun write(block: suspend () -> Unit) {
            busy = true
            scope.launch {
                try {
                    // Offline, Firestore keeps it and sends it later.
                    withTimeoutOrNull(4_000) { block() }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    AppMessages.say(failed)
                } finally {
                    busy = false
                }
            }
        }
        val nameOf = { id: String -> members[id]?.firstName.orEmpty() }
        val actions = BringActions(
            take = { itemId, forId -> write { bring.take(event.id, itemId, forId, nameOf(forId)) } },
            release = { itemId -> write { bring.release(event.id, itemId) } },
            join = { itemId, forId -> write { bring.join(event.id, itemId, forId) } },
            leave = { itemId, forId -> write { bring.leave(event.id, itemId, forId) } },
            add = { label, take, many ->
                val clean = label.trim()
                if (clean.isEmpty() || clean.length > BringItem.MAX_LABEL) {
                    false
                } else {
                    write { bring.add(event.id, clean, me.id, me.firstName, take, null, many) }
                    true
                }
            },
            answer = rsvps?.let { repo -> { status: RsvpStatus -> write { repo.setRsvp(event.id, me.id, status, me.id) } } },
        )
        val coming = answers.count { it.status == RsvpStatus.Yes }
        val meta = listOfNotNull(
            event.time?.let { formatTime(it) },
            event.place?.trim()?.takeIf { it.isNotEmpty() },
            if (coming > 0) pluralStringResource(R.plurals.bring_coming_count, coming, coming) else null,
        ).joinToString(" · ")
        GazetteTile(
            band = {
                GazetteLightBand(
                    title = stringResource(if (done) R.string.bring_done else R.string.bring_title),
                    label = gazetteDayLabel(event.date),
                    emoji = if (done) "✅" else "🧺",
                    band = if (done) GazetteBand.Memory else GazetteBand.Member,
                )
            },
            onOpen = null,
            foot = { BringFoot(shownTaken, total, done, open) },
        ) {
            GazetteBody {
                Text(event.title, style = GazettePostStyle, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                if (meta.isNotEmpty()) {
                    Text(meta, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
                }
                if (done && !expanded) {
                    BringFolded(items, shownTaken, members, me.id, total) { expanded = true }
                    if (access == BringAccess.Open) {
                        BringPanel(
                            rows = emptyList(), access = access, me = me, members = members, isOrganizer = isOrganizer,
                            enabled = !busy, actions = actions, careChildren = careChildren,
                        )
                    }
                } else {
                    BringProgress(shownTaken, total, Modifier.padding(top = 10.dp, bottom = 4.dp))
                    BringPanel(
                        rows = rows,
                        access = access,
                        me = me,
                        members = members,
                        isOrganizer = isOrganizer,
                        enabled = !busy,
                        actions = actions,
                        careChildren = careChildren,
                        maxLines = if (expanded) null else BRING_CARD_LINES,
                        onMore = open,
                    )
                }
            }
        }
    }
}

/** Everything taken (spec e): the basket, « 7 sur 7 pris », the faces in a line, « Toi : le pain », « Voir la liste ›». */
@Composable
private fun BringFolded(
    items: List<BringItem>,
    taken: Int,
    members: Map<String, Member>,
    meId: String,
    total: Int,
    onUnfold: () -> Unit,
) {
    val mine = items.filter { meId in it.takers }.joinToString(", ") { it.label.replaceFirstChar { c -> c.lowercase() } }
    val faces = items.flatMap { it.takers }.distinct().mapNotNull { members[it] }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🧺", fontSize = FamSize.Display, modifier = Modifier.clearAndSetSemantics { })
        Text(pluralStringResource(R.plurals.bring_count, taken, taken, total), style = GazettePostStyle, textAlign = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(vertical = 6.dp).clearAndSetSemantics { }) {
            faces.take(8).forEach { MemberAvatar(it, size = 28.dp) }
        }
        if (mine.isNotEmpty()) {
            Text(stringResource(R.string.bring_mine_done, mine), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        }
    }
    Text(
        stringResource(R.string.bring_see_list) + " ›",
        color = Fam.Accent,
        fontSize = FamSize.Text,
        fontWeight = FontWeight.Bold,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onUnfold)
            .padding(vertical = 16.dp),
    )
}

/** « 📅 Voir l'événement » and the pill « 🧺 3 / 7 », green at 7 / 7. */
@Composable
private fun BringFoot(taken: Int, total: Int, done: Boolean, onOpen: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(stringResource(R.string.bring_see_event), color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(FamRadius.Circle)
                .background(if (done) Fam.SuccessPale else Fam.Sand)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text("🧺 $taken / $total", color = if (done) Fam.Success else Fam.Ink, fontSize = FamSize.Note, fontWeight = FontWeight.Black)
        }
    }
}
