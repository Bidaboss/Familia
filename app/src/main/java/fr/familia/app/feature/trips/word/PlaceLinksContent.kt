package fr.familia.app.feature.trips.word

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.feature.trips.map.PlaceLink
import fr.familia.app.feature.trips.map.PlaceLinkKind

/**
 * What unfolds under « Chercher plus loin » (récit 96, DESIGN-69): « Restaurants près de… », « Hôtels à… »
 * and « Voir… sur Tripadvisor », each a link that opens another app. Whatever the network; nothing but the
 * [name] of the place leaves the phone.
 */
@Composable
internal fun PlaceLinksContent(name: String, links: List<PlaceLink>) {
    val uri = LocalUriHandler.current
    links.forEach { link ->
        val label = when (link.kind) {
            PlaceLinkKind.Restaurants -> elidedStringResource(R.string.place_links_restaurants, name)
            PlaceLinkKind.Hotels -> stringResource(R.string.place_links_hotels, name)
            PlaceLinkKind.Tripadvisor -> stringResource(R.string.place_links_tripadvisor, name)
        }
        FamTextButton(label, onClick = { runCatching { uri.openUri(link.url) } }, icon = Icons.AutoMirrored.Outlined.OpenInNew)
    }
    FormHint(stringResource(R.string.place_links_hint))
}
