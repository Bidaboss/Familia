package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Emergency
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.money.RatesTable
import fr.familia.app.core.place.PlaceArticle
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.feature.trips.TripPage
import fr.familia.app.feature.trips.money.number
import fr.familia.app.feature.trips.money.stepCurrency
import fr.familia.app.feature.trips.phrases.PhraseRow
import fr.familia.app.feature.trips.phrases.Speaker
import fr.familia.app.feature.trips.phrases.VoiceMissingNote
import fr.familia.app.feature.trips.phrases.rememberAbroadCountriesOrNull
import fr.familia.app.feature.trips.phrases.rememberSpeaker
import fr.familia.app.feature.trips.phrases.stepPhrases
import fr.familia.app.feature.trips.phrases.stepWithoutPhrases
import fr.familia.app.feature.trips.safety.EmergencyButtons
import fr.familia.app.feature.trips.safety.frenchCountryName
import fr.familia.app.feature.trips.safety.stepSafetyCountry

/*
 * Pastille « À savoir » (validée le 03/12, design/voyages/vague2/pastille-a-savoir-v1): what one
 * wants to know of a destination, in one sheet opened from the row of « Valise » and « Documents ».
 * The emergency numbers, the anecdote, the language and the currency, a pill per destination at
 * the top. Nothing new is looked for: the same tables and the same article as the page of a destination.
 */

private val Deep = Fam.Ink
private val Soft = Fam.InkSoft
private val Label = Fam.InkSoft
private val Line = Fam.Line
private val ChipEdge = Fam.Line

/** Where « À savoir » leads: the screens that already exist. */
class AboutPlacesLinks(
    val onOpenPhrases: ((country: String) -> Unit)?,
    val onOpenMoney: ((String) -> Unit)?,
    val onAllAbout: ((stepId: String) -> Unit)?,
)

/** The destinations of the sheet: the one of today first, then the others in their order. */
fun aboutPlacesOrder(destinations: List<TimelineRow.Destination>, current: TimelineRow.Destination?): List<TimelineRow.Destination> =
    if (current == null || current !in destinations) destinations else listOf(current) + (destinations - current)

/**
 * « À savoir » (retour d'essai du 03/12): its own screen over the map of the trip, pulled up like
 * « Valise » and « Documents », no more a sheet over the sheet of the page.
 */
@Composable
fun TripAboutRoute(
    container: AppContainer?,
    currentMember: Member,
    tripId: String,
    links: AboutPlacesLinks,
    onBack: () -> Unit,
) {
    val detail: TripDetailViewModel = viewModel(
        key = "trip-about-$tripId",
        factory = viewModelFactory { initializer { TripDetailViewModel(container?.tripRepository, container?.memberRepository, currentMember.id, tripId) } },
    )
    val state by detail.uiState.collectAsStateWithLifecycle()
    val success = state as? TripDetailUiState.Success
    TripPage(title = stringResource(R.string.about_places_title), subtitle = success?.trip?.title, onBack = onBack) {
        if (success == null) {
            TripNotLoaded(state, detail::retry, onBack)
        } else {
            AboutPlacesContent(container, success, links)
        }
    }
}

@Composable
private fun AboutPlacesContent(
    container: AppContainer?,
    success: TripDetailUiState.Success,
    links: AboutPlacesLinks,
) {
    val line = remember(success.trip, success.steps) { tripTimeline(success.trip, success.steps) }
    val places = remember(line, success.today) { aboutPlacesOrder(line.destinations, currentStay(line, success.today)) }
    var chosenId by rememberSaveable(success.trip.id) { mutableStateOf(places.firstOrNull()?.step?.id) }
    val chosen = places.firstOrNull { it.step.id == chosenId } ?: places.firstOrNull()
    CompositionLocalProvider(LocalContentColor provides Deep) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            if (places.size > 1) {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    places.forEach { place ->
                        val on = place.step.id == chosen?.step?.id
                        Box(
                            Modifier
                                .heightIn(min = 56.dp)
                                .clip(FamRadius.Circle)
                                .clickable(role = Role.Tab) { chosenId = place.step.id }
                                .semantics { selected = on },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                placeName(place.step),
                                fontSize = FamSize.Note,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (on) Color.White else Deep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(FamRadius.LargeShape)
                                    .background(if (on) Deep else Color.White)
                                    .heightIn(min = 44.dp)
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            )
                        }
                    }
                }
            }
            if (chosen != null) AboutPlace(container, chosen, links)
        }
    }
}

/** The cards of one destination, in the order of the admin (03/12): emergencies, « Le saviez-vous ? », language, currency. */
@Composable
private fun AboutPlace(container: AppContainer?, row: TimelineRow.Destination, links: AboutPlacesLinks) {
    val step = row.step
    val name = placeName(step)
    val steps = remember(step.id, step.lat, step.lng) { listOf(step) }
    // Still looking for the country (VOB-19): a skeleton, not the cards arriving all at once.
    val countries = rememberAbroadCountriesOrNull(container, steps)
    if (countries == null) {
        SkeletonList(count = 3)
        return
    }
    var rates by remember { mutableStateOf<RatesTable?>(null) }
    LaunchedEffect(container) { rates = container?.exchangeRates?.latest() }
    var anecdote by remember(step.place) { mutableStateOf<PlaceArticle?>(null) }
    LaunchedEffect(step.place, container) { anecdote = container?.placeAnecdotes?.about(step.place) }
    AboutPlaceCards(step.id, name, countries.firstOrNull(), rates, anecdote, rememberSpeaker(), links)
}

/** Stateless: the cards of the destination [name], in [country] (null in France or when it is not known). */
@Composable
internal fun AboutPlaceCards(
    stepId: String,
    name: String,
    country: String?,
    rates: RatesTable?,
    known: PlaceArticle?,
    speaker: Speaker?,
    links: AboutPlacesLinks,
) {
    val safety = stepSafetyCountry(country)
    val phrases = stepPhrases(country)
    // Abroad without a table yet (VOY-1): the Langue card says so rather than vanishing.
    val noPhrases = phrases == null && stepWithoutPhrases(country) != null
    val currency = stepCurrency(country)

    if (safety != null) {
        AboutCard(Icons.Outlined.Emergency, stringResource(R.string.about_places_emergency, frenchCountryName(safety))) {
            EmergencyButtons(safety)
        }
    }
    if (known != null || links.onAllAbout != null) {
        AboutCard(Icons.Outlined.Lightbulb, stringResource(R.string.place_anecdote_title)) {
            if (known != null) Text(known.extract, fontSize = FamSize.Body)
            links.onAllAbout?.let { open -> AboutLink(stringResource(R.string.destination_all_about, name)) { open(stepId) } }
        }
    }
    if (phrases != null) {
        AboutCard(Icons.Outlined.Translate, stringResource(R.string.about_places_language, phrases.language.frenchName)) {
            VoiceMissingNote(phrases.language, speaker)
            phrases.phrases.forEach { phrase -> PhraseRow(phrase, phrases.language, speaker) }
            links.onOpenPhrases?.let { open -> AboutLink(stringResource(R.string.about_places_all_phrases)) { open(phrases.country) } }
        }
    }
    if (noPhrases) {
        AboutCard(Icons.Outlined.Translate, stringResource(R.string.about_places_language_unknown)) {
            Text(stringResource(R.string.phrases_not_yet), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft)
        }
    }
    if (currency != null) {
        AboutCard(Icons.Outlined.Payments, stringResource(R.string.about_places_money, currency.name)) {
            rates?.perEuro(currency.code)?.let { perEuro ->
                Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("1 €", fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.about_places_rate, number(perEuro), currency.code), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold)
                }
                Text(stringResource(R.string.about_places_rate_hint), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Label, modifier = Modifier.padding(top = 4.dp))
            }
            links.onOpenMoney?.let { open -> AboutLink(stringResource(R.string.about_places_convert)) { open(currency.code) } }
        }
    }
    if (safety == null && phrases == null && !noPhrases && currency == null && known == null && links.onAllAbout == null) {
        Text(stringResource(R.string.about_places_nothing), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun AboutCard(icon: ImageVector, title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp).fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White).padding(12.dp),
    ) {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = Label, modifier = Modifier.size(20.dp))
            Text(title, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Label, modifier = Modifier.weight(1f).semantics { heading() })
        }
        content()
    }
}

/** « Toutes les phrases › »: a line of 56 dp to an existing screen. */
@Composable
private fun AboutLink(label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(FamRadius.SmallShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Fam.Ink, modifier = Modifier.weight(1f))
        Text("›", fontSize = FamSize.Title, fontWeight = FontWeight.ExtraBold, color = Fam.Ink)
    }
}
