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
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleLine
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.TaleOpenFeedCard
import fr.familia.app.feature.feed.TaleRevealedFeedCard
import fr.familia.app.feature.home.MyDayBanner
import fr.familia.app.feature.home.MyDayLine
import fr.familia.app.feature.feed.TaleArchiveFeedCard
import fr.familia.app.feature.feed.TaleSouvenirFeedCard
import fr.familia.app.feature.tales.TaleDayRow
import fr.familia.app.feature.tales.TalesMenuScreen
import fr.familia.app.feature.tales.TalesMenuState
import fr.familia.app.feature.tales.TalePublishRow
import fr.familia.app.feature.tales.TaleRevealedTile
import fr.familia.app.feature.tales.TaleRowState
import fr.familia.app.feature.tales.TaleSheetActions
import fr.familia.app.feature.tales.TaleSheetScreen
import fr.familia.app.feature.tales.TaleSheetUiState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * « L'histoire sans fin » (maquette histoire-sans-fin-FIGE-v6): the tiles of the gazette (H, I, J
 * with the orange edge R2, K with its foot), a revealed story with sentences opened (L) and the
 * detail (M), the volet of Publier (A, A bis, B to F), « Ma journée » (R, S), the menu (U, V,
 * empty), a past story (W) and the souvenir in the gazette (X); the round T is in R1bisScreenshotTest. At 100, 130 and
 * 200 % on 360 dp, and at 100 % on 320 dp. The app is always light. The bookmark (maquette
 * tuile-histoire-FIGE-v2): 4 sentences, 2 sentences with « Dévoiler », waiting, 200 %, and the window
 * « Dévoiler l'histoire ? » in [TaleConfirmScreenshotTest]. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h5200dp-xxhdpi")
class TaleScreenshotTest {

    private val camille = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val noe = Member("b", "Noé", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val ines = Member("d", "Inès", null, null, "h2", MemberProfile.Adult, false, emptyList(), null)
    private val jules = Member("c", "Jules", null, LocalDate.of(2019, 6, 1), "h2", MemberProfile.ChildWithoutApp, false, listOf("d"), null)
    private val lou = Member("e", "Lou", null, null, "h1", MemberProfile.ChildWithApp, false, listOf("a"), null)
    private val family = Family(listOf(Household("h1", "Foyer Un"), Household("h2", "Foyer Deux")), listOf(camille, noe, ines, jules, lou))
    private val today = LocalDate.of(2026, 12, 27)
    private val revealAt = Instant.parse("2026-12-27T08:00:00Z")
    private val started = Instant.parse("2026-12-20T09:00:00Z")

    private val sentences = listOf(
        TaleLine("Un matin, le chat de Papy avait disparu, et sur son coussin il y avait une carte au trésor.", "a", "Camille"),
        TaleLine("La carte montrait une croix rouge au fond du jardin, juste sous le vieux cerisier.", "c", "Jules", byId = "d", byName = "Inès"),
        TaleLine("Alors le facteur a sorti une boussole de sa sacoche et a dit : suivez-moi.", "e", "Lou"),
        TaleLine("Mais la boussole indiquait la cuisine de Mamie, pile sur le pot de confiture.", "b", "Noé"),
        TaleLine("Dans la cuisine, la boussole s'est mise à tourner comme une toupie.", "e", "Lou"),
        TaleLine("", "", "", hidden = true),
        TaleLine("Et derrière le pot, il y avait le chat, qui mangeait la confiture avec une cuillère.", "c", "Jules", byId = "d", byName = "Inès"),
        TaleLine("Le chat a dit merci, puis il a demandé du pain.", "d", "Inès"),
        TaleLine("Depuis, Papy cache la confiture dans le grenier. Mais le chat a gardé la carte.", "a", "Camille"),
    )

    private val revealed = Tale(
        "t0", revealed = true, count = 9, last = "", startedAt = started, revealAt = revealAt, revealedAt = revealAt,
        lines = sentences, starterId = "a", starterName = "Camille", authorCount = 5,
    )

    /** A story being written: the two sentences before [last] read with it (l'admin, 20/12). */
    private fun open(id: String, count: Int, last: String) = Tale(
        id, false, count, last, started, revealAt,
        recent = sentences.filterNot { it.hidden }.take(count - 1).takeLast(Tale.RECENT - 1).map { it.text } + last,
    )

    private object Threads : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(
            GazetteThread(
                reactions = mapOf("a" to "😂", "b" to "❤️", "c" to "😂", "d" to "😂", "e" to "❤️"),
                commentCount = 2,
                last = listOf(GazetteLastComment("c1", "b", "Noé", "Le chat à la cuillère 😂😂", null)),
            ),
        )

        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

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

    /** H (can write, orange edge R2), I (my sentence, the calm line), J (I began it: two buttons), K. */
    private fun gazette(name: String, scale: Float) = capture(name, scale) {
        CompositionLocalProvider(LocalIsOwner provides true) {
            val write = open("t1", 4, "…alors le facteur a sorti une boussole de sa sacoche et a dit : suivez-moi.")
            val mine = open("t2", 5, "Mais la boussole indiquait la cuisine de Mamie, pile sur le pot de confiture.")
            val began = open("t3", 6, "Dans la cuisine, la boussole s'est mise à tourner comme une toupie.")
            val state = FeedState(
                cards = listOf(
                    TaleOpenFeedCard(write, null, null),
                    TaleOpenFeedCard(mine, TaleMine(lastAt = 5), null),
                    TaleOpenFeedCard(began, TaleMine(started = true, lastAt = 1), null),
                    TaleRevealedFeedCard(revealed, null),
                ),
                context = FeedContext(camille, family, today, false),
                unseen = 0,
                canLoadMore = false,
                onMore = {},
                onSeen = {},
                social = FeedSocialEnv(Threads, null, camille, false),
            )
            FeedList(state, onPublish = {})
        }
    }

    /** The bookmark (maquette v2): 1 · 4 sentences, 2 · 2 sentences and I began it, 3 · I wait, then 1 sentence secret. */
    private fun bookmark(name: String, scale: Float) = capture(name, scale) {
        val context = FeedContext(camille, family, today, false)
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("1 · 4 phrases")
            TaleOpenFeedCard(open("t1", 4, "Mais la boussole indiquait la cuisine de Mamie, pile sur le pot de confiture."), null, null).Content(context)
            Caption("2 · 2 phrases, lanceur")
            TaleOpenFeedCard(open("t2", 2, "La carte montrait une croix rouge au fond du jardin, juste sous le vieux cerisier."), TaleMine(started = true, lastAt = 1), null).Content(context)
            Caption("3 · attente")
            TaleOpenFeedCard(open("t3", 6, "Dans la cuisine, la boussole s'est mise à tourner comme une toupie."), TaleMine(lastAt = 6), null).Content(context)
            Caption("3 phrases : 1 secrète")
            TaleOpenFeedCard(open("t4", 3, "Alors le facteur a sorti une boussole de sa sacoche et a dit : suivez-moi."), null, null).Content(context)
        }
    }

    @Test
    fun bookmark100() = bookmark("tale_marque_page_100", 1f)

    @Test
    fun bookmark200() = bookmark("tale_marque_page_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h5200dp-xxhdpi")
    fun bookmark320() = bookmark("tale_marque_page_320dp", 1f)

    /** L: two sentences opened in the gazette; M: the detail, a hidden sentence, all the authors. */
    private fun reveal(name: String, scale: Float) = capture(name, scale) {
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("L")
            TaleRevealedTile(revealed, family.members, today, inDetail = false, onReadAll = {}, openedAtFirst = setOf(1, 3))
            Caption("M")
            TaleRevealedTile(revealed.copy(lines = sentences.drop(4)), family.members, today, inDetail = true, onReadAll = null, onHide = {}, openedAtFirst = setOf(0, 2, 4))
        }
    }

    private fun ready(
        open: Tale? = null,
        mine: TaleMine? = null,
        text: String = "",
        chosen: String? = null,
        children: List<Member> = emptyList(),
        moved: Boolean = false,
    ) = TaleSheetUiState.Ready(
        open = open, mine = mine, text = text,
        starters = listOf("Un matin, le chat de Papy avait disparu…", "Personne n'avait jamais ouvert la porte du grenier…", "Ce Noël-là, il a neigé du chocolat…"),
        chosen = chosen, children = children, forId = null, sending = false, moved = moved, childWait = 0, emptyTouched = false, failed = false,
    )

    @Composable
    private fun Sheet(label: String, me: Member, state: TaleSheetUiState, fromRow: Boolean) {
        Caption(label)
        Box(Modifier.fillMaxWidth().heightIn(max = 1400.dp).background(Fam.Cream)) {
            TaleSheetScreen(me, state, TaleSheetActions(), onBackToPost = if (fromRow) ({}) else null, onClose = {})
        }
    }

    /** A, A bis (write, wait), then the volet: B, C, D (with « J'écris pour »), E, F. */
    private fun sheet(name: String, scale: Float) = capture(name, scale) {
        PaperTheme {
            Column(Modifier.fillMaxWidth().background(Fam.Cream), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val four = open("t1", 4, "…alors le facteur a sorti une boussole de sa sacoche et a dit : suivez-moi.")
                Caption("A, A bis")
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TalePublishRow(TaleRowState(null, null), onClick = {})
                    TalePublishRow(TaleRowState(four, null), onClick = {})
                    TalePublishRow(TaleRowState(four, TaleMine(lastAt = 4)), onClick = {})
                }
                Sheet("B", camille, ready(), fromRow = true)
                Sheet(
                    "C", camille,
                    ready(text = "Un matin, le chat de Papy avait disparu, et sur son coussin il y avait une carte au trésor.", chosen = "Un matin, le chat de Papy avait disparu…"),
                    fromRow = true,
                )
                Sheet("D", ines, ready(open = four, text = "Mais la boussole indiquait la cuisine de Mamie", children = listOf(jules)), fromRow = false)
                Sheet(
                    "E", noe,
                    ready(open = open("t1", 5, "Dans la cuisine, la boussole s'est mise à tourner comme une toupie."), text = "Mais la boussole indiquait la cuisine de Mamie", moved = true),
                    fromRow = false,
                )
                Sheet(
                    "F", noe,
                    ready(open = open("t1", 5, "Mais la boussole indiquait la cuisine de Mamie, pile sur le pot de confiture."), mine = TaleMine(lastAt = 5)),
                    fromRow = false,
                )
            }
        }
    }

    /** R: the story among the answers, before the event; S: it left the list of one of the two last authors. */
    private fun myDay(name: String, scale: Float) = capture(name, scale) {
        val event = MyDayLine("answer-e1", "🎉", "Réveillon Noël", "Jeudi 24 décembre · 20 h 00", "", onAnswer = {}, onAction = {})
        val tale = MyDayLine(
            key = "tale-t1", emoji = "", title = "L'histoire sans fin continue", detail = "4 phrases · se dévoile dim. 27 déc.", action = "",
            content = { TaleDayRow("L'histoire sans fin continue", "4 phrases · se dévoile dim. 27 déc.", onWrite = {}, onSkip = {}) },
            onAction = {},
        )
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("R")
            MyDayBanner(listOf(tale, event), emptyList(), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
            Caption("S")
            MyDayBanner(listOf(event), emptyList(), "Rien d'urgent", open = true, onToggle = {}, onOpenPlanning = {})
        }
    }

    private val past = listOf(
        revealed,
        Tale(
            "t8", true, 14, "", started, revealAt, revealedAt = Instant.parse("2026-11-29T08:00:00Z"),
            lines = listOf(TaleLine("Ce Noël-là, il a neigé du chocolat.", "b", "Noé")), authorCount = 8,
        ),
        Tale(
            "t7", true, 9, "", started, revealAt, revealedAt = Instant.parse("2026-11-08T08:00:00Z"),
            lines = listOf(TaleLine("Personne n'avait jamais ouvert la porte du grenier, jusqu'à ce mercredi de pluie.", "a", "Camille")), authorCount = 6,
        ),
    )

    /** U: a story being written, the rule folded, « Nos histoires ». */
    private fun menuU(name: String, scale: Float) = capture(name, scale) {
        val open = open("t1", 4, "…alors le facteur a sorti une boussole et a dit : suivez-moi.")
        TalesMenuScreen(TalesMenuState(open, TaleMine(started = false, lastAt = 2), past.drop(1)), camille, family, today, false, null, {}, {}, {})
    }

    /** V: nothing being written, the rule open, « Commencer une histoire »; then the very first time, empty. */
    private fun menuV(name: String, scale: Float, empty: Boolean = false) = capture(name, scale) {
        TalesMenuScreen(TalesMenuState(null, null, if (empty) emptyList() else past), camille, family, today, false, null, {}, {}, {})
    }

    /** W: a past story read again, « Remettre dans la gazette »; X: the souvenir in the gazette, its foot. */
    private fun souvenir(name: String, scale: Float) = capture(name, scale) {
        val brought = revealed.copy(souvenirAt = Instant.parse("2026-12-27T09:30:00Z"), souvenirById = "a", souvenirByName = "Camille")
        Column(Modifier.fillMaxWidth().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Caption("W")
            TaleArchiveFeedCard(revealed.copy(lines = sentences.take(4), count = 4), null, canBringBack = true).Content(FeedContext(camille, family, today, false))
            Caption("W, déjà remise")
            TaleArchiveFeedCard(brought.copy(lines = sentences.take(2), count = 2), null, canBringBack = true).Content(FeedContext(camille, family, today, false))
            Caption("X")
            val state = FeedState(
                cards = listOf(TaleSouvenirFeedCard(brought, null)),
                context = FeedContext(camille, family, today, false),
                unseen = 0,
                canLoadMore = false,
                onMore = {},
                onSeen = {},
                social = FeedSocialEnv(Threads, null, camille, false),
            )
            Box(Modifier.heightIn(max = 2400.dp)) { FeedList(state, onPublish = {}) }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h1600dp-xxhdpi")
    fun menuU100() = menuU("tale_menu_u_100", 1f)

    @Test
    @Config(qualifiers = "w360dp-h2000dp-xxhdpi")
    fun menuU130() = menuU("tale_menu_u_130", 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h3200dp-xxhdpi")
    fun menuU200() = menuU("tale_menu_u_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h1800dp-xxhdpi")
    fun menuU320() = menuU("tale_menu_u_320dp", 1f)

    @Test
    @Config(qualifiers = "w360dp-h1600dp-xxhdpi")
    fun menuV100() = menuV("tale_menu_v_100", 1f)

    @Test
    @Config(qualifiers = "w360dp-h2000dp-xxhdpi")
    fun menuV130() = menuV("tale_menu_v_130", 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h3200dp-xxhdpi")
    fun menuV200() = menuV("tale_menu_v_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h1800dp-xxhdpi")
    fun menuV320() = menuV("tale_menu_v_320dp", 1f)

    @Test
    @Config(qualifiers = "w360dp-h1200dp-xxhdpi")
    fun menuEmpty() = menuV("tale_menu_v_vide_100", 1f, empty = true)

    @Test
    @Config(qualifiers = "w360dp-h4400dp-xxhdpi")
    fun souvenir100() = souvenir("tale_souvenir_100", 1f)

    @Test
    @Config(qualifiers = "w360dp-h5600dp-xxhdpi")
    fun souvenir130() = souvenir("tale_souvenir_130", 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h9000dp-xxhdpi")
    fun souvenir200() = souvenir("tale_souvenir_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h5000dp-xxhdpi")
    fun souvenir320() = souvenir("tale_souvenir_320dp", 1f)

    @Test
    fun gazette100() = gazette("tale_gazette_100", 1f)

    @Test
    fun gazette130() = gazette("tale_gazette_130", 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h9000dp-xxhdpi")
    fun gazette200() = gazette("tale_gazette_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h5600dp-xxhdpi")
    fun gazette320() = gazette("tale_gazette_320dp", 1f)

    @Test
    fun reveal100() = reveal("tale_reveal_100", 1f)

    @Test
    fun reveal130() = reveal("tale_reveal_130", 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h9000dp-xxhdpi")
    fun reveal200() = reveal("tale_reveal_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h5600dp-xxhdpi")
    fun reveal320() = reveal("tale_reveal_320dp", 1f)

    @Test
    @Config(qualifiers = "w360dp-h6400dp-xxhdpi")
    fun sheet100() = sheet("tale_sheet_100", 1f)

    @Test
    @Config(qualifiers = "w360dp-h8000dp-xxhdpi")
    fun sheet130() = sheet("tale_sheet_130", 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h12000dp-xxhdpi")
    fun sheet200() = sheet("tale_sheet_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h7000dp-xxhdpi")
    fun sheet320() = sheet("tale_sheet_320dp", 1f)

    @Test
    @Config(qualifiers = "w360dp-h1600dp-xxhdpi")
    fun myDay100() = myDay("tale_myday_100", 1f)

    @Test
    @Config(qualifiers = "w360dp-h2000dp-xxhdpi")
    fun myDay130() = myDay("tale_myday_130", 1.3f)

    @Test
    @Config(qualifiers = "w360dp-h3000dp-xxhdpi")
    fun myDay200() = myDay("tale_myday_200", 2f)

    @Test
    @Config(qualifiers = "w320dp-h1800dp-xxhdpi")
    fun myDay320() = myDay("tale_myday_320dp", 1f)
}
