package fr.familia.app.feature.polls.list

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.frenchDate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Poll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Poll
import fr.familia.app.core.theme.ClayTint
import fr.familia.app.core.theme.FamiliaClay
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.polls.closingDayLabel
import fr.familia.app.feature.polls.kindLabel
import fr.familia.app.feature.polls.lastDayOf
import fr.familia.app.feature.polls.optionLabel
import java.time.Instant
import java.time.LocalDate
import fr.familia.app.core.ui.LoadingState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.rememberFabScroll

/**
 * « Sondages », opened from the Planning (récits 2 bis et 2 ter), in the glass of the Planning v2
 * (maquette design/sondages/liste-sondages.png, 30/11): the polls in 3 sections, « À répondre »,
 * « En cours » and « Terminés », and « ＋ Nouveau sondage » floating. Stateless.
 */
@Composable
fun PollsScreen(
    state: PollsUiState,
    onNew: () -> Unit,
    onOpen: (String) -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    today: LocalDate = familyToday(),
) {
    val fab = rememberFabScroll()
    GlassPage(
        title = stringResource(R.string.polls_title),
        onBack = onBack,
        actions = { HelpButton(ScreenHelp.Polls) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                PollsUiState.Loading -> LoadingState(Modifier.align(Alignment.Center))
                PollsUiState.Error -> EmptyState(
                    icon = Icons.Outlined.Poll,
                    title = stringResource(R.string.polls_error_title),
                    body = stringResource(R.string.polls_error_body),
                    action = {
                        Button(onClick = onRetry, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_retry)) }
                    },
                )
                is PollsUiState.Success -> PollList(state, today, onOpen, Modifier.nestedScroll(fab.connection))
            }
            if ((state as? PollsUiState.Success)?.canAsk == true) {
                FamiliaFab(
                    stringResource(R.string.polls_new),
                    onClick = onNew,
                    expanded = fab.expanded,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
}

@Composable
private fun PollList(state: PollsUiState.Success, today: LocalDate, onOpen: (String) -> Unit, modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = ClaySpacing.screen, top = 8.dp, end = ClaySpacing.screen, bottom = FamiliaFabDefaults.ListBottomSpace),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.isEmpty) {
            item(key = "empty") { EmptyPolls(state.canAsk) }
        }
        section("toAnswer", R.string.polls_section_to_answer, state.toAnswer, today, onOpen)
        section("ongoing", R.string.polls_section_open, state.ongoing, today, onOpen)
        section("closed", R.string.polls_section_closed, state.closed, today, onOpen)
    }
}

private fun LazyListScope.section(key: String, @StringRes title: Int, rows: List<PollRow>, today: LocalDate, onOpen: (String) -> Unit) {
    if (rows.isEmpty()) return
    item(key = key) { SectionTitle(stringResource(title)) }
    items(rows, key = { it.poll.id }) { row -> PollListCard(row, today, onOpen) }
}

/** A white title on the photo, with its shadow; the ink of the theme without a photo. */
@Composable
private fun SectionTitle(text: String) {
    val photo = LocalPhotoTheme.current != null
    Text(
        text,
        color = if (photo) Color.White else MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 16.sp,
        style = if (photo) LocalTextStyle.current.copy(shadow = PhotoTitleShadow) else LocalTextStyle.current,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp).semantics { heading() },
    )
}

/** « Aucun sondage »: 📊 in a pale blue round and a sentence, nothing else (créer : le bouton flottant). */
@Composable
private fun EmptyPolls(canAsk: Boolean) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .creamGlass(22.dp)
            .padding(horizontal = 16.dp, vertical = 22.dp),
    ) {
        GlassInk {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(72.dp).clip(CircleShape).background(EmptyRound).clearAndSetSemantics {},
            ) { Text("📊", fontSize = 34.sp) }
            Text(
                stringResource(R.string.polls_empty_title),
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(if (canAsk) R.string.polls_empty_body else R.string.polls_empty_body_child),
                color = GlassColors.Soft,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * One poll of « Sondages »: its kind in a lilac pill, its question, who asked · until when · how
 * many answered, the bar of who answered, then where I am (« Tu n'as pas répondu », « Ta réponse
 * est envoyée », « ✓ Au Planning ») and « Répondre » or « Voir ». At 130 % the button goes under.
 */
@Composable
internal fun PollListCard(row: PollRow, today: LocalDate, onOpen: (String) -> Unit) {
    val poll = row.poll
    val open = { onOpen(poll.id) }
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .creamGlass(22.dp)
            .clickable(onClickLabel = stringResource(R.string.poll_open_one), onClick = open)
            .padding(12.dp),
    ) {
        GlassInk {
            Text(
                kindLabel(poll.kind),
                color = GlassColors.Lilac,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 14.sp,
                modifier = Modifier.clip(PillShape).background(GlassColors.LilacPale).padding(horizontal = 10.dp, vertical = 2.dp),
            )
            Text(poll.question, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            Text(pollMeta(row, today), color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            ParticipationBar(row.answeredCount, row.askedCount)
            val action = stringResource(if (row.needsAnswer) R.string.polls_action_answer else R.string.polls_action_see)
            val status: @Composable () -> Unit = { PollStatus(row) }
            val button: @Composable () -> Unit = { CardButton(action, open) }
            if (LocalDensity.current.fontScale >= 1.3f) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 2.dp)) {
                    status()
                    button()
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) {
                    Box(Modifier.weight(1f)) { status() }
                    Spacer(Modifier.width(8.dp))
                    button()
                }
            }
        }
    }
}

/** « Par Inès · jusqu'au sam. 28 nov. · 9 sur 12 ont répondu », or « Date choisie : sam. 14 mars ». */
@Composable
private fun pollMeta(row: PollRow, today: LocalDate): String {
    val poll = row.poll
    val chosenDay = poll.chosen
        ?.takeIf { poll.kind == Poll.Kind.Date }
        ?.let { poll.options.getOrNull(it) }
        ?.let { Poll.dateOption(it)?.first }
    if (chosenDay != null) return stringResource(R.string.polls_chosen_day, frenchDate(chosenDay, "EEE d MMMM"))
    val parts = mutableListOf(if (row.isMine) stringResource(R.string.polls_by_you) else stringResource(R.string.poll_by, row.authorName))
    when {
        !row.isOpen && row.leaders.isNotEmpty() ->
            parts += stringResource(R.string.poll_result, row.leaders.joinToString(" / ") { optionLabel(poll, it, today) })
        !row.isOpen -> parts += stringResource(R.string.poll_closed)
        else -> poll.closesAt?.let { parts += stringResource(R.string.poll_until, frenchDate(lastDayOf(it), "EEE d MMM")) }
    }
    if (row.isOpen) parts += pluralStringResource(R.plurals.polls_answered_of, row.answeredCount, row.answeredCount, row.askedCount)
    return parts.joinToString(" · ")
}

/** The lilac bar of who answered; the line above says it in words. */
@Composable
private fun ParticipationBar(answered: Int, asked: Int) {
    val fraction = if (asked <= 0) 0f else (answered.toFloat() / asked).coerceIn(0f, 1f)
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(BarTrack)
            .clearAndSetSemantics {},
    ) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(GlassColors.Lilac))
    }
}

/** Where I am with this poll: red when someone of mine has to answer, green when it is done. */
@Composable
private fun PollStatus(row: PollRow) {
    when {
        row.meToAnswer -> Badge(stringResource(R.string.polls_you_did_not_answer), GlassColors.Danger, Color.White)
        row.needsAnswer -> Badge(stringResource(R.string.poll_to_answer_for, row.childrenToAnswer.joinToString(", ")), GlassColors.Danger, Color.White)
        row.poll.chosen != null && (row.poll.kind == Poll.Kind.Date || row.poll.createdEventId != null) -> Badge(stringResource(R.string.polls_in_planning), GlassColors.GreenPale, GlassColors.Green)
        row.isOpen && row.meAsked -> Badge(stringResource(R.string.polls_answer_sent), GlassColors.GreenPale, GlassColors.Green)
    }
}

@Composable
private fun Badge(text: String, background: Color, ink: Color) {
    Text(
        text,
        color = ink,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 14.sp,
        modifier = Modifier.clip(PillShape).background(background).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** « Répondre » or « Voir »: white with the brown edge, 56 dp high like every button (48 dp is for Cadeaux only). */
@Composable
private fun CardButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(2.dp, GlassColors.Brown),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = GlassColors.Brown),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Text(text, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
    }
}

private val PillShape = RoundedCornerShape(12.dp)
private val EmptyRound = Color(0xFFE3EEF8)
private val BarTrack = Color(0xFFEADFD0)

/** One poll of a list: its kind, its question, who asked, what is left to answer or its result. Stateless. */
@Composable
internal fun PollCard(row: PollRow, today: LocalDate, onOpen: (String) -> Unit) {
    val poll = row.poll
    ClayCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = { onOpen(poll.id) },
        onClickLabel = stringResource(R.string.poll_open_one),
    ) {
        Text(kindLabel(poll.kind), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Text(poll.question, style = MaterialTheme.typography.titleMedium)
        val variant = FamiliaClay.colors.onTintVariant(ClayTint.Plain)
        Text(
            if (row.isMine) stringResource(R.string.poll_by_me) else stringResource(R.string.poll_by, row.authorName),
            style = MaterialTheme.typography.bodyMedium,
            color = variant,
        )
        when {
            row.meToAnswer -> Text(stringResource(R.string.poll_to_answer), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            row.childrenToAnswer.isNotEmpty() -> Text(
                stringResource(R.string.poll_to_answer_for, row.childrenToAnswer.joinToString(", ")),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        val status = when {
            poll.chosen != null -> stringResource(R.string.poll_chosen_date, optionLabel(poll, poll.chosen, today))
            !row.isOpen && row.leaders.isNotEmpty() ->
                stringResource(R.string.poll_result, row.leaders.joinToString(" / ") { optionLabel(poll, it, today) })
            !row.isOpen -> stringResource(R.string.poll_closed)
            else -> buildString {
                append(stringResource(R.string.poll_answers_count, row.answeredCount, row.askedCount))
                poll.closesAt?.let { append(" · ").append(stringResource(R.string.poll_closes_on, closingDayLabel(lastDayOf(it)))) }
            }
        }
        Text(status, style = MaterialTheme.typography.bodyMedium, color = variant)
    }
}

/** Fictional data for previews and screenshots. */
internal fun previewPolls(): PollsUiState.Success {
    fun poll(id: String, kind: Poll.Kind, question: String, options: List<String>, author: String, closed: Boolean = false, chosen: Int? = null) = Poll(
        id = id, kind = kind, question = question, options = options, multiple = false,
        askedIds = listOf("me", "b", "c", "d", "e"), viewerIds = listOf(author.lowercase(), "me"), eventId = null,
        closesAt = if (closed) null else Instant.parse("2026-11-30T23:00:00Z"), closed = closed, chosen = chosen,
        createdEventId = null, authorId = author.lowercase(), authorName = author, createdAt = null,
    )
    return PollsUiState.Success(
        open = listOf(
            PollRow(poll("p1", Poll.Kind.Date, "Quand fait-on le repas de Noël ?", listOf("2026-12-19", "2026-12-20"), "Inès"), "Inès", isMine = false, isOpen = true, meToAnswer = true, childrenToAnswer = listOf("Noé"), meAsked = true, answeredCount = 9, askedCount = 12, leaders = emptyList()),
            PollRow(poll("p2", Poll.Kind.Choice, "Où fête-t-on l'anniversaire de Lou ?", listOf("La Pizzeria", "Le Bistrot"), "Moi"), "Camille", isMine = true, isOpen = true, meToAnswer = false, childrenToAnswer = emptyList(), meAsked = true, answeredCount = 5, askedCount = 12, leaders = emptyList()),
        ),
        closed = listOf(
            PollRow(poll("p3", Poll.Kind.Date, "Week-end à la mer", listOf("2027-03-13", "2027-03-14"), "Jules", closed = true, chosen = 0), "Jules", isMine = false, isOpen = false, meToAnswer = false, childrenToAnswer = emptyList(), meAsked = true, answeredCount = 12, askedCount = 12, leaders = listOf(0)),
            PollRow(poll("p4", Poll.Kind.Choice, "Quel film dimanche ?", listOf("Le dessin animé", "Le documentaire"), "Jules", closed = true), "Jules", isMine = false, isOpen = false, meToAnswer = false, childrenToAnswer = emptyList(), meAsked = true, answeredCount = 5, askedCount = 5, leaders = listOf(0)),
        ),
        canAsk = true,
    )
}

@FamiliaPreviews
@Composable
private fun PollsScreenPreview() {
    FamiliaTheme { Surface { PollsScreen(previewPolls(), {}, {}, {}, {}, today = LocalDate.of(2026, 11, 20)) } }
}
