package fr.familia.app.feature.trips.word

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Euro
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.money.RatesTable
import fr.familia.app.feature.trips.TripTile
import fr.familia.app.feature.trips.money.StepMoneyContent
import fr.familia.app.feature.trips.money.number
import fr.familia.app.feature.trips.money.stepCurrency
import fr.familia.app.feature.trips.phrases.StepPhrasesContent
import fr.familia.app.feature.trips.phrases.rememberAbroadCountries
import fr.familia.app.feature.trips.phrases.stepPhrases
import fr.familia.app.feature.trips.safety.EmergencyButtons
import fr.familia.app.feature.trips.safety.frenchCountryName
import fr.familia.app.feature.trips.safety.stepSafetyCountry

/**
 * « Pratique sur place » on the page of a step abroad (AUDIT-39; récit 112, règles 39, 42, 43 et 44): the
 * emergency numbers of its country, always in sight, then the useful phrases and the currency, closed.
 * Nothing in France, nor while the phone has not placed the step.
 */
@Composable
fun StepPracticalTile(
    container: AppContainer?,
    step: TripStep,
    onOpenPhrases: ((country: String) -> Unit)?,
    onOpenMoney: ((String) -> Unit)?,
) {
    val steps = remember(step.id, step.lat, step.lng) { listOf(step) }
    val country = rememberAbroadCountries(container, steps).firstOrNull() ?: return
    var rates by remember { mutableStateOf<RatesTable?>(null) }
    LaunchedEffect(container) { rates = container?.exchangeRates?.latest() }
    StepPracticalContent(country, rates, onOpenPhrases, onOpenMoney)
}

/** The tile itself, for [country]: only the lines Familia knows something for, and nothing without any. */
@Composable
internal fun StepPracticalContent(
    country: String,
    rates: RatesTable?,
    onOpenPhrases: ((country: String) -> Unit)?,
    onOpenMoney: ((String) -> Unit)?,
) {
    val emergency = stepSafetyCountry(country)
    val phrases = stepPhrases(country)
    val currency = stepCurrency(country)
    if (emergency == null && phrases == null && currency == null) return
    TripTile(Icons.Outlined.HealthAndSafety, stringResource(R.string.step_practical_title)) {
        if (emergency != null) {
            Text(
                stringResource(R.string.step_practical_emergency, frenchCountryName(emergency)),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.semantics { heading() },
            )
            EmergencyButtons(emergency)
        }
        if (phrases != null) {
            if (emergency != null) HorizontalDivider()
            FoldRow(
                Icons.Outlined.QuestionAnswer,
                stringResource(R.string.phrases_step_title, phrases.language.frenchName),
                stringResource(R.string.step_practical_phrases, phrases.phrases.joinToString(", ") { it.french }.lowercase().replaceFirstChar { it.uppercase() }),
            ) { StepPhrasesContent(phrases, onOpenPhrases) }
        }
        if (currency != null) {
            if (emergency != null || phrases != null) HorizontalDivider()
            val rate = rates?.perEuro(currency.code)
            FoldRow(
                Icons.Outlined.Euro,
                stringResource(R.string.step_practical_money, currency.name.replaceFirstChar { it.lowercase() }),
                rate?.let { stringResource(R.string.money_rate_value, number(it), currency.code) },
            ) { StepMoneyContent(currency, rates, onOpenMoney) }
        }
    }
}
