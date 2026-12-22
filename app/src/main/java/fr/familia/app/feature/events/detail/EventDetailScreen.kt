package fr.familia.app.feature.events.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ShoppingBasket
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.mention.MentionText
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.place.DirectionsButton
import fr.familia.app.core.share.ShareButton
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassEmptyState
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.dayTitle
import fr.familia.app.core.ui.form.FormTile
import fr.familia.app.core.ui.form.RsvpChoices
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.events.edit.TargetChoice
import fr.familia.app.feature.events.edit.targetLabel
import fr.familia.app.feature.events.eventPlaceView
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

/** An event, read only, and "qui vient" for the member and their children. Stateless. */
@Composable
fun EventDetailScreen(
    state: EventDetailUiState,
    onAnswer: (memberId: String, status: RsvpStatus) -> Unit,
    onRetry: () -> Unit,
    onEdit: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** « Ajouter à mon agenda » (PRD, récit 30); hidden when null. */
    onAddToCalendar: (() -> Unit)? = null,
    /** « Partager » vers une messagerie (PRD, récit 31); hidden when null. */
    onShare: (() -> Unit)? = null,
    /** Above the title: the cover of the event (récit 44), when its module is on. */
    header: @Composable () -> Unit = {},
    /** The band right after my « Je viens » (récit 152); hidden when null. */
    calendarOffer: CalendarOffer? = null,
    /** Straight to « À apporter » or to the photos, far below the answers (PLA-09). */
    shortcuts: List<EventShortcut> = emptyList(),
    // Last, so a trailing lambda stays the album.
    album: @Composable () -> Unit = {},
) {
    // The photo of the theme behind, the cream rounds and glass tiles, like its form (habillage verre, l'admin 01/12).
    GlassPage(
        title = stringResource(R.string.event_detail_title),
        onBack = onBack,
        modifier = modifier,
        // « Modifier » and « Partager » in the round of the bar (récit 85).
        actions = {
            if (state is EventDetailUiState.Success && state.canManage) {
                IconButton(onClick = onEdit, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.event_detail_edit))
                }
            }
            if (onShare != null && state is EventDetailUiState.Success) ShareButton(onClick = onShare)
            HelpButton(ScreenHelp.EventDetail)
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                EventDetailUiState.Loading -> SkeletonList(Modifier.fillMaxSize().padding(horizontal = ClaySpacing.screen, vertical = 16.dp), count = 3)
                EventDetailUiState.Missing -> GlassEmptyState(
                    icon = Icons.Outlined.Event,
                    title = stringResource(R.string.event_detail_missing_title),
                    body = stringResource(R.string.event_detail_missing_body),
                    action = {
                        GlassButton(stringResource(R.string.event_detail_back_to_planning), onClick = onBack, strong = true)
                    },
                )
                EventDetailUiState.Error -> ErrorState(onRetry = onRetry, title = stringResource(R.string.event_error_title))
                is EventDetailUiState.Success -> Content(state, onAnswer, onAddToCalendar, album, header, calendarOffer, shortcuts)
            }
        }
    }
}

/**
 * A tile of the page of an event (récit 85), drawn like a [fr.familia.app.core.ui.form.FormTile]
 * (cream glass, 22 dp, brown ink) but without its title: the sections (« On y va ensemble », « Qui
 * apporte quoi »…) keep their own. [accent] is kept for the callers: the tiles have no colored edge
 * any more (habillage verre, l'admin 01/12).
 */
@Composable
fun EventSectionTile(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") accent: Color = Color.Unspecified,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .creamGlass(22.dp)
            .padding(16.dp),
    ) {
        GlassInk { Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Content(
    state: EventDetailUiState.Success,
    onAnswer: (String, RsvpStatus) -> Unit,
    onAddToCalendar: (() -> Unit)?,
    album: @Composable () -> Unit,
    header: @Composable () -> Unit,
    calendarOffer: CalendarOffer?,
    shortcuts: List<EventShortcut>,
) {
    var showAnswers by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        header()
        // One « Ajouter à mon agenda » at a time: the band under my answer has its own (PLA-111).
        HeaderTile(state, onAddToCalendar.takeIf { calendarOffer == null })
        if (shortcuts.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shortcuts.forEach { FamButton(it.label, onClick = it.onClick, kind = FamButtonKind.Secondary, icon = it.icon) }
            }
        }
        FormTile(Icons.Outlined.Groups, stringResource(R.string.rsvp_title)) {
            // One line per person, 14 apart (AUDIT-3, rule 12).
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                state.answerers.forEach { answerer ->
                    AnswerRow(answerer, onAnswer)
                    // Right under my own line, before the children (PLA-10).
                    if (answerer.isMe) calendarOffer?.let { CalendarOfferBand(it) }
                }
            }
            if (state.sendFailed) {
                Text(
                    stringResource(R.string.rsvp_send_failed),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            // « N viennent » with their avatars; a tap shows every answer (DESIGN-5).
            ComingLine(state, onClick = { showAnswers = true })
        }
        // Each section in its tile, in the same order (récit 85).
        album()
    }
    if (showAnswers) {
        FamConfirmDialog(
            title = stringResource(R.string.rsvp_answers_title),
            confirm = stringResource(R.string.action_close),
            dismiss = null,
            onConfirm = { showAnswers = false },
            onDismiss = { showAnswers = false },
            content = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Summary(R.string.rsvp_summary_coming, state.coming)
                    Summary(R.string.rsvp_summary_maybe, state.maybe)
                    Summary(R.string.rsvp_summary_not_coming, state.notComing)
                }
            },
        )
    }
}

/**
 * The head of the page (récit 85): the box of the day and the title, the day and the hour, the
 * place in a band with « Itinéraire » (récit 74), who it is for, the note with its @, then
 * « Ajouter à mon agenda » when it is offered.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeaderTile(
    state: EventDetailUiState.Success,
    onAddToCalendar: (() -> Unit)?,
) {
    val event = state.event
    EventSectionTile {
        // Read inside the tile: the light colors of the glass, whatever the theme.
        val colors = MaterialTheme.colorScheme
        Row(verticalAlignment = Alignment.CenterVertically) {
            DayBox(event.date)
            Column(Modifier.padding(start = 14.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    event.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.semantics { heading() },
                )
                val day = dayTitle(event.date, state.today)
                Text(
                    event.time?.let { stringResource(R.string.event_detail_when, day, formatTime(it)) } ?: day,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
            }
        }
        // Under the time (récit 74), with the route in Google Maps or Waze as soon as there is an address.
        eventPlaceView(event, state.households, true)?.let { place ->
            FlowRow(
                Modifier
                    .fillMaxWidth()
                    .clip(FamRadius.CardShape)
                    .background(colors.surface)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Home, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
                    Text(place.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
                }
                place.directions?.let { DirectionsButton(it) }
            }
        }
        Text(
            if (event.target is EventTarget.ForFamily) {
                stringResource(R.string.planning_by, state.authorName)
            } else {
                stringResource(R.string.event_detail_for_by, targetLabel(state.target), state.authorName)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
        )
        event.note?.let { MentionText(it, event.mentionIds, style = MaterialTheme.typography.bodyLarge) }
        if (onAddToCalendar != null) {
            // Secondary actions stay outlined (DESIGN-11): the one dark choice of the page is the answer.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                onAddToCalendar?.let { FamButton(stringResource(R.string.calendar_add), onClick = it, kind = FamButtonKind.Secondary, icon = Icons.Outlined.CalendarMonth) }
            }
        }
    }
}

/** A section of the page reached at a touch, from under the title. */
data class EventShortcut(val label: String, val icon: ImageVector, val onClick: () -> Unit)

/** What the band after « Je viens » does (récit 152): each action closes it. */
data class CalendarOffer(
    /** Opens the phone's calendar already filled in, like « Ajouter à mon agenda ». */
    val onAdd: () -> Unit,
    /** « Ne plus proposer »: silent for every event on this phone, until the account sheet turns it back on. */
    val onNever: () -> Unit,
    val onClose: () -> Unit,
)

/**
 * Right under my answer, in a white band: « Tu viens ! Tu l'ajoutes à l'agenda de ton téléphone ? »,
 * then « Ajouter à mon agenda » and « Ne plus proposer », every target 56 dp. Read aloud when it comes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CalendarOfferBand(offer: CalendarOffer) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(FamRadius.CardShape)
            .background(colors.surface)
            .padding(start = 12.dp, top = 4.dp, bottom = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
            Text(
                stringResource(R.string.calendar_prompt_text),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
            IconButton(onClick = offer.onClose, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.calendar_prompt_close))
            }
        }
        FlowRow(
            Modifier.padding(end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FamButton(stringResource(R.string.calendar_add), onClick = offer.onAdd, kind = FamButtonKind.Secondary, icon = Icons.Outlined.CalendarMonth)
            FamTextButton(stringResource(R.string.calendar_prompt_never), onClick = offer.onNever)
        }
    }
}

/** « SAM » over « 28 », in a pale square: the date is said by the line next to it. */
@Composable
private fun DayBox(date: LocalDate) {
    // The container pair of the theme, so the small « JEU » keeps 4.5:1 in every theme.
    val accent = MaterialTheme.colorScheme.onPrimaryContainer
    Column(
        Modifier
            .clip(FamRadius.CardShape)
            .background(MaterialTheme.colorScheme.primaryContainer)
            .widthIn(min = 60.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .clearAndSetSemantics {},
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            date.dayOfWeek.getDisplayName(JavaTextStyle.SHORT, Locale.FRANCE).trimEnd('.').uppercase(Locale.FRANCE),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = accent,
        )
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = accent)
    }
}

/** Up to five avatars of those who come, then « 3 viennent · 1 peut-être » and « Voir ». */
@Composable
private fun ComingLine(state: EventDetailUiState.Success, onClick: () -> Unit) {
    val coming = state.coming.size
    val maybe = state.maybe.size
    val label = when {
        coming == 0 && maybe == 0 -> stringResource(R.string.rsvp_nobody_yet)
        else -> listOfNotNull(
            pluralStringResource(R.plurals.planning_coming, coming, coming).takeIf { coming > 0 },
            pluralStringResource(R.plurals.planning_maybe, maybe, maybe).takeIf { maybe > 0 },
        ).joinToString(" · ")
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = stringResource(R.string.rsvp_answers_open), onClick = onClick)
            .heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val shown = state.comingMembers.take(5)
        if (shown.isNotEmpty()) {
            Box(Modifier.padding(end = 12.dp)) {
                shown.forEachIndexed { index, member ->
                    MemberAvatar(member, size = 32.dp, modifier = Modifier.padding(start = (index * 22).dp))
                }
            }
        }
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Text(
            stringResource(R.string.rsvp_answers_see),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/**
 * One person I answer for (me, then my children): the avatar of 32 and the name above, then « Je viens ·
 * Peut-être · Non » on one line under them (AUDIT-3 of 19/12, rule 12), stacked when a word no longer fits.
 */
@Composable
private fun AnswerRow(answerer: Answerer, onAnswer: (String, RsvpStatus) -> Unit) {
    val name = if (answerer.isMe) stringResource(R.string.rsvp_me) else answerer.member.firstName
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MemberAvatar(answerer.member, size = 32.dp)
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, modifier = Modifier.padding(start = 10.dp))
        }
        RsvpChoices(answerer.status, onChoose = { onAnswer(answerer.member.id, it) }, who = name)
        if (answerer.pending) {
            Text(
                stringResource(R.string.rsvp_pending),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun Summary(titleRes: Int, names: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(stringResource(titleRes, names.size), style = MaterialTheme.typography.titleMedium)
        Text(
            if (names.isEmpty()) stringResource(R.string.rsvp_summary_nobody) else names.joinToString(", "),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The shortcuts of the page, for previews and screenshots. */
internal fun previewShortcuts(onClick: (String) -> Unit = {}): List<EventShortcut> = listOf(
    EventShortcut("À apporter", Icons.Outlined.ShoppingBasket) { onClick("À apporter") },
    EventShortcut("Photos", Icons.Outlined.PhotoLibrary) { onClick("Photos") },
)

/** Fictional event for previews and screenshots. */
internal fun previewEventDetail(canManage: Boolean = true): EventDetailUiState.Success {
    fun member(id: String, name: String, profile: MemberProfile = MemberProfile.Adult) =
        Member(id, name, null, null, "h1", profile, false, emptyList(), null)
    val today = LocalDate.of(2026, 12, 23)
    return EventDetailUiState.Success(
        event = Event(
            "e1", "Repas de Noël", LocalDate.of(2026, 12, 24), LocalTime.of(19, 30), "Chez les parents",
            "Chacun apporte un dessert.", EventTarget.ForFamily, "a", "Camille",
        ),
        today = today,
        target = TargetChoice(EventTarget.ForFamily, null),
        authorName = "Camille",
        canManage = canManage,
        answerers = listOf(
            Answerer(member("a", "Camille"), RsvpStatus.Yes, isMe = true),
            Answerer(member("c", "Noé", MemberProfile.ChildWithoutApp), null, isMe = false),
        ),
        coming = listOf("Camille", "Inès"),
        maybe = listOf("Jules"),
        notComing = emptyList(),
    )
}

@FamiliaPreviews
@Composable
private fun EventDetailScreenPreview() {
    FamiliaTheme { Surface { EventDetailScreen(previewEventDetail(), { _, _ -> }, {}, {}, {}) } }
}
