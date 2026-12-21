package fr.familia.app.feature.custody

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.CustodyRepository
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyPlace
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.custodyChildren
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.LocalSay
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.trips.joinNames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The sheet « Je suis à… » and its writes: [open] shows it; a write that fails says so in a toast
 * (the choice stays as it was).
 */
@Composable
fun CustodyChooserHost(container: AppContainer?, custody: Custody, open: Boolean, onClose: () -> Unit) {
    val repository = container?.custodyRepository ?: return
    if (!open) return
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val say = LocalSay.current
    val today = familyToday()
    val write: (suspend CustodyRepository.() -> Unit) -> Unit = { action ->
        scope.launch {
            try {
                repository.action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                say(context.getString(R.string.custody_failed))
            }
        }
    }
    CustodyChooserSheet(
        custody = custody,
        today = today,
        onChoose = { place -> write { choose(place, today) } },
        onBackToAgenda = { write { clearChoice() } },
        onDismiss = onClose,
    )
}

/**
 * On the page of the member of the config only (screens 2 and 5): the pill 📍 under the name, for
 * the whole family; on their own page « Ma position » and « 📍 Je suis à… »; on the page seen by
 * another household, « Voir ses jours avec Lou et Noé », which unfolds two weeks and the band.
 */
@Composable
fun CustodyFicheSection(container: AppContainer?, currentMember: Member, memberId: String) {
    val custody = rememberCustody(container)
    val config = custody.config ?: return
    if (config.memberId != memberId) return
    val families = remember(container) { container?.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by families.collectAsStateWithLifecycle(initialValue = null)
    CustodyFicheContent(
        custody = custody,
        family = family,
        today = familyToday(),
        isMe = currentMember.id == memberId && LocalViewAs.current.viewed == null,
        otherHousehold = currentMember.householdId != config.householdId,
        chooser = { open, onClose -> CustodyChooserHost(container, custody, open, onClose) },
    )
}

/** The content of [CustodyFicheSection], without its data (for the screenshots). */
@Composable
fun CustodyFicheContent(
    custody: Custody,
    family: Family?,
    today: LocalDate,
    isMe: Boolean,
    otherHousehold: Boolean,
    chooser: @Composable (open: Boolean, onClose: () -> Unit) -> Unit = { _, _ -> },
) {
    val config = custody.config ?: return
    val where = custody.placeOn(today)
    var choosing by rememberSaveable { mutableStateOf(false) }
    var showDays by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (where != null) {
            CustodyPill(custody, where)
        }
        if (isMe) {
            GlassSection(stringResource(R.string.custody_mine_title)) {
                FormSubmitButton("📍 " + stringResource(R.string.custody_mine_button), onClick = { choosing = true })
                Text(stringResource(R.string.custody_mine_hint), color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
            }
        } else if (otherHousehold && custody.days?.hasUrl == true) {
            val names = family?.let { custodyChildren(config, it).map { child -> child.firstName } }.orEmpty()
            val label = if (names.isEmpty()) {
                stringResource(R.string.custody_see_days_place, config.placeWith)
            } else {
                stringResource(R.string.custody_see_days, joinNames(names))
            }
            GlassButton("${fr.familia.app.core.ui.Picto.Calendar.emoji} $label", onClick = { showDays = !showDays }, strong = true, modifier = Modifier.fillMaxWidth())
            if (showDays) {
                val monday = today.with(DayOfWeek.MONDAY)
                val weeks = listOf(monday, monday.plusWeeks(1)).map { start -> (0L until 7L).map { start.plusDays(it) } }
                GlassSection(today.format(MONTH).replaceFirstChar { it.titlecase(Locale.FRANCE) }) {
                    weeks.forEach { week -> CustodyDaysRow(custody, week, today) }
                    custody.runsTouching(weeks.flatten()).forEach { run -> CustodyBand(custodyBandText(custody, family, run)) }
                    Text(stringResource(R.string.custody_note), color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
                }
            }
        }
    }
    chooser(choosing) { choosing = false }
}

private val MONTH = DateTimeFormatter.ofPattern("MMMM", Locale.FRANCE)
