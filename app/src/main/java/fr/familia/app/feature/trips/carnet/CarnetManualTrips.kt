package fr.familia.app.feature.trips.carnet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.FamSize
import java.time.format.DateTimeFormatter
import java.util.Locale
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

/** « sept. 2026 » under the name of a trip. */
private val shortMonthYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRENCH)

/** The places shown while a trip is folded (maquette « carnet-presentation-voyage »). */
private const val FOLDED = 3

/** The liseré of a trip's card. */
private val Rim = Fam.Line

/**
 * The name of a place as the carnet shows it: without the postal code the geocoder sometimes gives
 * (« Samoure 281 00 » → « Samoure »). The data keeps it.
 */
fun shownPlaceName(name: String): String {
    val trimmed = name.trim()
    val withoutPostal = trimmed.replace(Regex("""\s+\d[\d\s-]*$"""), "").replace(Regex("""^\d[\d\s-]*\s+"""), "").trim()
    return withoutPostal.ifEmpty { trimmed }
}

/**
 * One trip added by hand, as the maquette « carnet-presentation-voyage » (demande de l'admin du 29/11):
 * a cream card, the flag in a round, the name, « sept. 2026 · 8 jours · 7 lieux » on one line, the
 * pencil in a round of 56 dp; « avec … » with the initials of the members; its places on a timeline with
 * their days in a pill, folded on the first three. A touch on the card opens « Modifier le voyage » like
 * the pencil. A trip shared by another member cannot be changed here: a cross offers to leave it
 * ([onLeave]). Both null in « Voir comme ».
 */
@Composable
internal fun ManualTripCard(
    trip: ManualTrip,
    people: List<Pair<String, Color>>,
    onEdit: (() -> Unit)?,
    onLeave: (() -> Unit)?,
    /** In « Souvenirs » (retour du 29/11): the touch opens the carnet, without pencil nor cross. */
    onOpen: (() -> Unit)? = null,
) {
    key(trip.places.first().id) {
        var open by rememberSaveable { mutableStateOf(false) }
        val shape = FamRadius.LargeShape
        val editDescribed = stringResource(R.string.carnet_edit_described, trip.title)
        Column(
            Modifier.fillMaxWidth().clip(shape).background(CarnetColors.Paper).border(1.5.dp, Rim, shape)
                .then(
                    when {
                        onEdit != null -> Modifier.clickable(role = Role.Button, onClickLabel = editDescribed, onClick = onEdit)
                        onOpen != null -> {
                            // The card read as one by TalkBack: its name, month and days, its places, « Ajouté à la main ».
                            val line = stringResource(
                                R.string.trips_dates_and_length,
                                trip.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.FRENCH)).replaceFirstChar { it.titlecase(Locale.FRANCE) },
                                pluralStringResource(R.plurals.trips_days, trip.days, trip.days),
                            )
                            val stops = if (trip.places.size > 1) trip.places.map { stringResource(R.string.carnet_manual_line, shownPlaceName(it.name), it.days) }.joinToString(", ") else null
                            val described = listOfNotNull(trip.title, line, stops, stringResource(R.string.carnet_hand_added)).joinToString(", ")
                            // Read as one card (its places are in the description, the frieze is not read again).
                            Modifier
                                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.carnet_open_from_souvenirs), onClick = onOpen)
                                .clearAndSetSemantics { contentDescription = described; role = Role.Button }
                        }
                        else -> Modifier
                    },
                ),
        ) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(Color.White).border(1.5.dp, Rim, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text(trip.places.first().countryCode?.let(::flagOf).orEmpty(), fontSize = FamSize.Large) }
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(trip.title, fontSize = FamSize.Band, lineHeight = 23.sp, fontWeight = FontWeight.Bold, color = CarnetColors.Ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOf(
                            trip.start.format(shortMonthYear),
                            pluralStringResource(R.plurals.carnet_trip_days, trip.days, trip.days),
                            pluralStringResource(R.plurals.carnet_trip_places, trip.places.size, trip.places.size),
                        ).joinToString(" · "),
                        fontSize = FamSize.Note,
                        color = CarnetColors.Soft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                when {
                    onEdit != null -> RoundAction(editDescribed, onEdit) { Icon(Icons.Outlined.Edit, contentDescription = null, tint = CarnetColors.Ink) }
                    onLeave != null -> {
                        val described = stringResource(R.string.carnet_remove_described, trip.title)
                        RoundAction(described, onLeave) { Icon(Icons.Outlined.Close, contentDescription = null, tint = CarnetColors.Ink) }
                    }
                }
            }
            if (people.isNotEmpty()) {
                Row(Modifier.padding(start = 72.dp, top = 6.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    people.forEach { (name, color) ->
                        Box(Modifier.padding(end = 4.dp).size(24.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                            Text(name.take(1).uppercase(Locale.FRENCH), color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(
                        stringResource(R.string.carnet_shared_with, people.joinToString(", ") { it.first }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = CarnetColors.Soft,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            val shown = if (open || trip.places.size <= FOLDED) trip.places else trip.places.take(FOLDED)
            Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = if (trip.places.size > FOLDED) 0.dp else 10.dp)) {
                shown.forEachIndexed { index, place ->
                    StopLine(shownPlaceName(place.name), place.days, first = index == 0, last = index == shown.lastIndex)
                }
            }
            if (trip.places.size > FOLDED) {
                HorizontalDivider(color = Rim)
                val label = if (open) stringResource(R.string.carnet_manual_less) else stringResource(R.string.carnet_manual_more, trip.places.size)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button) { open = !open },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(label, fontWeight = FontWeight.ExtraBold, color = CarnetColors.CoralText)
                    Icon(if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = CarnetColors.CoralText, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** The pencil (or the cross of a shared trip): a white round, 56 dp to touch. */
@Composable
private fun RoundAction(described: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(56.dp).clearAndSetSemantics { contentDescription = described; role = Role.Button }) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color.White).border(1.5.dp, CarnetColors.Dash, CircleShape), contentAlignment = Alignment.Center) { icon() }
    }
}

/** One place on the timeline: a dot (full for the first and the last), its name, « 2 j » in a pill. */
@Composable
private fun StopLine(name: String, days: Int, first: Boolean, last: Boolean) {
    val daysText = stringResource(R.string.carnet_add_stop_days, days)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 42.dp).clearAndSetSemantics { contentDescription = "$name, $daysText" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val line = CarnetColors.Peach
        Box(
            Modifier.width(24.dp).heightIn(min = 42.dp).drawBehind {
                val x = size.width / 2
                val stroke = 2.dp.toPx()
                if (!first) drawLine(line, Offset(x, 0f), Offset(x, size.height / 2), stroke)
                if (!last) drawLine(line, Offset(x, size.height / 2), Offset(x, size.height), stroke)
            },
            contentAlignment = Alignment.Center,
        ) {
            val dot = Modifier.size(12.dp).clip(CircleShape)
            if (first || last) Box(dot.background(CarnetColors.Peach)) else Box(dot.background(CarnetColors.Paper).border(2.dp, CarnetColors.Peach, CircleShape))
        }
        Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = CarnetColors.Ink, modifier = Modifier.weight(1f).padding(start = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.clip(FamRadius.SmallShape).background(CarnetColors.Sand.copy(alpha = 0.7f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
            Text(daysText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = CarnetColors.Ink)
        }
    }
}
