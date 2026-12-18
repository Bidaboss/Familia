package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.Poll
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.feature.feed.publish.PollSheetActions
import fr.familia.app.feature.feed.publish.PollSheetScreen
import fr.familia.app.feature.feed.publish.PostEditScreen
import fr.familia.app.feature.feed.publish.PostEditUiState
import fr.familia.app.feature.feed.publish.PostForm
import fr.familia.app.feature.feed.publish.SheetCream
import fr.familia.app.feature.polls.edit.previewPollEdit
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/**
 * La fenêtre « Publier dans la gazette » v1, version A « Ticket guidé » (validée par l'admin le 05/12,
 * design/accueil/publier/v1/publier-v3.png et sondage-v1.png): vide, remplie avec le défi coché, en
 * police 130 %, et le sondage dessiné dans le volet (choix libre et dates).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class PublishSheetScreenshotTest {

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val other = Member("b", "Noé", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val defi = MonthDefi(YearMonth.of(2026, 12), DefiDraft(title = "Le mois de Noël", button = "Partager"))
    private val today = LocalDate.of(2026, 12, 5)
    private val actions = PollSheetActions({}, {}, {}, {}, {}, {})

    @Test
    fun empty() = capture("publier_v1_vide") {
        PostEditScreen(
            PostEditUiState.Editing(PostForm(), null, me, listOf(other), defiOffer = defi),
            {}, {}, {}, {}, {}, {}, {}, onClose = {}, onLocate = {}, onPoll = {},
        )
    }

    @Test
    fun filledWithDefi() = capture("publier_v1_rempli_defi") {
        PostEditScreen(
            PostEditUiState.Editing(
                PostForm(text = "Qui est partant pour une raclette dimanche soir chez nous ?", defi = defi.month),
                null, me, listOf(other), defiOffer = defi,
            ),
            {}, {}, {}, {}, {}, {}, {}, onClose = {}, onLocate = {}, onPoll = {},
        )
    }

    @Test
    @Config(fontScale = 1.3f)
    fun bigFont() = capture("publier_v1_police_130") {
        PostEditScreen(
            PostEditUiState.Editing(PostForm(), null, me, listOf(other), defiOffer = defi),
            {}, {}, {}, {}, {}, {}, {}, onClose = {}, onLocate = {}, onPoll = {},
        )
    }

    @Test
    fun pollChoice() = capture("publier_v1_sondage_choix") {
        PollSheetScreen(me, previewPollEdit(Poll.Kind.Choice), actions, onBackToPost = {}, onClose = {}, today = today)
    }

    @Test
    @Config(fontScale = 2f)
    fun pollChoiceFontScale200() = capture("publier_v1_sondage_choix_police_200") {
        PollSheetScreen(me, previewPollEdit(Poll.Kind.Choice), actions, onBackToPost = {}, onClose = {}, today = today)
    }

    @Test
    fun pollDates() = capture("publier_v1_sondage_dates") {
        PollSheetScreen(me, previewPollEdit(Poll.Kind.Date), actions, onBackToPost = {}, onClose = {}, today = today)
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize().background(SheetCream)) { PaperTheme { content() } }
            }
        }
    }
}
