package fr.familia.app.feature.gifts.item

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.family.OtherFamily
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.model.wishesListId
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.SinglePhotoSaver
import fr.familia.app.feature.gifts.share.SharedWish

/** Connects the item form to its ViewModel; [onDone] closes it once saved or removed. */
@Composable
fun GiftItemEditRoute(
    container: AppContainer?,
    currentMember: Member,
    listId: String,
    itemId: String?,
    onDone: () -> Unit,
    /** A link shared from another app, to start a new wish with. */
    shared: SharedWish? = null,
    /** Récit 50: from « Ajouter à mes envies »: « Une idée pour… », and nothing read from the shop. */
    fromShare: Boolean = false,
) {
    // Plusieurs familles (récit 145): a new wish of my own goes to one family, the open one by default.
    val ownNewWish = itemId == null && listId == wishesListId(currentMember.id)
    var families by remember { mutableStateOf<Pair<FamilyTag, List<OtherFamily>>?>(null) }
    LaunchedEffect(container, currentMember.email, ownNewWish) {
        if (ownNewWish) families = otherFamiliesOf(container, currentMember)
    }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    var carried by remember { mutableStateOf<GiftItemForm?>(null) }
    val other = families?.second?.firstOrNull { it.tag.id == chosen }
    val target = other?.container ?: container
    // « Déjà acheté » (récit 68): for the whole family or nobody.
    val viewModel: GiftItemEditViewModel = viewModel(
        key = "gift-item-${other?.tag?.id ?: "open"}",
        factory = viewModelFactory {
            initializer {
                GiftItemEditViewModel(
                    target?.giftRepository, target?.memberRepository, other?.meId ?: currentMember.id,
                    other?.let { wishesListId(it.meId) } ?: listId, itemId,
                    saved = createSavedStateHandle(),
                    shared = shared?.let { GiftItemForm(title = it.title, url = it.url) },
                    previews = target?.linkPreviewRepository,
                    photos = photoSaver(target),
                    fromShare = fromShare,
                    alreadyBought = true,
                    carried = carried,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) {
        if (state == GiftItemEditUiState.Done) onDone()
    }
    GiftItemEditScreen(
        state = state,
        onChange = viewModel::update,
        onChooseTarget = viewModel::chooseTarget,
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onBack = onDone,
        onPasteLink = viewModel::pasteLink,
        familyChoice = families?.let { (open, others) ->
            FamilyChoice(listOf(open) + others.map { it.tag }, other?.tag?.id ?: open.id) { id ->
                if (id != (other?.tag?.id ?: open.id)) {
                    carried = (state as? GiftItemEditUiState.Editing)?.form
                    chosen = id.takeIf { id != open.id }
                }
            }
        },
    )
}

internal fun photoSaver(container: AppContainer?): SinglePhotoSaver? {
    val uploader = container?.photoUploader ?: return null
    val storage = container.photoStorage ?: return null
    return SinglePhotoSaver(uploader, storage)
}
