package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import fr.familia.app.core.model.BirthdayCard
import fr.familia.app.core.model.defiMembers
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiYear
import fr.familia.app.core.model.GiftListKind
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.SouvenirCounters
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.feature.capsules.CapsuleDetailScreen
import fr.familia.app.feature.capsules.CapsuleDetailUiState
import fr.familia.app.feature.capsules.CapsuleEditActions
import fr.familia.app.feature.capsules.CapsuleEditScreen
import fr.familia.app.feature.capsules.CapsulesScreen
import fr.familia.app.feature.capsules.CapsulesUiState
import fr.familia.app.feature.capsules.previewCapsuleEdit
import fr.familia.app.feature.capsules.previewCapsulesState
import fr.familia.app.feature.defis.admin.DefiDeleteSheet
import fr.familia.app.feature.defis.admin.DefiEditSheet
import fr.familia.app.feature.defis.page.DefisPageState
import fr.familia.app.feature.defis.page.DefisScreen
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.gifts.GiftsScreen
import fr.familia.app.feature.gifts.detail.GiftListActions
import fr.familia.app.feature.gifts.detail.GiftListUiState
import fr.familia.app.feature.gifts.detail.ItemSheet
import fr.familia.app.feature.gifts.detail.MyWishDetail
import fr.familia.app.feature.gifts.detail.WishListScreen
import fr.familia.app.feature.gifts.detail.previewGiftList
import fr.familia.app.feature.gifts.notebook.NotebookActions
import fr.familia.app.feature.gifts.notebook.NotebookScreen
import fr.familia.app.feature.gifts.notebook.NotebookUiState
import fr.familia.app.feature.gifts.notebook.StatusSheet
import fr.familia.app.feature.gifts.notebook.previewNotebook
import fr.familia.app.feature.gifts.previewGifts
import fr.familia.app.feature.gifts.surprise.admin.OfferedSurprisesScreen
import fr.familia.app.feature.gifts.surprise.admin.OfferedSurprisesState
import fr.familia.app.feature.souvenirs.SouvenirKind
import fr.familia.app.feature.souvenirs.SouvenirMedal
import fr.familia.app.feature.wishes.BirthdayCardsContent
import fr.familia.app.feature.wishes.BirthdayCardsState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Cadeaux, capsules, the notebook, défis, birthday cards and medals in the states and text sizes no capture showed (audit design du 21/12, lot 1). Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class CadeauxEtatsScreenshotTest {

    private fun wishes(state: GiftListUiState.Success) =
        state.copy(list = state.list.copy(kind = GiftListKind.Wishes, title = "Mes envies", occasion = null, date = null))

    @Test
    fun wishList() {
        val hers = wishes(previewGiftList())
        captureLooks("envies_liste", height = 1700) { WishListScreen(hers, GiftListActions(), ideas = emptyList(), freshIds = setOf("i1")) }
        captureLooks("envies_liste_contraste", height = 1700, looks = listOf(Look.Normal), theme = FamiliaThemeId.HighContrast) {
            WishListScreen(hers, GiftListActions(), ideas = emptyList(), freshIds = setOf("i1"))
        }
        captureLooks("envies_les_miennes", height = 1500) {
            WishListScreen(wishes(previewGiftList(keptFromMe = true)), GiftListActions(), ideas = null, freshIds = emptySet())
        }
    }

    @Test
    fun myWish() {
        val wish = previewGiftList(keptFromMe = true).items.first().item.copy(
            url = "https://exemple.invalid/livres/romans-policiers/un-roman-policier-en-poche-edition-2026?ref=famille",
        )
        captureLooks("envie_detail", height = 1200) { Surface { MyWishDetail(wish, {}, {}, {}, {}) } }
    }

    @Test
    fun jointGift() {
        val state = previewGiftList().let { it.copy(items = listOf(it.items[1])) }
        captureWindowLooks("cadeau_commun_feuille", height = 1100) { ItemSheet(state.items.first(), state, GiftListActions(), {}) }
        // Tall: the window is drawn under the sheet, and shows whole above it.
        captureWindowLooks("cadeau_commun_annuler", height = 2200, open = { tap("Annuler le cadeau commun") }) {
            ItemSheet(state.items.first(), state, GiftListActions(), {})
        }
    }

    @Test
    fun newWishes() = captureLooks("cadeaux_nouvelles", height = 1300) {
        Surface { GiftsScreen(previewGifts().copy(newWishes = mapOf("w-b" to 2)), {}, {}) }
    }

    @Test
    fun capsuleStates() {
        captureLooks("capsules_erreur") { Surface { CapsulesScreen(CapsulesUiState.Failed, {}) } }
        captureLooks("capsule_introuvable") { Surface { CapsuleDetailScreen(CapsuleDetailUiState.Missing, {}, {}) } }
        captureLooks("capsules_page", height = 1300, looks = listOf(Look.Text130, Look.Narrow)) {
            Surface { CapsulesScreen(previewCapsulesState(), {}, onOpen = {}, onAdd = {}) }
        }
        captureLooks("surprises_offertes_erreur") { Surface { OfferedSurprisesScreen(OfferedSurprisesState.Error, {}, {}) } }
    }

    @Test
    fun leaveCapsule() = captureWindowLooks(
        "capsule_abandonner",
        open = { onAllNodes(hasContentDescription("Retour")).onFirst().performClick() },
    ) { CapsuleEditScreen(previewCapsuleEdit(), CapsuleEditActions(), {}) }

    @Test
    fun notebook() {
        captureLooks("carnet_cadeaux_page", height = 1500) { Surface { NotebookScreen(previewNotebook(), NotebookActions()) } }
        captureWindowLooks("carnet_cadeaux_budget", height = 1100, open = { tap("Changer le budget") }) { NotebookScreen(previewNotebook(), NotebookActions()) }
        captureWindowLooks("carnet_cadeaux_etat", height = 1100) {
            StatusSheet(previewNotebook().people.first().entries.first(), NotebookActions(), {})
        }
        captureLooks("carnet_cadeaux_erreur") { Surface { NotebookScreen(NotebookUiState.Error, NotebookActions()) } }
    }

    @Test
    fun defis() {
        val march = YearMonth.of(2027, 3)
        val nature = DefiDraft("🌱", "Le mois de la nature", "Chacun fait comme il le souhaite : une fleur, une balade.", "Partager un coin de nature", DefiColor.Teal)
        val state = DefisPageState(
            year = DefiYear.of(march, listOf("2026-12", "2027-02")),
            defi = MonthDefi(march, nature, setOf("adult1")),
            members = defiMembers(TestFamily.family),
            next = DefiItem("j", DefiDraft("🎲", "Le mois du jeu", button = "Proposer un jeu", color = DefiColor.Plum), 0, null) to march.plusMonths(1),
        )
        captureLooks("defis_page_entiere", height = 1900) { DefisScreen(state, onBack = {}, onShare = {}, today = LocalDate.of(2027, 3, 10)) }
        captureWindowLooks("defi_nouveau_feuille", height = 1500) { DefiEditSheet(null, {}, {}) }
        captureWindowLooks("defi_modifier_feuille", height = 1500) { DefiEditSheet(nature, {}, {}) }
        captureWindowLooks("defi_supprimer_feuille") { DefiDeleteSheet("Le mois de la nature", {}, {}) }
    }

    @Test
    fun birthdayCards() {
        val mine = BirthdayCard("noe", "camille", "Camille", "Joyeux anniversaire, profite bien de ta journée !", 2026)
        val cards = listOf(mine, BirthdayCard("noe", "ines", "Inès", "Plein de bisous et une belle année !", 2026))
        captureLooks("cartes_de_voeux_page", height = 1200) {
            Surface { Column(Modifier.padding(16.dp)) { BirthdayCardsContent(BirthdayCardsState(cards, canWrite = true, mine = mine), "Noé", {}, {}) } }
        }
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test
    fun medals() = captureLooks("souvenirs_medaillons", looks = listOf(Look.Text130, Look.Narrow)) {
        Surface {
            FlowRow(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SouvenirMedal(SouvenirKind.FirstGoodNews, Instant.parse("2026-12-02T10:00:00Z"))
                SouvenirMedal(SouvenirKind.HelpGiven5, null, counters = SouvenirCounters(helpGiven = 2))
                SouvenirMedal(SouvenirKind.OneYear, null)
            }
        }
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteractionsProvider.tap(text: String) = onAllNodes(hasText(text)).onFirst().performScrollTo().performClick()
}
