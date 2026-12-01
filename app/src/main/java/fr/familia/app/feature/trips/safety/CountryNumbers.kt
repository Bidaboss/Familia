package fr.familia.app.feature.trips.safety

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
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
        val description = stringResource(R.string.safety_call, line.kind.label, line.number)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) {
                    // The dialer opens with the number typed: one more tap calls, nothing rings by mistake.
                    try {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${line.number}")))
                    } catch (_: ActivityNotFoundException) {
                        // A phone without a dialer: the number stays readable on the screen.
                    }
                }
                .semantics(mergeDescendants = true) { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(line.kind.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(line.number, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}
