package fr.familia.app.feature.a11y

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import fr.familia.app.R
import fr.familia.app.core.grimace.DetectedFace
import fr.familia.app.core.grimace.FacePoint
import fr.familia.app.core.grimace.FaceScan
import fr.familia.app.core.grimace.Grimace
import fr.familia.app.core.grimace.GrimaceOutfit
import fr.familia.app.core.grimace.GrimacePick
import fr.familia.app.core.grimace.GrimaceTarget
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.navigation.FamiliaTabBar
import fr.familia.app.core.navigation.TopLevelDestination
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.core.ui.checkAccessibility
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.feature.feed.publish.GrimaceActions
import fr.familia.app.feature.feed.publish.GrimaceEditor
import fr.familia.app.feature.feed.publish.GrimaceEditorScreen
import fr.familia.app.feature.feed.publish.PhotoGrimaces
import fr.familia.app.feature.feed.publish.PostEditUiState
import fr.familia.app.feature.feed.publish.PostForm
import fr.familia.app.feature.members.admin.AdministrationScreen
import fr.familia.app.feature.members.admin.ShakeShowSection
import fr.familia.app.feature.members.admin.previewAdministrationState
import fr.familia.app.feature.photothrow.AskSheet
import fr.familia.app.feature.secrets.ShakeShowChoice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The parts added since the 18/12 that no accessibility test looked at (audit design du 21/12,
 * TRA-110): the grimaces, « Lancer une photo », the hidden surprises of the administration and the
 * bar of the bottom, at 200 % and with TalkBack. L'histoire sans fin is in TalesAccessibilityTest.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi", fontScale = 2f)
class SurprisesAccessibilityTest {

    @get:Rule
    val compose = createComposeRule()

    private fun check(content: @Composable () -> Unit) = compose.checkAccessibility(content)

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val photo = "content://dessin/1"

    private fun face(cx: Float, cy: Float, r: Float) = DetectedFace(
        left = cx - r, top = cy - r, right = cx + r, bottom = cy + r,
        leftEye = FacePoint(cx - 0.33f * r, cy - 0.1f * r),
        rightEye = FacePoint(cx + 0.33f * r, cy - 0.1f * r),
        nose = FacePoint(cx, cy + 0.12f * r),
    )

    private val faces = FaceScan(1280, 960, listOf(face(300f, 560f, 150f), face(900f, 500f, 170f)))
    private val nobody = FaceScan(1280, 960, emptyList())

    private fun editor(scan: FaceScan, outfit: GrimaceOutfit, target: GrimaceTarget = GrimaceTarget.Everyone, picked: GrimacePick? = null) = check {
        val state = PostEditUiState.Editing(
            PostForm(text = "Le goûter du dimanche !", photos = listOf(photo)),
            null, me, emptyList(),
            grimaces = mapOf(photo to PhotoGrimaces(scan = scan, outfit = outfit)),
            grimaceEditor = GrimaceEditor(photo, target = target, picked = picked),
        )
        PaperTheme { GrimaceEditorScreen(state, state.grimaceEditor!!, GrimaceActions({}, {}, {}, {}, {}, {}, {}, {}, {})) }
    }

    @Test
    fun `the grimaces for everyone`() = editor(faces, GrimaceOutfit().toggled(Grimace.RED_NOSE, GrimaceTarget.Everyone, 2))

    @Test
    fun `the grimaces for one face`() = editor(faces, GrimaceOutfit(), GrimaceTarget.Face(1))

    @Test
    fun `the grimaces when no face is found`() = editor(nobody, GrimaceOutfit())

    @Test
    fun `a grimace laid by hand`() = editor(
        nobody,
        GrimaceOutfit().toggled(Grimace.MOUSTACHE, GrimaceTarget.ByHand, 0, GrimaceOutfit.handPlacement(nobody)),
        picked = GrimacePick.Free(Grimace.MOUSTACHE),
    )

    @Test
    fun `the first time of Lancer une photo`() = check {
        AskSheet(stringResource(R.string.photo_throw_ask_title), stringResource(R.string.photo_throw_ask_body), onAllow = {}, onNotNow = {})
    }

    @Test
    fun `the hidden surprises of the administration`() = check {
        CompositionLocalProvider(LocalIsOwner provides true) {
            AdministrationScreen(
                previewAdministrationState(),
                onBack = {},
                onRetry = {},
                onSetChef = { _, _ -> },
                onAddHousehold = {},
                onDeleteHousehold = {},
                onOpenExport = {},
                shakeShow = { ShakeShowSection(ShakeShowChoice.Santa) {} },
                initialPage = "Secrets",
            )
        }
    }

    @Test
    fun `the bar of the bottom`() = check {
        FamiliaTabBar(TopLevelDestination.TABS, me, selected = { it == TopLevelDestination.Home }, onTab = {})
    }
}
