package fr.familia.app.feature.home

import fr.familia.app.core.model.RsvpStatus

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels

/** The colors of the three families of modules (R1 bis, §1): the pill, its pale background, its text. */
internal data class ToneColors(val pill: Color, val pale: Color, val text: Color)

internal fun toneColors(tone: DayTone): ToneColors = when (tone) {
    DayTone.Organise -> ToneColors(Color(0xFFC9B8F5), FamPastels[3], Fam.MentionDeep)
    DayTone.Party -> ToneColors(Color(0xFFF9B99A), Fam.AccentPale, Fam.Ink)
}

/** What the Accueil opens, beside [HomeActions]. */
class HomeR1bisActions(
    val onAnswer: (eventId: String, status: RsvpStatus) -> Unit = { _, _ -> },
    /** An event of another family of mine (AUDIT-3): answered in that family. */
    val onAnswerIn: (familyId: String, eventId: String, status: RsvpStatus) -> Unit = { _, _, _ -> },
)

/**
 * The Accueil: la gazette (récit 115) with the banner « À la une » at its top (piste B, 29/11) and,
 * while something waits, the pill that stays at the top as it scrolls down. AUDIT-27 (18/12): the
 * old Accueil of R1 bis (the frise of the week, the chosen day, the cards, the two columns of the
 * tablet), never shown since the gazette, is gone with its captures.
 */
@Composable
fun HomeR1bisScreen(
    state: HomeUiState,
    actions: HomeActions,
    r1: HomeR1bisActions,
    /** La gazette, given the banner for its top and the pill (null while nothing waits). */
    feed: @Composable (banner: @Composable () -> Unit, pill: (@Composable (onTop: () -> Unit) -> Unit)?) -> Unit,
    /**
     * « Rejoignez-moi » (récit 33): the places I was sent in the last 24 h and the one I share, under
     * the lines of the banner, only while there is one (l'admin, 20/11).
     */
    joinMe: (@Composable () -> Unit)? = null,
    /** The banner « Ma journée » unfolded; [onMyDay] unfolds or folds it. */
    myDayOpen: Boolean = false,
    onMyDay: (Boolean) -> Unit = {},
    /** « Défi du mois » in the banner, while there is one. */
    onOpenChallenge: (() -> Unit)? = null,
    /** What the line of the défi of the month says (récit 35 ter); null: « Défi du mois » alone. */
    defiLine: fr.familia.app.feature.defis.DefiDayLine? = null,
    /** My surprises: the one of the day shows first among the answers. */
    mySurprises: List<fr.familia.app.core.model.Surprise> = emptyList(),
    /** « Surprise de X : n idées à noter », after the surprise of the day. */
    surprisesToRate: List<PhotoSurpriseToRate> = emptyList(),
    /** « 📍 À Port-Joie · Changer » in « Ma journée » (récit 135). */
    custodyLine: MyDayLine? = null,
    /** AUDIT-28: the departure or the trip under way, a line of the banner. */
    travelLine: MyDayLine? = null,
    /** AUDIT-28: « Mes premiers pas », a line of the banner. */
    firstStepsLine: MyDayLine? = null,
    /** « L'histoire sans fin continue », an answer of the banner. */
    taleLine: MyDayLine? = null,
) {
    val ready = state as? HomeUiState.Ready ?: return
    val days = ready.days.ifEmpty { emptyHomeDays(ready.today) }
    // La gazette est l'Accueil (récit 115) and « Ma journée » is its banner (piste B, 29/11): no
    // zipper, no screen of its own.
    val lines = myDayLines(ready, days, mySurprises, surprisesToRate, actions, r1, onOpenChallenge, defiLine, custodyLine = custodyLine, travelLine = travelLine, firstStepsLine = firstStepsLine, taleLine = taleLine)
    val waiting = lines.answers.size
    // Folded when nothing waits (l'admin, 01/12), even if the member left it unfolded earlier: it
    // opens by itself only for an answer to give or a « rejoins-moi », else on a touch.
    var touched by remember { mutableStateOf(false) }
    val openNow = bannerShown(myDayOpen, waiting, joinMe != null, touched)
    val banner: @Composable () -> Unit = {
        MyDayBanner(
            lines.answers, lines.others, lines.calm, openNow,
            onToggle = {
                touched = true
                onMyDay(!openNow)
            },
            onOpenPlanning = actions.onOpenPlanning,
            modifier = Modifier.padding(top = 12.dp),
            extra = joinMe,
        )
    }
    // The pill at the top only while something waits (règle 1 du 29/11): a touch comes back up, unfolded.
    val pill: (@Composable (onTop: () -> Unit) -> Unit)? = if (waiting > 0) {
        { onTop ->
            MyDayPill(
                waiting,
                onClick = {
                    onMyDay(true)
                    onTop()
                },
            )
        }
    } else {
        null
    }
    feed(banner, pill)
}

/** The 7 days, empty, while the state has none (previews, Firebase not configured). */
private fun emptyHomeDays(today: LocalDate): List<HomeDay> = (0 until HomeWindow.WEEK_DAYS).map { HomeDay(today.plusDays(it), emptyList()) }
