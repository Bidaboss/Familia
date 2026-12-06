package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.model.RecipeCategory
import fr.familia.app.core.model.RecipeComment
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Recipes live in `recipes/{recipeId}`. See docs/data-model.md for the fields and the rights. */
class FirestoreRecipeRepository(private val db: FamilyRoot) : RecipeRepository {

    override fun observeRecipes(): Flow<List<Recipe>> = callbackFlow {
        val registration = db.collection(RECIPES).meteredListener("FirestoreRecipeRepository:22") { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(snapshot.documents.mapNotNull { it.toRecipe() }.sortedWith(recipeOrder))
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeRecipe(id: String): Flow<Recipe?> = callbackFlow {
        val registration = db.collection(RECIPES).document(id).meteredListener("FirestoreRecipeRepository:33") { snapshot, error ->
            if (error != null) close(error) else trySend(snapshot?.takeIf { it.exists() }?.toRecipe())
        }
        awaitClose { registration.remove() }
    }

    override suspend fun getRecipe(id: String): Recipe? =
        db.collection(RECIPES).document(id).get().metered("FirestoreRecipeRepository:40").await().takeIf { it.exists() }?.toRecipe()

    override fun newRecipeId(): String = db.collection(RECIPES).document().id

    override suspend fun saveRecipe(recipe: Recipe, isNew: Boolean) {
        val fields = mapOf(
            "title" to recipe.title,
            "origin" to recipe.origin,
            "originMemberId" to recipe.originMemberId,
            "servings" to recipe.servings?.toLong(),
            "ingredients" to recipe.ingredients,
            "steps" to recipe.steps,
            "tags" to recipe.tags,
            "category" to recipe.category.key,
            "authorId" to recipe.authorId,
            "authorName" to recipe.authorName,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val ref = db.collection(RECIPES).document(recipe.id)
        // Its little story (récit 47) only when there is one: rules older than the field accept
        // the recipe as long as it does not name it.
        val story = recipe.story.takeIf { it.isNotEmpty() }
        // Its time (liste v2) the same way: only named when there is one.
        val minutes = recipe.minutes?.toLong()
        if (isNew) {
            val optional = listOfNotNull(story?.let { "story" to it }, minutes?.let { "minutes" to it })
            ref.set(fields + ("createdAt" to FieldValue.serverTimestamp()) + optional).await()
        } else {
            ref.set(fields + ("story" to (story ?: FieldValue.delete())) + ("minutes" to (minutes ?: FieldValue.delete())), SetOptions.merge()).await()
        }
    }

    override fun observeFavorites(memberId: String): Flow<Set<String>> = callbackFlow {
        val registration = favorites(memberId).meteredListener("FirestoreRecipeRepository:73") { snapshot, error ->
            if (error != null) {
                close(error)
                return@meteredListener
            }
            val ids = (snapshot?.get("favoriteIds") as? List<*>)?.filterIsInstance<String>().orEmpty()
            trySend(ids.toSet())
        }
        awaitClose { registration.remove() }
    }

    override suspend fun setFavorite(memberId: String, recipeId: String, favorite: Boolean) {
        val change = if (favorite) FieldValue.arrayUnion(recipeId) else FieldValue.arrayRemove(recipeId)
        favorites(memberId).set(mapOf("favoriteIds" to change, "updatedAt" to FieldValue.serverTimestamp()), SetOptions.merge()).await()
    }

    private fun favorites(memberId: String) = db.collection("members").document(memberId).collection("settings").document("recipes")

    override suspend fun deleteRecipe(id: String) {
        db.collection(RECIPES).document(id).delete().await()
    }

    override fun observeComments(recipeId: String): Flow<List<RecipeComment>> = callbackFlow {
        val registration = comments(recipeId).meteredListener("FirestoreRecipeRepository:96") { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(snapshot.documents.mapNotNull { it.toComment() }.sortedWith(recipeCommentOrder))
            }
        }
        awaitClose { registration.remove() }
    }

    override suspend fun addComment(recipeId: String, text: String, me: Member, mentionIds: List<String>) {
        val fields = mutableMapOf<String, Any>(
            "text" to text,
            "authorId" to me.id,
            "authorName" to me.firstName,
            "createdAt" to FieldValue.serverTimestamp(),
        )
        if (mentionIds.isNotEmpty()) fields["mentionIds"] = mentionIds.distinct()
        comments(recipeId).document().set(fields).await()
    }

    override suspend fun deleteComment(recipeId: String, commentId: String) {
        comments(recipeId).document(commentId).delete().await()
    }

    private fun comments(recipeId: String) = db.collection(RECIPES).document(recipeId).collection(COMMENTS)

    private fun DocumentSnapshot.toComment(): RecipeComment? {
        val text = getString("text") ?: return null
        return RecipeComment(
            id = id,
            text = text,
            authorId = getString("authorId").orEmpty(),
            authorName = getString("authorName").orEmpty(),
            createdAt = getTimestamp("createdAt")?.toDate()?.toInstant(),
            mentionIds = (get("mentionIds") as? List<*>).orEmpty().filterIsInstance<String>(),
        )
    }

    private fun DocumentSnapshot.toRecipe(): Recipe? {
        val title = getString("title") ?: return null
        return Recipe(
            id = id,
            title = title,
            origin = getString("origin").orEmpty(),
            originMemberId = getString("originMemberId"),
            servings = getLong("servings")?.toInt(),
            ingredients = getString("ingredients").orEmpty(),
            steps = getString("steps").orEmpty(),
            tags = (get("tags") as? List<*>)?.filterIsInstance<String>().orEmpty(),
            authorId = getString("authorId").orEmpty(),
            authorName = getString("authorName").orEmpty(),
            createdAt = getTimestamp("createdAt")?.toDate()?.toInstant(),
            story = getString("story").orEmpty(),
            category = RecipeCategory.fromKey(getString("category")),
            minutes = getLong("minutes")?.toInt(),
        )
    }

    private companion object {
        const val RECIPES = "recipes"
        const val COMMENTS = "comments"
    }
}
