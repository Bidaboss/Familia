package fr.familia.app.feature.whoisit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.model.WhoIsItFace
import fr.familia.app.core.photo.LocalPhotoStorage
import fr.familia.app.core.photo.PhotoZoom
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.Zoomable
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.form.FormOutlineButton

/*
 * The photo of « Qui est-ce ? » with its numbered faces (maquette qui-est-ce-tags-FIGE-v2, 30/12).
 * The whole photo shows, never cropped: the marks are fractions of it. Two fingers zoom, so that
 * the faces of a big group come apart. The list under the photo does all that the marks do.
 */

/** One mark as drawn: [name] is read by TalkBack and [named] fills the number. */
data class WhoIsItMark(val face: WhoIsItFace, val name: String? = null, val named: Boolean = name != null)

/** Where the photo comes from: Storage once published, the phone before. */
sealed interface FacePhotoSource {
    data class Stored(val path: String) : FacePhotoSource
    data class Picked(val uri: String) : FacePhotoSource
}

/**
 * [onPlace]: a touch beside the marks adds one there (its author, before publishing). [onMark]: a
 * touch on a mark. [bubble]: a name on the photo, away from the marks of its edge. [selected]: the
 * mark in yellow. [onTap]: a touch beside the marks when nothing is to place. [fullScreen]: in the viewer of the albums, on black and in its own colours.
 */
@Composable
fun FacePhoto(
    source: FacePhotoSource,
    marks: List<WhoIsItMark>,
    onMark: (Int) -> Unit,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    bubble: String? = null,
    onPlace: ((WhoIsItFace) -> Unit)? = null,
    fullScreen: Boolean = false,
    onTap: (() -> Unit)? = null,
) {
    // The marks wait for the shape of the photo: on a guessed one they would fall beside the faces.
    val drawnOnly = source is FacePhotoSource.Stored && LocalPhotoStorage.current == null
    var shape by remember(source) { mutableStateOf<Float?>(null) }
    val ratio = shape ?: DEFAULT_RATIO
    val onSize = { size: Size -> if (size.width > 0f && size.height > 0f) shape = size.width / size.height }
    val zoom = remember(source) { PhotoZoom() }
    Box(
        if (fullScreen) {
            modifier.fillMaxSize()
        } else {
            modifier
                .fillMaxWidth()
                // A very tall photo stays on one screen, whole, with a band on each side.
                .aspectRatio(ratio.coerceAtLeast(TALLEST_RATIO))
                .clip(FamRadius.CardShape)
                .background(GlassColors.Line)
        },
        contentAlignment = Alignment.Center,
    ) {
        Zoomable(zoom, onTap = onTap) { zoomed ->
            Box(zoomed, contentAlignment = Alignment.Center) {
                val whole = if (fullScreen) Modifier.aspectRatio(ratio) else if (ratio < TALLEST_RATIO) Modifier.fillMaxHeight().aspectRatio(ratio, matchHeightConstraintsFirst = true) else Modifier.fillMaxSize()
                BoxWithConstraints(whole) {
                    Photo(source, onSize, if (shape != null) onPlace else null, sepia = !fullScreen)
                    if (shape != null || drawnOnly) {
                        marks.forEachIndexed { i, mark -> Mark(i, mark, i == selected, maxWidth, maxHeight, zoom, onMark) }
                    }
                }
            }
        }
        if (bubble != null) {
            Text(
                bubble,
                color = GlassColors.Brown,
                fontWeight = FontWeight.ExtraBold,
                fontSize = FamSize.Body,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(if (marks.any { it.face.y > LOW } && marks.none { it.face.y < HIGH }) Alignment.TopCenter else Alignment.BottomCenter)
                    .padding(8.dp)
                    .fillMaxWidth()
                    .clip(FamRadius.CardShape)
                    .background(GlassColors.Cream)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

/**
 * [FacePhoto] whose numbers leave the photo to see it whole (retour du 30/12): at the button under
 * it, or at a touch beside the faces. [naming]: a face is being named, its number shows whatever was chosen.
 */
@Composable
fun HideableFacePhoto(
    source: FacePhotoSource,
    marks: List<WhoIsItMark>,
    onMark: (Int) -> Unit,
    selected: Int? = null,
    bubble: String? = null,
    onPlace: ((WhoIsItFace) -> Unit)? = null,
    naming: Boolean = false,
) {
    // Shown again on another photo or once no mark is left: hidden, one could no longer place any.
    var asked by rememberSaveable(source, marks.isEmpty()) { mutableStateOf(false) }
    val hidden = asked && !naming
    FacePhoto(
        source,
        if (hidden) emptyList() else marks,
        onMark,
        Modifier.testTag(FACE_PHOTO_TAG),
        selected = selected,
        bubble = bubble?.takeIf { !hidden },
        // Hidden, a touch shows the numbers again: it never adds one that nobody would see.
        onPlace = onPlace?.takeIf { !hidden },
        onTap = { asked = !asked }.takeIf { marks.isNotEmpty() },
    )
    if (marks.isNotEmpty()) {
        FormOutlineButton(
            stringResource(if (hidden) R.string.who_is_it_numbers_show else R.string.who_is_it_numbers_hide),
            onClick = { asked = !hidden },
            icon = Icons.Outlined.Visibility,
        )
    }
}

@Composable
private fun Photo(source: FacePhotoSource, onSize: (Size) -> Unit, onPlace: ((WhoIsItFace) -> Unit)?, sepia: Boolean) {
    val place by rememberUpdatedState(onPlace)
    val description = stringResource(if (onPlace != null) R.string.who_is_it_faces_photo_to_mark else R.string.who_is_it_photo)
    val touch = if (onPlace == null) {
        Modifier
    } else {
        Modifier.pointerInput(source) {
            detectTapGestures { at -> place?.invoke(WhoIsItFace(at.x.toDouble() / size.width, at.y.toDouble() / size.height)) }
        }
    }
    when (source) {
        is FacePhotoSource.Stored -> StorageImage(
            path = source.path,
            contentDescription = description,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            showLoading = true,
            colorFilter = OldPhotoSepia.takeIf { sepia },
            onSize = onSize,
        )
        is FacePhotoSource.Picked -> AsyncImage(
            model = source.uri,
            contentDescription = description,
            contentScale = ContentScale.Fit,
            colorFilter = OldPhotoSepia,
            onSuccess = { onSize(it.painter.intrinsicSize) },
            modifier = Modifier.fillMaxSize().then(touch),
        )
    }
}

/** A ring around the face and its number on the edge: below, or above for a face at the bottom. */
@Composable
private fun Mark(index: Int, mark: WhoIsItMark, chosen: Boolean, width: Dp, height: Dp, zoom: PhotoZoom, onMark: (Int) -> Unit) {
    val x = width * mark.face.x.toFloat()
    val y = height * mark.face.y.toFloat()
    val above = y + RING / 2 + NUMBER > height
    val label = if (mark.name.isNullOrBlank()) {
        stringResource(R.string.who_is_it_face_to_name, index + 1)
    } else {
        stringResource(R.string.who_is_it_face_named, index + 1, mark.name)
    }
    val ringY = if (above) MARK_HEIGHT - RING / 2 else RING / 2
    Box(
        Modifier
            .offset(x - RING / 2, y - ringY)
            .size(RING, MARK_HEIGHT)
            // The photo grows under two fingers, the marks keep their size: close faces come apart.
            .graphicsLayer {
                scaleX = 1f / zoom.scale
                scaleY = 1f / zoom.scale
                transformOrigin = TransformOrigin(0.5f, ringY / MARK_HEIGHT)
            }
            .clickable(remember { MutableInteractionSource() }, indication = null) { onMark(index) }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                selected = chosen
                onClick { onMark(index); true }
            },
    ) {
        val ring = if (chosen) Fam.Highlight else Fam.OnDark
        Box(
            Modifier
                .align(if (above) Alignment.BottomCenter else Alignment.TopCenter)
                .size(RING)
                .border(1.5.dp, MarkShade, CircleShape)
                .padding(1.5.dp)
                .border(if (chosen) 4.dp else 2.5.dp, ring, CircleShape),
        )
        FaceNumber(index + 1, mark.named, Modifier.align(if (above) Alignment.TopCenter else Alignment.BottomCenter), chosen)
    }
}

/** The number of a face, on the photo and in the lists: filled once it has an answer. Its size follows the photo, not the text of the phone. */
@Composable
fun FaceNumber(number: Int, filled: Boolean, modifier: Modifier = Modifier, chosen: Boolean = false) {
    val background = when {
        chosen -> Fam.Highlight
        filled -> GlassColors.Brown
        else -> Fam.Surface
    }
    val text = with(LocalDensity.current) { NUMBER_TEXT.toSp() }
    Box(
        modifier.size(NUMBER).background(background, CircleShape).border(2.dp, GlassColors.Brown, CircleShape).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(
            number.toString(),
            color = if (filled && !chosen) Fam.OnDark else GlassColors.Brown,
            fontWeight = FontWeight.ExtraBold,
            fontSize = text,
            lineHeight = text,
            maxLines = 1,
        )
    }
}

internal const val FACE_PHOTO_TAG = "facePhoto"

private val RING = 48.dp
private val NUMBER = 30.dp
private val NUMBER_TEXT = 15.dp

/** The ring, then the number half on its edge. */
private val MARK_HEIGHT = 72.dp
private val MarkShade = Fam.PhotoShade.copy(alpha = 0.6f)

/** A mark lower than [LOW] is under a name at the bottom, one higher than [HIGH] under a name at the top. */
private const val LOW = 0.7
private const val HIGH = 0.25
private const val DEFAULT_RATIO = 4f / 3f
private const val TALLEST_RATIO = 0.75f
