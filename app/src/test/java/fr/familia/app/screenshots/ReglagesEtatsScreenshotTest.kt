package fr.familia.app.screenshots

import fr.familia.app.feature.families.FamilySwitch
import fr.familia.app.core.family.FamilyCard
import android.content.Context
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.test.core.app.ApplicationProvider
import fr.familia.app.core.data.AppVersionSeen
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.CrashGroup
import fr.familia.app.core.model.CrashReport
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Feedback
import fr.familia.app.core.model.FeedbackContext
import fr.familia.app.core.model.FeedbackOrigin
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.navigation.AccountActions
import fr.familia.app.core.navigation.AccountSheet
import fr.familia.app.core.theme.BodyFont
import fr.familia.app.core.theme.ThemeChoice
import fr.familia.app.core.theme.TitleFont
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.feature.crashes.CrashesScreen
import fr.familia.app.feature.crashes.CrashesState
import fr.familia.app.feature.feedback.FeedbackFailure
import fr.familia.app.feature.feedback.FeedbackFormScreen
import fr.familia.app.feature.feedback.FeedbackFormState
import fr.familia.app.feature.feedback.FeedbackListScreen
import fr.familia.app.feature.feedback.FeedbackListState
import fr.familia.app.feature.members.admin.AdministrationScreen
import fr.familia.app.feature.members.admin.AllAppVersionsSection
import fr.familia.app.feature.members.admin.AppVersionsSection
import fr.familia.app.feature.members.admin.FamilyVersions
import fr.familia.app.feature.members.admin.ShakeShowSection
import fr.familia.app.feature.members.admin.allAppVersionRows
import fr.familia.app.feature.members.admin.appVersionRows
import fr.familia.app.feature.members.admin.previewAdministrationState
import fr.familia.app.feature.members.admin.previewConsumption
import fr.familia.app.feature.recap.RecapScreen
import fr.familia.app.feature.recap.RecapUiState
import fr.familia.app.feature.recap.WeekPhoto
import fr.familia.app.feature.recap.WeekRecap
import fr.familia.app.feature.secrets.ShakeShowChoice
import fr.familia.app.feature.settings.NotificationSettingsScreen
import fr.familia.app.feature.settings.NotificationSettingsUiState
import fr.familia.app.feature.settings.appearance.AppearanceScreen
import fr.familia.app.feature.update.ApkFile
import fr.familia.app.feature.update.AppUpdate
import fr.familia.app.feature.update.InAppUpdateDialogs
import fr.familia.app.feature.update.InAppUpdater
import fr.familia.app.core.data.AppConfigOfflineException
import fr.familia.app.feature.update.LocalInAppUpdater
import fr.familia.app.feature.update.LocalUpdateOffer
import fr.familia.app.feature.update.UpdateChangeLine
import fr.familia.app.feature.update.UpdateChanges
import fr.familia.app.feature.update.UpdateRefusal
import fr.familia.app.feature.update.UpdateRequiredScreen
import fr.familia.app.feature.update.UpdateSheetContent
import fr.familia.app.feature.usage.UsageReportScreen
import fr.familia.app.feature.usage.previewUsageState
import fr.familia.app.feature.yearinreview.ReviewPage
import fr.familia.app.feature.yearinreview.YearInReviewScreen
import fr.familia.app.feature.yearinreview.YearInReviewUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.time.LocalDate

/**
 * Réglages, administration, mises à jour, récap and albums in the states no capture showed (audit
 * design du 21/12, « Captures manquantes » des réglages). The long pages are taken whole. Fictional family.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ReglagesEtatsScreenshotTest {

    private val today = LocalDate.of(2026, 12, 19)
    private val at = Instant.parse("2026-12-19T09:00:00Z")
    private fun member(id: String, name: String, household: String = "h1", profile: MemberProfile = MemberProfile.Adult) =
        Member(id, name, null, null, household, profile, false, emptyList(), null)
    private val me = member("a", "Camille")
    private val lou = member("e", "Lou")
    private val family = Family(
        listOf(Household("h1", "Foyer Martin"), Household("h2", "Foyer Bernard")),
        listOf(me, member("b", "Noé"), member("c", "Inès", "h2"), member("d", "Jules", "h2", MemberProfile.ChildWithApp), lou),
        ownerId = "a",
    )

    // Mises à jour.

    private val update = AppUpdate("1.0.8", ApkFile("releases/familia-8.apk", 40_000_000, "0"), 8)

    /** The dialogs of an updater whose download never ends: only its first moment shows. */
    private fun updateDialog(name: String, mayInstall: Boolean = true, then: (InAppUpdater) -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        shadowOf(context.packageManager).setCanRequestPackageInstalls(mayInstall)
        captureWindowLooks(name) {
            val updater = InAppUpdater(context, CoroutineScope(Dispatchers.Unconfined)) { awaitCancellation() }
            then(updater)
            InAppUpdateDialogs(updater, update, family, me)
        }
    }

    @Test
    fun updatePermission() = updateDialog("mise_a_jour_etat_autorisation", mayInstall = false) { it.start(update) }

    @Test
    fun updateDownloading() = updateDialog("mise_a_jour_etat_en_cours") { it.start(update) }

    @Test
    fun redownloadQuestion() = updateDialog("retelecharger_etat_question") { it.askRedownload() }

    @Test
    fun redownloadOffline() = updateDialog("retelecharger_etat_hors_ligne") { it.redownload { throw AppConfigOfflineException() } }

    @Test
    fun updateFailed() = updateDialog("mise_a_jour_etat_echec") { it.installFailed(update, null) }

    @Test
    fun updateRefused() = updateDialog("mise_a_jour_etat_refus_android") { it.installFailed(update, UpdateRefusal(UpdateRefusal.Kind.Other)) }

    @Test
    fun updateUnverified() = updateDialog("mise_a_jour_etat_refus_play_protect") { it.installFailed(update, UpdateRefusal(UpdateRefusal.Kind.Unverified)) }

    @Test
    fun updateSheet() = captureLooks("mise_a_jour_etat_feuille", looks = listOf(Look.Text200, Look.Narrow)) {
        Surface {
            UpdateSheetContent(
                "1.0.8",
                UpdateChanges(listOf(UpdateChangeLine("🎨", "De nouveaux thèmes pour l'appli"), UpdateChangeLine("🤡", "Des grimaces sur les photos")), fixes = true),
                onUpdate = {}, onLater = {}, startOpen = true,
            )
        }
    }

    @Test
    fun updateRequired() = captureLooks("mise_a_jour_etat_obligatoire", looks = listOf(Look.Text200, Look.Narrow)) { UpdateRequiredScreen("1.0.3", "1.0.8", {}) }

    // Administration.

    private val seen = listOf(AppVersionSeen("a", 8, "1.0.8", at), AppVersionSeen("b", 7, "1.0.7", at), AppVersionSeen("c", 8, "1.0.8", at))
    private val otherFamily = Family(listOf(Household("h9", "Foyer Petit")), listOf(member("z", "Sam", "h9")), ownerId = "z")

    private fun admin(name: String, page: String, looks: List<Look> = Look.entries, height: Int = 1600, versions: (@Composable () -> Unit)? = null) =
        captureLooks(name, height, looks) {
            CompositionLocalProvider(LocalIsOwner provides true) {
                Surface {
                    AdministrationScreen(
                        previewAdministrationState(),
                        onBack = {}, onRetry = {}, onSetChef = { _, _ -> }, onAddHousehold = {}, onDeleteHousehold = {}, onOpenExport = {}, onOpenUsage = {},
                        onRenameHousehold = { _, _ -> },
                        consumption = previewConsumption(),
                        onShareApp = {},
                        appVersions = versions,
                        shakeShow = { ShakeShowSection(ShakeShowChoice.Santa) {} },
                        initialPage = page,
                    )
                }
            }
        }

    @Test
    fun versions() = admin("administration_etat_versions", "Follow") { AppVersionsSection(family, appVersionRows(family.members, seen, 8)) }

    @Test
    fun versionsOfAllFamilies() = admin("administration_etat_versions_familles", "Follow") {
        AllAppVersionsSection(
            allAppVersionRows(
                listOf(FamilyVersions("Famille Martin", family, seen), FamilyVersions("Famille Petit", otherFamily, listOf(AppVersionSeen("z", 6, "1.0.6", at)))),
                8,
            ),
        )
    }

    @Test
    fun data() = admin("administration_etat_donnees", "Data", height = 780)

    @Test
    fun familyPage() = admin("administration_etat_famille", "Family", listOf(Look.Text200, Look.Narrow), height = 2000)

    /** Down to the end: the music and « envoyer ». */
    @Test
    fun secrets() = admin("administration_etat_surprises_cachees", "Secrets", listOf(Look.Normal, Look.Text200, Look.Narrow), height = 2600)

    @Test
    fun usage() = captureLooks("administration_etat_utilisation", 2000, listOf(Look.Text200, Look.Narrow)) {
        UsageReportScreen(previewUsageState(today), onRetry = {}, onBack = {}, today = today)
    }

    // Notifications et Apparence.

    private fun notifications(name: String, state: NotificationSettingsUiState, looks: List<Look>) = captureLooks(name, 2400, looks) {
        Surface {
            NotificationSettingsScreen(
                state, notificationsAllowed = true, onAllowNotifications = {}, onDayBeforeReminderChange = {}, onOpenSystemSettings = {}, onRetry = {}, onBack = {},
            )
        }
    }

    /** Down to « Souvenirs » and the last switch. */
    @Test
    fun notificationsWhole() = notifications("notifications_etat_entier", NotificationSettingsUiState.Ready(dayBeforeReminder = true), Look.entries)

    @Test
    fun notificationsNotSaved() = notifications(
        "notifications_etat_non_enregistre", NotificationSettingsUiState.Ready(dayBeforeReminder = true, saveFailed = true), listOf(Look.Normal, Look.Text200),
    )

    /** The whole page: special themes, fonts, high contrast, opening, shake and throw. */
    @Test
    fun appearance() = captureLooks("apparence_etat_entiere", 4200) {
        AppearanceScreen(ThemeChoice.Season, {}, {}, today = today, highContrast = true, titleFont = TitleFont.Elegant, bodyFont = BodyFont.Legible)
    }

    /** As it opens: the gallery folded, nothing changed yet (AUDIT-39). */
    @Test
    fun appearanceAtFirst() = captureLooks("apparence_mieux_lire", 2600) {
        AppearanceScreen(ThemeChoice.Season, {}, {}, today = today)
    }

    // « Une idée ? Un souci ? », retours et plantages.

    private fun form(name: String, state: FeedbackFormState) = captureLooks(name) {
        FeedbackFormScreen(state, onChoose = {}, onType = {}, onSend = {}, onBack = {}, onOpenMine = {})
    }

    private val idea = "Ce serait bien de pouvoir ranger les recettes par saison."

    @Test
    fun feedbackForm() = form("retour_etat_formulaire", FeedbackFormState(text = idea, canAddScreenshot = true))

    @Test
    fun feedbackSent() = form("retour_etat_envoye", FeedbackFormState(sent = true))

    @Test
    fun feedbackFailed() = form("retour_etat_echec", FeedbackFormState(text = idea, failure = FeedbackFailure.Offline, canAddScreenshot = true))

    @Test
    fun feedbackList() = captureLooks("retour_etat_liste", 1400) {
        val from = FeedbackContext("1.0.8", "14", "Téléphone d'exemple", FeedbackOrigin.Help)
        FeedbackListScreen(
            FeedbackListState.Ready(
                listOf(
                    Feedback("f1", Feedback.Kind.Idea, idea, "b", "Noé", from, at),
                    Feedback("f2", Feedback.Kind.Problem, "La photo ne s'affiche pas.", "c", "Inès", from, at, Feedback.Status.Done, "Corrigé dans la dernière version."),
                ),
            ),
            onBack = {}, onAnswer = { _, _, _ -> }, onShareForClaude = {},
        )
    }

    @Test
    fun crashes() = captureLooks("plantages_etat_liste", 1200) {
        val report = CrashReport(
            "k1", "b", "1.0.7", 7, "14", "Téléphone d'exemple", "Home",
            "java.lang.IllegalStateException: exemple\n\tat fr.familia.app.feature.home.HomeViewModel.load(HomeViewModel.kt:42)", "s1", at,
        )
        CrashesScreen(CrashesState.Ready(listOf(CrashGroup("s1", listOf(report, report.copy(id = "k2", memberId = "c"))))), onBack = {}, onSettle = {})
    }

    // Menu du compte.

    private fun account(name: String, offer: AppUpdate?, families: FamilySwitch? = null) = captureWindowLooks(name, 1000) {
        val scope = rememberCoroutineScope()
        val updater = InAppUpdater(ApplicationProvider.getApplicationContext(), scope)
        CompositionLocalProvider(LocalUpdateOffer provides offer, LocalInAppUpdater provides updater) {
            AccountSheet(
                container = null,
                member = me,
                actions = AccountActions({}, {}, {}, {}, {}, {}, null, null, null, {}, onRedownload = {}),
                onDismiss = {},
                whatsNewIsNew = true,
                familySwitch = families,
            )
        }
    }

    /** « Mes familles » under my card, for a member of several (AUDIT-39). */
    @Test
    fun accountMenuOfTwoFamilies() {
        val martin = FamilyCard("racine", "Famille Martin", 3)
        account("compte_mes_familles", null, FamilySwitch(martin, listOf(martin, FamilyCard("f2", "Famille Bernard", 9))) {})
    }

    @Test
    fun accountMenu() = account("compte_etat_menu", null)

    @Test
    fun accountMenuWithUpdate() = account("compte_etat_menu_mise_a_jour", update)

    // Récap, Notre année et albums.

    private val trip = Trip("t1", "Vacances d'hiver", today.plusDays(7), today.plusDays(14), listOf("a", "b"), emptyList(), "a", "Camille")

    @Test
    fun recap() = captureLooks("recap_etat_semaine", 1100) {
        RecapScreen(
            RecapUiState.Ready(
                WeekRecap(listOf(WeekPhoto("n1", "x"), WeekPhoto("n2", "y"), WeekPhoto("n3", "z")), listOf(Birthday(lou, today.plusDays(3), 34)), null, listOf(trip)),
                today,
            ),
            onBack = {}, onOpenGoodNews = {}, onOpenTrip = {},
        )
    }

    @Test
    fun recapEmptyAndFailed() {
        val looks = listOf(Look.Normal, Look.Text200)
        captureLooks("recap_etat_calme", looks = looks) { RecapScreen(RecapUiState.Ready(WeekRecap(emptyList(), emptyList(), null, emptyList()), today), {}, {}, {}) }
        captureLooks("recap_etat_erreur", looks = looks) { RecapScreen(RecapUiState.Error, {}, {}, {}) }
    }

    @Test
    fun yearInReview() {
        listOf(
            "intro" to ReviewPage.Intro(2026),
            "chiffres" to ReviewPage.Numbers(42, 12),
            "voyage" to ReviewPage.TripOfTheYear(trip),
            "nouveaux" to ReviewPage.Newcomers(listOf(lou)),
            "merci" to ReviewPage.Thanks,
        ).forEach { (name, page) ->
            captureLooks("notre_annee_etat_$name", looks = listOf(Look.Normal, Look.Text200)) {
                YearInReviewScreen(YearInReviewUiState(loading = false, pages = listOf(page)), year = 2026, onClose = {})
            }
        }
        captureLooks("notre_annee_etat_erreur", looks = listOf(Look.Normal, Look.Text200)) {
            YearInReviewScreen(YearInReviewUiState(loading = false, failed = true), year = 2026, onClose = {})
        }
    }
}
