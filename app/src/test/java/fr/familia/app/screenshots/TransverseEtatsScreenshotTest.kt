package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.theme.BodyFont
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.PostFeedCard
import fr.familia.app.feature.feed.TaleOpenFeedCard
import fr.familia.app.feature.planning.PlanningScreen
import fr.familia.app.feature.planning.previewPlanning
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/** What every screen shares, in the text sizes no capture showed (audit design du 21/12, lot 1). Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class TransverseEtatsScreenshotTest {

    @Test
    fun errorInCard() = captureLooks("erreur_carte") {
        Column(Modifier.fillMaxSize().background(Fam.Cream).padding(16.dp)) { ErrorState(onRetry = {}, inCard = true, title = "La gazette n'a pas chargé") }
    }

    @Test
    fun empty() = captureLooks("etat_vide") {
        Surface { EmptyState(Icons.Outlined.Cake, "Pas encore d'anniversaire", "Ajoute les dates de naissance dans les fiches de la famille.") }
    }

    /** « Police du texte : Très lisible » (Atkinson) on what is read the most. */
    @Test
    fun legibleFont() {
        val camille = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
        val today = LocalDate.of(2026, 12, 27)
        val context = FeedContext(camille, Family(listOf(Household("h1", "Foyer Un")), listOf(camille)), today, false)
        val last = "Alors Mamie a ouvert la fenêtre et lui a tendu le grand bol rouge des dimanches…"
        val tale = Tale(
            "t1", false, 12, last, Instant.parse("2026-12-20T09:00:00Z"), revealAt = Instant.parse("2026-12-29T08:00:00Z"),
            recent = listOf("Le traîneau s'est posé sur le toit, mais le renne refusait de redescendre", last), status = TaleStatus.Open,
        )
        val post = GazettePost("p1", "a", "Camille", "Balade au bord du lac, puis un chocolat chaud pour tout le monde.", createdAt = Instant.parse("2026-12-27T07:12:00Z"))
        captureLooks("tres_lisible_gazette", height = 1100, bodyFont = BodyFont.Legible) {
            Column(Modifier.fillMaxSize().background(Fam.Cream).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PostFeedCard(post, posts = null).Content(context)
                TaleOpenFeedCard(tale, null, null).Content(context)
            }
        }
        captureLooks("tres_lisible_planning", height = 1500, bodyFont = BodyFont.Legible) { Surface { PlanningScreen(previewPlanning(), {}, camille, {}) } }
    }
}
