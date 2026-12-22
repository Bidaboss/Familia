package fr.familia.app.screenshots

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.photo.LocalOnline
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.SkeletonFeed
import fr.familia.app.core.ui.SkeletonGrid
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.feature.capsules.CapsulesScreen
import fr.familia.app.feature.capsules.CapsulesUiState
import fr.familia.app.feature.feed.FeedPartialBand
import fr.familia.app.feature.trips.detail.TripDetailUiState
import fr.familia.app.feature.trips.detail.TripNotLoaded
import fr.familia.app.feature.update.UpdateRequiredScreen
import fr.familia.app.feature.whoisit.WhoIsItActions
import fr.familia.app.feature.whoisit.WhoIsItPostScreen
import fr.familia.app.feature.whoisit.WhoIsItPostUiState
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Skeletons and the common error (maquette « palette et états », parties 3 et 4), on cream, always light. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class LoadingErrorScreenshotTest {

    /** Animations off, as on a phone that asks for it: the skeletons stay still, so the picture is stable. */
    @Before
    fun stillSkeletons() {
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
    }

    @Test
    fun feed() = capture("squelette_gazette") { SkeletonFeed() }

    @Test
    @Config(fontScale = 2f)
    fun feedFontScale200() = capture("squelette_gazette_police_200") { SkeletonFeed() }

    @Test
    fun feedPartial() = capture("gazette_erreur_partielle") { FeedPartialBand(onRetry = {}) }

    @Test
    @Config(fontScale = 1.3f)
    fun feedPartialFontScale130() = capture("gazette_erreur_partielle_police_130") { FeedPartialBand(onRetry = {}) }

    @Test
    @Config(fontScale = 2f)
    fun feedPartialFontScale200() = capture("gazette_erreur_partielle_police_200") { FeedPartialBand(onRetry = {}) }

    @Test
    fun tripMissing() = capture("voyage_plus_disponible") { TripNotLoaded(TripDetailUiState.Missing, onRetry = {}, onBack = {}) }

    @Test
    @Config(fontScale = 2f)
    fun tripMissingFontScale200() = capture("voyage_plus_disponible_police_200") { TripNotLoaded(TripDetailUiState.Missing, onRetry = {}, onBack = {}) }

    @Test
    fun tripError() = capture("voyage_erreur") { TripNotLoaded(TripDetailUiState.Error, onRetry = {}, onBack = {}) }

    @Test
    fun grid() = capture("squelette_album") { SkeletonGrid() }

    @Test
    fun list() = capture("squelette_liste") { SkeletonList() }

    @Test
    fun errorFullPage() = capture("erreur_pleine_page") { ErrorState(onRetry = {}) }

    @Test
    @Config(fontScale = 2f)
    fun errorFullPageFontScale200() = capture("erreur_pleine_page_police_200") { ErrorState(onRetry = {}) }

    @Test
    fun errorInCard() = capture("erreur_dans_une_carte") { ErrorState(onRetry = {}, inCard = true, title = "La gazette n'a pas chargé") }

    @Test
    fun errorOffline() = capture("erreur_hors_reseau", online = false) { ErrorState(onRetry = {}) }

    @Test
    @Config(fontScale = 1.3f)
    fun errorOfflineFontScale130() = capture("erreur_hors_reseau_police_130", online = false) { ErrorState(onRetry = {}) }

    @Test
    @Config(fontScale = 2f)
    fun errorOfflineFontScale200() = capture("erreur_hors_reseau_police_200", online = false) { ErrorState(onRetry = {}) }

    @Test
    fun capsulesError() = capture("capsules_erreur") { CapsulesScreen(CapsulesUiState.Failed, {}) }

    @Test
    @Config(fontScale = 1.3f)
    fun capsulesErrorFontScale130() = capture("capsules_erreur_police_130") { CapsulesScreen(CapsulesUiState.Failed, {}) }

    @Test
    @Config(fontScale = 2f)
    fun capsulesErrorFontScale200() = capture("capsules_erreur_police_200") { CapsulesScreen(CapsulesUiState.Failed, {}) }

    @Test
    fun whoIsItPostError() = capture("qui_est_ce_photo_erreur") { WhoIsItPostScreen(WhoIsItPostUiState.Error, WhoIsItActions(), {}, {}) }

    @Test
    @Config(fontScale = 2f)
    fun whoIsItPostErrorFontScale200() = capture("qui_est_ce_photo_erreur_police_200") { WhoIsItPostScreen(WhoIsItPostUiState.Error, WhoIsItActions(), {}, {}) }

    @Test
    fun updateRequiredOffline() = capture("mise_a_jour_obligatoire_hors_reseau", online = false) { UpdateRequiredScreen("1.0.3", "1.0.8", {}, helpName = "Camille") }

    @Test
    @Config(fontScale = 2f)
    fun updateRequiredOfflineFontScale200() = capture("mise_a_jour_obligatoire_hors_reseau_police_200", online = false) {
        UpdateRequiredScreen("1.0.3", "1.0.8", {}, helpName = "Camille")
    }

    private fun capture(name: String, online: Boolean = true, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme {
                CompositionLocalProvider(LocalOnline provides online) {
                    Column(Modifier.fillMaxSize().background(Fam.Cream).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        content()
                    }
                }
            }
        }
    }
}
