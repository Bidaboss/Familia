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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import fr.familia.app.MainActivity
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.comments.EventCommentsContent
import fr.familia.app.feature.events.comments.EventCommentsUiState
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
        lateinit var view: View
        rule.setContent {
            view = LocalView.current
            FamiliaTheme {
                // As in the app: the room of the keyboard at the root, and again in the screen.
                Box(Modifier.fillMaxSize().imePadding()) {
                    Column(Modifier.fillMaxSize().imePadding().testTag("page").verticalScroll(rememberScrollState())) {
                        Spacer(Modifier.height(500.dp))
                        EventCommentsContent(
                            EventCommentsUiState(draft = "Merci beaucoup\nà tous\nles deux", isLoading = false),
                            { _, _ -> }, {}, {}, { _, _, _ -> true }, {}, {},
                        )
                        Spacer(Modifier.height(300.dp))
                    }
                }
            }
        }
        rule.onNode(hasSetTextAction()).performClick()
        rule.runOnIdle {
            val keyboard = (300 * view.resources.displayMetrics.density).toInt()
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(view.parent as View, insets)
        }
        rule.waitForIdle()
        val page = rule.onNodeWithTag("page").getUnclippedBoundsInRoot()
        assertEquals(440f, page.bottom.value, 1f)
        val button = rule.onNodeWithText("Publier le commentaire").getUnclippedBoundsInRoot()
        assertTrue("bouton à ${button.bottom}, clavier à 440", button.bottom <= 440.dp)
    }
}
