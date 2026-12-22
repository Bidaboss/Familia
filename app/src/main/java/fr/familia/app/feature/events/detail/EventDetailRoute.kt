package fr.familia.app.feature.events.detail

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.calendar.CalendarEntry
import fr.familia.app.core.calendar.CalendarPromptSettings
import fr.familia.app.core.calendar.addToCalendar
import fr.familia.app.core.calendar.parisNow
import fr.familia.app.core.calendar.shouldOfferCalendar
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.photo.CoverBanner
import fr.familia.app.core.share.eventShare
import fr.familia.app.core.share.share
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.events.album.EventAlbumSection
import fr.familia.app.feature.events.album.isAlbumOpen
import fr.familia.app.feature.events.bring.BringSection
import fr.familia.app.feature.events.bring.bringAccess
import fr.familia.app.feature.events.carpool.CarpoolSection
import fr.familia.app.feature.events.comments.EventCommentsSection
import fr.familia.app.feature.events.reminders.EventRemindersSection
import fr.familia.app.feature.polls.event.EventPollsSection
import kotlinx.coroutines.launch

/** Connects the event view to its ViewModel, and closes it when the event is deleted meanwhile. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EventDetailRoute(
    container: AppContainer?,
    currentMember: Member,
    eventId: String,
    onEdit: () -> Unit,
    onBack: () -> Unit,
    onOpenAlbum: () -> Unit = {},
    /** Opens a recipe joined to a line of « Qui apporte quoi », while the Recettes module is on. */
    onOpenRecipe: ((recipeId: String) -> Unit)? = null,
    /** The polls of the event (récit 2 quater). */
    onOpenPoll: (pollId: String) -> Unit = {},
) {
    val viewModel: EventDetailViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                EventDetailViewModel(
                    container?.eventRepository,
                    container?.memberRepository,
                    container?.rsvpRepository,
                    currentMember.id,
                    eventId,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var wasShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) {
        // Deleted from the form opened here, or by someone else: back to the planning.
        if (state is EventDetailUiState.Success) wasShown = true
        if (state == EventDetailUiState.Missing && wasShown) onBack()
    }
    val context = LocalContext.current
    val shown = state as? EventDetailUiState.Success
    val addShown: (() -> Unit)? = shown?.let { success ->
        { addToCalendar(context, CalendarEntry.forEvent(success.event, context.getString(R.string.calendar_created_from))) }
    }
    // Récit 152: the band after my « Je viens », kept on this phone only; never in « Voir comme ».
    val viewingAs = LocalViewAs.current.viewed != null
    val prompt = remember(context, viewingAs) { CalendarPromptSettings(context).takeIf { !viewingAs } }
    var offerCalendar by rememberSaveable(eventId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val toBring = remember { BringIntoViewRequester() }
    val toPhotos = remember { BringIntoViewRequester() }
    // Taller than any screen, so that the section comes to the top of it, not just into sight.
    val go: (BringIntoViewRequester) -> Unit = { place -> scope.launch { place.bringIntoView(Rect(0f, 0f, 1f, TALL)) } }
    EventDetailScreen(
        state = state,
        shortcuts = if (shown == null) {
            emptyList()
        } else {
            listOf(
                EventShortcut(stringResource(R.string.bring_title), Icons.Outlined.ShoppingBasket) { go(toBring) },
                EventShortcut(stringResource(R.string.event_album_title), Icons.Outlined.PhotoLibrary) { go(toPhotos) },
            )
        },
        onAddToCalendar = addShown,
        onShare = shown?.let { success ->
            { share(context, eventShare(context, success.event, success.today)) }
        },
        onAnswer = { memberId, status ->
            viewModel.answer(memberId, status)
            val forMe = memberId == currentMember.id
            val event = shown?.event
            if (prompt != null && event != null && shouldOfferCalendar(status, forMe, event, parisNow(), prompt)) {
                prompt.markOffered(event.id)
                offerCalendar = true
            } else if (forMe && status != RsvpStatus.Yes) {
                offerCalendar = false // « Peut-être » or « Non » after all: the band goes.
            }
        },
        calendarOffer = if (offerCalendar && addShown != null && prompt != null) {
            CalendarOffer(
                onAdd = {
                    offerCalendar = false
                    addShown()
                },
                onNever = {
                    prompt.enabled = false
                    offerCalendar = false
                },
                onClose = { offerCalendar = false },
            )
        } else {
            null
        },
        onRetry = viewModel::retry,
        onEdit = onEdit,
        onBack = onBack,
        header = {
            val cover = (state as? EventDetailUiState.Success)?.event?.coverPhoto
            if (cover != null) {
                CoverBanner(cover, Modifier.padding(bottom = 8.dp))
            }
        },
        album = {
            val success = state as? EventDetailUiState.Success
            // « Me le rappeler » (récit 56), private, right under « Je viens ».
            if (success != null && container?.eventReminderRepository != null) {
                EventSectionTile {
                    EventRemindersSection(
                        container, currentMember, success.event,
                        coming = success.answerers.any { it.isMe && it.status == RsvpStatus.Yes },
                    )
                }
            }
            // « On y va ensemble » (récit 52), right under « Je viens »: me and the children I answer for.
            if (success != null) {
                EventSectionTile {
                    CarpoolSection(
                        container, currentMember, eventId,
                        riderIds = success.answerers.map { it.member.id },
                        iAmComing = success.answerers.any { it.isMe && it.status == RsvpStatus.Yes },
                    )
                }
            }
            // « À apporter » (récit 4 bis, récit 155), before the album: the same lines as the gazette.
            if (success != null) {
                val myStatus = success.answerers.firstOrNull { it.isMe }?.status
                val careChildren = success.answerers
                    .filter { !it.isMe && it.member.profile == MemberProfile.ChildWithoutApp && it.status != null && it.status != RsvpStatus.No }
                    .map { it.member }
                EventSectionTile(Modifier.bringIntoViewRequester(toBring)) {
                    BringSection(
                        container, currentMember, eventId, success.canManage,
                        access = bringAccess(myStatus, isOrganizer = success.event.authorId == currentMember.id, readOnly = viewingAs),
                        isOrganizer = success.event.authorId == currentMember.id,
                        careChildren = careChildren,
                        onOpenRecipe = onOpenRecipe,
                    )
                }
            }
            if (success != null) {
                EventSectionTile(Modifier.bringIntoViewRequester(toPhotos)) {
                    EventAlbumSection(container, currentMember, eventId, isAlbumOpen(success.event, success.today), onOpenAlbum)
                }
            }
            // Its polls (récit 2 quater): a date, a menu, a place, asked to its guests.
            if (success != null) {
                EventPollsSection(container, currentMember, eventId, success.today, onOpenPoll, tile = { content ->
                    EventSectionTile { content() }
                })
            }
            // The comments (récit 28), last: they can grow long.
            if (success != null) {
                EventSectionTile {
                    EventCommentsSection(container, currentMember, eventId)
                }
            }
        },
    )
}

/** In pixels, more than the height of any screen. */
private const val TALL = 100_000f
