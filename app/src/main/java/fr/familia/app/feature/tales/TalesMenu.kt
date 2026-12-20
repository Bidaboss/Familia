package fr.familia.app.feature.tales

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.TaleRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamButtonTone
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedNavigation
import fr.familia.app.feature.feed.LocalFeedNavigation
import fr.familia.app.feature.feed.TaleOpenFeedCard
import java.time.Instant
import java.time.LocalDate

/*
 * Le menu « L'histoire sans fin » (maquette FIGE-v6, T à W, demande de l'admin du 19/12): every
 * function in one place. The rule of the game, the story being written (the same tile as in the
 * gazette) or « Commencer une histoire », then « Nos histoires », newest first, each one to read again.
 */

/** What the menu shows. */
data class TalesMenuState(
    val open: Tale?,
    val mine: TaleMine?,
    /** The revealed stories, newest first. */
    val past: List<Tale>,
)

/** The stories of the menu: the one being written and the revealed ones, newest revealed first. */
fun talesMenuState(list: List<Tale>, mine: TaleMine?): TalesMenuState {
    val open = list.firstOrNull { !it.revealed }
    val past = list.filter { it.revealed }.sortedByDescending { it.revealedAt ?: it.startedAt ?: Instant.EPOCH }
    return TalesMenuState(open, mine.takeIf { open != null }, past)
}

/**
 * U, V: stateless. [onWrite] opens the volet (B or D), [onOpen] a past story (W). [tales] does the
 * « Dévoiler » of the tile (null in the captures). [readOnly] (« Voir comme »): the buttons greyed.
 */
@Composable
fun TalesMenuScreen(
    state: TalesMenuState?,
    me: Member,
    family: Family?,
    today: LocalDate,
    readOnly: Boolean,
    tales: TaleRepository?,
    onBack: () -> Unit,
    onWrite: () -> Unit,
    onOpen: (String) -> Unit,
) {
    GlassPage(
        title = stringResource(R.string.tale_title),
        onBack = onBack,
        actions = {
            Image(painterResource(R.drawable.ic_histoire_sans_fin), contentDescription = null, modifier = Modifier.padding(end = 12.dp).size(36.dp).clearAndSetSemantics { })
        },
    ) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        ) {
            if (state == null) return@Column
            val open = state.open
            // Open while nothing is being written, or while I have not written in this one (V); else folded (U).
            TaleRules(openAtFirst = open == null || state.mine == null)
            if (open != null) {
                SectionTitle(stringResource(R.string.tale_menu_current))
                CompositionLocalProvider(LocalFeedNavigation provides FeedNavigation(onWriteTale = onWrite)) {
                    TaleOpenFeedCard(open, state.mine, tales).Content(FeedContext(me, family ?: Family(emptyList(), listOf(me)), today, readOnly))
                }
            } else {
                FamButton(stringResource(R.string.tale_menu_start), onClick = onWrite, modifier = Modifier.fillMaxWidth(), tone = FamButtonTone.Story, enabled = !readOnly)
            }
            if (state.past.isEmpty()) {
                TalesEmpty()
            } else {
                SectionTitle(stringResource(R.string.tale_menu_past, state.past.size))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.past.forEach { tale -> PastTaleRow(tale) { onOpen(tale.id) } }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        color = Fam.InkSoft,
        fontSize = FamSize.Text,
        fontWeight = FontWeight.ExtraBold,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

private val RuleShape = RoundedCornerShape(16.dp)

/** « 📜 La règle du jeu », a line of 56 that unfolds into its 4 lines on a pale blue box. */
@Composable
private fun TaleRules(openAtFirst: Boolean) {
    var open by rememberSaveable { mutableStateOf(openAtFirst) }
    val shown = stringResource(R.string.tale_menu_rules_shown)
    val hidden = stringResource(R.string.tale_menu_rules_hidden)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RuleShape)
            .background(Fam.BandBluePale)
            .border(1.5.dp, Fam.Filet, RuleShape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = if (open) shown else hidden }
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(stringResource(R.string.tale_menu_rules), color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Text(if (open) "⌃" else "›", color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
        }
        if (open) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(R.string.tale_menu_rule_1, R.string.tale_menu_rule_2, R.string.tale_menu_rule_3, R.string.tale_menu_rule_4).forEach { rule ->
                    Text(stringResource(rule), color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** « 29 nov. · Ce Noël-là, il a neigé du chocolat… · 14 phrases · 8 auteurs › »; at 200 %, the date above. */
@Composable
private fun PastTaleRow(tale: Tale, onClick: () -> Unit) {
    val date = frenchDate(tale.revealedAt ?: tale.startedAt ?: Instant.EPOCH, "d MMM")
    val sentences = pluralStringResource(R.plurals.tale_sentences, tale.count, tale.count)
    val authors = pluralStringResource(R.plurals.tale_authors, tale.authorCount, tale.authorCount)
    val first = tale.first.let { if (it.isBlank()) "" else "${it.trimEnd('…', '.', ' ')}…" }
    val shape = RoundedCornerShape(16.dp)
    val text = @Composable { modifier: Modifier ->
        Column(modifier) {
            Text(first, color = Fam.Ink, fontSize = FamSize.Body, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.tale_menu_row_detail, sentences, authors), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        }
    }
    // One width for every date, the widest month: the first words of the stories line up (audit design 20/12).
    val dateStyle = LocalTextStyle.current.merge(TextStyle(fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold))
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val dateWidth = with(density) { measurer.measure(WIDEST_DATE, dateStyle, softWrap = false).size.width.toDp() }
    val dateText = @Composable { modifier: Modifier ->
        Text(date, color = Fam.BandBlue, style = dateStyle, modifier = modifier)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(Color.White)
            .border(1.5.dp, Fam.Filet, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        if (isVeryLargeText()) {
            Column(Modifier.weight(1f)) {
                dateText(Modifier)
                text(Modifier)
            }
        } else {
            dateText(Modifier.padding(end = 12.dp).widthIn(min = dateWidth))
            text(Modifier.weight(1f))
        }
        Text("›", color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 8.dp).clearAndSetSemantics { })
    }
}

/** The widest short date (« 30 sept. »), for the column of dates of « Nos histoires ». */
private const val WIDEST_DATE = "30\u00A0sept."

/** No story yet: the dragon and one sentence, never a white screen (V). */
@Composable
private fun TalesEmpty() {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
        Image(painterResource(R.drawable.ic_histoire_sans_fin), contentDescription = null, modifier = Modifier.size(72.dp).clearAndSetSemantics { })
        Text(
            stringResource(R.string.tale_menu_empty),
            color = Fam.InkSoft,
            fontSize = FamSize.Body,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}

/**
 * Under a past story (W): « ↻ Remettre dans la gazette » and what it does, once per story; once done,
 * « Remise dans la gazette le 20 décembre. » in its place. Nothing for the others.
 */
@Composable
fun TaleBringBack(tale: Tale, allowed: Boolean, onBringBack: () -> Unit) {
    val at = tale.souvenirAt
    if (at != null) {
        Text(
            stringResource(R.string.tale_brought_back, frenchDate(at, "d MMMM")),
            color = Fam.InkSoft,
            fontSize = FamSize.Text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 16.dp),
        )
        return
    }
    if (!allowed) return
    var sending by remember(tale.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FamButton(
            stringResource(R.string.tale_bring_back),
            onClick = {
                sending = true
                onBringBack()
            },
            modifier = Modifier.fillMaxWidth(),
            kind = FamButtonKind.Secondary,
            tone = FamButtonTone.Story,
            enabled = !sending,
        )
        Text(stringResource(R.string.tale_bring_back_help), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}
