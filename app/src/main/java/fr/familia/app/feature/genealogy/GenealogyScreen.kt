package fr.familia.app.feature.genealogy

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.KinPhotoChange
import fr.familia.app.core.model.GenealogyTree
import fr.familia.app.core.model.Kin
import fr.familia.app.core.model.KinLink
import fr.familia.app.core.model.KinLinkKind
import fr.familia.app.core.model.TreeBox
import fr.familia.app.core.model.TreePerson
import fr.familia.app.core.model.treeParentLines
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamRoundButton
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.KinAvatar
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.core.ui.LocalMemberPhotos
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.members.photo.MemberPhotoViewer
import fr.familia.app.feature.members.profileLine
import java.time.LocalDate

private const val MIN_ZOOM = 0.5f
private const val MAX_ZOOM = 2.5f

/**
 * L'arbre généalogique (PRD, récit 40): one row per generation, eldest at the top, with lines from
 * parents to children and between partners. Pinch, or the two buttons, to zoom. A tap opens the
 * person's card. Stateless but for the zoom and the open card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GenealogyScreen(
    state: GenealogyUiState,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** A member's page (récit 34), when the Souvenirs module is on. */
    onOpenProfile: ((String) -> Unit)? = null,
    /** Changing the tree and one's words (récit 40c); read only when null. */
    actions: GenealogyActions? = null,
    actionFailed: Boolean = false,
    onFailureShown: () -> Unit = {},
    /** L'arbre de vie (switch arbreDeVie): the « Arbre » and « Liste » tabs; off, the rows only. */
    treeOfLife: Boolean = false,
    onRetry: () -> Unit = {},
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            FamiliaTopBar(
                title = { Text(stringResource(R.string.genealogy_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { BackButton(onClick = onBack) },
                actions = { HelpButton(ScreenHelp.Genealogy) },
            )
        },
    ) { padding ->
        GenealogyContent(state, onOpenProfile, actions, onBack, treeOfLife, Modifier.padding(padding), onRetry = onRetry)
    }
    GenealogyFailure(actionFailed, onFailureShown)
}

/**
 * The tree without its title bar: the page « Arbre généalogique », or the « Arbre » tab of Famille
 * ([inFamilyTab], brief Famille règle 1: the drawing only, no « Liste », no way back).
 */
@Composable
internal fun GenealogyContent(
    state: GenealogyUiState,
    onOpenProfile: ((String) -> Unit)?,
    actions: GenealogyActions?,
    onBack: (() -> Unit)?,
    treeOfLife: Boolean,
    modifier: Modifier = Modifier,
    inFamilyTab: Boolean = false,
    onRetry: () -> Unit = {},
) {
    Box(modifier.fillMaxSize()) {
        when (state) {
            GenealogyUiState.Loading -> LoadingState(Modifier.align(Alignment.Center))
            GenealogyUiState.Failed -> ErrorState(onRetry = onRetry, title = stringResource(R.string.genealogy_failed_title))
            is GenealogyUiState.Ready -> ReadyTree(state, onOpenProfile, actions, onBack, treeOfLife, inFamilyTab)
        }
    }
}

@Composable
internal fun GenealogyFailure(actionFailed: Boolean, onFailureShown: () -> Unit) {
    if (actionFailed) {
        FamConfirmDialog(
            title = stringResource(R.string.genealogy_failed_change_title),
            body = stringResource(R.string.genealogy_failed_change_body),
            confirm = stringResource(R.string.action_close),
            dismiss = null,
            onConfirm = onFailureShown,
            onDismiss = onFailureShown,
        )
    }
}

/** What one can do on the tree; each is checked again by the ViewModel and the rules. */
data class GenealogyActions(
    val onAddLink: (personId: String, relation: Relation, otherId: String) -> Unit,
    val onRemoveLink: (KinLink) -> Unit,
    val onSaveKin: (kin: Kin, joinTo: Pair<String, Relation>?, photo: KinPhotoChange?) -> Unit,
    val onDeleteKin: (String) -> Unit,
    val onSetWord: (personId: String, word: String) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReadyTree(
    state: GenealogyUiState.Ready,
    onOpenProfile: ((String) -> Unit)?,
    actions: GenealogyActions?,
    onBack: (() -> Unit)?,
    treeOfLife: Boolean = false,
    inFamilyTab: Boolean = false,
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    // The tree opens on my own card, and « Recentrer » goes back to it (FAM-14).
    var home by remember { mutableStateOf(Offset.Zero) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    // The dialogs: one at a time, each named by the person it is about.
    var wordFor by rememberSaveable { mutableStateOf<String?>(null) }
    var linkFor by rememberSaveable { mutableStateOf<String?>(null) }
    var editKin by rememberSaveable { mutableStateOf<String?>(null) }
    var joinPerson by rememberSaveable { mutableStateOf<String?>(null) }
    var joinRelation by rememberSaveable { mutableStateOf<Relation?>(null) }
    var removeKin by rememberSaveable { mutableStateOf<String?>(null) }
    var pickFirst by rememberSaveable { mutableStateOf(false) }
    val editing = actions?.takeIf { state.canEdit }
    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        pan += panChange
    }
    val addFirst: (@Composable () -> Unit)? = if (editing == null) {
        null
    } else {
        {
            // An empty tree still shows nobody: « Relier deux membres » picks the first one by name.
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (state.joinable.size > 1) {
                    FamButton(stringResource(R.string.genealogy_join_members), onClick = { pickFirst = true })
                    FamButton(stringResource(R.string.genealogy_kin_add), onClick = { editKin = NEW_KIN }, kind = FamButtonKind.Secondary)
                } else {
                    FamButton(stringResource(R.string.genealogy_kin_add), onClick = { editKin = NEW_KIN })
                }
            }
        }
    }
    if (state.isEmpty) {
        EmptyState(
            icon = Icons.Outlined.AccountTree,
            title = stringResource(R.string.genealogy_empty_title),
            body = stringResource(R.string.genealogy_empty_body),
            // Who cannot add a link reads who does; « ← » is in the bar (FAM-37).
            action = addFirst,
        )
    } else Column(Modifier.fillMaxSize()) {
        // L'arbre de vie (spec DESIGN du 18/11), behind its switch: « Arbre » draws it, « Liste »
        // keeps the rows, the plain reading for TalkBack and Contraste fort, where it opens.
        // In the Famille tab, the drawing only (DESIGN-174: no « Liste », TalkBack reads each medallion).
        val prefersList = rememberPrefersList() && !inFamilyTab
        var view by rememberSaveable { mutableStateOf(if (treeOfLife && !prefersList) TreeView.Tree else TreeView.List) }
        if (treeOfLife && !inFamilyTab) {
            TreeViewSwitch(view, onChange = { view = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        }
        if (treeOfLife && view == TreeView.Tree) {
            TreeOfLifeView(state, onOpen = { open = it }, onAddKin = editing?.let { { editKin = NEW_KIN } }, onPhoto = inFamilyTab && LocalPhotoTheme.current != null)
        } else {
            if (editing != null) {
                FamButton(
                    stringResource(R.string.genealogy_kin_add),
                    onClick = { editKin = NEW_KIN },
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
                    kind = FamButtonKind.Secondary,
                )
            }
            // Three rounds of 56 dp, their word spoken: words in three equal buttons broke in the middle
            // (« Réduir / e », « Agran / dir ») even at 100 % (AUDIT-25, FAM-02).
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
            ) {
                FamRoundButton(
                    stringResource(R.string.genealogy_zoom_out),
                    onClick = { zoom = (zoom / 1.25f).coerceAtLeast(MIN_ZOOM) },
                    enabled = zoom > MIN_ZOOM,
                ) { Icon(Icons.Outlined.ZoomOut, contentDescription = null) }
                FamRoundButton(
                    stringResource(R.string.genealogy_zoom_in),
                    onClick = { zoom = (zoom * 1.25f).coerceAtMost(MAX_ZOOM) },
                    enabled = zoom < MAX_ZOOM,
                ) { Icon(Icons.Outlined.ZoomIn, contentDescription = null) }
                // Moved too far, or lost: back to the start (relecture #122).
                FamRoundButton(
                    stringResource(R.string.genealogy_recenter),
                    onClick = {
                        zoom = 1f
                        pan = home
                    },
                    enabled = zoom != 1f || pan != home,
                ) { Icon(Icons.Outlined.MyLocation, contentDescription = null) }
            }
            BoxWithConstraints(
                Modifier
                    .fillMaxSize()
                    .clipToBounds()
                    .transformable(transform),
            ) {
                val viewWidth = constraints.maxWidth
                TreeDrawing(
                    tree = state.tree,
                    words = state.words,
                    onOpen = { open = it },
                    me = state.me,
                    onMyPlace = { fromMiddle, width ->
                        // A tree that fits on the screen stays whole in sight.
                        val spare = ((width - viewWidth) / 2f).coerceAtLeast(0f)
                        val place = Offset((-fromMiddle).coerceIn(-spare, spare), 0f)
                        if (home != place) {
                            if (pan == home) pan = place
                            home = place
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .graphicsLayer {
                            scaleX = zoom
                            scaleY = zoom
                            translationX = pan.x
                            translationY = pan.y
                        },
                )
            }
    
        }
    }
    val person = open?.let { state.tree.people[it] }
    if (person != null) {
        ModalBottomSheet(onDismissRequest = { open = null }) {
            PersonCard(
                person = person,
                tree = state.tree,
                words = state.words,
                onOpenProfile = onOpenProfile?.takeIf { person is TreePerson.OfMember }?.let { go ->
                    {
                        open = null
                        go(person.id)
                    }
                },
                onClose = { open = null },
                onWord = actions?.takeIf { person.id != state.me }?.let { { wordFor = person.id } },
                onAddLink = editing?.takeIf { state.canEditPerson(person.id) }?.let { { linkFor = person.id } },
                onRemoveLink = editing?.let { a -> { link: KinLink -> a.onRemoveLink(link) } },
                canEditLink = state::canEditLink,
                onEditKin = editing?.takeIf { person is TreePerson.OfKin && state.canEditPerson(person.id) }?.let { { editKin = person.id } },
                onRemoveKin = editing?.takeIf { person is TreePerson.OfKin && state.canEditPerson(person.id) }?.let { { removeKin = person.id } },
                profileEditable = person.id == state.me || editing != null && state.canEditPerson(person.id),
            )
        }
    }
    val people = state.tree.people
    wordFor?.let { people[it] }?.let { person ->
        WordDialog(person, state.words[person.id], onSave = { word ->
            actions?.onSetWord(person.id, word)
            wordFor = null
        }, onDismiss = { wordFor = null })
    }
    if (pickFirst) {
        PickPersonDialog(state.joinable, onPick = { id ->
            pickFirst = false
            linkFor = id
        }, onDismiss = { pickFirst = false }, everyone = state.tree.people.values, householdNames = state.householdNames)
    }
    linkFor?.let { people[it] }?.let { person ->
        LinkDialog(person, state.tree, onPick = { relation, other ->
            linkFor = null
            if (other == NEW_KIN) {
                joinPerson = person.id
                joinRelation = relation
                editKin = NEW_KIN
            } else {
                editing?.onAddLink(person.id, relation, other)
            }
        }, onDismiss = { linkFor = null }, canJoin = { relation, other -> state.canJoin(person.id, relation, other) }, householdNames = state.householdNames)
    }
    editKin?.let { id ->
        val kin = (people[id] as? TreePerson.OfKin)?.kin
        if (id == NEW_KIN || kin != null) {
            val close = {
                editKin = null
                joinPerson = null
                joinRelation = null
            }
            KinDialog(kin, photo = kin?.let { LocalMemberPhotos.current[it.id] }, onSave = { saved, photo ->
                val join = joinPerson?.let { p -> joinRelation?.let { r -> p to r } }
                editing?.onSaveKin(saved, join, photo)
                close()
            }, onDismiss = close)
        }
    }
    removeKin?.let { (people[it] as? TreePerson.OfKin)?.kin }?.let { kin ->
        RemoveKinDialog(kin, onConfirm = {
            editing?.onDeleteKin(kin.id)
            removeKin = null
            open = null
        }, onDismiss = { removeKin = null })
    }
}

/** The rows of people, and behind them the lines measured from where each one landed. */
@Composable
internal fun TreeDrawing(
    tree: GenealogyTree,
    words: Map<String, String>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** My own card, marked « Toi » (FAM-14). */
    me: String? = null,
    /** How far my card is from the middle of the drawing, and the width of the drawing, once placed. */
    onMyPlace: (fromMiddle: Float, width: Int) -> Unit = { _, _ -> },
) {
    val boxes = remember { mutableStateMapOf<String, Rect>() }
    var origin by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val line = MaterialTheme.colorScheme.outline
    Column(
        modifier = modifier
            .wrapContentSize(unbounded = true)
            .onGloballyPositioned { origin = it }
            .drawBehind {
                val stroke = 2.dp.toPx()
                for (link in tree.links) {
                    if (link.kind != KinLinkKind.Partner) continue
                    val a = boxes[link.aId] ?: continue
                    val b = boxes[link.bId] ?: continue
                    val (left, right) = if (a.center.x < b.center.x) a to b else b to a
                    // At the height of the faces: straight, also between two cards of different heights (FAM-13).
                    val y = minOf(left.top, right.top) + FACE_MIDDLE.toPx()
                    drawLine(line, Offset(left.right, y), Offset(right.left, y), stroke * 2)
                }
                // One drop per couple or parent, one bar per family (retour du 17/11).
                val placed = boxes.mapValues { (_, r) -> TreeBox(r.left, r.top, r.right, r.bottom) }
                for (piece in treeParentLines(tree.links, placed)) {
                    drawLine(line, Offset(piece.x1, piece.y1), Offset(piece.x2, piece.y2), stroke)
                }
            }
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        // Each card on its column, so children stand under the middle of their parents (retour du 18/11).
        val rowWidth = NODE_SLOT * tree.width.toFloat() - NODE_GAP
        tree.rows.forEach { row ->
            Box(Modifier.width(rowWidth)) {
                row.forEach { id ->
                    val person = tree.people.getValue(id)
                    PersonNode(
                        person = person,
                        name = tree.drawnName(id),
                        word = words[id],
                        isMe = id == me,
                        onClick = { onOpen(id) },
                        modifier = Modifier.offset(x = NODE_SLOT * (tree.columns[id] ?: 0.0).toFloat()).onGloballyPositioned { coords ->
                            val root = origin ?: return@onGloballyPositioned
                            if (!root.isAttached || !coords.isAttached) return@onGloballyPositioned
                            val topLeft = root.localPositionOf(coords, Offset.Zero)
                            val box = Rect(topLeft, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
                            boxes[id] = box
                            if (id == me) onMyPlace(box.center.x - root.size.width / 2f, root.size.width)
                        },
                    )
                }
            }
        }
    }
}

/** A card of the tree and the space after it. */
private val NODE_WIDTH = 128.dp
private val NODE_GAP = 24.dp

/** From the top of a card to the middle of its face: 12 of margin, half of 48. */
private val FACE_MIDDLE = 36.dp
private val NODE_SLOT = NODE_WIDTH + NODE_GAP

@Composable
private fun PersonNode(person: TreePerson, name: String, word: String?, isMe: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ClayCard(
        modifier = modifier.width(NODE_WIDTH).then(if (isMe) Modifier.border(3.dp, Fam.Accent, FamRadius.CardShape) else Modifier),
        onClick = onClick,
        onClickLabel = stringResource(R.string.genealogy_open_card),
        contentPadding = PaddingValues(12.dp),
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Avatar(person)
            Text(
                name,
                style = MaterialTheme.typography.titleSmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (isMe) Text(stringResource(R.string.rsvp_me), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
            word?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, maxLines = 2)
            }
            lifeLine(person)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun Avatar(person: TreePerson) {
    when (person) {
        is TreePerson.OfMember -> MemberAvatar(person.member, size = 48.dp)
        is TreePerson.OfKin -> KinAvatar(person.id, person.firstName, size = 48.dp)
    }
}

/** « 1921 – 1999 » for someone remembered, a year of birth for a living relative, or nothing. */
@Composable
internal fun lifeLine(person: TreePerson): String? {
    val kin = (person as? TreePerson.OfKin)?.kin ?: return null
    val born = kin.born?.take(4)
    val died = kin.died?.take(4)
    return when {
        !kin.living && born != null && died != null -> stringResource(R.string.genealogy_years, born, died)
        !kin.living && died != null -> stringResource(R.string.genealogy_died, died)
        !kin.living -> stringResource(R.string.genealogy_remembered)
        born != null -> stringResource(R.string.genealogy_born, born)
        else -> null
    }
}

/**
 * The sheet of links of one person (brief Famille-recettes F3): who they are, their parents, partner
 * and children, each with « Retirer » where I may change it, then « Choisir ton mot », « Ajouter un
 * lien », « Modifier sa fiche » (« Voir sa page » for who cannot change it), « Retirer de l'arbre » for
 * a relative without an account, and « Fermer ».
 */
@Composable
internal fun PersonCard(
    person: TreePerson,
    tree: GenealogyTree,
    words: Map<String, String>,
    onOpenProfile: (() -> Unit)?,
    onClose: () -> Unit,
    onWord: (() -> Unit)? = null,
    onAddLink: (() -> Unit)? = null,
    onRemoveLink: ((KinLink) -> Unit)? = null,
    canEditLink: (KinLink) -> Boolean = { false },
    onEditKin: (() -> Unit)? = null,
    onRemoveKin: (() -> Unit)? = null,
    profileEditable: Boolean = false,
    today: LocalDate = LocalDate.now(),
) {
    // Removing a link changes the tree for the whole family: asked once more.
    var confirm by remember { mutableStateOf<KinLink?>(null) }
    // A touch on the photo opens it large, as in the Famille tab (l'admin, 06/12).
    val photo = LocalMemberPhotos.current[person.id]
    var fullPhoto by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val myWord = words[person.id]?.let { stringResource(R.string.genealogy_my_word, it) }
        // On the whole width in very large text: « Arrière-grand-mère » was cut in the middle beside the photo.
        val wordUnder = isVeryLargeText()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (photo != null) {
                val open = elidedStringResource(R.string.photo_of, person.firstName)
                Box(
                    Modifier.size(56.dp).clickable(role = Role.Button, onClickLabel = open) { fullPhoto = true },
                    contentAlignment = Alignment.Center,
                ) { Avatar(person) }
            } else {
                Avatar(person)
            }
            Column {
                Text(fullName(person), style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
                val line = when (person) {
                    is TreePerson.OfMember -> profileLine(person.member, today)
                    is TreePerson.OfKin -> stringResource(if (person.kin.living) R.string.genealogy_kin_living else R.string.genealogy_kin_remembered)
                }
                Text(line, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (myWord != null && !wordUnder) Text(myWord, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (myWord != null && wordUnder) Text(myWord, style = MaterialTheme.typography.bodyMedium)
        (person as? TreePerson.OfKin)?.kin?.let { kin ->
            lifeLine(person)?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            kin.note?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        }
        if (fullPhoto && photo != null) MemberPhotoViewer(person.firstName, photo, onDismiss = { fullPhoto = false })
        val mine = tree.links.filter { it.aId == person.id || it.bId == person.id }
        val sections = listOf(
            R.string.genealogy_parents to mine.filter { it.kind == KinLinkKind.Parent && it.bId == person.id },
            R.string.genealogy_partners to mine.filter { it.kind == KinLinkKind.Partner },
            R.string.genealogy_children to mine.filter { it.kind == KinLinkKind.Parent && it.aId == person.id },
        )
        sections.forEach { (title, links) ->
            if (links.isEmpty()) return@forEach
            Column {
                Text(
                    stringResource(title).uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.semantics { heading() },
                )
                links.mapNotNull { link -> tree.people[if (link.aId == person.id) link.bId else link.aId]?.let { link to it } }
                    .sortedBy { (_, other) -> other.firstName.lowercase() }
                    .forEach { (link, other) -> LinkRow(person, link, other, words, onRemoveLink?.takeIf { canEditLink(link) }?.let { { confirm = link } }) }
            }
        }
        // One main action, the others lighter, the one that deletes in red (FAM-106).
        val onProfile = onEditKin ?: onOpenProfile
        if (onProfile != null) {
            FamButton(
                stringResource(if (onEditKin != null || profileEditable) R.string.genealogy_kin_edit else R.string.genealogy_open_profile),
                onClick = onProfile,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (onWord != null) {
            FamButton(
                stringResource(R.string.genealogy_word_action, person.firstName),
                onClick = onWord,
                modifier = Modifier.fillMaxWidth(),
                kind = FamButtonKind.Secondary,
            )
        }
        if (onAddLink != null) {
            FamButton(stringResource(R.string.genealogy_link_add), onClick = onAddLink, modifier = Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary)
        }
        if (onRemoveKin != null) {
            FamButton(stringResource(R.string.genealogy_kin_remove), onClick = onRemoveKin, modifier = Modifier.fillMaxWidth(), kind = FamButtonKind.Danger)
        }
        FamTextButton(stringResource(R.string.genealogy_close), onClick = onClose, modifier = Modifier.fillMaxWidth())
    }
    confirm?.let { link ->
        val otherId = if (link.aId == person.id) link.bId else link.aId
        RemoveLinkDialog(
            firstName = person.firstName,
            otherName = tree.people[otherId]?.firstName.orEmpty(),
            onConfirm = {
                confirm = null
                onRemoveLink?.invoke(link)
            },
            onDismiss = { confirm = null },
        )
    }
}

/** One parent, partner or child on the sheet, and « Retirer » when [onRemove]. */
@Composable
private fun LinkRow(person: TreePerson, link: KinLink, other: TreePerson, words: Map<String, String>, onRemove: (() -> Unit)?) {
    val role = when {
        link.kind == KinLinkKind.Partner -> R.string.genealogy_role_partner
        link.bId == person.id -> R.string.genealogy_role_parent
        else -> R.string.genealogy_role_child
    }
    val removeLabel = stringResource(R.string.genealogy_link_remove_described, stringResource(role, other.firstName))
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            words[other.id]?.let { "${other.firstName} ($it)" } ?: other.firstName,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (onRemove != null) {
            FamTextButton(
                stringResource(R.string.genealogy_link_remove),
                onClick = onRemove,
                modifier = Modifier.semantics { contentDescription = removeLabel },
                danger = true,
            )
        }
    }
}

private fun fullName(person: TreePerson): String = when (person) {
    is TreePerson.OfMember -> person.firstName
    is TreePerson.OfKin -> listOfNotNull(person.kin.firstName, person.kin.lastName).joinToString(" ")
}
