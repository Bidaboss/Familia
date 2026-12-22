package fr.familia.app.feature.trips.safety

import fr.familia.app.core.ui.LARGE_TEXT_SCALE
import androidx.compose.ui.platform.LocalDensity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import java.util.Locale
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

// The emergency numbers of a country, shown in the « Sécurité » tile of the page of a step abroad
// (récit 112). The « Sécurité » screen of a trip was removed on 01/12/2026, at the admin's choice.

/** The name of a country in French, « Espagne » for ES. */
internal fun frenchCountryName(code: String): String =
    Locale("", code).getDisplayCountry(Locale.FRANCE).replaceFirstChar { it.titlecase(Locale.FRANCE) }

/** The numbers of a country, each one opening the dialer; [titled] false inside a tile that names it. */
@Composable
internal fun CountryBlock(code: String, titled: Boolean = true) {
    val context = LocalContext.current
    if (titled) Text(frenchCountryName(code), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
    EmergencyNumbers.of(code).forEach { line ->
        val description = stringResource(R.string.safety_call, stringResource(line.kind.labelRes), line.number)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) { dial(context, line.number) }
                .semantics(mergeDescendants = true) { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(line.kind.labelRes), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(line.number, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** The dialer opens with [number] typed: one more tap calls, nothing rings by mistake. */
internal fun dial(context: android.content.Context, number: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
    } catch (_: ActivityNotFoundException) {
        // A phone without a dialer: the number stays readable on the screen.
    }
}

/**
 * Pastille « À savoir » (03/12): the numbers of [code] as buttons of 56 dp, three by line (two in large text), the number
 * in red over its kind. Same table as the « Sécurité » tile, kept in the app: readable without network.
 */
@Composable
internal fun EmergencyButtons(code: String) {
    val context = LocalContext.current
    val perLine = if (LocalDensity.current.fontScale >= LARGE_TEXT_SCALE) 2 else 3
    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        EmergencyNumbers.of(code).chunked(perLine).forEach { line ->
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                line.forEach { number ->
                    val description = stringResource(R.string.safety_call, stringResource(number.kind.labelRes), number.number)
                    androidx.compose.foundation.layout.Column(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(FamRadius.CardShape)
                            .background(Fam.DangerPale)
                            .clickable(role = Role.Button) { dial(context, number.number) }
                            .semantics(mergeDescendants = true) { contentDescription = description }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        Text(number.number, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Fam.Danger)
                        Text(stringResource(number.kind.labelRes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, color = Fam.Ink)
                    }
                }
                repeat(perLine - line.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
