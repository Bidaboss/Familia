package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.data.CustodyRepository
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyConfig
import fr.familia.app.core.model.CustodyDays
import fr.familia.app.core.model.CustodyPlace
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.custody.CustodyFicheContent
import fr.familia.app.feature.members.admin.CustodyAdminSection
import fr.familia.app.feature.planning.PlanningCustody
import fr.familia.app.feature.planning.PlanningV2
import fr.familia.app.feature.planning.previewPlanning
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * Récit 135 (maquette design/localisation/lieu-garde-v1.png): the golden days and the band of the
 * Planning, the pill and « Voir ses jours » of the page, the card of Administration › Données.
 * Fictional names and places.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class CustodyScreenshotTest {

    private val today = LocalDate.of(2026, 12, 19)
    private val camille = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val family = Family(
        listOf(Household("h1", "Foyer Un")),
        listOf(
            camille,
            Member("c", "Noé", null, LocalDate.of(2016, 12, 20), "h1", MemberProfile.ChildWithoutApp, false, listOf("a"), null),
            Member("l", "Lou", null, LocalDate.of(2014, 3, 2), "h1", MemberProfile.ChildWithApp, false, listOf("a"), null),
        ),
    )
    private val custody = Custody(
        CustodyConfig("Enfants Camille", "Le Val-de-Brume", "Port-Joie", "papa", "h1", "a"),
        CustodyDays((16..20).map { LocalDate.of(2026, 12, it) }.toSet(), hasUrl = true, readAt = Instant.parse("2026-12-19T06:02:00Z"), found = 2, error = null),
    )

    private val planning: @Composable () -> Unit = {
        Surface { PlanningV2(previewPlanning(), camille, {}, {}, onShareBirthday = null, custody = PlanningCustody(custody, family)) }
    }

    private val ficheOther: @Composable () -> Unit = {
        Surface {
            Box(Modifier.padding(16.dp)) {
                CustodyFicheContent(custody, family, today, isMe = false, otherHousehold = true)
            }
        }
    }

    private val ficheMine: @Composable () -> Unit = {
        Surface { Box(Modifier.padding(16.dp)) { CustodyFicheContent(custody, family, today, isMe = true, otherHousehold = false) } }
    }

    private val admin: @Composable () -> Unit = {
        Surface { CustodyAdminSection(custody, camille, family, NoCustody) }
    }

    @Test
    fun planningLight() = capture("garde_planning_clair", content = planning)

    @Test
    @Config(qualifiers = "+night")
    fun planningDark() = capture("garde_planning_sombre", darkTheme = true, content = planning)

    @Test
    @Config(fontScale = 2f)
    fun planningFontScale200() = capture("garde_planning_police_200", content = planning)

    @Test
    @Config(fontScale = 1.3f)
    fun planningFontScale130() = capture("garde_planning_police_130", content = planning)

    @Test
    fun ficheMineLight() = capture("garde_fiche_moi_clair", content = ficheMine)

    @Test
    fun ficheOtherLight() = capture("garde_fiche_autre_foyer_clair", content = ficheOther)

    @Test
    @Config(qualifiers = "+night")
    fun ficheOtherDark() = capture("garde_fiche_autre_foyer_sombre", darkTheme = true, content = ficheOther)

    @Test
    fun adminLight() = capture("garde_administration_clair", content = admin)

    @Test
    @Config(qualifiers = "+night")
    fun adminDark() = capture("garde_administration_sombre", darkTheme = true, content = admin)

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }

    private object NoCustody : CustodyRepository {
        override fun observe(): Flow<Custody> = flowOf(Custody())
        override suspend fun saveConfig(config: CustodyConfig) = Unit
        override suspend fun saveUrl(url: String) = Unit
        override suspend fun removeUrl() = Unit
        override suspend fun requestRead() = Unit
        override suspend fun choose(place: CustodyPlace, day: LocalDate) = Unit
        override suspend fun clearChoice() = Unit
    }
}
