package fr.familia.app.feature.feed.publish

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.grimace.DetectedFace
import fr.familia.app.core.grimace.FaceScan
import fr.familia.app.core.grimace.FaceSelection
import fr.familia.app.core.grimace.Grimace
import fr.familia.app.core.grimace.GrimaceOutfit
import fr.familia.app.core.grimace.GrimacePick
import fr.familia.app.core.grimace.GrimacePlacement
import fr.familia.app.core.grimace.GrimaceTarget
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.SideBySide
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.isLargeText
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

/** What the editor of grimaces does (récit 160): everything goes through the ViewModel of « Publier ». */
class GrimaceActions(
    val onOpen: (photo: String?) -> Unit,
    val onPhoto: (String) -> Unit,
    val onTarget: (GrimaceTarget) -> Unit,
    val onToggle: (Grimace) -> Unit,
    val onRemoveFace: (Int) -> Unit,
    val onClear: () -> Unit,
    val onUndo: () -> Unit,
    val onUndoOver: () -> Unit,
    val onFinish: () -> Unit,
    /** A touch on a grimace of the photo, or on nothing (null). */
    val onPick: (GrimacePick?) -> Unit = {},
    /** A drag (dx, dy in the pixels of the scan) or a pinch (scale) on the grimace touched. */
    val onAdjust: (dx: Float, dy: Float, scale: Float) -> Unit = { _, _, _ -> },
    /** The arrows ◀ ▲ ▼ ▶ (-1, 0, 1 on each axis) and − ＋ (-1 or 1). */
    val onNudge: (x: Int, y: Int, grow: Int) -> Unit = { _, _, _ -> },
    /** « Retirer nez rouge ». */
    val onRemovePicked: () -> Unit = {},
    /** « Publier aussi la photo d'origine », in « Publier ». */
    val onKeepOriginals: (Boolean) -> Unit = {},
)

/** How long « Grimaces enlevées · Annuler » stays (brief : 6 s, no window of confirmation). */
private const val UNDO_MS = 6_000L

/** The ring around a face, as a share of its half height (the mock-up: 1.22 r). */
private const val RING = 1.22f

/**
 * The editor of grimaces, over the whole screen above « Publier » (maquette grimaces-FIGE-v3): the
 * photo on its dark stage with a ring and a number on each face, then the cream panel: « POUR QUI ? »,
 * « CHOISIS UNE GRIMACE », « Tout enlever » and « Terminé ». « retour », « ‹ » and « Terminé » all
 * go back to « Publier », keeping what is on.
 */
@Composable
fun GrimaceEditorDialog(state: PostEditUiState.Editing, actions: GrimaceActions) {
    val editor = state.grimaceEditor ?: return
    Dialog(
        onDismissRequest = actions.onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        GrimaceEditorScreen(state, editor, actions)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GrimaceEditorScreen(state: PostEditUiState.Editing, editor: GrimaceEditor, actions: GrimaceActions) {
    val originals = state.originalPhotos
    val number = originals.indexOf(editor.photo) + 1
    val work = state.grimaces[editor.photo] ?: PhotoGrimaces()
    val scan = work.scan
    val faces = scan?.faces.orEmpty()
    var help by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(editor.undo) {
        if (editor.undo != null) {
            delay(UNDO_MS)
            actions.onUndoOver()
        }
    }
    Column(Modifier.fillMaxSize().background(Fam.PhotoStage)) {
        FamiliaTopBar(
            title = {
                Column {
                    Text(stringResource(R.string.grimaces_title))
                    Text(stringResource(R.string.grimaces_photo_of, number, originals.size), fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
                }
            },
            navigationIcon = { BackButton(onClick = actions.onFinish) },
            actions = {
                val helpLabel = stringResource(R.string.grimaces_help)
                IconButton(onClick = { help = true }, modifier = Modifier.size(56.dp).semantics { contentDescription = helpLabel }) {
                    Text("?", color = Fam.Ink, fontSize = FamSize.Title, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
                }
                // « Valider » always in sight at the top (l'admin, 20/12: the back arrow was not obvious).
                val waits = waitsForRoom(editor.photo, state.form.photos, state.form.videos.size, state.grimaces, state.keepOriginals)
                Surface(
                    onClick = { if (!editor.finishing) actions.onFinish() },
                    enabled = !waits,
                    shape = RoundedCornerShape(28.dp),
                    color = if (waits) Fam.Sand else Fam.Spotlight,
                    modifier = Modifier.padding(start = 4.dp, end = 8.dp).heightIn(min = 56.dp),
                ) {
                    Box(Modifier.heightIn(min = 56.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.grimaces_validate), color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
                    }
                }
            },
            containerColor = Fam.PhotoStage,
            contentColor = Color.White,
        )
        // In large text the photo gives way to the panel, so that the grimaces show (audit design 20/12, P1).
        val stageMin = if (isLargeText()) STAGE_MIN_LARGE else STAGE_MIN
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val panelMax = (maxHeight - stageMin).coerceAtLeast(200.dp)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().heightIn(min = stageMin)) {
                    PhotoStage(editor.photo, scan, work.outfit, editor, actions)
                    if (editor.undo != null) {
                        UndoBanner(actions.onUndo, Modifier.align(Alignment.BottomCenter).padding(12.dp))
                    }
                }
                Panel(state, editor, work, faces, originals, actions, Modifier.heightIn(max = panelMax))
            }
        }
    }
    if (help) {
        ModalBottomSheet(onDismissRequest = { help = false }, containerColor = Fam.Cream) {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.grimaces_help), color = Fam.Ink, fontSize = FamSize.Title, fontWeight = FontWeight.Bold)
                listOf(R.string.grimaces_help_line1, R.string.grimaces_help_line2, R.string.grimaces_help_line3).forEach {
                    Text(stringResource(it), color = Fam.Ink, fontSize = FamSize.Body)
                }
            }
        }
    }
}

/** The least height of the photo; in large text, less, so that the grid of grimaces stays in sight. */
private val STAGE_MIN = 200.dp
private val STAGE_MIN_LARGE = 150.dp

/** The 8 drawings, read once for the stage. */
@Composable
private fun grimacePainters(): Map<Grimace, Painter> = Grimace.entries.associateWith { painterResource(it.drawing) }

/**
 * The photo, fitted on the dark stage, with the grimaces drawn where they will be in the copy, a ring
 * in double line on each face (brown under, white dashes over; orange when chosen) and its number
 * under the chin. A touch on a grimace takes it (orange dashes and 4 handles), to drag or pinch; a
 * touch on a face chooses it. Each grimace appears with a small bounce (0.6 → 1 in 180 ms), not
 * when the animations of the phone are off.
 */
@Composable
private fun PhotoStage(photo: String, scan: FaceScan?, outfit: GrimaceOutfit, editor: GrimaceEditor, actions: GrimaceActions) {
    val painters = grimacePainters()
    val density = LocalDensity.current
    val context = LocalContext.current
    val drawn = scan?.let { outfit.drawn(it) }.orEmpty()
    // Not a state: only the values of the Animatable are read, when drawing.
    val bounce = remember { HashMap<Pair<GrimacePick, Grimace>, Animatable<Float, AnimationVector1D>>() }
    val still = remember { animationsOff(context) }
    // A grimace taken away bounces again when it comes back.
    bounce.keys.retainAll(drawn.map { it.pick to it.grimace }.toSet())
    drawn.forEach { item ->
        val grows = bounce.getOrPut(item.pick to item.grimace) { Animatable(if (still) 1f else 0.6f) }
        key(item.pick, item.grimace) {
            LaunchedEffect(Unit) { grows.animateTo(1f, tween(BOUNCE_MS)) }
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val scanWidth = scan?.width ?: 0
        val scanHeight = scan?.height ?: 0
        val fit = if (scanWidth > 0 && scanHeight > 0) min(width / scanWidth, height / scanHeight) else null
        val left = fit?.let { (width - scanWidth * it) / 2f } ?: 0f
        val top = fit?.let { (height - scanHeight * it) / 2f } ?: 0f
        val faces = scan?.faces.orEmpty()
        val chosen = (editor.target as? GrimaceTarget.Face)?.index
        val picked = editor.picked
        val latestDrawn by rememberUpdatedState(drawn)
        val latestPicked by rememberUpdatedState(picked)
        AsyncImage(
            model = photo,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    if (fit == null) return@drawWithContent
                    drawn.forEach { item ->
                        val at = item.placement
                        val side = at.size * fit * (bounce[item.pick to item.grimace]?.value ?: 1f)
                        translate(left + at.centerX * fit, top + at.centerY * fit) {
                            rotate(at.rotationDegrees, pivot = Offset.Zero) {
                                translate(-side / 2f, -side / 2f) {
                                    with(painters.getValue(item.grimace)) { draw(Size(side, side)) }
                                }
                            }
                        }
                    }
                    faces.forEachIndexed { index, face ->
                        val center = Offset(left + face.centerX * fit, top + face.centerY * fit)
                        val radius = RING * GrimacePlacement.halfHeight(face) * fit
                        if (index == chosen) {
                            drawCircle(Fam.Ink, radius, center, style = Stroke(7.dp.toPx()))
                            drawCircle(Fam.Spotlight, radius, center, style = Stroke(4.dp.toPx()))
                        } else {
                            drawCircle(Fam.Ink, radius, center, alpha = 0.7f, style = Stroke(5.dp.toPx()))
                            drawCircle(
                                Color.White, radius, center,
                                style = Stroke(2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 6.dp.toPx()))),
                            )
                        }
                    }
                    // The grimace taken: orange dashes and its 4 handles.
                    drawn.firstOrNull { it.pick == picked }?.let { item ->
                        val at = item.placement
                        val half = at.size * fit / 2f
                        translate(left + at.centerX * fit, top + at.centerY * fit) {
                            rotate(at.rotationDegrees, pivot = Offset.Zero) {
                                val box = androidx.compose.ui.geometry.Rect(-half, -half, half, half)
                                drawRect(Fam.Ink, box.topLeft, box.size, style = Stroke(4.dp.toPx()))
                                drawRect(
                                    Fam.Spotlight, box.topLeft, box.size,
                                    style = Stroke(2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                                )
                                listOf(box.topLeft, box.topRight, box.bottomLeft, box.bottomRight).forEach { corner ->
                                    drawCircle(Color.White, 7.dp.toPx(), corner)
                                    drawCircle(Fam.Spotlight, 7.dp.toPx(), corner, style = Stroke(2.5.dp.toPx()))
                                }
                            }
                        }
                    }
                }
                .pointerInput(scan, fit) {
                    detectTapGestures { tap ->
                        if (fit == null) return@detectTapGestures
                        // The grimace on top first, then the faces; elsewhere: let go.
                        val hit = latestDrawn.lastOrNull { item ->
                            val at = item.placement
                            hypot(tap.x - (left + at.centerX * fit), tap.y - (top + at.centerY * fit)) <= at.size * fit / 2f
                        }
                        if (hit != null) {
                            actions.onPick(hit.pick)
                            return@detectTapGestures
                        }
                        val face = faces.indices.firstOrNull { index ->
                            val f = faces[index]
                            hypot(tap.x - (left + f.centerX * fit), tap.y - (top + f.centerY * fit)) <= RING * GrimacePlacement.halfHeight(f) * fit
                        }
                        actions.onPick(null)
                        if (face != null) actions.onTarget(GrimaceTarget.Face(face))
                    }
                }
                .pointerInput(scan, fit) {
                    // Drag and pinch the grimace taken; the arrows of the panel do the same without a gesture.
                    detectTransformGestures { _, pan, zoom, _ ->
                        if (fit == null || latestPicked == null) return@detectTransformGestures
                        actions.onAdjust(pan.x / fit, pan.y / fit, zoom)
                    }
                },
        )
        if (fit != null) {
            faces.forEachIndexed { index, face ->
                val radius = RING * GrimacePlacement.halfHeight(face) * fit
                val x = left + face.centerX * fit
                val y = top + face.centerY * fit
                val half = with(density) { 14.dp.toPx() }
                // TalkBack: « Visage 2 sur 3, porte nez rouge et lunettes géantes »; never more about the face.
                val worn = outfit.grimacesOf(index).map { stringResource(it.label).lowercase(Locale.FRANCE) }
                val said = if (worn.isEmpty()) {
                    stringResource(R.string.grimaces_face_a11y_bare, index + 1, faces.size)
                } else {
                    stringResource(R.string.grimaces_face_a11y, index + 1, faces.size, worn.joinToString(stringResource(R.string.grimaces_and)))
                }
                val sideDp = with(density) { (radius * 2f).toDp() }
                Box(
                    Modifier
                        .offset { IntOffset((x - radius).roundToInt(), (y - radius).roundToInt()) }
                        .size(sideDp)
                        .semantics {
                            contentDescription = said
                            role = Role.Button
                            onClick { actions.onTarget(GrimaceTarget.Face(index)); true }
                        },
                )
                FaceNumber(
                    number = index + 1,
                    chosen = index == chosen,
                    modifier = Modifier
                        .offset { IntOffset((x - half).roundToInt(), (y + radius - half).roundToInt()) }
                        .clearAndSetSemantics { },
                )
            }
        }
    }
}

/** The small bounce of a grimace that appears. */
private const val BOUNCE_MS = 180

@Composable
private fun FaceNumber(number: Int, chosen: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier
            .sizeIn(minWidth = 28.dp, minHeight = 28.dp)
            .clip(CircleShape)
            .background(if (chosen) Fam.Spotlight else Fam.Ink)
            .border(2.dp, if (chosen) Fam.Ink else Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text("$number", color = if (chosen) Fam.Ink else Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.Black)
    }
}

/** « Grimaces enlevées · Annuler », 6 s, over the bottom of the photo. */
@Composable
private fun UndoBanner(onUndo: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Fam.Ink)
            .padding(start = 16.dp, end = 4.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(stringResource(R.string.grimaces_removed), color = Color.White, fontSize = FamSize.Body, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(R.string.grimaces_undo), color = Fam.Highlight, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
        }
    }
}

/** The cream panel under the photo, its top corners round (26). It scrolls; the two buttons stay at its bottom. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Panel(
    state: PostEditUiState.Editing,
    editor: GrimaceEditor,
    work: PhotoGrimaces,
    faces: List<DetectedFace>,
    originals: List<String>,
    actions: GrimaceActions,
    modifier: Modifier = Modifier,
) {
    val waitsForRoom = waitsForRoom(editor.photo, state.form.photos, state.form.videos.size, state.grimaces, state.keepOriginals)
    val large = isLargeText()
    val clear: @Composable (Modifier) -> Unit = { item ->
        FamButton(
            stringResource(R.string.grimaces_clear),
            onClick = actions.onClear,
            kind = FamButtonKind.Secondary,
            enabled = !work.outfit.isEmpty && !editor.finishing,
            modifier = item,
        )
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp))
            .background(Fam.Cream)
            .navigationBarsPadding(),
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (originals.size > 1) PhotoChoice(state, editor, originals, actions.onPhoto)
            StatusLine(work, editor, waitsForRoom)
            // Once the faces are searched, a grimace can go on: on a face, or by hand without one.
            val ready = work.scan != null
            val found = work.scan?.found ?: 0
            val target = effectiveTarget(editor.target, faces.size)
            PublishSectionTitle(stringResource(R.string.grimaces_for_who))
            // One row that slides sideways: never « 3 » alone on a second line that pushes the grid down.
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (faces.isNotEmpty()) {
                    TargetPill(stringResource(R.string.grimaces_everyone), target == GrimaceTarget.Everyone, ready, wide = true) {
                        actions.onTarget(GrimaceTarget.Everyone)
                    }
                }
                faces.indices.forEach { index ->
                    val chosen = target == GrimaceTarget.Face(index)
                    TargetPill("${index + 1}", chosen, ready, wide = false, description = stringResource(R.string.grimaces_face, index + 1)) {
                        actions.onTarget(GrimaceTarget.Face(index))
                    }
                }
                // « À la main »: alone without a face, or for the faces left out beyond 6.
                if (ready && (faces.isEmpty() || found > faces.size)) {
                    TargetPill(stringResource(R.string.grimaces_by_hand), target == GrimaceTarget.ByHand, ready, wide = true) {
                        actions.onTarget(GrimaceTarget.ByHand)
                    }
                }
            }
            PublishSectionTitle(stringResource(R.string.grimaces_choose))
            GrimaceGrid(work.outfit, target, faces.size, ready, actions.onToggle)
            val picked = editor.picked?.let { pick -> work.outfit.grimaceOf(pick) }
            if (picked != null) MoveControls(picked, actions)
            val face = (target as? GrimaceTarget.Face)?.index
            if (face != null) {
                FamButton(
                    stringResource(R.string.grimaces_remove_face, face + 1),
                    onClick = { actions.onRemoveFace(face) },
                    kind = FamButtonKind.Secondary,
                    enabled = work.outfit.grimacesOf(face).isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // In large text « Tout enlever » ends the list (with its « Annuler »), « Terminé » alone stays below.
            if (large) clear(Modifier.fillMaxWidth().padding(bottom = 4.dp))
        }
        val done: @Composable (Modifier) -> Unit = { item ->
            DoneButton(enabled = !waitsForRoom, busy = editor.finishing, onClick = actions.onFinish, modifier = item)
        }
        if (large) {
            done(Modifier.fillMaxWidth().padding(16.dp))
        } else {
            SideBySide(Modifier.fillMaxWidth().padding(16.dp)) { item ->
                clear(item)
                done(item)
            }
        }
    }
}

/** The line at the top of the panel: searching, how many faces, none, cleared, or no room. */
@Composable
private fun StatusLine(work: PhotoGrimaces, editor: GrimaceEditor, waitsForRoom: Boolean) {
    val scan = work.scan
    val text = when {
        scan == null -> stringResource(R.string.grimaces_searching)
        waitsForRoom -> stringResource(R.string.grimaces_no_room)
        scan.faces.isEmpty() -> stringResource(R.string.grimaces_none)
        editor.undo != null -> stringResource(R.string.grimaces_cleared)
        scan.found > FaceSelection.MAX_FACES -> stringResource(R.string.grimaces_found_more, scan.found)
        else -> pluralStringResource(R.plurals.grimaces_found, scan.faces.size, scan.faces.size)
    }
    val warn = waitsForRoom || scan?.faces?.isEmpty() == true
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (warn) Fam.BringMine else Fam.TripSky)
            .border(if (warn) 2.dp else 0.dp, if (warn) Fam.BringFree else Color.Transparent, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        if (scan == null) {
            CircularProgressIndicator(Modifier.size(20.dp), color = Fam.BandBlue, strokeWidth = 2.dp)
        }
        Text(
            text,
            color = Fam.Ink,
            fontSize = FamSize.Text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = if (scan == null) 10.dp else 0.dp),
        )
    }
}

/**
 * « DÉPLACER ET CHANGER LA TAILLE » for the grimace touched on the photo: ◀ ▲ ▼ ▶ − ＋, each 56 by 56,
 * do what the finger does (never a gesture alone, WCAG 2.5.7), then « Retirer nez rouge ».
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoveControls(grimace: Grimace, actions: GrimaceActions) {
    val name = stringResource(grimace.label).lowercase(Locale.FRANCE)
    PublishSectionTitle(stringResource(R.string.grimaces_move_title))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            Triple("◀", R.string.grimaces_move_left, Triple(-1, 0, 0)),
            Triple("▲", R.string.grimaces_move_up, Triple(0, -1, 0)),
            Triple("▼", R.string.grimaces_move_down, Triple(0, 1, 0)),
            Triple("▶", R.string.grimaces_move_right, Triple(1, 0, 0)),
            Triple("−", R.string.grimaces_smaller, Triple(0, 0, -1)),
            Triple("＋", R.string.grimaces_bigger, Triple(0, 0, 1)),
        ).forEach { (sign, label, step) ->
            val said = stringResource(label)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Fam.Surface)
                    .border(1.5.dp, Fam.Filet, RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button, onClickLabel = said) { actions.onNudge(step.first, step.second, step.third) }
                    .semantics { contentDescription = said },
            ) {
                Text(sign, color = Fam.Ink, fontSize = FamSize.Title, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { })
            }
        }
    }
    FamButton(
        stringResource(R.string.grimaces_remove_one, name),
        onClick = actions.onRemovePicked,
        kind = FamButtonKind.Secondary,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** « Tout le monde » or a number, 56 high; chosen: dark brown, white text, and an orange edge for a number. */
@Composable
private fun TargetPill(text: String, chosen: Boolean, enabled: Boolean, wide: Boolean, description: String? = null, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .heightIn(min = 56.dp)
            .sizeIn(minWidth = 56.dp)
            .clip(CircleShape)
            .background(if (chosen) Fam.Ink else Fam.Surface)
            .border(
                if (chosen && !wide) 3.dp else 1.5.dp,
                if (chosen && !wide) Fam.Spotlight else if (chosen) Fam.Ink else Fam.Filet,
                CircleShape,
            )
            .selectable(selected = chosen, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .padding(horizontal = if (wide) 20.dp else 8.dp)
            .alpha(if (enabled) 1f else 0.4f),
    ) {
        Text(text, color = if (chosen) Color.White else Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/**
 * The 8 tiles: the drawing (40) and its name (14 sp); worn by the target: terracotta edge, pale fill
 * and ✓. 4 a row while each word of each name fits the tile, measured in its own style, else 3, else 2,
 * else one a row: never « Moustach / e ».
 */
@Composable
private fun GrimaceGrid(outfit: GrimaceOutfit, target: GrimaceTarget, faces: Int, enabled: Boolean, onToggle: (Grimace) -> Unit) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current.merge(TextStyle(fontSize = FamSize.Note, fontWeight = FontWeight.Bold))
    val words = Grimace.entries.flatMap { stringResource(it.label).split(' ') }
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val longest = words.maxOf { measurer.measure(it, style).size.width }
        val gap = with(density) { 8.dp.roundToPx() }
        val inside = with(density) { (TILE_SIDE_PADDING * 2 + 2.dp).roundToPx() }
        val columns = listOf(4, 3, 2).firstOrNull { n -> (constraints.maxWidth - gap * (n - 1)) / n - inside >= longest } ?: 1
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Grimace.entries.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { grimace ->
                        val ticked = outfit.isTicked(grimace, target, faces)
                        val name = stringResource(grimace.label)
                        // TalkBack: « Nez rouge : sur tout le monde. Toucher pour retirer. »
                        val said = when {
                            !ticked -> stringResource(R.string.grimaces_tile_off, name)
                            target is GrimaceTarget.Face -> stringResource(R.string.grimaces_tile_on_face, name, target.index + 1)
                            target == GrimaceTarget.ByHand -> stringResource(R.string.grimaces_tile_on_hand, name)
                            else -> stringResource(R.string.grimaces_tile_on_everyone, name)
                        }
                        GrimaceTile(grimace, ticked, enabled, said, columns == 1, { onToggle(grimace) }, Modifier.weight(1f))
                    }
                    // The last row keeps the width of the others.
                    repeat(columns - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The inner margin of a tile on each side. */
private val TILE_SIDE_PADDING = 4.dp

private val TileShape = RoundedCornerShape(16.dp)

@Composable
private fun GrimaceTile(
    grimace: Grimace,
    ticked: Boolean,
    enabled: Boolean,
    said: String,
    alone: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val look = Modifier
        .fillMaxWidth()
        .heightIn(min = if (alone) 56.dp else 84.dp)
        .clip(TileShape)
        .background(if (ticked) Fam.AccentPale else Fam.Surface)
        .border(if (ticked) 2.dp else 1.5.dp, if (ticked) Fam.BandTerracotta else Fam.Filet, TileShape)
        .toggleable(value = ticked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
        .semantics { contentDescription = said }
        .padding(horizontal = if (alone) 12.dp else TILE_SIDE_PADDING, vertical = 6.dp)
        .alpha(if (enabled) 1f else 0.4f)
    val name: @Composable (Modifier) -> Unit = { place ->
        Text(
            stringResource(grimace.label),
            color = Fam.Ink,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            textAlign = if (alone) TextAlign.Start else TextAlign.Center,
            lineHeight = 17.sp,
            maxLines = 2,
            modifier = place.clearAndSetSemantics { },
        )
    }
    Box(modifier) {
        if (alone) {
            // One a row (very large text): the drawing on the left, its name on the right.
            Row(verticalAlignment = Alignment.CenterVertically, modifier = look) {
                Image(painterResource(grimace.drawing), contentDescription = null, modifier = Modifier.size(40.dp))
                name(Modifier.weight(1f).padding(start = 12.dp, end = 24.dp))
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = look) {
                Image(painterResource(grimace.drawing), contentDescription = null, modifier = Modifier.size(40.dp))
                name(Modifier)
            }
        }
        if (ticked) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(22.dp).clip(CircleShape).background(Fam.BandTerracotta),
                contentAlignment = Alignment.Center,
            ) { Text("✓", color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { }) }
        }
    }
}

/** One round of 56 per photo, to go from one to another; a small « Grimaces » on those that wear some. */
@Composable
private fun PhotoChoice(state: PostEditUiState.Editing, editor: GrimaceEditor, originals: List<String>, onPhoto: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        originals.forEachIndexed { index, photo ->
            val chosen = photo == editor.photo
            val dressed = state.grimaces[photo]?.outfit?.isEmpty == false
            // TalkBack: « Photo 1 sur 3, avec grimaces ».
            val label = if (dressed) {
                stringResource(R.string.grimaces_photo_dressed_a11y, index + 1, originals.size)
            } else {
                stringResource(R.string.grimaces_photo_a11y, index + 1, originals.size)
            }
            Box(
                Modifier
                    .size(56.dp)
                    .selectable(selected = chosen, role = Role.Tab, onClick = { onPhoto(photo) })
                    .semantics { contentDescription = label },
            ) {
                AsyncImage(
                    model = photo,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Fam.AccentPale)
                        .border(if (chosen) 3.dp else 1.5.dp, if (chosen) Fam.Spotlight else Fam.Filet, RoundedCornerShape(14.dp)),
                )
                if (dressed) {
                    Box(
                        Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp).size(24.dp).clip(CircleShape).background(Fam.Surface),
                        contentAlignment = Alignment.Center,
                    ) { Image(painterResource(R.drawable.ic_grimaces), contentDescription = null, modifier = Modifier.size(20.dp)) }
                }
            }
        }
    }
}

/** « Terminé »: dark brown with its orange round ✓, like « Publier ». */
@Composable
private fun DoneButton(enabled: Boolean, busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val on = enabled || busy
    Surface(
        onClick = { if (!busy) onClick() },
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        color = if (on) Fam.Ink else Fam.Sand,
        border = BorderStroke(2.dp, if (on) Fam.Spotlight else Fam.Filet),
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Box(Modifier.size(32.dp).clip(CircleShape).background(if (on) Fam.Spotlight else Fam.Filet), contentAlignment = Alignment.Center) {
                    Text("✓", color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
                }
                Text(
                    stringResource(R.string.grimaces_done),
                    color = if (on) Color.White else Fam.InkSoft,
                    fontSize = FamSize.Lead,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

/**
 * « Ajouter des grimaces » under the thumbnails of « Publier » (cut like « Faire un sondage »), with a
 * terracotta edge until the editor is opened once; after it, « 1 photo avec grimaces ajoutée » and « L'originale
 * reste. Toucher pour modifier », then « Publier aussi la photo d'origine » (on at first): off, only the
 * copies go (the admin, 20/12).
 */
@Composable
internal fun GrimacesRow(
    state: PostEditUiState.Editing,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    onKeepOriginals: (Boolean) -> Unit = {},
) {
    val copies = state.grimaceCopies
    val title = if (copies > 0) pluralStringResource(R.plurals.publish_grimaces_added, copies, copies) else stringResource(R.string.publish_grimaces_row)
    val hint = stringResource(
        when {
            copies == 0 -> R.string.publish_grimaces_row_hint
            state.keepOriginals -> R.string.publish_grimaces_added_hint
            else -> R.string.publish_grimaces_replaced_hint
        },
    )
    Column(
        modifier
            .fillMaxWidth()
            .clip(PublishTileShape)
            .background(Fam.Surface)
            .border(if (state.grimacesHighlighted) 2.dp else 1.5.dp, if (state.grimacesHighlighted) Fam.Accent else Fam.Filet, PublishTileShape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, onClick = onOpen)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Image(painterResource(R.drawable.ic_grimaces), contentDescription = null, modifier = Modifier.size(28.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                // Both lines on the left, whatever the sheet around says (audit design 20/12).
                Text(title, color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                Text(hint, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
            }
            Text("›", color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold)
        }
        if (copies > 0 && !state.fromAlbum) {
            // Back on only while the originals fit in the 6 photos.
            val enabled = state.keepOriginals || state.canKeepOriginals
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(1.dp).background(Fam.Filet))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .toggleable(value = state.keepOriginals, enabled = enabled, role = Role.Switch, onValueChange = onKeepOriginals)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(stringResource(R.string.publish_grimaces_keep), color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
                    if (!enabled) {
                        Text(stringResource(R.string.publish_grimaces_keep_full), color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
                    }
                }
                Switch(checked = state.keepOriginals, onCheckedChange = null, enabled = enabled)
            }
        }
    }
}
