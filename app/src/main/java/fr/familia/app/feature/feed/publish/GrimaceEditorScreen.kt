package fr.familia.app.feature.feed.publish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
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
import fr.familia.app.core.grimace.GrimacePlace
import fr.familia.app.core.grimace.GrimacePlacement
import fr.familia.app.core.grimace.GrimaceTarget
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.SideBySide
import fr.familia.app.core.ui.isLargeText
import kotlinx.coroutines.delay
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
            },
            containerColor = Fam.PhotoStage,
            contentColor = Color.White,
        )
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val panelMax = (maxHeight - 200.dp).coerceAtLeast(200.dp)
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth().heightIn(min = 200.dp)) {
                    PhotoStage(editor.photo, scan, work.outfit, editor.target, actions.onTarget)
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

/** The 8 drawings, read once for the stage. */
@Composable
private fun grimacePainters(): Map<Grimace, Painter> = Grimace.entries.associateWith { painterResource(it.drawing) }

/**
 * The photo, fitted on the dark stage, with the grimaces drawn where they will be in the copy, a ring
 * in double line on each face (brown under, white dashes over; orange when chosen) and its number
 * under the chin. A touch on a face chooses it.
 */
@Composable
private fun PhotoStage(photo: String, scan: FaceScan?, outfit: GrimaceOutfit, target: GrimaceTarget, onTarget: (GrimaceTarget) -> Unit) {
    val painters = grimacePainters()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        val scanWidth = scan?.width ?: 0
        val scanHeight = scan?.height ?: 0
        val fit = if (scanWidth > 0 && scanHeight > 0) min(width / scanWidth, height / scanHeight) else null
        val left = fit?.let { (width - scanWidth * it) / 2f } ?: 0f
        val top = fit?.let { (height - scanHeight * it) / 2f } ?: 0f
        val faces = scan?.faces.orEmpty()
        val chosen = (target as? GrimaceTarget.Face)?.index
        AsyncImage(
            model = photo,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    drawContent()
                    if (fit == null) return@drawWithContent
                    faces.forEachIndexed { index, face ->
                        outfit.grimacesOf(index).sortedBy { DRAW_ORDER.indexOf(it.place) }.forEach { grimace ->
                            val at = GrimacePlacement.place(grimace, face)
                            val side = at.size * fit
                            translate(left + at.centerX * fit, top + at.centerY * fit) {
                                rotate(at.rotationDegrees, pivot = Offset.Zero) {
                                    translate(-side / 2f, -side / 2f) {
                                        with(painters.getValue(grimace)) { draw(Size(side, side)) }
                                    }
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
                }
                .pointerInput(scan, fit) {
                    detectTapGestures { tap ->
                        if (fit == null) return@detectTapGestures
                        val hit = faces.indices.firstOrNull { index ->
                            val face = faces[index]
                            val radius = RING * GrimacePlacement.halfHeight(face) * fit
                            hypot(tap.x - (left + face.centerX * fit), tap.y - (top + face.centerY * fit)) <= radius
                        }
                        if (hit != null) onTarget(GrimaceTarget.Face(hit))
                    }
                },
        )
        // The numbers under the chins: drawn as text, so they grow with the font of the phone.
        if (fit != null) {
            faces.forEachIndexed { index, face ->
                val radius = RING * GrimacePlacement.halfHeight(face) * fit
                val x = left + face.centerX * fit
                val y = top + face.centerY * fit + radius
                val half = with(density) { 14.dp.toPx() }
                FaceNumber(
                    number = index + 1,
                    chosen = index == chosen,
                    modifier = Modifier.offset { IntOffset((x - half).roundToInt(), (y - half).roundToInt()) },
                )
            }
        }
    }
}

private val DRAW_ORDER = listOf(GrimacePlace.HEAD, GrimacePlace.EYES, GrimacePlace.MOUTH, GrimacePlace.NOSE)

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
    val room = roomForCopies(state.form.photos, state.form.videos.size, state.grimaces)
    val waitsForRoom = !room && work.copy == null && !work.outfit.isEmpty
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
            val ready = faces.isNotEmpty()
            PublishSectionTitle(stringResource(R.string.grimaces_for_who))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TargetPill(stringResource(R.string.grimaces_everyone), editor.target == GrimaceTarget.Everyone, ready, wide = true) {
                    actions.onTarget(GrimaceTarget.Everyone)
                }
                faces.indices.forEach { index ->
                    val chosen = editor.target == GrimaceTarget.Face(index)
                    TargetPill("${index + 1}", chosen, ready, wide = false, description = stringResource(R.string.grimaces_face, index + 1)) {
                        actions.onTarget(GrimaceTarget.Face(index))
                    }
                }
            }
            PublishSectionTitle(stringResource(R.string.grimaces_choose))
            GrimaceGrid(work.outfit, editor.target, faces.size, ready, actions.onToggle)
            val face = (editor.target as? GrimaceTarget.Face)?.index
            if (face != null) {
                FamButton(
                    stringResource(R.string.grimaces_remove_face, face + 1),
                    onClick = { actions.onRemoveFace(face) },
                    kind = FamButtonKind.Secondary,
                    enabled = work.outfit.grimacesOf(face).isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val clear: @Composable (Modifier) -> Unit = { item ->
            FamButton(
                stringResource(R.string.grimaces_clear),
                onClick = actions.onClear,
                kind = FamButtonKind.Secondary,
                enabled = !work.outfit.isEmpty && !editor.finishing,
                modifier = item,
            )
        }
        val done: @Composable (Modifier) -> Unit = { item ->
            DoneButton(enabled = !waitsForRoom, busy = editor.finishing, onClick = actions.onFinish, modifier = item)
        }
        SideBySide(Modifier.fillMaxWidth().padding(16.dp)) { item ->
            // Stacked in large text, « Terminé » on top (maquette v2).
            if (isLargeText()) {
                done(item)
                clear(item)
            } else {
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
                        GrimaceTile(grimace, outfit.isTicked(grimace, target, faces), enabled, { onToggle(grimace) }, Modifier.weight(1f))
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
private fun GrimaceTile(grimace: Grimace, ticked: Boolean, enabled: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 84.dp)
                .clip(TileShape)
                .background(if (ticked) Fam.AccentPale else Fam.Surface)
                .border(if (ticked) 2.dp else 1.5.dp, if (ticked) Fam.BandTerracotta else Fam.Filet, TileShape)
                .toggleable(value = ticked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
                .padding(horizontal = TILE_SIDE_PADDING, vertical = 6.dp)
                .alpha(if (enabled) 1f else 0.4f),
        ) {
            Image(painterResource(grimace.drawing), contentDescription = null, modifier = Modifier.size(40.dp))
            Text(
                stringResource(grimace.label),
                color = Fam.Ink,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
                maxLines = 2,
            )
        }
        if (ticked) {
            Box(
                Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp).size(22.dp).clip(CircleShape).background(Fam.BandTerracotta),
                contentAlignment = Alignment.Center,
            ) { Text("✓", color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.Bold) }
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
            val label = stringResource(R.string.grimaces_photo_number, index + 1)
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
 * blue edge until the editor is opened once; after it, « 1 photo avec grimaces ajoutée » and « L'originale
 * reste. Toucher pour modifier ».
 */
@Composable
internal fun GrimacesRow(state: PostEditUiState.Editing, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val copies = state.grimaceCopies
    val title = if (copies > 0) pluralStringResource(R.plurals.publish_grimaces_added, copies, copies) else stringResource(R.string.publish_grimaces_row)
    val hint = stringResource(if (copies > 0) R.string.publish_grimaces_added_hint else R.string.publish_grimaces_row_hint)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(Fam.Surface)
            .border(if (state.grimacesHighlighted) 2.dp else 1.5.dp, if (state.grimacesHighlighted) Fam.BandBlue else Fam.Filet, PublishTileShape)
            .clickable(role = Role.Button, onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Image(painterResource(R.drawable.ic_grimaces), contentDescription = null, modifier = Modifier.size(28.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
            Text(hint, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
        }
        Text("›", color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold)
    }
}
