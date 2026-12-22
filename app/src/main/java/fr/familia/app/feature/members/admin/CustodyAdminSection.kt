package fr.familia.app.feature.members.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.CustodyRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.data.isCustodyUrl
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyConfig
import fr.familia.app.core.model.CustodyDays
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.custodyChildren
import fr.familia.app.core.text.frenchAt
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.core.ui.form.FormOutlineButton
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.trips.joinNames
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A write that waits for the network still leaves by itself: past this, the screen goes on. */
private const val WRITE_TIMEOUT_MILLIS = 4_000L

/** What the last button gave, for the line under them. */
private enum class CustodyResult { Saved, Queued, Failed, BadUrl, Missing }

/**
 * « Agenda de garde des enfants » (récit 135, maquette design/localisation, écran 1), in
 * Administration › Données: the admin principal pastes the secret iCal address of their Google
 * calendar once, names the all-day events to read, the two places and the word of the band. One
 * config for the whole family, for the admin principal alone (l'admin, 30/11): the address is never
 * read back, only the state of the last reading.
 */
@Composable
internal fun CustodyAdminSection(
    custody: Custody,
    me: Member,
    family: Family?,
    repository: CustodyRepository,
    modifier: Modifier = Modifier,
) {
    val config = custody.config
    var title by rememberSaveable { mutableStateOf("") }
    var placeWith by rememberSaveable { mutableStateOf("") }
    var placeWithout by rememberSaveable { mutableStateOf("") }
    var word by rememberSaveable { mutableStateOf("") }
    var url by rememberSaveable { mutableStateOf("") }
    var filled by rememberSaveable { mutableStateOf(false) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    var result by remember { mutableStateOf<CustodyResult?>(null) }
    val defaultTitle = stringResource(R.string.custody_admin_title_default, me.firstName)
    // The fields start from the config once it is read (or from their defaults when there is none).
    LaunchedEffect(config) {
        if (!filled) {
            title = config?.title ?: defaultTitle
            placeWith = config?.placeWith.orEmpty()
            placeWithout = config?.placeWithout.orEmpty()
            word = config?.word ?: me.firstName
            filled = true
        }
    }
    val scope = rememberCoroutineScope()
    val write: (suspend () -> Unit) -> Unit = { action ->
        busy = true
        scope.launch {
            result = try {
                if (withTimeoutOrNull(WRITE_TIMEOUT_MILLIS) { action() } != null) CustodyResult.Saved else CustodyResult.Queued
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                CustodyResult.Failed
            } finally {
                busy = false
            }
        }
    }
    val hasUrl = custody.days?.hasUrl == true
    Column(
        modifier.fillMaxWidth().padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ClayCardTitle("📍 " + stringResource(R.string.custody_admin_title), style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(R.string.custody_admin_step_1, R.string.custody_admin_step_2, R.string.custody_admin_step_3).forEachIndexed { i, step ->
                Text(stringResource(R.string.calendar_feed_step, i + 1, stringResource(step)), style = MaterialTheme.typography.bodyMedium)
            }
        }
        val urlLabel = stringResource(if (hasUrl) R.string.custody_admin_url_new else R.string.custody_admin_url)
        FormLabel(urlLabel, Modifier.clearAndSetSemantics { })
        OutlinedTextField(
            value = url,
            onValueChange = { url = it.onOneLine().take(URL_MAX) },
            placeholder = { Text(URL_HINT) },
            shape = FamRadius.SmallShape,
            colors = fieldColors(),
            singleLine = oneLineField(),
            maxLines = oneLineFieldMaxLines(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = oneLineFieldAction()),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = urlLabel },
        )
        FormHint(stringResource(R.string.custody_admin_privacy))
        ReadState(custody.days)
        Field(title, { title = it.take(CustodyConfig.TITLE_MAX) }, R.string.custody_admin_title_label)
        Field(placeWith, { placeWith = it.take(CustodyConfig.PLACE_MAX) }, R.string.custody_admin_with_label)
        Field(placeWithout, { placeWithout = it.take(CustodyConfig.PLACE_MAX) }, R.string.custody_admin_without_label)
        Field(word, { word = it.take(CustodyConfig.WORD_MAX) }, R.string.custody_admin_word_label)
        val names = family?.let { f ->
            custodyChildren(CustodyConfig(title, placeWith, placeWithout, word, me.householdId, me.id), f).map { it.firstName }
        }.orEmpty()
        if (word.isNotBlank()) {
            val example = if (names.isEmpty()) {
                stringResource(R.string.custody_band_alone, word.trim(), frenchAt(placeWith))
            } else {
                stringResource(R.string.custody_band_with, joinNames(names), word.trim())
            }
            Text("«\u00A0$example\u00A0»", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (title.isNotBlank() && placeWith.isNotBlank() && placeWithout.isNotBlank()) {
            Text(
                stringResource(R.string.custody_admin_rule, title.trim(), frenchAt(placeWith), frenchAt(placeWithout)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FormSubmitButton(
            stringResource(R.string.custody_admin_save),
            busy = busy,
            onClick = {
                val typed = url.trim()
                when {
                    listOf(title, placeWith, placeWithout, word).any { it.isBlank() } -> result = CustodyResult.Missing
                    typed.isNotEmpty() && !isCustodyUrl(typed) -> result = CustodyResult.BadUrl
                    else -> write {
                        repository.saveConfig(CustodyConfig(title.trim(), placeWith.trim(), placeWithout.trim(), word.trim(), me.householdId, me.id))
                        if (typed.isNotEmpty()) {
                            repository.saveUrl(typed)
                            url = ""
                        }
                    }
                }
            },
        )
        if (hasUrl && config != null) {
            FormOutlineButton(stringResource(R.string.custody_admin_read_now), enabled = !busy, onClick = { write { repository.requestRead() } })
            FamButton(stringResource(R.string.custody_admin_remove), { removing = true }, Modifier.fillMaxWidth(), kind = FamButtonKind.Danger, enabled = !busy)
        }
        result?.let { shown ->
            Text(
                stringResource(
                    when (shown) {
                        CustodyResult.Saved -> R.string.custody_admin_saved
                        CustodyResult.Queued -> R.string.custody_admin_queued
                        CustodyResult.Failed -> R.string.custody_admin_failed
                        CustodyResult.BadUrl -> R.string.custody_admin_bad_url
                        CustodyResult.Missing -> R.string.custody_admin_missing
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = if (shown == CustodyResult.Saved || shown == CustodyResult.Queued) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
    if (removing) {
        FamConfirmDialog(
            title = stringResource(R.string.custody_admin_remove_title),
            body = stringResource(R.string.custody_admin_remove_body),
            confirm = stringResource(R.string.custody_admin_remove),
            danger = true,
            onConfirm = { removing = false; write { repository.removeUrl() } },
            onDismiss = { removing = false },
        )
    }
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: Int) {
    // White and rounded with its label above, like the other forms (REG-122).
    val text = stringResource(label)
    FormLabel(text, Modifier.clearAndSetSemantics { })
    OutlinedTextField(
        value = value,
        onValueChange = { onChange(it.onOneLine()) },
        shape = FamRadius.SmallShape,
        colors = fieldColors(),
        singleLine = oneLineField(),
        maxLines = oneLineFieldMaxLines(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = oneLineFieldAction()),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = text },
    )
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surface,
    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
)

/** « ✓ Lu aujourd'hui à 7 h 02 · 14 jours de garde trouvés », or the error in red. */
@Composable
private fun ReadState(days: CustodyDays?) {
    val today = familyToday()
    val error = days?.error
    val readAt = days?.readAt
    val (text, failed) = when {
        days == null || !days.hasUrl -> stringResource(R.string.custody_admin_no_url) to false
        error != null -> error to true
        readAt == null -> stringResource(R.string.custody_admin_not_read) to false
        else -> {
            val at = readAt.atZone(FAMILY_ZONE)
            val time = formatTime(at.toLocalTime())
            val whenRead = if (at.toLocalDate() == today) {
                stringResource(R.string.custody_admin_read_today, time)
            } else {
                stringResource(R.string.custody_admin_read_on, readDay(at.toLocalDate()), time)
            }
            val found = pluralStringResource(R.plurals.custody_admin_found, days.found, days.found)
            "✓ $whenRead · $found" to false
        }
    }
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

internal fun readDay(date: LocalDate): String = date.format(DateTimeFormatter.ofPattern("d MMMM", Locale.FRANCE))

private const val URL_MAX = 500
private const val URL_HINT = "https://calendar.google.com/calendar/ical/…/basic.ics"
