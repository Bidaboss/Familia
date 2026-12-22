package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.Poll
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.polls.detail.PollDetailScreen
import fr.familia.app.feature.polls.detail.PollDetailUiState
import fr.familia.app.feature.polls.detail.previewHelpDetail
import fr.familia.app.feature.polls.detail.previewPollDetail
import fr.familia.app.feature.polls.edit.OptionCount
import fr.familia.app.feature.polls.edit.PollEditScreen
import fr.familia.app.feature.polls.edit.PollModify
import fr.familia.app.feature.polls.edit.previewHelpEdit
import fr.familia.app.feature.polls.edit.previewPlanned
import fr.familia.app.feature.polls.edit.previewPollEdit
import fr.familia.app.feature.polls.list.PollsScreen
import fr.familia.app.feature.polls.list.PollsUiState
import fr.familia.app.feature.polls.list.previewPolls
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** The polls (récits 2 bis et 2 ter): list, form and one poll, in light, dark and at 200 % font size. Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class PollScreenshotTest {

    private val today = LocalDate.of(2026, 11, 20)

    private val list: @Composable () -> Unit = { Surface { PollsScreen(previewPolls(), {}, {}, {}, {}, today = today) } }
    private val empty: @Composable () -> Unit = {
        Surface { PollsScreen(PollsUiState.Success(open = emptyList(), closed = emptyList(), canAsk = true), {}, {}, {}, {}, today = today) }
    }
    private val form: @Composable () -> Unit = { Surface { PollEditScreen(previewPollEdit(), {}, {}, {}, {}, {}, {}, {}, today = today, planned = previewPlanned()) } }
    private val formChoice: @Composable () -> Unit = {
        Surface { PollEditScreen(previewPollEdit(Poll.Kind.Choice), {}, {}, {}, {}, {}, {}, {}, today = today) }
    }
    private val modify: @Composable () -> Unit = {
        Surface {
            PollEditScreen(
                previewPollEdit().copy(
                    modify = PollModify(
                        answered = 3,
                        asked = 5,
                        counts = mapOf("2026-12-19 12:30" to OptionCount(2, 1), "2026-12-20" to OptionCount(1, 0)),
                    ),
                ),
                {}, {}, {}, {}, {}, {}, {}, today = today, planned = previewPlanned(),
            )
        }
    }
    private val date: @Composable () -> Unit = { Surface { detail(previewPollDetail()) } }
    private val author: @Composable () -> Unit = {
        Surface { detail(previewPollDetail().copy(isMine = true, canManage = true, canChooseDate = true)) }
    }
    private val helpForm: @Composable () -> Unit = {
        Surface { PollEditScreen(previewHelpEdit(), {}, {}, {}, {}, {}, {}, {}, today = today, planned = previewPlanned()) }
    }
    private val help: @Composable () -> Unit = { Surface { detail(previewHelpDetail()) } }
    private val choice: @Composable () -> Unit = { Surface { detail(previewPollDetail(Poll.Kind.Choice)) } }

    @Composable
    private fun detail(state: PollDetailUiState) =
        PollDetailScreen(state, { _, _, _ -> }, { _, _ -> }, {}, {}, { _, _ -> }, {}, {}, {}, {}, today = today)

    @Test
    fun pollsLight() = capture("sondages_liste_clair", content = list)

    @Test
    @Config(qualifiers = "+night")
    fun pollsDark() = capture("sondages_liste_sombre", darkTheme = true, content = list)

    @Test
    @Config(fontScale = 2f)
    fun pollsFontScale200() = capture("sondages_liste_police_200", content = list)

    @Test
    @Config(fontScale = 1.3f)
    fun pollsFontScale130() = capture("sondages_liste_police_130", content = list)

    @Test
    fun pollsEmptyLight() = capture("sondages_liste_vide_clair", content = empty)

    @Test
    fun pollFormLight() = capture("sondage_nouveau_clair", content = form)

    @Test
    fun pollFormChoiceLight() = capture("sondage_nouveau_choix_clair", content = formChoice)

    @Test
    @Config(qualifiers = "+night")
    fun pollFormDark() = capture("sondage_nouveau_sombre", darkTheme = true, content = form)

    @Test
    fun pollModifyLight() = capture("sondage_modifier_clair", content = modify)

    @Test
    @Config(fontScale = 2f)
    fun pollModifyFontScale200() = capture("sondage_modifier_police_200", content = modify)

    @Test
    fun pollDateLight() = capture("sondage_date_clair", content = date)

    @Test
    @Config(qualifiers = "+night")
    fun pollDateDark() = capture("sondage_date_sombre", darkTheme = true, content = date)

    @Test
    @Config(fontScale = 2f)
    fun pollDateFontScale200() = capture("sondage_date_police_200", content = date)

    @Test
    @Config(fontScale = 1.3f)
    fun pollDateFontScale130() = capture("sondage_date_police_130", content = date)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun pollDateNarrow() = capture("sondage_date_320dp_police_130", content = date)

    @Test
    fun pollDateAuthorLight() = capture("sondage_date_auteur_clair", content = author)

    @Test
    fun helpFormLight() = capture("sondage_coup_de_main_nouveau_clair", content = helpForm)

    @Test
    @Config(fontScale = 2f)
    fun helpFormFontScale200() = capture("sondage_coup_de_main_nouveau_police_200", content = helpForm)

    @Test
    fun helpLight() = capture("sondage_coup_de_main_clair", content = help)

    @Test
    @Config(qualifiers = "+night")
    fun helpDark() = capture("sondage_coup_de_main_sombre", darkTheme = true, content = help)

    @Test
    fun pollChoiceLight() = capture("sondage_choix_clair", content = choice)

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
