package fr.familia.app.feature.trips.phrases

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.feature.trips.TripPage
import fr.familia.app.feature.trips.carnet.flagOf
import fr.familia.app.feature.trips.detail.TripDetailUiState
import fr.familia.app.feature.trips.detail.TripDetailViewModel
import fr.familia.app.feature.trips.detail.TripNotLoaded
import fr.familia.app.feature.trips.detail.TripPathColors
import java.util.Locale

/**
 * « Phrases utiles » of [tripId] (récit 105, règle 44): one block per country abroad, read by anyone who
 * follows the trip. From the page of a step (récit 112), [country] keeps only the language of that step.
 */
@Composable
fun TripPhrasesRoute(container: AppContainer?, currentMember: Member, tripId: String, onBack: () -> Unit, country: String? = null) {
    val detail: TripDetailViewModel = viewModel(
        key = "trip-phrases-$tripId",
        factory = viewModelFactory {
            initializer { TripDetailViewModel(container?.tripRepository, container?.memberRepository, currentMember.id, tripId) }
        },
    )
    val state by detail.uiState.collectAsStateWithLifecycle()
    val steps = (state as? TripDetailUiState.Success)?.steps.orEmpty()
    // Null while the phone looks for the countries (VOB-19): a skeleton, never « aucune phrase » first.
    val abroad = rememberAbroadCountriesOrNull(container, steps)
    val asked = if (country == null) abroad else listOf(country)
    val countries = asked?.let(PhraseBook::abroad)
    TripPhrasesScreen(
        loading = state !is TripDetailUiState.Success || countries == null,
        countries = countries.orEmpty(),
        withoutTable = asked?.let(PhraseBook::withoutTable).orEmpty(),
        speaker = rememberSpeaker(),
        onBack = onBack,
        tripTitle = (state as? TripDetailUiState.Success)?.trip?.title,
        tripState = state,
        onRetryTrip = detail::retry,
    )
}

/** Stateless. The light blue page of the trips (fiche F3): one white card of phrases per language. */
@Composable
fun TripPhrasesScreen(
    loading: Boolean,
    countries: List<String>,
    speaker: Speaker?,
    onBack: () -> Unit,
    tripTitle: String? = null,
    /** The trip while [loading]: its skeleton, its error or « plus disponible » (VOB-04). */
    tripState: TripDetailUiState = TripDetailUiState.Loading,
    onRetryTrip: () -> Unit = {},
    /** The countries whose language has no table yet, each said (VOB-26). */
    withoutTable: List<String> = emptyList(),
) {
    // The name of the trip under the title (outils A).
    TripPage(title = stringResource(R.string.phrases_title), subtitle = tripTitle, onBack = onBack) {
        if (loading) {
            TripNotLoaded(tripState, onRetryTrip, onBack)
            return@TripPage
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.phrases_intro), fontSize = FamSize.Text, color = TripPathColors.Ink.copy(alpha = 0.8f))
            if (countries.isEmpty() && withoutTable.isEmpty()) {
                Text(stringResource(R.string.phrases_none), fontSize = FamSize.Body)
            }
            // Two countries that speak the same language show it once.
            countries.groupBy { PhraseBook.languageOf(it) }.forEach { (language, codes) ->
                if (language != null) LanguageBlock(language, codes, speaker)
            }
            withoutTable.forEach { code ->
                Text(stringResource(R.string.phrases_not_yet_in, countryName(code)), fontSize = FamSize.Body)
            }
        }
    }
}

private fun countryName(code: String): String = Locale("", code).getDisplayCountry(Locale.FRANCE).replaceFirstChar { it.titlecase(Locale.FRANCE) }

@Composable
private fun LanguageBlock(language: PhraseLanguage, codes: List<String>, speaker: Speaker?) {
    val countries = codes.joinToString(", ", transform = ::countryName)
    // A round flag before the language (outils A); the flag is drawn only, the name says the country.
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(34.dp).clip(CircleShape).background(Color.White).clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Text(flagOf(codes.first()), fontSize = FamSize.Title)
        }
        Text(
            stringResource(R.string.phrases_language, countries, language.frenchName),
            fontFamily = titleFontFamily,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
    }
    VoiceMissingNote(language, speaker)
    Surface(shape = FamRadius.CardShape, color = Color.White, contentColor = TripPathColors.Ink, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp)) {
            PhraseBook.phrases(language).forEachIndexed { index, phrase ->
                if (index > 0) HorizontalDivider(color = TripPathColors.Ink.copy(alpha = 0.08f))
                PhraseRow(phrase, language, speaker)
            }
        }
    }
}

/** The cream of the speaker (fiche F3). */
private val SpeakerCream = FamPastels[4]

/** The cream box of a voice that is not installed (outils A). */
private val VoiceCream = FamPastels[4]

/** « La voix en grec n'est pas installée · Installer »; nothing while it is there, or not known yet (VOB-26: under a step and in « À savoir » too). */
@Composable
internal fun VoiceMissingNote(language: PhraseLanguage, speaker: Speaker?) {
    // Règle 44: a missing voice is said, never just a speaker that is not there.
    if (speaker != null && voiceMissing(speaker.checked, speaker.available, language)) {
        val context = LocalContext.current
        // No screen of voices on this phone (C1 of #568): the button goes, the way through the settings is said.
        var noInstaller by rememberSaveable { mutableStateOf(false) }
        // In a cream box, « Installer » on the right (outils A); the way through the settings stays in the box.
        Column(Modifier.fillMaxWidth().clip(FamRadius.CardShape).background(VoiceCream).padding(start = 14.dp, end = 4.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.phrases_voice_missing, language.frenchName),
                    fontSize = FamSize.Note,
                    color = TripPathColors.Ink.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp).padding(end = 8.dp),
                )
                if (!noInstaller) {
                    FamTextButton(stringResource(R.string.phrases_voice_install), onClick = { noInstaller = !openVoiceInstall(context) })
                }
            }
            if (noInstaller) {
                Text(
                    stringResource(R.string.phrases_voice_settings),
                    fontSize = FamSize.Note,
                    color = TripPathColors.Ink.copy(alpha = 0.8f),
                    modifier = Modifier.padding(end = 10.dp, bottom = 12.dp),
                )
            }
        }
    }
}

/**
 * A phrase in the language of the country in bold, then « French · pronunciation », with its cream
 * speaker when the voice is installed (fiche F3).
 */
@Composable
internal fun PhraseRow(phrase: Phrase, language: PhraseLanguage, speaker: Speaker?) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            // The font of the app has only four Greek letters (Δ, Σ, μ, π): a Greek phrase takes the one of the phone, whole.
            val font = if (language == PhraseLanguage.Greek) FontFamily.SansSerif else null
            Text(phrase.local, fontFamily = font, fontSize = FamSize.Text, fontWeight = FontWeight.Bold)
            Text(
                buildAnnotatedString {
                    append(phrase.french)
                    append(" · ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(phrase.pronunciation) }
                },
                fontSize = FamSize.Note,
                color = LocalContentColor.current.copy(alpha = 0.75f),
            )
        }
        if (speaker != null && language in speaker.available) {
            // A 42 dp cream circle drawn in a 56 dp touch (outils A).
            Box(
                Modifier.size(56.dp).clip(CircleShape).clickable(role = Role.Button) { speaker.say(phrase.local, language) },
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(42.dp).clip(CircleShape).background(SpeakerCream), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.Campaign,
                        contentDescription = stringResource(R.string.phrases_say, phrase.local),
                        tint = TripPathColors.Ink,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
    }
}
