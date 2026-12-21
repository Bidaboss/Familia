package fr.familia.app.feature.members.admin

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import fr.familia.app.feature.secrets.ShakeShowChoice
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.ui.GlassColors

/** One secret: its emoji, the gesture, and what it does. */
private class SecretLine(val emoji: String, @StringRes val gesture: Int, @StringRes val effect: Int)

/** The secrets of récit 159 ter, in the order of the PRD, and the shake first (it is public). */
private val SecretLines = listOf(
    SecretLine("📳", R.string.secrets_admin_shake_title, R.string.secrets_admin_shake_body),
    SecretLine("👋", R.string.secrets_admin_hello_title, R.string.secrets_admin_hello_body),
    SecretLine("😴", R.string.secrets_admin_snore_title, R.string.secrets_admin_snore_body),
    SecretLine("🎂", R.string.secrets_admin_cake_title, R.string.secrets_admin_cake_body),
    // Lancer une photo au téléphone d'à côté (PRODUIT-10).
    SecretLine("🎩", R.string.secrets_admin_throw_title, R.string.secrets_admin_throw_body),
    // La chanson cachée: its music is chosen on the line « Musique » just below.
    SecretLine("🎵", R.string.secrets_admin_song_title, R.string.secrets_admin_song_body),
)

/**
 * 🥚 Surprises cachées (récit 159 ter): read only, the admin principal only, no switch. The one place
 * where the secrets are written: neither the help nor « Quoi de neuf » tells them.
 */
@Composable
internal fun SecretsPage(shakeShow: (@Composable () -> Unit)? = null) {
    shakeShow?.invoke()
    AdminBlock(null) {
        SecretLines.forEachIndexed { i, line ->
            if (i > 0) AdminDivider()
            val gesture = stringResource(line.gesture)
            val effect = stringResource(line.effect)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .semantics(mergeDescendants = true) { },
                verticalAlignment = Alignment.Top,
            ) {
                EmojiRound(line.emoji, GlassColors.LilacPale, 40)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(gesture, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, color = GlassColors.Brown)
                    Text(effect, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = GlassColors.Soft)
                }
            }
        }
    }
    SecretSongLine()
    AdminNote(stringResource(R.string.secrets_admin_note))
}

/**
 * « Quand on secoue l'Accueil » (récit 159 ter, l'admin 21/12): the show of a shake on every phone of
 * the family. One choice, written at once in config/app.shakeShow.
 */
@Composable
internal fun ShakeShowSection(current: ShakeShowChoice, onChoose: (ShakeShowChoice) -> Unit) {
    AdminBlock(stringResource(R.string.secrets_admin_show_title)) {
        Column(Modifier.selectableGroup()) {
            ShakeShowChoice.entries.forEachIndexed { i, choice ->
                if (i > 0) AdminDivider()
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .selectable(selected = choice == current, role = Role.RadioButton, onClick = { onChoose(choice) })
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EmojiRound(if (choice == ShakeShowChoice.Santa) "🎅" else "❄️", GlassColors.LilacPale, 40)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        stringResource(if (choice == ShakeShowChoice.Santa) R.string.secrets_admin_show_santa else R.string.secrets_admin_show_season),
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleSmall,
                        color = GlassColors.Brown,
                        modifier = Modifier.weight(1f),
                    )
                    RadioButton(selected = choice == current, onClick = null)
                }
            }
        }
    }
}
