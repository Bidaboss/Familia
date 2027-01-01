package fr.familia.app.core.ui

import android.content.ComponentName
import android.content.pm.PackageManager
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import fr.familia.app.MainActivity
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.comments.EventCommentsContent
import fr.familia.app.feature.events.comments.EventCommentsUiState
import fr.familia.app.feature.recipes.RecipeCommentsSection
import fr.familia.app.feature.recipes.RecipeCommentsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Retour d'essai du 31/12 : un bandeau vide au-dessus du clavier cachait « Publier le commentaire ». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xhdpi", application = android.app.Application::class)
class KeyboardRoomTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun `Android ne glisse pas la fenêtre en plus de la place du clavier`() {
        val context = RuntimeEnvironment.getApplication()
        val activity = context.packageManager.getActivityInfo(ComponentName(context, MainActivity::class.java), PackageManager.GET_META_DATA)
        assertEquals(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            activity.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST,
        )
    }

    @Test
    fun `le bouton Publier reste au-dessus du clavier, la place n'est prise qu'une fois`() {
        showPage("Merci beaucoup\nà tous\nles deux") { draft, onType -> EventComments(draft, onType) }
        rule.onNode(hasSetTextAction()).performClick()
        openKeyboard()
        assertEquals(440f, rule.onNodeWithTag("page").getUnclippedBoundsInRoot().bottom.value, 1f)
        assertButtonAboveKeyboard()
    }

    @Test
    fun `taper @ sous un événement garde le champ visible, puis le bouton revient`() {
        showPage("") { draft, onType -> EventComments(draft, onType) }
        nameSomeone()
    }

    @Test
    fun `taper @ sous une recette garde le champ visible, puis le bouton revient`() {
        showPage("") { draft, onType ->
            RecipeCommentsSection(RecipeCommentsUiState(draft = draft), { text, _ -> onType(text) }, {}, {}, groups = family)
        }
        nameSomeone()
    }

    private fun nameSomeone() {
        rule.onNode(hasSetTextAction()).performClick()
        openKeyboard()
        assertButtonAboveKeyboard()
        rule.onNode(hasSetTextAction()).performTextInput("@")
        rule.waitForIdle()
        rule.onNodeWithText("Membre1").assertExists()
        val field = rule.onNode(hasSetTextAction()).getUnclippedBoundsInRoot()
        assertTrue("champ de ${field.top} à ${field.bottom}", field.top >= 0.dp && field.bottom <= 440.dp)
        rule.onNodeWithText("Membre1").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Membre2").assertDoesNotExist()
        assertButtonAboveKeyboard()
    }

    private fun assertButtonAboveKeyboard() {
        val button = rule.onNodeWithText("Publier le commentaire").getUnclippedBoundsInRoot()
        assertTrue("bouton de ${button.top} à ${button.bottom}, clavier à 440", button.top >= 0.dp && button.bottom <= 440.dp)
    }

    /** As in the app: the room of the keyboard at the root, and again in the screen. */
    private fun showPage(text: String, comments: @Composable (String, (String) -> Unit) -> Unit) {
        rule.setContent {
            view = LocalView.current
            var draft by remember { mutableStateOf(text) }
            FamiliaTheme {
                Box(Modifier.fillMaxSize().imePadding()) {
                    Column(Modifier.fillMaxSize().imePadding().testTag("page").verticalScroll(rememberScrollState())) {
                        Spacer(Modifier.height(500.dp))
                        comments(draft) { draft = it }
                        Spacer(Modifier.height(300.dp))
                    }
                }
            }
        }
    }

    @Composable
    private fun EventComments(draft: String, onType: (String) -> Unit) = EventCommentsContent(
        EventCommentsUiState(draft = draft, isLoading = false),
        { text, _ -> onType(text) }, {}, {}, { _, _, _ -> true }, {}, {}, groups = family,
    )

    private fun openKeyboard() {
        rule.runOnIdle {
            val keyboard = (300 * view.resources.displayMetrics.density).toInt()
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(view.parent as View, insets)
        }
        rule.waitForIdle()
    }

    private lateinit var view: View

    private val family = listOf(
        PickGroup("Foyer", (1..10).map { Member("m$it", "Membre$it", null, null, "h", MemberProfile.entries.first(), false, emptyList(), null) }),
    )
}
