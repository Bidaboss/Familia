package fr.familia.app.feature.recipes

import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamConfirmDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.R
import fr.familia.app.core.mention.MentionText
import fr.familia.app.core.mention.MentionTextField
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.ui.rememberKeepInView
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.RecipeRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.RecipeComment
import fr.familia.app.core.ui.GlassInset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A comment, and whether the current member may remove it (its author, the recipe's, or the admin). */
data class CommentRow(val comment: RecipeComment, val canRemove: Boolean)

data class RecipeCommentsUiState(
    val comments: List<CommentRow> = emptyList(),
    val draft: String = "",
    /** The members named « @Prénom » in [draft] so far. */
    val draftMentionIds: List<String> = emptyList(),
    val isSending: Boolean = false,
    val problem: CommentProblem? = null,
) {
    val canSend: Boolean get() = draft.isNotBlank() && draft.trim().length <= RecipeComment.MAX_TEXT && !isSending
}

enum class CommentProblem { SendFailed, RemoveFailed }

/**
 * The comments under a recipe (PRD, récit 38): every member reads them and writes their own. The
 * draft is kept in [savedState], so a comment half written survives Android stopping the app.
 */
class RecipeCommentsViewModel(
    private val recipes: RecipeRepository?,
    members: MemberRepository?,
    private val currentMemberId: String,
    private val recipeId: String,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val writeTimeoutMillis: Long = 4_000,
) : ViewModel() {

    private val draft = savedState.getStateFlow(DRAFT, "")
    private val draftMentions = savedState.getStateFlow(DRAFT_MENTIONS, arrayListOf<String>())
    private val sending = MutableStateFlow(false)
    private val problem = MutableStateFlow<CommentProblem?>(null)
    private var me: Member? = null

    val uiState: StateFlow<RecipeCommentsUiState> =
        if (recipes == null || members == null) {
            MutableStateFlow(RecipeCommentsUiState()) // Firebase not configured (previews).
        } else {
            combine(recipes.observeComments(recipeId), recipes.observeRecipe(recipeId), members.observeFamily(), combine(draft, draftMentions) { t, ids -> t to ids.toList() }, combine(sending, problem) { isSending, issue -> isSending to issue }) {
                    list, recipe, family, (text, mentionIds), (isSending, issue) ->
                val current = family.members.firstOrNull { it.id == currentMemberId }
                me = current
                val manages = recipe != null && current != null && canManageRecipe(recipe, current)
                RecipeCommentsUiState(
                    comments = list.map { CommentRow(it, manages || it.authorId == currentMemberId) },
                    draft = text,
                    draftMentionIds = mentionIds,
                    isSending = isSending,
                    problem = issue,
                )
            }
                .catch { e -> if (e is CancellationException) throw e else emit(RecipeCommentsUiState()) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipeCommentsUiState())
        }

    /** [mentionIds]: the members still named « @Prénom » in [text]. */
    fun type(text: String, mentionIds: List<String> = emptyList()) {
        savedState[DRAFT] = text.take(RecipeComment.MAX_TEXT)
        savedState[DRAFT_MENTIONS] = ArrayList(mentionIds.distinct())
        problem.value = null
    }

    /** Sends the draft; offline, Firestore keeps it and sends it later. */
    fun send() {
        val repo = recipes ?: return
        val author = me ?: return
        val state = uiState.value
        if (!state.canSend) return
        val text = state.draft.trim()
        val mentionIds = state.draftMentionIds
        sending.value = true
        viewModelScope.launch {
            try {
                withTimeoutOrNull(writeTimeoutMillis) { repo.addComment(recipeId, text, author, mentionIds) }
                savedState[DRAFT] = ""
                savedState[DRAFT_MENTIONS] = arrayListOf<String>()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem.value = CommentProblem.SendFailed
            } finally {
                sending.value = false
            }
        }
    }

    fun remove(row: CommentRow) {
        val repo = recipes ?: return
        if (!row.canRemove) return
        viewModelScope.launch {
            try {
                withTimeoutOrNull(writeTimeoutMillis) { repo.deleteComment(recipeId, row.comment.id) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                problem.value = CommentProblem.RemoveFailed
            }
        }
    }

    private companion object {
        const val DRAFT = "recipe_comment_draft"
        const val DRAFT_MENTIONS = "recipe_comment_draft_mentions"
    }
}

/** The « Commentaires » part of a recipe: the comments, then a field and « Publier ». */
@Composable
fun RecipeCommentsSection(
    state: RecipeCommentsUiState,
    onType: (String, List<String>) -> Unit,
    onSend: () -> Unit,
    onRemove: (CommentRow) -> Unit,
    /** Whom « @ » suggests (l'admin, 19/11). */
    groups: List<PickGroup> = emptyList(),
) {
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.comments.isEmpty()) {
            Text(stringResource(R.string.recipe_comments_empty), style = MaterialTheme.typography.bodyLarge, color = muted)
        }
        state.comments.forEach { row ->
            // A white card on the glass tile (habillage verre, l'admin 01/12).
            GlassInset {
                Text(row.comment.authorName, style = MaterialTheme.typography.titleSmall)
                MentionText(row.comment.text, row.comment.mentionIds, style = MaterialTheme.typography.bodyLarge)
                if (row.canRemove) {
                    FamTextButton(stringResource(R.string.recipe_comment_remove), onClick = { removing = row.comment.id }, danger = true)
                }
            }
        }
        state.problem?.let {
            Text(
                stringResource(if (it == CommentProblem.SendFailed) R.string.recipe_comment_send_failed else R.string.recipe_comment_remove_failed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        val keep = rememberKeepInView()
        MentionTextField(
            text = state.draft,
            mentionIds = state.draftMentionIds,
            onChange = onType,
            groups = groups,
            label = { Text(stringResource(R.string.recipe_comment_field)) },
            modifier = keep.field,
            supportingText = fr.familia.app.feature.events.comments.commentCount(state.draft.length, RecipeComment.MAX_TEXT),
            minLines = 2,
            maxLength = RecipeComment.MAX_TEXT,
        )
        FamButton(
            stringResource(R.string.recipe_comment_send),
            onClick = onSend,
            modifier = keep.button.fillMaxWidth(),
            enabled = state.canSend,
            kind = FamButtonKind.Secondary,
        )
    }
    val target = state.comments.firstOrNull { it.comment.id == removing }
    if (target != null) {
        FamConfirmDialog(
            title = stringResource(R.string.recipe_comment_remove_title),
            body = target.comment.text,
            confirm = stringResource(R.string.dialog_remove_comment),
            dismiss = stringResource(R.string.action_keep),
            danger = true,
            onConfirm = { removing = null; onRemove(target) },
            onDismiss = { removing = null },
        )
    }
}

/** Fictional comments for previews and screenshots. */
internal fun previewRecipeComments(): RecipeCommentsUiState = RecipeCommentsUiState(
    comments = listOf(
        CommentRow(RecipeComment("c1", "Je la fais avec un peu moins de sucre, c'est parfait.", "b", "Inès", null), canRemove = false),
        CommentRow(RecipeComment("c2", "Avec des poires aussi, c'est très bon !", "a", "Camille", null), canRemove = true),
    ),
)
