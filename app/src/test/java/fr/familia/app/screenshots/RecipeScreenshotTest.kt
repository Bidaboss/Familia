package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.album.AlbumPhotosSection
import fr.familia.app.core.album.PhotoActions
import fr.familia.app.core.album.previewAlbumPhotos
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.recipes.RecipeCommentsSection
import fr.familia.app.feature.recipes.RecipeDetailScreen
import fr.familia.app.feature.recipes.RecipeEditScreen
import fr.familia.app.feature.recipes.RecipesScreen
import fr.familia.app.feature.recipes.previewRecipeComments
import fr.familia.app.feature.recipes.previewRecipeDetail
import fr.familia.app.feature.recipes.previewRecipeEdit
import fr.familia.app.feature.recipes.previewMemberEmptyState
import fr.familia.app.feature.recipes.previewRecipesState
import fr.familia.app.feature.recipes.previewRecipesFilteredState
import fr.familia.app.feature.recipes.previewEmptyBookState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The recipe book (récit 38) in light, dark and at 200 % font size. Fictional data, no loading state. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class RecipeScreenshotTest {

    private val list: @Composable () -> Unit = { Surface { RecipesScreen(previewRecipesState(), {}, {}, {}, {}, onMakeBook = {}) } }
    private val memberEmpty: @Composable () -> Unit = { Surface { RecipesScreen(previewMemberEmptyState(), {}, {}, {}, {}, onMakeBook = {}) } }
    private val filtered: @Composable () -> Unit = { Surface { RecipesScreen(previewRecipesFilteredState(), {}, {}, {}, {}) } }
    private val emptyBook: @Composable () -> Unit = { Surface { RecipesScreen(previewEmptyBookState(), {}, {}, {}, {}) } }
    private val detail: @Composable () -> Unit = {
        Surface {
            RecipeDetailScreen(
                previewRecipeDetail(),
                {},
                {},
                {},
                // Two photos of the dish, one place left: no photo being sent, so no moving bar.
                photos = { AlbumPhotosSection(previewAlbumPhotos("recipes/1", count = 2).copy(maxPerMember = 3), PhotoActions(), "", showSeeAll = false) },
                comments = { RecipeCommentsSection(previewRecipeComments(), { _, _ -> }, {}, {}) },
            )
        }
    }
    private val detailOther: @Composable () -> Unit = { Surface { RecipeDetailScreen(previewRecipeDetail(canManage = false), {}, {}, {}) } }
    private val edit: @Composable () -> Unit = { Surface { RecipeEditScreen(previewRecipeEdit(), {}, {}, {}, showStory = true) } }
    private val new: @Composable () -> Unit = { Surface { RecipeEditScreen(previewRecipeEdit(isNew = true), {}, {}, {}) } }

    @Test
    fun recipesLight() = capture("recettes_clair", content = list)

    @Test
    @Config(qualifiers = "+night")
    fun recipesDark() = capture("recettes_sombre", darkTheme = true, content = list)

    @Test
    @Config(fontScale = 2f)
    fun recipesFontScale200() = capture("recettes_police_200", content = list)

    @Test
    @Config(fontScale = 1.3f)
    fun recipesFontScale130() = capture("recettes_police_130", content = list)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun recipesNarrow() = capture("recettes_320dp_police_130", content = list)

    @Test
    fun recipesFiltered() = capture("recettes_filtres_clair", content = filtered)

    @Test
    fun recipesEmptyBook() = capture("recettes_carnet_vide", content = emptyBook)

    @Test
    fun recipesMemberEmpty() = capture("recettes_membre_vide", content = memberEmpty)

    @Test
    fun recipeLight() = capture("recette_clair", content = detail)

    @Test
    @Config(qualifiers = "+night")
    fun recipeDark() = capture("recette_sombre", darkTheme = true, content = detail)

    @Test
    @Config(fontScale = 2f)
    fun recipeFontScale200() = capture("recette_police_200", content = detail)

    @Test
    fun recipeOtherLight() = capture("recette_autre_clair", content = detailOther)

    @Test
    fun recipeEditLight() = capture("recette_modifier_clair", content = edit)

    @Test
    fun recipeNewLight() = capture("recette_nouvelle_clair", content = new)

    @Test
    @Config(qualifiers = "+night")
    fun recipeEditDark() = capture("recette_modifier_sombre", darkTheme = true, content = edit)

    @Test
    @Config(fontScale = 2f)
    fun recipeEditFontScale200() = capture("recette_modifier_police_200", content = edit)

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
