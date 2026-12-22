package fr.familia.app.screenshots

import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.runAndroidComposeUiTest
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Family
import fr.familia.app.core.theme.BodyFont
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.feature.events.FakeMembers
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import java.lang.reflect.Proxy

/**
 * The phones a screen is looked at on (audit design du 21/12, lot 1): normal text, 130 % and 200 % on
 * 360 dp, and normal text on a small phone of 320 dp. The suffix is the one of the other captures.
 */
internal enum class Look(val suffix: String, val width: Int, val fontScale: Float) {
    Normal("", 360, 1f),
    Text130("_police_130", 360, 1.3f),
    Text200("_police_200", 360, 2f),
    Narrow("_320dp", 320, 1f),
    ;

    /** [height] in dp: a tall one shows a scrolling page down to its end. */
    fun apply(height: Int, animations: Boolean = false) {
        RuntimeEnvironment.setQualifiers("w${width}dp-h${height}dp-xxhdpi")
        RuntimeEnvironment.setFontScale(fontScale)
        // « Animations coupées »: a capture would never end on an animation that turns for ever.
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, if (animations) 1f else 0f)
    }
}

private fun file(name: String, look: Look) = "build/outputs/roborazzi/$name${look.suffix}.png"

/** One capture of [content] per look; the app is always light. */
internal fun captureLooks(
    name: String,
    height: Int = 780,
    looks: List<Look> = Look.entries,
    theme: FamiliaThemeId = FamiliaThemeId.Classic,
    bodyFont: BodyFont = BodyFont.Normal,
    content: @Composable () -> Unit,
) = looks.forEach { look ->
    look.apply(height)
    captureRoboImage(file(name, look)) { FamiliaTheme(darkTheme = false, theme = theme, bodyFont = bodyFont, seeds = true) { content() } }
}

/**
 * The same for a dialog or a bottom sheet (a window of its own, so the whole screen is taken), and for
 * a screen whose content arrives a moment later. The clock of the test moves by hand: the sheet has
 * risen and what it reads is there, and an animation that turns for ever does not hold the capture.
 * [open] taps what opens the window, when the screen opens it itself.
 */
@OptIn(ExperimentalTestApi::class)
internal fun captureWindowLooks(
    name: String,
    height: Int = 780,
    looks: List<Look> = Look.entries,
    open: (SemanticsNodeInteractionsProvider.() -> Unit)? = null,
    content: @Composable () -> Unit,
) = looks.forEach { look ->
    look.apply(height, animations = true)
    runAndroidComposeUiTest<ComponentActivity> {
        mainClock.autoAdvance = false
        // Shown over a page already there: a window with a text field drawn from the start never lets the test go.
        val shown = mutableStateOf(false)
        setContent { FamiliaTheme(darkTheme = false, seeds = true) { Surface(Modifier.fillMaxSize()) { if (shown.value) content() } } }
        runOnUiThread { shown.value = true }
        settle()
        open?.let {
            it()
            settle()
        }
        captureScreenRoboImage(file(name, look))
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.settle() = repeat(20) {
    mainClock.advanceTimeBy(100)
    shadowOf(Looper.getMainLooper()).idle()
}

/** A container that only knows [family]: enough for the screens that read nothing else of it. */
internal fun containerOf(family: Family): AppContainer {
    val members = FakeMembers(family)
    return Proxy.newProxyInstance(AppContainer::class.java.classLoader, arrayOf(AppContainer::class.java)) { self, method, args ->
        when (method.name) {
            "getMemberRepository" -> members
            // Compose compares what it is given.
            "equals" -> self === args?.firstOrNull()
            "hashCode" -> System.identityHashCode(self)
            "toString" -> "containerOf"
            else -> null
        }
    } as AppContainer
}
