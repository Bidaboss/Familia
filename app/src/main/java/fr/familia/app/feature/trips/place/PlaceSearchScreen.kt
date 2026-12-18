package fr.familia.app.feature.trips.place

import androidx.activity.compose.BackHandler
import fr.familia.app.core.ui.elidedStringResource
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.place.FoundPlace
import fr.familia.app.core.place.SearchFailure
import fr.familia.app.core.place.distanceLabel
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.TripFormScaffold
import fr.familia.app.feature.trips.TripSearchField
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.map.LocalBackdropHeader
import fr.familia.app.core.theme.FamRadius

/**
 * The search dedicated to each kind of place (récit 103, règle 20): a field, the places found
 * around the destination, nearest first, and « Ajouter « … » » for a name it does not know. A touch
 * on a place opens its page (règle 21). Stateless.
 *
 * Retours E-41 à E-46 (fiche F2 §3): a screen of its own over the map, one header (round back,
 * title, help) and no handle; the white field of 56 dp rounded 20 with its magnifier; white lines in
 * ink, never the red of the theme; a short line under the field and the source in small at the bottom.
 */
@Composable
fun PlaceSearchScreen(
    state: PlaceSearchUiState,
    /** Null while the destination is still read (VOB-25): the page opens at once, the line comes after. */
    destination: String?,
    onType: (String) -> Unit,
    onRetry: () -> Unit,
    onChoose: (FoundPlace) -> Unit,
    onChooseTyped: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val backdrop = LocalBackdropHeader.current
    if (backdrop != null) {
        DisposableEffect(backdrop) {
            backdrop.full = true
            onDispose { backdrop.full = false }
        }
    }
    TripFormScaffold(
        title = stringResource(
            when (state.kind) {
                TripPlaceKind.Lodging -> R.string.place_search_lodging
                TripPlaceKind.Restaurant -> R.string.place_search_restaurant
                TripPlaceKind.Spot, TripPlaceKind.Excursion -> R.string.place_search_spot
            },
        ),
        help = ScreenHelp.TripStepEdit,
        onBack = onBack,
        action = null,
        busy = false,
        onAction = {},
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TripSearchField(label = stringResource(R.string.place_search_field), value = state.text, onValueChange = onType)
            if (destination != null) {
                SkyHint(
                    if (destination.isEmpty()) {
                        stringResource(R.string.place_search_hint_nowhere)
                    } else {
                        elidedStringResource(R.string.place_search_hint, destination)
                    },
                )
            }

            val typed = state.text.trim()
            if (typed.isNotEmpty()) {
                SearchRow(
                    icon = Icons.Outlined.Add,
                    title = stringResource(R.string.place_search_add_typed, typed),
                    detail = stringResource(R.string.place_search_add_typed_hint),
                    onClick = { onChooseTyped(typed) },
                )
            }

            if (state.searching || state.results == PlaceSearchResults.Loading) {
                SearchWaitLine(state, destination, onRetry)
            }
            when (val results = state.results) {
                PlaceSearchResults.Loading -> SearchSkeleton()
                PlaceSearchResults.NoPoint -> SkyHint(stringResource(R.string.place_search_no_point))
                is PlaceSearchResults.Failed -> Column {
                    SkyHint(stringResource(failureText(results.cause)))
                    TextButton(
                        onClick = onRetry,
                        colors = ButtonDefaults.textButtonColors(contentColor = TripPathColors.Ink),
                        modifier = Modifier.heightIn(min = 56.dp),
                    ) { Text(stringResource(R.string.action_retry), fontWeight = FontWeight.ExtraBold) }
                }
                is PlaceSearchResults.Found -> if (results.places.isEmpty()) {
                    SkyHint(stringResource(if (typed.isEmpty()) R.string.place_search_none_around else R.string.place_search_none))
                } else {
                    // A new question on its way: the places found stay, paler, under a thin bar (VOB-01).
                    if (state.searching) {
                        LinearProgressIndicator(
                            color = TripPathColors.Ink,
                            trackColor = Color.White,
                            modifier = Modifier.fillMaxWidth().height(3.dp),
                        )
                    }
                    Column(
                        Modifier.alpha(if (state.searching) 0.6f else 1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        results.places.forEach { place ->
                            val distance = distanceLabel(place.meters)
                            SearchRow(
                                icon = placeKindIcon(state.kind),
                                title = place.name,
                                detail = listOfNotNull(place.genre, distance, place.address).joinToString(" · "),
                                onClick = { onChoose(place) },
                            )
                        }
                    }
                }
            }
            Text(
                stringResource(R.string.place_search_source),
                fontSize = FamSize.Note,
                color = TripPathColors.InkSoft,
                modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
            )
        }
    }
}

/**
 * What the search is doing, said aloud by TalkBack (VOB-01): « On cherche des restaurants autour
 * de … », then past 4 s that it is long, then past 10 s « Réessayer » and the way out by the name.
 */
@Composable
private fun SearchWaitLine(state: PlaceSearchUiState, destination: String?, onRetry: () -> Unit) {
    val text = when {
        state.wait != SearchWait.Short -> stringResource(R.string.place_search_long)
        destination.isNullOrEmpty() -> stringResource(R.string.place_search_loading)
        else -> elidedStringResource(
            when (state.kind) {
                TripPlaceKind.Lodging -> R.string.place_search_loading_lodging
                TripPlaceKind.Restaurant -> R.string.place_search_loading_restaurant
                TripPlaceKind.Spot, TripPlaceKind.Excursion -> R.string.place_search_loading_spot
            },
            destination,
        )
    }
    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TripPathColors.Ink)
        if (state.wait == SearchWait.VeryLong) {
            SkyHint(stringResource(R.string.place_search_stuck))
            TextButton(
                onClick = onRetry,
                colors = ButtonDefaults.textButtonColors(contentColor = TripPathColors.Ink),
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.action_retry), fontWeight = FontWeight.ExtraBold) }
        }
    }
}

/**
 * Three lines of 72 dp that breathe (VOB-01): white, with a 1 dp edge, alpha 0.55 to 1 in 900 ms;
 * still when the phone turned animations off. Before, white at 60 % on the sky could not be seen.
 */
@Composable
private fun SearchSkeleton() {
    val context = LocalContext.current
    val still = LocalInspectionMode.current || remember { animationsOff(context) }
    val alpha = if (still) {
        1f
    } else {
        val breath = rememberInfiniteTransition(label = "placeSearch")
        val value by breath.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "placeSearchAlpha",
        )
        value
    }
    Column(Modifier.clearAndSetSemantics { }.alpha(alpha), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .clip(FamRadius.CardShape)
                    .background(Color.White)
                    .border(1.dp, Fam.Edge, FamRadius.CardShape),
            )
        }
    }
}

/** Why OpenStreetMap gave nothing, in words (retour E-45). */
private fun failureText(cause: SearchFailure): Int = when (cause) {
    SearchFailure.Offline -> R.string.place_search_failed_offline
    SearchFailure.Busy -> R.string.place_search_failed_busy
    SearchFailure.Slow -> R.string.place_search_failed_slow
    SearchFailure.Other -> R.string.place_search_failed
}

/** A line written on the sky of the trips, out of a tile: always dark, in light and dark themes alike. */
@Composable
private fun SkyHint(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = TripPathColors.InkSoft)
}

/** One choice: a white line of 56 dp at least, rounded 16, in ink; clickable reads its lines in one go to TalkBack. */
@Composable
private fun SearchRow(icon: ImageVector, title: String, detail: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.CardShape)
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, contentDescription = null, tint = TripPathColors.Ink)
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = TripPathColors.Ink)
            Text(detail, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = TripPathColors.InkSoft)
        }
    }
}

/** Fictional data for previews, screenshots and the accessibility tests. */
internal fun previewPlaceSearchState(
    kind: TripPlaceKind = TripPlaceKind.Restaurant,
    text: String = "",
    results: PlaceSearchResults = PlaceSearchResults.Found(
        listOf(
            FoundPlace("Le Bistrot du Port", "Restaurant", "4 quai de la Citadelle, Ajaccio", 41.9192, 8.7386, 350),
            FoundPlace("U Pampasgiolu", "Restaurant", null, 41.9205, 8.7371, 1_200),
        ),
    ),
) = PlaceSearchUiState(kind = kind, text = text, results = results)

@FamiliaPreviews
@Composable
private fun PlaceSearchScreenPreview() {
    FamiliaTheme { Surface { PlaceSearchScreen(previewPlaceSearchState(), "Ajaccio", {}, {}, {}, {}, {}) } }
}
