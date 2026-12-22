package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.DetailCream
import fr.familia.app.feature.feed.FamSocialFoot
import fr.familia.app.feature.feed.FeedCommentLine
import fr.familia.app.feature.feed.FeedCommentText
import fr.familia.app.feature.feed.FootComments
import fr.familia.app.feature.feed.FootState
import fr.familia.app.feature.feed.GazetteBand
import fr.familia.app.feature.feed.GazetteBody
import fr.familia.app.feature.feed.GazetteLightBand
import fr.familia.app.feature.feed.GazetteMemberBand
import fr.familia.app.feature.feed.GazetteTile
import fr.familia.app.feature.feed.ReactionPickerPill
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Le pied commun J'aime / Commenter (récit 157, maquette boutons-jaime-commenter-FIGE-v2): each state
 * of the section 2, A to N, in light, in dark and with the font at 130 %; the icons alone at 200 %
 * and on a screen of 320 dp at 130 % (the words stay while « Commenter » fits its half); O, the
 * detail on black. G (the ripple under the finger) only shows while touched. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h520dp-xxhdpi")
class FamSocialFootScreenshotTest {

    private class Case(
        val name: String,
        val band: @Composable () -> Unit,
        val text: String,
        val state: FootState,
        val last: FeedCommentLine? = null,
        val picker: Boolean = false,
    )

    private fun word(name: String = "Camille") = @Composable { GazetteMemberBand(null, name, "a publié un mot · 18\u00A0h\u00A012", "✍️") }

    private val normal = FootState(null, false, emptyList(), "", 0, 0, FootComments.Open, readOnly = false)
    private val counted = normal.copy(reactions = listOf("❤️", "😮"), reactors = "Noé et 3 autres", reactionCount = 4, commentCount = 2)
    private val beach = "Premier bain de mer de l'hiver."
    private val nice = FeedCommentLine("Noé", "Trop beau !")

    private val cases = listOf(
        Case("A_normal", word(), beach, normal),
        Case("B_compteurs", word(), beach, counted, nice),
        Case("C_deja_aime", word(), beach, counted.copy(mine = "❤️", reactors = "Toi, Noé et 3 autres"), nice),
        Case(
            "D_autre_reaction",
            { GazetteMemberBand(null, "Noé", "a publié 3 photos · 17\u00A0h\u00A040", "📷") },
            "Le sapin est prêt",
            normal.copy(mine = "😂", reactions = listOf("😂", "❤️"), reactors = "Toi et Lou", reactionCount = 2),
        ),
        Case(
            "E_deja_commente",
            { GazetteMemberBand(null, "Camille", "a ajouté une recette · 13\u00A0h", "🍳") },
            "Tarte aux pommes",
            normal.copy(commented = true, reactions = listOf("❤️"), reactors = "Lou", reactionCount = 1, commentCount = 1),
            FeedCommentLine("Toi", "Je la fais dimanche !"),
        ),
        Case(
            "F_aime_et_commente",
            { GazetteMemberBand(null, "Noé", "a planifié un événement · 10\u00A0h", "📅") },
            "Raclette, dimanche 19 h",
            FootState("🎉", true, listOf("🎉", "❤️"), "Toi, Inès et 4 autres", 6, 3, FootComments.Open, readOnly = false),
            FeedCommentLine("Toi", "On apporte le fromage"),
        ),
        Case("H_selecteur", word(), beach, normal.copy(mine = "❤️", reactions = listOf("❤️"), reactors = "Toi", reactionCount = 1), picker = true),
        Case(
            "I_notre_annee",
            { GazetteLightBand("Notre année 2026", "JEU. 31 DÉC.", "🎞️", GazetteBand.Auto) },
            "Revivez votre année en photos",
            normal.copy(mine = "❤️", reactions = listOf("❤️"), reactors = "Toi et Noé", reactionCount = 2, comments = FootComments.None),
        ),
        Case(
            "J_qui_est_ce_ferme",
            { GazetteMemberBand(null, "Noé", "lance un Qui est-ce ? · 11\u00A0h", "🕵️") },
            "Un mariage, au printemps",
            normal.copy(reactions = listOf("❤️", "😮"), reactors = "Lou et 3 autres", reactionCount = 4, commentCount = 5, comments = FootComments.Closed),
        ),
        Case("K_lecture_seule", word(), beach, counted.copy(readOnly = true), nice),
        Case("L_police_130", word(), beach, counted.copy(mine = "❤️", commented = true, reactors = "Toi, Noé et 3 autres"), FeedCommentLine("Toi", "Bravo !")),
        Case("N_sombre", word(), beach, counted.copy(mine = "❤️", commented = true, reactors = "Toi, Noé et 3 autres"), FeedCommentLine("Toi", "Bravo !")),
    )

    @Composable
    private fun Tile(case: Case) {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(20.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            if (case.picker) ReactionPickerPill(mine = case.state.mine, onPick = {})
            GazetteTile(band = case.band, onOpen = {}) {
                GazetteBody { Text(case.text) }
                case.last?.let { line ->
                    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(Fam.Line))
                    Box(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                        FeedCommentText(line)
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(Fam.Line))
                FamSocialFoot(case.state, onReact = {}, onComment = {}, onWho = {}, onComments = {})
            }
        }
    }

    private fun capture(case: Case, variant: String, dark: Boolean, scale: Float) {
        captureRoboImage("build/outputs/roborazzi/pied_${case.name}_$variant.png") {
            FamiliaTheme(darkTheme = dark) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { Tile(case) }
            }
        }
    }

    /** O: the detail on black, the same two buttons in cream, the summary under them. */
    @Composable
    private fun DetailOnBlack(state: FootState) {
        Column(Modifier.fillMaxSize().background(Color.Black).padding(16.dp), verticalArrangement = Arrangement.Center) {
            Text("Camille a publié 3 photos", color = Color.White, style = MaterialTheme.typography.titleMedium)
            Text("Balade au bord du lac", color = DetailCream, modifier = Modifier.padding(bottom = 16.dp))
            FamSocialFoot(state, onReact = {}, onComment = {}, onWho = {}, onComments = {}, ink = DetailCream, summaryBelow = true)
        }
    }

    private val detailStates = listOf(
        "O_detail_noir" to FootState("❤️", false, listOf("❤️", "😂"), "Toi et Noé", 2, 2, FootComments.Open, readOnly = false),
        "O_detail_noir_commente" to FootState(null, true, listOf("😂"), "Noé", 1, 3, FootComments.Open, readOnly = false),
    )

    @Test
    fun detail() = listOf(1f to "clair", 1.3f to "police_130").forEach { (scale, variant) ->
        detailStates.forEach { (name, state) ->
            captureRoboImage("build/outputs/roborazzi/pied_${name}_$variant.png") {
                FamiliaTheme {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { DetailOnBlack(state) }
                }
            }
        }
    }

    @Test
    fun light() = cases.forEach { capture(it, "clair", dark = false, scale = 1f) }

    @Test
    fun dark() = cases.forEach { capture(it, "sombre", dark = true, scale = 1f) }

    @Test
    fun bigFont() = cases.forEach { capture(it, "police_130", dark = false, scale = 1.3f) }

    /** M: past 130 % the words go, on every tile at once; « 2 commentaires » becomes « 💬 2 ». */
    // A taller screen: at 200 % the tile is higher than 520 dp, and the last row (the foot) was
    // squeezed by the capture itself, not by the gazette, which scrolls (audit design 20/12, P1).
    @Test
    @Config(qualifiers = "w360dp-h900dp-xxhdpi")
    fun iconsAt200() = listOf(cases[2], cases[5], cases[7]).forEach { capture(it, "M_icones_police_200", dark = false, scale = 2f) }

    @Test
    @Config(qualifiers = "w320dp-h520dp-xxhdpi")
    fun iconsOnNarrowScreen() = listOf(cases[2], cases[5]).forEach { capture(it, "M_icones_320dp_police_130", dark = false, scale = 1.3f) }
}
