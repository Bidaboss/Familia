package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleBallotEnd
import fr.familia.app.core.model.TaleLine
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.TaleVoice
import fr.familia.app.core.model.taleBallot
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.TaleOpenFeedCard
import fr.familia.app.feature.home.MyDayBanner
import fr.familia.app.feature.home.MyDayLine
import fr.familia.app.feature.tales.TALE_END_OPEN
import fr.familia.app.feature.tales.TALE_OTHER_ENDS_OPEN
import fr.familia.app.feature.tales.TaleDayRow
import fr.familia.app.feature.tales.TaleRevealedTile
import fr.familia.app.feature.tales.TaleQuillPicto
import fr.familia.app.feature.tales.TaleSheetActions
import fr.familia.app.feature.tales.TaleSheetScreen
import fr.familia.app.feature.tales.TaleSheetUiState
import fr.familia.app.feature.tales.TaleUrnPicto
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * Le concours de fins de « L'histoire sans fin » (maquette concours-de-fins-FIGE-v3): the tiles of each
 * time (A, A bis, B, D, F, H, J, then revealed L and M), the volets « Écrire ma fin » (E) and of the vote (I), and « Ma
 * journée » (C, G, K). At 100 and 200 % on 360 dp, and at 100 % on 320 dp. Fictional names and
 * sentences only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h3000dp-xxhdpi")
class TaleContestScreenshotTest {

    private val camille = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val ines = Member("d", "Inès", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val jules = Member("c", "Jules", null, LocalDate.of(2019, 6, 1), "h2", MemberProfile.ChildWithoutApp, false, listOf("d"), null)
    private val family = Family(listOf(Household("h1", "Foyer Un"), Household("h2", "Foyer Deux")), listOf(camille, ines, jules))
    private val today = LocalDate.of(2026, 12, 27)
    private val started = Instant.parse("2026-12-20T09:00:00Z")
    private val tomorrow = Instant.parse("2026-12-28T08:00:00Z")

    private val before = "Le traîneau s'est posé sur le toit, mais le renne refusait de redescendre sans sa tasse de chocolat"
    private val last = "Alors Mamie a ouvert la fenêtre et lui a tendu le grand bol rouge des dimanches…"

    private fun story(count: Int, status: TaleStatus = TaleStatus.Open, warned: Boolean = false, endsCount: Int = 0, ends: List<TaleBallotEnd> = emptyList()) = Tale(
        "t1", false, count, last, started, revealAt = tomorrow.plusSeconds(86_400),
        recent = listOf(before, last), status = status, endingAt = started, votingAt = tomorrow, warned = warned, endsCount = endsCount, ends = ends,
    ).let { if (status == TaleStatus.Voting) it.copy(revealAt = tomorrow) else it }

    private val myEnd = "Le renne a bu d'un trait, a fait un clin d'œil, et depuis, chaque 24 décembre, le bol rouge disparaît du placard."
    private val ends = listOf(
        TaleBallotEnd("k1", "Le renne a tout bu, a remercié Mamie, puis s'est envolé en emportant le bol. On ne l'a jamais revu."),
        TaleBallotEnd("k2", myEnd),
        TaleBallotEnd("k3", "Et c'est comme ça que Mamie est devenue la seule mamie au monde à avoir un renne comme voisin."),
        TaleBallotEnd("k4", "Le chocolat était trop chaud : le renne a éternué et tous les cadeaux sont tombés dans la cheminée."),
        TaleBallotEnd("k5", "Le renne s'est endormi devant la cheminée et, au matin, il était devenu un gros chat roux."),
    )

    private fun capture(name: String, scale: Float, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { content() }
            }
        }
    }

    @Composable
    private fun Caption(text: String) {
        Text(text, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
    }

    /** A, A bis, B (the bell), D (the ends). */
    private fun tilesWriting(name: String, scale: Float) = capture(name, scale) {
        val asCamille = FeedContext(camille, family, today, false)
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("A · 27 phrases")
            TaleOpenFeedCard(story(27), null, null).Content(asCamille)
            Caption("A bis · 29 phrases")
            TaleOpenFeedCard(story(29), null, null).Content(asCamille)
            Caption("B · Demain, on écrit la fin")
            TaleOpenFeedCard(story(12, warned = true), null, null).Content(asCamille)
            Caption("D · La fin")
            TaleOpenFeedCard(story(30, TaleStatus.Ending, endsCount = 4), null, null).Content(asCamille)
        }
    }

    /** F (my end and the child's), H and J (the vote). */
    private fun tilesEnding(name: String, scale: Float) = capture(name, scale) {
        val asCamille = FeedContext(camille, family, today, false)
        val asInes = FeedContext(ines, family, today, false)
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("F · Ta fin, et celle de Jules")
            TaleOpenFeedCard(
                story(30, TaleStatus.Ending, endsCount = 5),
                TaleMine(end = myEnd, endKey = "k2", kids = mapOf("c" to TaleVoice("Et Mamie a gardé le renne pour Noël.", "k6"))),
                null,
            ).Content(asInes)
            Caption("H · Le vote")
            TaleOpenFeedCard(story(30, TaleStatus.Voting, ends = ends), TaleMine(endKey = "k2"), null).Content(asCamille)
            Caption("H bis · Mon vote est donné, il reste celui de Jules")
            TaleOpenFeedCard(story(30, TaleStatus.Voting, ends = ends), TaleMine(endKey = "k2", vote = "k3"), null).Content(asInes)
            Caption("J · Après le vote")
            TaleOpenFeedCard(story(30, TaleStatus.Voting, ends = ends), TaleMine(endKey = "k2", vote = "k3"), null).Content(asCamille)
        }
    }

    private val revealed = Tale(
        "t0", true, 30, "", started, revealAt = tomorrow, revealedAt = tomorrow, starterId = "a", authorCount = 3, status = TaleStatus.Revealed,
        lines = listOf(
            TaleLine("Un soir de décembre, un renne a atterri dans le jardin de Mamie, tout essoufflé.", "a", "Camille"),
            TaleLine("Il portait autour du cou une petite clochette et une étiquette : « À livrer avant minuit ».", "d", "Inès"),
            TaleLine("Mamie l'a fait entrer au chaud, et le chat s'est caché sous le buffet.", "c", "Jules", "d", "Inès"),
        ) + List(27) { TaleLine(if (it % 2 == 0) before else last, if (it % 2 == 0) "a" else "d", if (it % 2 == 0) "Camille" else "Inès") },
        end = TaleLine(myEnd, "d", "Inès"),
        otherEnds = ends.filter { it.text != myEnd }.mapIndexed { i, e -> TaleLine(e.text, if (i % 2 == 0) "a" else "c", if (i % 2 == 0) "Camille" else "Jules", if (i % 2 == 0) null else "d", if (i % 2 == 0) "" else "Inès") },
    )

    /** L (at rest), M (the other ends unfolded, one open, the chosen one open), and the detail with the end last. */
    private fun tilesRevealed(name: String, scale: Float) = capture(name, scale) {
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("L · Dévoilée, au repos")
            TaleRevealedTile(revealed, family.members, today, inDetail = false, onReadAll = {})
            Caption("M · Dans le détail, les autres fins dépliées")
            TaleRevealedTile(revealed.copy(lines = revealed.lines.take(3)), family.members, today, inDetail = true, onReadAll = null, openedAtFirst = setOf(TALE_END_OPEN, TALE_OTHER_ENDS_OPEN, TALE_OTHER_ENDS_OPEN + 2))
        }
    }

    private fun detailRevealed(name: String, scale: Float) = capture(name, scale) {
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp)) {
            Caption("Détail · la fin en dernier")
            TaleRevealedTile(revealed.copy(lines = revealed.lines.take(4), count = 4), family.members, today, inDetail = true, onReadAll = null, onHide = {})
        }
    }

    @Test
    fun revealed100() = tilesRevealed("tale_concours_devoilee_100", 1f)

    @Test
    fun revealed200() = tilesRevealed("tale_concours_devoilee_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h3000dp-xxhdpi")
    fun revealed320() = tilesRevealed("tale_concours_devoilee_320dp", 1f)

    @Test
    fun detail100() = detailRevealed("tale_concours_detail_100", 1f)

    @Test
    fun tiles100() = tilesWriting("tale_concours_tuiles_100", 1f)

    @Test
    fun tiles200() = tilesWriting("tale_concours_tuiles_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h3000dp-xxhdpi")
    fun tiles320() = tilesWriting("tale_concours_tuiles_320dp", 1f)

    @Test
    fun ends100() = tilesEnding("tale_concours_fin_vote_100", 1f)

    @Test
    fun ends200() = tilesEnding("tale_concours_fin_vote_200", 2f)

    /** E (Inès writes her end, « Pour Jules » offered). */
    private fun sheetEnd(name: String, scale: Float) = capture(name, scale) {
        PaperTheme {
            Box(Modifier.fillMaxWidth().heightIn(max = 1600.dp).background(Fam.Cream)) {
                TaleSheetScreen(ines, ready(story(30, TaleStatus.Ending, endsCount = 4), null, text = myEnd), TaleSheetActions(), onBackToPost = null, onClose = {})
            }
        }
    }

    /** I (her end greyed, one touched). */
    private fun sheetVote(name: String, scale: Float) = capture(name, scale) {
        PaperTheme {
            Box(Modifier.fillMaxWidth().heightIn(max = 2400.dp).background(Fam.Cream)) {
                TaleSheetScreen(ines, ready(story(30, TaleStatus.Voting, ends = ends), TaleMine(endKey = "k2"), picked = "k3"), TaleSheetActions(), onBackToPost = null, onClose = {})
            }
        }
    }

    /** I bis: Inès has just voted, the volet goes on with Jules (retour du 29/12). */
    private fun sheetVoteNext(name: String, scale: Float) = capture(name, scale) {
        PaperTheme {
            Box(Modifier.fillMaxWidth().heightIn(max = 2400.dp).background(Fam.Cream)) {
                TaleSheetScreen(ines, ready(story(30, TaleStatus.Voting, ends = ends), TaleMine(endKey = "k2", vote = "k3"), forId = "c").copy(saved = true), TaleSheetActions(), onBackToPost = null, onClose = {})
            }
        }
    }

    @Test
    fun sheetVoteNext100() = sheetVoteNext("tale_concours_volet_vote_enfant_100", 1f)

    @Test
    fun sheetVoteNext200() = sheetVoteNext("tale_concours_volet_vote_enfant_200", 2f)

    @Test
    fun sheetEnd100() = sheetEnd("tale_concours_volet_fin_100", 1f)

    @Test
    fun sheetEnd200() = sheetEnd("tale_concours_volet_fin_200", 2f)

    @Test
    fun sheetVote100() = sheetVote("tale_concours_volet_vote_100", 1f)

    @Test
    fun sheetVote200() = sheetVote("tale_concours_volet_vote_200", 2f)

    private fun ready(open: Tale, mine: TaleMine?, text: String = "", forId: String? = null, picked: String? = null) = TaleSheetUiState.Ready(
        open = open, mine = mine, text = text, starters = emptyList(), chosen = null, children = listOf(jules), forId = forId,
        sending = false, moved = false, childWait = 0, emptyTouched = false, failed = false,
        ballot = if (open.status == TaleStatus.Voting) taleBallot(open, ines.id) else emptyList(), picked = picked,
    )

    /** C, G, K: the line of the story in « À répondre » at each time. */
    private fun myDay(name: String, scale: Float) = capture(name, scale) {
        fun line(key: String, title: String, detail: String, action: String, vote: Boolean = false) = MyDayLine(
            key = key, emoji = "", title = title, detail = detail, action = action,
            content = { TaleDayRow(title, detail, onWrite = {}, onSkip = {}, action = action, icon = if (vote) TaleUrnPicto else TaleQuillPicto) },
            onAction = {},
        )
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("C")
            MyDayBanner(listOf(line("tale-c", "L'histoire sans fin continue", "Plus que 3 phrases avant la fin", "Écrire la suite")), emptyList(), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
            Caption("G")
            MyDayBanner(listOf(line("tale-g", "À toi d'écrire la fin", "L'histoire sans fin · jusqu'à demain 9 h", "Écrire ma fin")), emptyList(), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
            Caption("K")
            MyDayBanner(listOf(line("tale-k", "Choisis la meilleure fin", "L'histoire sans fin · 2 voix : toi et Jules", "Voter", vote = true)), emptyList(), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
            Caption("K bis")
            MyDayBanner(listOf(line("tale-k", "Choisis la meilleure fin", "L'histoire sans fin · pour Jules, jusqu'à demain 9 h", "Choisir pour Jules", vote = true)), emptyList(), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
        }
    }

    @Test
    fun myDay100() = myDay("tale_concours_ma_journee_100", 1f)

    @Test
    fun myDay200() = myDay("tale_concours_ma_journee_200", 2f)
}
