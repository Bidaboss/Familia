package fr.familia.app.feature.trips.phrases

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.TripStep
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * The countries abroad of the steps of a trip (récit 105: « Phrases utiles », « Sécurité »), found by the
 * geocoder of the phone from the point each step already has (nothing new is stored). A step the
 * phone cannot place, or that is in France, counts for nothing. Remembered for the life of the app so
 * the trip and the phrases screen do not ask twice.
 */
object TripCountries {
    private val known = ConcurrentHashMap<String, String>()

    private fun keyOf(lat: Double, lng: Double): String = "${(lat * 10).roundToInt()}/${(lng * 10).roundToInt()}"

    /** The country codes abroad (France left out), in the order of the steps, each once. */
    suspend fun abroad(steps: List<TripStep>, countryOf: suspend (Double, Double) -> String?): List<String> {
        val codes = steps.mapNotNull { step ->
            val lat = step.lat ?: return@mapNotNull null
            val lng = step.lng ?: return@mapNotNull null
            val key = keyOf(lat, lng)
            known[key] ?: countryOf(lat, lng)?.also { known[key] = it }
        }
        return codes.map { it.uppercase(Locale.ROOT) }.filter { it.length == 2 && it != "FR" }.distinct()
    }
}

/** The countries abroad of [steps]; empty while they are looked up or when none. */
@Composable
fun rememberAbroadCountries(container: AppContainer?, steps: List<TripStep>): List<String> =
    rememberAbroadCountriesOrNull(container, steps).orEmpty()

/**
 * The countries abroad of [steps]; null while they are looked up (VOB-19), so that a page shows a
 * skeleton then, and « aucun pays » only once it is known.
 */
@Composable
fun rememberAbroadCountriesOrNull(container: AppContainer?, steps: List<TripStep>): List<String>? {
    val locator = container?.placeLocator
    var state by remember(steps, locator) { mutableStateOf(if (locator == null) emptyList<String>() else null) }
    LaunchedEffect(steps, locator) {
        state = if (locator == null) emptyList() else TripCountries.abroad(steps, locator::countryCodeOf)
    }
    return state
}
