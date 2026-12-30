package fr.familia.app.screenshots

import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import fr.familia.app.feature.whoisit.previewWhoIsItPeople
import fr.familia.app.feature.whoisit.previewWhoIsItFaces
import fr.familia.app.feature.whoisit.previewWhoIsItJudged
import fr.familia.app.feature.whoisit.WhoIsItNamedFace
import fr.familia.app.feature.whoisit.WhoIsItForm
import fr.familia.app.feature.whoisit.FaceNameContent
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.model.WhoIsItName
import fr.familia.app.feature.families.AddExistingMemberDialog
import fr.familia.app.feature.families.ExistingCandidate
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import fr.familia.app.core.family.FamilyCard
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.model.GenealogyTree
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Kin
import fr.familia.app.core.model.KinLink
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberCard
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.feature.families.FamiliesScreen
import fr.familia.app.feature.genealogy.GenealogyUiState
import fr.familia.app.feature.genealogy.KinDialog
import fr.familia.app.feature.genealogy.LinkDialog
import fr.familia.app.feature.genealogy.PersonCard
import fr.familia.app.feature.genealogy.PickPersonDialog
import fr.familia.app.feature.genealogy.RemoveKinDialog
import fr.familia.app.feature.genealogy.RemoveLinkDialog
import fr.familia.app.feature.genealogy.TreeOfLifeView
import fr.familia.app.feature.genealogy.WordDialog
import fr.familia.app.feature.members.MembersUiState
import fr.familia.app.feature.members.manage.ManageFamilyScreen
import fr.familia.app.feature.members.photo.MemberPhotoEditor
import fr.familia.app.feature.members.previewGroups
import fr.familia.app.feature.members.profile.FicheDraft
import fr.familia.app.feature.members.profile.FicheEdit
import fr.familia.app.feature.members.profile.KinPerson
import fr.familia.app.feature.members.profile.Kinship
import fr.familia.app.feature.members.profile.MemberProfileScreen
import fr.familia.app.feature.members.profile.MemberProfileUiState
import fr.familia.app.feature.members.profile.ProfileV2State
import fr.familia.app.feature.members.profile.ProfileV2Ui
import fr.familia.app.feature.recipes.RecipeDetailScreen
import fr.familia.app.feature.recipes.RecipeDetailUiState
import fr.familia.app.feature.recipes.RecipesScreen
import fr.familia.app.feature.recipes.RecipesUiState
import fr.familia.app.feature.recipes.book.BookRecipe
import fr.familia.app.feature.recipes.book.RecipeBookActions
import fr.familia.app.feature.recipes.book.RecipeBookScreen
import fr.familia.app.feature.recipes.book.RecipeBookUiState
import fr.familia.app.feature.recipes.previewRecipes
import fr.familia.app.feature.recipes.previewRecipesState
import fr.familia.app.feature.whoisit.WhoIsItActions
import fr.familia.app.feature.whoisit.WhoIsItEditActions
import fr.familia.app.feature.whoisit.WhoIsItEditScreen
import fr.familia.app.feature.whoisit.WhoIsItEditUiState
import fr.familia.app.feature.whoisit.WhoIsItListScreen
import fr.familia.app.feature.whoisit.WhoIsItListUiState
import fr.familia.app.feature.whoisit.WhoIsItPostScreen
import fr.familia.app.feature.whoisit.previewWhoIsIt
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/** Famille: pages of members, the tree and its windows, « Qui est-ce ? », recipes, families, in the states and text sizes no capture showed (audit design du 21/12, lot 1). Fictional people. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class FamilleEtatsScreenshotTest {

    private fun member(id: String, name: String, born: LocalDate? = null, profile: MemberProfile = MemberProfile.Adult) =
        Member(id, name, null, born, "h1", profile, false, emptyList(), null)

    private val camille = member("camille", "Camille", LocalDate.of(1990, 5, 4)).copy(phone = "0600000001", nickname = "Cam")
    private val ines = member("ines", "Inès", LocalDate.of(1980, 11, 30))
    private val noe = member("noe", "Noé", LocalDate.of(2016, 12, 20), MemberProfile.ChildWithoutApp)
    private val lou = member("lou", "Lou", LocalDate.of(2014, 2, 3), MemberProfile.ChildWithApp)
    private val jeanne = Kin(
        "jeanne", "Jeanne", "Martin", living = false, born = "1921", died = "1999",
        note = "Elle faisait les meilleures crêpes.", householdId = "h1",
    )
    private val tree = GenealogyTree(
        listOf(camille, ines, noe, lou),
        listOf(jeanne),
        listOf(
            KinLink.parent("jeanne", "camille"),
            KinLink.partners("camille", "ines"),
            KinLink.parent("camille", "noe"),
            KinLink.parent("ines", "noe"),
            KinLink.parent("camille", "lou"),
        ),
    )
    private val words = mapOf("jeanne" to "Arrière-grand-mère", "ines" to "Bonus-maman")

    private val v2 = ProfileV2State(
        today = LocalDate.of(2026, 12, 19),
        household = Household("h1", "Foyer Martin", "3 rue des Lilas, Nantes"),
        kinship = Kinship(
            parents = listOf(KinPerson("jeanne", "Jeanne", null)),
            partners = listOf(KinPerson("ines", "Inès", ines)),
            children = listOf(KinPerson("noe", "Noé", noe), KinPerson("lou", "Lou", lou)),
        ),
        moments = emptyList(),
        photos = emptyList(),
        managesHousehold = false,
        hasTastes = true,
        wishCount = 4,
        recipeCount = 2,
        card = MemberCard(
            "camille", shoes = "39", tastes = "Le chocolat noir, les polars", hobbies = "La randonnée, le tricot", top = "M", bottom = "40",
            allergies = "Arachides", diet = "Végétarien", now = "Je prépare le repas de Noël pour toute la famille",
        ),
        canEditCard = true,
        householdSize = 4,
        note = "Aime les surprises, mais pas les bougies parfumées.",
        member = camille,
        canEdit = true,
    )

    private fun fiche(isMe: Boolean, edit: FicheEdit? = null): @Composable () -> Unit = {
        MemberProfileScreen(
            state = MemberProfileUiState.Ready(camille, "Foyer Martin", isMe = isMe, canEdit = isMe, souvenirs = emptyList()),
            onBack = {},
            onEdit = {},
            v2 = ProfileV2Ui(
                if (isMe) v2.copy(note = null, canRenameHousehold = true) else v2.copy(canEditCard = false, canEdit = false),
                onOpenWishes = {}, onPrepareSurprise = if (isMe) null else ({}), onOpenRecipes = {}, edit = edit,
            ),
        )
    }

    @Test
    fun profile() {
        captureLooks("fiche_membre_page", height = 2600, content = fiche(isMe = false))
        captureLooks("ma_fiche_page", height = 2600, content = fiche(isMe = true))
    }

    @Test
    fun profileEdit() {
        val edit = FicheEdit(
            FicheDraft("Cam", "0600000001", requireNotNull(v2.card), birthDate = camille.birthDate, ownBirth = true, colorIndex = 2, ownColor = true),
            changed = true,
            phoneValid = true,
        )
        captureLooks("fiche_modifier_page", height = 3200, content = fiche(isMe = true, edit = edit))
    }

    @Test
    fun manageFamily() = captureLooks("famille_gerer_page", height = 1600) {
        Surface { ManageFamilyScreen(MembersUiState.Success(previewGroups(), "a", ownerId = "a", isOwner = true), {}, {}, {}, {}) }
    }

    @Test
    fun photoSheet() = captureWindowLooks("fiche_photo_fenetre") { Surface { MemberPhotoEditor(camille, hasPhoto = true, {}, {}, {}) } }

    @Test
    fun personCard() = captureWindowLooks("genealogie_personne", height = 1100) {
        Surface {
            PersonCard(
                requireNotNull(tree.people["jeanne"]), tree, words, onOpenProfile = null, onClose = {}, onWord = {}, onAddLink = {},
                onRemoveLink = {}, canEditLink = { true }, onEditKin = {}, onRemoveKin = {}, today = v2.today,
            )
        }
    }

    @Test
    fun genealogyWindows() {
        val person = requireNotNull(tree.people["camille"])
        captureWindowLooks("genealogie_lien_fenetre") { Surface { LinkDialog(person, tree, { _, _ -> }, {}) } }
        // Not at 200 %: under Robolectric this window is then measured again for ever.
        captureWindowLooks("genealogie_proche_fenetre", height = 1500, looks = listOf(Look.Normal, Look.Text130)) { Surface { KinDialog(jeanne, { _, _ -> }, {}) } }
        captureWindowLooks("genealogie_mot_fenetre") { Surface { WordDialog(person, "Bonus-maman", {}, {}) } }
        captureWindowLooks("genealogie_retirer_proche") { Surface { RemoveKinDialog(jeanne, {}, {}) } }
        captureWindowLooks("genealogie_retirer_lien") { Surface { RemoveLinkDialog("Camille", "Inès", {}, {}) } }
        captureWindowLooks("genealogie_choisir_personne") { Surface { PickPersonDialog(tree.people.values.toList(), {}, {}) } }
    }

    @Test
    fun treeOfLife() = captureLooks("genealogie_arbre_de_vie") {
        Surface { TreeOfLifeView(GenealogyUiState.Ready(tree, words, "noe"), {}, {}) }
    }

    @Test
    fun whoIsItList() {
        val posts = listOf(
            WhoIsItPost("w1", "a", "Camille", "Un mariage, au printemps", null),
            WhoIsItPost("w2", "b", "Inès", "", null, guessers = listOf("c")),
        )
        captureLooks("qui_est_ce_liste", height = 1300) { Surface { WhoIsItListScreen(WhoIsItListUiState.Ready(posts), {}, {}, {}) } }
        captureLooks("qui_est_ce_vide") { Surface { WhoIsItListScreen(WhoIsItListUiState.Ready(emptyList()), {}, {}, {}) } }
        captureLooks("qui_est_ce_erreur") { Surface { WhoIsItListScreen(WhoIsItListUiState.Error, {}, {}, {}) } }
    }

    @Test
    fun whoIsItFaces() {
        captureLooks("qui_est_ce_visages_a_deviner", height = 1800) { Surface { WhoIsItPostScreen(previewWhoIsItFaces(answered = false), WhoIsItActions(), {}, {}) } }
        captureLooks("qui_est_ce_visages_repondu", height = 1800) { Surface { WhoIsItPostScreen(previewWhoIsItFaces(answered = true), WhoIsItActions(), {}, {}) } }
        captureLooks("qui_est_ce_visages_valider", height = 2100) { Surface { WhoIsItPostScreen(previewWhoIsItJudged(revealed = false), WhoIsItActions(), {}, {}) } }
        captureLooks("qui_est_ce_visages_devoile", height = 1600) { Surface { WhoIsItPostScreen(previewWhoIsItJudged(revealed = true), WhoIsItActions(), {}, {}) } }
        val mine = previewWhoIsItJudged(revealed = false).copy(judging = false, canMoveReveal = true, canDelete = true)
        captureLooks("qui_est_ce_visages_ma_photo", height = 2000) { Surface { WhoIsItPostScreen(mine, WhoIsItActions(), {}, {}) } }
        captureLooks("qui_est_ce_visages_corriger", height = 1700) {
            Surface { WhoIsItPostScreen(mine.copy(correcting = true, hint = mine.post.hint, year = "1961", names = mine.faces.map { it.name }), WhoIsItActions(), {}, {}) }
        }
        captureLooks("qui_est_ce_visages_noms", height = 1500) {
            Surface(color = GlassColors.Cream) {
                GlassInk {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        FaceNameContent(4, WhoIsItName("Papi Louis", "k2"), previewWhoIsItPeople, "Je ne sais pas qui c’est", {}, {}, {})
                    }
                }
            }
        }
        val form = WhoIsItForm(
            photo = "content://photo",
            faces = previewWhoIsItFaces(answered = true).run { post.faces.zip(myGuess!!.names) { face, name -> WhoIsItNamedFace(face, name) } },
            year = "1961",
        )
        captureLooks("qui_est_ce_visages_publier", height = 2400) {
            Surface { WhoIsItEditScreen(WhoIsItEditUiState.Editing(form), WhoIsItEditActions(), {}, revealDay = LocalDate.of(2026, 12, 26)) }
        }
    }

    @Test
    fun whoIsItPost() {
        captureLooks("qui_est_ce_a_deviner", height = 1800) { Surface { WhoIsItPostScreen(previewWhoIsIt(revealed = false), WhoIsItActions(), {}, {}) } }
        captureLooks("qui_est_ce_devoile", height = 1800) { Surface { WhoIsItPostScreen(previewWhoIsIt(revealed = true), WhoIsItActions(), {}, {}) } }
        val mine = previewWhoIsIt(revealed = false).copy(isAuthor = true, canGuess = false, editing = false, canMoveReveal = true, canDelete = true, canCorrect = true, answer = WhoIsItAnswer("Mamie Jeanne", 1961))
        captureLooks("qui_est_ce_ma_photo", height = 1800) { Surface { WhoIsItPostScreen(mine, WhoIsItActions(), {}, {}) } }
        captureLooks("qui_est_ce_modifier", height = 1800) {
            Surface { WhoIsItPostScreen(mine.copy(correcting = true, hint = "Un mariage, au printemps", who = "Mamie Jeanne", year = "1961"), WhoIsItActions(), {}, {}) }
        }
        captureLooks("qui_est_ce_nouveau", height = 2000) {
            Surface { WhoIsItEditScreen(WhoIsItEditUiState.Editing(), WhoIsItEditActions(), {}, revealDay = LocalDate.of(2026, 12, 26)) }
        }
    }

    @Test
    fun recipeStates() {
        captureLooks("recettes_erreur") { Surface { RecipesScreen(RecipesUiState.Failed, {}, {}, {}, {}) } }
        captureLooks("recette_introuvable") { Surface { RecipeDetailScreen(RecipeDetailUiState.Missing, {}, {}, {}) } }
        captureLooks("recette_chargement", looks = listOf(Look.Normal, Look.Narrow)) { Surface { RecipeDetailScreen(RecipeDetailUiState.Loading, {}, {}, {}) } }
    }

    @Test
    fun recipesOfWhom() = captureWindowLooks(
        "recettes_de_qui",
        open = { onNodeWithContentDescription("Choisir de qui sont les recettes", substring = true).performClick() },
    ) { Surface { RecipesScreen(previewRecipesState(), {}, {}, {}, {}) } }

    @Test
    fun recipeBook() {
        val recipes = previewRecipes().map { BookRecipe(it, it.origin.ifBlank { it.authorName }, null) }
        val actions = RecipeBookActions({}, {}, {}, {}, {})
        captureLooks("livre_recettes_page", height = 1900) {
            Surface { RecipeBookScreen(RecipeBookUiState.Choosing(recipes, setOf("1", "2", "4"), "Les recettes de la famille", 2026), actions, {}) }
        }
        captureLooks("livre_recettes_vide") { Surface { RecipeBookScreen(RecipeBookUiState.Empty, actions, {}) } }
    }

    @Test
    fun addExisting() = captureWindowLooks("familles_membre_existant_fenetre", height = 1100) {
        val someone = listOf(ExistingCandidate("f2", "Famille Martin", camille))
        AddExistingMemberDialog("Famille Lefèvre-Durand", someone, listOf(Household("h1", "Foyer Durand"), Household("h2", "Foyer Lefèvre")), emptyList(), { _, _, _ -> }, {})
    }

    @Test
    fun familyWindows() {
        val families = listOf(FamilyCard(FamilyRoot.ROOT_FAMILY, "Famille Martin", 0), FamilyCard("f2", "Famille Lefèvre-Durand", 4))
        val screen: @Composable () -> Unit = {
            Surface { FamiliesScreen(families, FamilyRoot.ROOT_FAMILY, "Camille", {}, {}, { _, _, _ -> }, {}, onDelete = {}, onAddExisting = {}) }
        }
        fun window(name: String, button: SemanticsMatcher) = captureWindowLooks(
            name,
            height = 1100,
            // The action, not a touch: in large text the middle of a family is its button « Modifier ».
            open = { onAllNodes(button and hasClickAction()).onFirst().performSemanticsAction(SemanticsActions.OnClick) },
            content = screen,
        )
        window("familles_nouvelle_fenetre", hasContentDescription("Nouvelle famille"))
        window("familles_modifier_fenetre", hasText("Modifier"))
        window("familles_ouvrir_fenetre", hasContentDescription("Famille Lefèvre-Durand"))
        window("familles_supprimer_fenetre", hasText("Supprimer"))
    }
}
