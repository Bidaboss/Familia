package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.grimace.DetectedFace
import fr.familia.app.core.grimace.FacePoint
import fr.familia.app.core.grimace.FaceScan
import fr.familia.app.core.grimace.Grimace
import fr.familia.app.core.grimace.GrimaceOutfit
import fr.familia.app.core.grimace.GrimacePick
import fr.familia.app.core.grimace.GrimacePlace
import fr.familia.app.core.grimace.GrimaceTarget
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.feature.feed.publish.GrimaceActions
import fr.familia.app.feature.feed.publish.GrimaceEditor
import fr.familia.app.feature.feed.publish.GrimaceEditorScreen
import fr.familia.app.feature.feed.publish.KeepGrimacesQuestion
import fr.familia.app.feature.feed.publish.PhotoGrimaces
import fr.familia.app.feature.feed.publish.PostEditScreen
import fr.familia.app.feature.feed.publish.PostEditUiState
import fr.familia.app.feature.feed.publish.PostForm
import fr.familia.app.feature.feed.publish.SheetCream
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Les grimaces sur les photos (récit 160, maquette grimaces-FIGE-v3) : la ligne de Publier avant et
 * après l'éditeur, l'éditeur en recherche, avec 3 visages dessinés (jamais une vraie photo), un
 * visage choisi, et en police 130 %. La photo elle-même ne se charge pas sous Robolectric : la scène
 * reste sombre, les grimaces et les cercles sont dessinés.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class GrimacesScreenshotTest {

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val actions = GrimaceActions({}, {}, {}, {}, {}, {}, {}, {}, {})

    private fun face(cx: Float, cy: Float, r: Float) = DetectedFace(
        left = cx - 0.92f * r, top = cy - r, right = cx + 0.92f * r, bottom = cy + r,
        leftEye = FacePoint(cx - 0.33f * r, cy - 0.1f * r),
        rightEye = FacePoint(cx + 0.33f * r, cy - 0.1f * r),
        nose = FacePoint(cx, cy + 0.12f * r),
    )

    private val scan = FaceScan(1280, 960, listOf(face(300f, 560f, 150f), face(640f, 500f, 170f), face(980f, 580f, 140f)))
    private val photos = listOf("content://dessin/1", "content://dessin/2")

    private fun state(outfit: GrimaceOutfit, target: GrimaceTarget = GrimaceTarget.Everyone, scanned: FaceScan? = scan, picked: GrimacePick? = null) =
        PostEditUiState.Editing(
            PostForm(text = "Le goûter du dimanche !", photos = photos),
            null, me, emptyList(),
            grimaces = mapOf(photos[0] to PhotoGrimaces(scan = scanned, outfit = outfit)),
            grimaceEditor = GrimaceEditor(photos[0], target = target, picked = picked),
        )

    private val dressed = GrimaceOutfit()
        .toggled(Grimace.RED_NOSE, GrimaceTarget.Everyone, 3)
        .toggled(Grimace.GIANT_GLASSES, GrimaceTarget.Everyone, 3)
        .toggled(Grimace.PARTY_HAT, GrimaceTarget.Face(1), 3)

    @Test
    fun publierLine() = capture("grimaces_publier_ligne") {
        PostEditScreen(
            PostEditUiState.Editing(PostForm(text = "Le goûter du dimanche !", photos = photos), null, me, emptyList(), grimacesHighlighted = true),
            {}, {}, {}, {}, {}, {}, {}, onClose = {}, grimaces = actions,
        )
    }

    @Test
    fun publierWithCopy() = capture("grimaces_publier_copie") {
        val copy = "file:///grimaces/copie.jpg"
        PostEditScreen(
            PostEditUiState.Editing(
                PostForm(text = "Le goûter du dimanche !", photos = listOf(photos[0], copy, photos[1])),
                null, me, emptyList(),
                grimaces = mapOf(photos[0] to PhotoGrimaces(scan = scan, outfit = dressed, copy = copy, copiedOutfit = dressed)),
            ),
            {}, {}, {}, {}, {}, {}, {}, onClose = {}, grimaces = actions,
        )
    }

    @Test
    fun publierWithoutOriginal() = capture("grimaces_publier_sans_originale") {
        val copy = "file:///grimaces/copie.jpg"
        PostEditScreen(
            PostEditUiState.Editing(
                PostForm(text = "Le goûter du dimanche !", photos = listOf(photos[0], copy, photos[1])),
                null, me, emptyList(),
                grimaces = mapOf(photos[0] to PhotoGrimaces(scan = scan, outfit = dressed, copy = copy, copiedOutfit = dressed)),
                keepOriginals = false,
            ),
            {}, {}, {}, {}, {}, {}, {}, onClose = {}, grimaces = actions,
        )
    }

    // The editor while it searches: GrimacesSearchingScreenshotTest, with a clock that moves only when told to.

    @Test
    fun everyone() = capture("grimaces_tout_le_monde") {
        val s = state(dressed)
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    fun oneFace() = capture("grimaces_un_visage") {
        val s = state(dressed, GrimaceTarget.Face(1))
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    fun noFace() = capture("grimaces_aucun_visage") {
        val s = state(GrimaceOutfit(), scanned = FaceScan(1280, 960, emptyList()))
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    fun byHand() = capture("grimaces_a_la_main") {
        val empty = FaceScan(1280, 960, emptyList())
        val outfit = GrimaceOutfit().toggled(Grimace.MOUSTACHE, GrimaceTarget.ByHand, 0, GrimaceOutfit.handPlacement(empty))
        val s = state(outfit, scanned = empty, picked = GrimacePick.Free(Grimace.MOUSTACHE))
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    fun pickedOnFace() = capture("grimaces_grimace_choisie") {
        val s = state(dressed, picked = GrimacePick.Worn(1, GrimacePlace.HEAD))
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    @Config(fontScale = 1.5f)
    fun veryBigFont() = capture("grimaces_police_150") {
        val s = state(dressed)
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    @Config(fontScale = 1.3f)
    fun bigFont() = capture("grimaces_police_130") {
        val s = state(dressed, GrimaceTarget.Face(1))
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    @Config(fontScale = 2f)
    fun hugeFont() = capture("grimaces_police_200") {
        val s = state(dressed)
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    @Config(qualifiers = "+w320dp")
    fun smallPhone() = capture("grimaces_320dp") {
        val s = state(dressed)
        GrimaceEditorScreen(s, s.grimaceEditor!!, actions)
    }

    @Test
    fun keepQuestion() = captureWindowLooks("grimaces_garder_question") { KeepGrimacesQuestion({}, {}, {}) }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = false) {
                Box(Modifier.fillMaxSize().background(SheetCream)) { PaperTheme { content() } }
            }
        }
    }
}
