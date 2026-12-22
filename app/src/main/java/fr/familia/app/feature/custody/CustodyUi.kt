package fr.familia.app.feature.custody

import fr.familia.app.core.theme.FamRadius
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyPlace
import fr.familia.app.core.model.CustodyWhere
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.custodyChildren
import fr.familia.app.core.model.custodyShortName
import fr.familia.app.core.text.frenchAt
import fr.familia.app.core.text.startingUpper
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.feature.trips.joinNames
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.flowOf

/*
 * Récit 135 (maquette design/localisation/lieu-garde-v1.png): the pieces the fiche, the Planning and
 * « Ma journée » share. The band and the golden days are a mere indication, computed on display from
 * the calendar read: no event, no card, nothing to touch, no notification.
 */

/** The custody documents, kept up to date; empty while there is none (or no repository). */
@Composable
fun rememberCustody(container: AppContainer?): Custody {
    val flow = remember(container) { container?.custodyRepository?.observe() ?: flowOf(Custody()) }
    val custody by flow.collectAsStateWithLifecycle(initialValue = Custody())
    return custody
}

/** The gold of the days of custody, and its ink (contrast 5.7 on the gold, 8 on white). */
internal val CustodyGold = Color(0xFFF3D9A8)
internal val CustodyGoldLight = Color(0xFFF7E8C8)
internal val CustodyGoldInk = Color(0xFF6E4708)

/** The pill of the place: green for the place of custody, lilac for the other one. */
private val PillGreen = Fam.GreenPale
private val PillGreenInk = Color(0xFF236B40)
private val PillLilac = Fam.LilacPale
private val PillLilacInk = Color(0xFF4B2F8A)

/** « 📍 À Port-Joie » and « d'après l'agenda », the pill under the name of the member (fiche, screen 2). */
@Composable
fun CustodyPill(custody: Custody, where: CustodyWhere, modifier: Modifier = Modifier) {
    val with = where.place == CustodyPlace.With
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (with) PillGreen else PillLilac)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "📍 " + frenchAt(custody.nameOf(where.place)).startingUpper(),
                color = if (with) PillGreenInk else PillLilacInk,
                fontWeight = FontWeight.ExtraBold,
                fontSize = FamSize.Text,
                textAlign = TextAlign.Center,
            )
            Text(
                custodySource(where),
                color = if (with) PillGreenInk else PillLilacInk,
                fontWeight = FontWeight.Bold,
                fontSize = FamSize.Note,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** « d'après l'agenda » or « choisi à la main · jusqu'à minuit », under the pill. */
@Composable
fun custodySource(where: CustodyWhere): String =
    stringResource(if (where.chosen) R.string.custody_source_chosen else R.string.custody_source_agenda)

/**
 * « Aujourd'hui, je suis à… » (screen 4): the two places, the one of now in brown, and « Revenir à
 * l'agenda » while a choice is made. Valid until midnight.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustodyChooserSheet(
    custody: Custody,
    today: LocalDate,
    onChoose: (CustodyPlace) -> Unit,
    onBackToAgenda: () -> Unit,
    onDismiss: () -> Unit,
) {
    val now = custody.placeOn(today)
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = GlassColors.Cream, contentColor = GlassColors.Brown) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        ) {
            Text(
                stringResource(R.string.custody_sheet_title),
                fontWeight = FontWeight.ExtraBold,
                fontSize = FamSize.Figure,
                modifier = Modifier.semantics { heading() },
            )
            listOf(CustodyPlace.Without, CustodyPlace.With).forEach { place ->
                val on = now?.place == place
                SheetOption(custody.nameOf(place), on = on, onClick = { onChoose(place); onDismiss() })
            }
            if (custody.override?.day == today) {
                SheetOption("↺ " + stringResource(R.string.custody_sheet_back), on = false, dashed = true, onClick = { onBackToAgenda(); onDismiss() })
            }
            Text(
                stringResource(R.string.custody_sheet_valid),
                color = GlassColors.Soft,
                fontWeight = FontWeight.Bold,
                fontSize = FamSize.Note,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun SheetOption(text: String, on: Boolean, onClick: () -> Unit, dashed: Boolean = false) {
    val shape = FamRadius.ButtonShape
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (on) GlassColors.Brown else if (dashed) Color.Transparent else Fam.Surface)
            .border(1.5.dp, if (on) GlassColors.Brown else Fam.Handle, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = on }
            .padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Text(text, color = if (on) Fam.OnDark else GlassColors.Brown, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body)
    }
}

/** What the band says: « Lou et Noé avec papa · du mer. 2 au ven. 4 ». */
@Composable
fun custodyBandText(custody: Custody, family: Family?, run: ClosedRange<LocalDate>): String {
    val config = custody.config ?: return ""
    val names = family?.let { custodyChildren(config, it).map { child -> child.firstName } }.orEmpty()
    val who = if (names.isEmpty()) {
        stringResource(R.string.custody_band_alone, config.word, frenchAt(config.placeWith))
    } else {
        stringResource(R.string.custody_band_with, joinNames(names), config.word)
    }
    val days = if (run.start == run.endInclusive) {
        stringResource(R.string.custody_band_day, shortDay(run.start))
    } else {
        stringResource(R.string.custody_band_range, shortDay(run.start), shortDay(run.endInclusive))
    }
    return "$who · $days"
}

/** « mer. 2 ». */
internal fun shortDay(date: LocalDate): String = date.format(SHORT_DAY)

private val SHORT_DAY = DateTimeFormatter.ofPattern("EEE d", Locale.FRANCE)

/** The golden band of the Planning and of the fiche (screens 3 and 5); nothing to touch. */
@Composable
fun CustodyBand(text: String, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.horizontalGradient(listOf(CustodyGold, CustodyGoldLight)))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .semantics(mergeDescendants = true) { },
    ) {
        Text("🏠 $text", color = GlassColors.Brown, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Text)
    }
}

/**
 * The days of [dates] in boxes (the fiche, screen 5): the days of custody in gold with a small house,
 * and the short name of the place under each when [named].
 */
@Composable
fun CustodyDaysRow(custody: Custody, dates: List<LocalDate>, today: LocalDate, named: Boolean = false) {
    val withShort = custodyShortName(custody.nameOf(CustodyPlace.With))
    val withoutShort = custodyShortName(custody.nameOf(CustodyPlace.Without))
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
        dates.forEach { date ->
            val with = custody.placeOn(date)?.place == CustodyPlace.With
            val shape = FamRadius.CardShape
            val spoken = "${date.format(LONG_DAY)}, " + frenchAt(custody.nameOf(if (with) CustodyPlace.With else CustodyPlace.Without)).startingUpper()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 60.dp)
                    .clip(shape)
                    .background(if (with) CustodyGold else Fam.Surface)
                    // AUDIT-29 (PLA-32): the ring of today in the accent, 5,1:1 on white (2,0:1 in coral).
                    .then(if (date == today) Modifier.border(2.dp, Fam.Accent, shape) else Modifier)
                    .semantics { contentDescription = spoken }
                    .padding(vertical = 6.dp),
            ) {
                Text(
                    date.format(LETTER).replace(".", "").take(1).uppercase(Locale.FRANCE),
                    color = GlassColors.Brown,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = FamSize.Note,
                    modifier = Modifier.clearAndSetSemantics { },
                )
                Text(date.dayOfMonth.toString(), color = GlassColors.Brown, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Lead, modifier = Modifier.clearAndSetSemantics { })
                when {
                    named -> Text(
                        if (with) "🏠 $withShort" else withoutShort,
                        color = CustodyGoldInk,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = FamSize.Note,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clearAndSetSemantics { },
                    )
                    with -> Text("🏠", fontSize = FamSize.Note, modifier = Modifier.clearAndSetSemantics { })
                }
            }
        }
    }
}

private val LETTER = DateTimeFormatter.ofPattern("EEE", Locale.FRANCE)
private val LONG_DAY = DateTimeFormatter.ofPattern("EEEE d\u00A0MMMM", Locale.FRANCE)
