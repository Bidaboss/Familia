package fr.familia.app.feature.trips.word

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.place.NearbyPlaces
import fr.familia.app.core.place.PlaceArticles
import fr.familia.app.feature.trips.TripTile
import fr.familia.app.feature.trips.map.placeLinks

/**
 * « Découvrir Brighton » (AUDIT-39): what the web knows of [place], the place of the step. Four lines, all
 * closed at first, each one asking only once open: « À savoir », « Autour de l'étape » for a step placed on
 * the map, « Chercher plus loin », and « Le saviez-vous ? » always last (règle 45). Nothing is stored.
 */
@Composable
fun StepDiscoverTile(place: String, lat: Double?, lng: Double?, articles: PlaceArticles?, nearby: NearbyPlaces?, anecdotes: PlaceArticles?) {
    val name = place.trim()
    val links = remember(place) { placeLinks(place) }
    val rows = buildList<@Composable () -> Unit> {
        if (articles != null) {
            add {
                FoldRow(Icons.Outlined.Info, stringResource(R.string.place_article_title, name), stringResource(R.string.step_discover_article)) {
                    ArticleContent(place, articles, stringResource(R.string.place_article_source))
                }
            }
        }
        if (nearby != null && lat != null && lng != null) {
            add {
                FoldRow(Icons.Outlined.Restaurant, stringResource(R.string.nearby_title), stringResource(R.string.step_discover_nearby)) {
                    NearbyContent(lat, lng, nearby)
                }
            }
        }
        if (links != null) {
            add {
                FoldRow(Icons.Outlined.Search, stringResource(R.string.place_links_title), stringResource(R.string.step_discover_links)) {
                    PlaceLinksContent(name, links)
                }
            }
        }
        if (anecdotes != null) {
            add {
                FoldRow(Icons.Outlined.Lightbulb, stringResource(R.string.place_anecdote_title), stringResource(R.string.step_discover_anecdote, name)) {
                    ArticleContent(place, anecdotes, stringResource(R.string.place_anecdote_source))
                }
            }
        }
    }
    if (rows.isEmpty()) return
    TripTile(Icons.Outlined.Place, stringResource(R.string.step_discover_title, name)) {
        rows.forEachIndexed { index, row ->
            if (index > 0) HorizontalDivider()
            row()
        }
    }
}
