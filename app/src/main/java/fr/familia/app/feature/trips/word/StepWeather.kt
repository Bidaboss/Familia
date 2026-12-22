package fr.familia.app.feature.trips.word

import androidx.compose.material.icons.Icons
import fr.familia.app.core.ui.formatTime
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.Fam
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.place.OpenMeteoWeather
import fr.familia.app.core.place.PlaceWeather
import fr.familia.app.core.place.WeatherNow
import fr.familia.app.core.place.weatherWords
import fr.familia.app.core.theme.FamSize
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

/** The weather at a point and the time there, « 12 °C, couvert · 23 h 40 sur place »; null without network. */
@Composable
private fun rememberWeatherLine(lat: Double, lng: Double, weather: PlaceWeather?): String? {
    var now by remember(lat, lng) { mutableStateOf<WeatherNow?>(null) }
    LaunchedEffect(lat, lng, weather) {
        now = weather?.now(lat, lng)
    }
    val current = now ?: return null
    // The local time moves on while the screen is open.
    var instant by remember { mutableStateOf(Instant.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            instant = Instant.now()
        }
    }
    return weatherLine(current, instant)
}

/**
 * The weather and the local time in the card of the step (récit 105, règle 45; AUDIT-39): under a thin
 * line, with the source. Only the point of the step is sent. Nothing at all without network.
 */
@Composable
fun StepWeather(lat: Double, lng: Double, weather: PlaceWeather?) {
    val line = rememberWeatherLine(lat, lng, weather) ?: return
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(Icons.Outlined.WbSunny, contentDescription = null, tint = Fam.TripBlue)
        Column(Modifier.weight(1f)) {
            Text(line, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = Fam.Ink)
            Text(stringResource(R.string.weather_source, OpenMeteoWeather.SOURCE), style = MaterialTheme.typography.bodyMedium, color = Fam.InkSoft)
        }
    }
}

/** The same line alone, on the page of a destination (fiche F5); nothing without network. */
@Composable
fun WeatherTimeLine(lat: Double, lng: Double, weather: PlaceWeather?, color: Color) {
    val line = rememberWeatherLine(lat, lng, weather) ?: return
    Text(line, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = color)
}

/** « 12 °C, couvert · 23 h 40 sur place », and the difference with France when there is one. */
internal fun weatherLine(weather: WeatherNow, at: Instant, home: ZoneId = ZoneId.of("Europe/Paris")): String {
    val time = formatTime(at.atZone(weather.zone).toLocalTime())
    val gap = (weather.zone.rules.getOffset(at).totalSeconds - home.rules.getOffset(at).totalSeconds) / 3600.0
    val gapText = when {
        gap == 0.0 -> ""
        gap % 1.0 == 0.0 -> String.format(Locale.FRANCE, " (%+d h)", gap.roundToInt())
        else -> String.format(Locale.FRANCE, " (%+.1f h)", gap)
    }
    return "${weather.temperatureC.roundToInt()} °C, ${weatherWords(weather.code)} · $time sur place$gapText"
}
