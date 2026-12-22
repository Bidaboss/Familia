package fr.familia.app.feature.trips.money

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.money.Currencies
import fr.familia.app.core.money.RatesTable
import fr.familia.app.core.money.TripCurrency
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The currency of the country of a step, or null: France, the euro zone, or a currency not in the list. */
fun stepCurrency(countryCode: String?): TripCurrency? = Currencies.ofCountries(listOfNotNull(countryCode)).firstOrNull()

/**
 * « Monnaie » unfolded on the page of a step outside the euro zone (récit 112, règles 39 et 42, PRODUIT-162):
 * the rate of the day with its date and source, once known, and « Convertir » that opens « Monnaie » on
 * [currency] (retour C1 de #574).
 */
@Composable
internal fun StepMoneyContent(currency: TripCurrency, rates: RatesTable?, onOpen: ((String) -> Unit)?) {
    val perEuro = rates?.perEuro(currency.code)
    if (rates != null && perEuro != null) {
        Text(stringResource(R.string.money_rate_value, number(perEuro), currency.code), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Source(rates.date.format(DateTimeFormatter.ofPattern("d\u00A0MMMM yyyy", Locale.FRANCE)))
    }
    if (onOpen != null) {
        FamButton(
            stringResource(R.string.money_step_open),
            onClick = { onOpen(currency.code) },
            modifier = Modifier.padding(top = 4.dp),
            kind = FamButtonKind.Secondary,
        )
    }
}
