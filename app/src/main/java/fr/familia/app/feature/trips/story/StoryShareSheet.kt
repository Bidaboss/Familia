package fr.familia.app.feature.trips.story

import fr.familia.app.core.ui.rememberLeaveGuard
import androidx.compose.foundation.background
import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.ui.elidedStringResource
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.TripStories
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

private val Card = Color.White
private val Label = Fam.InkSoft
private val Soft = Fam.InkSoft
private val Cream = Fam.Cream
private val Dashed = Fam.Edge

/** What « Ma story » shows; the screen decides nothing on its own. */
class StoryShareContent(
    /** True for the first one of the day (écran B): the word is asked. False: « Ajouter mes photos » (écran E). */
    val creating: Boolean,
    val subtitle: String,
    /** The photos of the day offered (not in the story yet), ticked unless touched. */
    val offered: List<AlbumPhoto>,
    /** How many elements the story already holds. */
    val already: Int,
    val followers: Int,
    /** Photos of this phone still on their way to the album. */
    val sending: Int,
    /** « Du téléphone »: null when no photo nor video can be added. */
    val onFromPhone: (() -> Unit)?,
)

/**
 * « Ma story » (récit 142, maquette écrans B et E): the photos and videos of the day, all ticked, a
 * touch takes one out; « Du téléphone » adds more (into the album too); the word of the day for the
 * first one only; who sees it; « Publier ma story ». Full screen over the trip.
 */
@Composable
fun StoryShareSheet(content: StoryShareContent, state: StoryShareUiState, viewModel: StoryShareViewModel, onPublish: () -> Unit, onDismiss: () -> Unit) {
    // VOB-107 (AUDIT-35): a word written, a photo taken out or a video added, the ✕ and Retour ask first.
    val dirty = state.caption.isNotBlank() || state.unticked.isNotEmpty() || state.videos.isNotEmpty()
    val guard = rememberLeaveGuard(
        dirty = dirty && !state.publishing,
        onLeave = { viewModel.reset(); onDismiss() },
        title = stringResource(R.string.story_discard_title),
        body = null,
        handleBack = false,
    )
    Dialog(onDismissRequest = guard::leave, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        Surface(color = TripPathColors.Sky, contentColor = TripPathColors.Ink, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = Color.White, shadowElevation = 2.dp) {
                        IconButton(onClick = guard::leave, modifier = Modifier.size(56.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.story_share_close), tint = TripPathColors.Ink)
                        }
                    }
                    Text(
                        stringResource(if (content.creating) R.string.story_share_title else R.string.story_add_title),
                        fontFamily = titleFontFamily,
                        fontSize = FamSize.Large,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 12.dp).semantics { heading() },
                    )
                }
                Text(content.subtitle, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft, modifier = Modifier.padding(horizontal = 16.dp))
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PhotosCard(content, state, viewModel)
                    if (content.creating) WordCard(state.caption, viewModel::setCaption)
                    problemText(state.problem)?.let { Text(it, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Fam.Danger) }
                }
                val photos = viewModel.chosen(content.offered.map { it.id })
                val count = photos.size + state.videos.size
                val fits = count + content.already <= TripStories.MAX_ELEMENTS && state.videos.size <= TripStories.MAX_VIDEOS
                Text(
                    pluralStringResource(R.plurals.story_share_audience, content.followers, content.followers),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                    color = Label,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
                val busy = state.publishing || state.preparing != null || content.sending > 0
                val enabled = count > 0 && fits && !busy
                Box(
                    Modifier
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(FamRadius.Circle)
                        .background(Cream)
                        .border(2.dp, TripPathColors.Ink, FamRadius.Circle)
                        .clickable(enabled = enabled, role = Role.Button, onClick = onPublish)
                        .alpha(if (enabled) 1f else 0.45f),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.publishing) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = TripPathColors.Ink, strokeWidth = 3.dp)
                    } else {
                        val label = when {
                            content.sending > 0 -> stringResource(R.string.story_share_sending)
                            state.preparing != null -> stringResource(R.string.story_share_preparing)
                            content.creating -> stringResource(R.string.story_share_publish)
                            else -> stringResource(R.string.story_share_add)
                        }
                        Text(label, fontSize = FamSize.Lead, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun problemText(problem: StoryShareProblem?): String? = when (problem) {
    null -> null
    StoryShareProblem.Failed -> stringResource(R.string.story_share_failed)
    StoryShareProblem.Full -> stringResource(R.string.story_share_full)
    StoryShareProblem.VideoTooLong -> stringResource(R.string.story_share_video_too_long)
    StoryShareProblem.VideoTooBig -> stringResource(R.string.story_share_video_too_big)
    StoryShareProblem.VideoUnreadable -> stringResource(R.string.story_share_video_unreadable)
}

/** « 📷 MES PHOTOS DU JOUR · 8 sur 10 »: three by three, a check on each, « + Du téléphone » last. */
@Composable
private fun PhotosCard(content: StoryShareContent, state: StoryShareUiState, viewModel: StoryShareViewModel) {
    val photos = viewModel.chosen(content.offered.map { it.id })
    val count = photos.size + state.videos.size + content.already
    StoryCard {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.story_share_photos).uppercase(java.util.Locale.FRANCE),
                fontSize = FamSize.Note,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = Label,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            Text(stringResource(R.string.story_share_count, count, TripStories.MAX_ELEMENTS), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = if (count > TripStories.MAX_ELEMENTS) Fam.Danger else TripPathColors.Ink)
        }
        val tiles: List<@Composable (Modifier) -> Unit> = buildList {
            content.offered.forEach { photo ->
                add { m -> PhotoTile(photo.thumbnailPath, photo.id !in state.unticked, elidedStringResource(R.string.album_photo_by, photo.authorName), m) { viewModel.toggle(photo.id) } }
            }
            state.videos.forEach { draft ->
                add { m -> VideoTile(draft, m) { viewModel.removeVideo(draft.id) } }
            }
            content.onFromPhone?.let { pick -> add { m -> FromPhoneTile(state.preparing, content.sending, m, pick) } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            tiles.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { tile -> tile(Modifier.weight(1f).aspectRatio(1f)) }
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        val hint = when {
            content.offered.isEmpty() && state.videos.isEmpty() -> stringResource(R.string.story_share_none)
            count > TripStories.MAX_ELEMENTS || state.videos.size > TripStories.MAX_VIDEOS -> stringResource(R.string.story_share_too_many, TripStories.MAX_ELEMENTS)
            else -> stringResource(R.string.story_share_hint)
        }
        Text(hint, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft, modifier = Modifier.padding(top = 8.dp))
        state.preparing?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp), color = TripPathColors.Ink) }
    }
}

/** A photo of the day: a touch takes it out of the story or puts it back. */
@Composable
private fun PhotoTile(path: String, ticked: Boolean, description: String, modifier: Modifier, onToggle: () -> Unit) {
    val on = stringResource(R.string.story_share_checked)
    val off = stringResource(R.string.story_share_unchecked)
    Box(
        modifier
            .clip(FamRadius.SmallShape)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .semantics(mergeDescendants = true) { contentDescription = description; stateDescription = if (ticked) on else off },
    ) {
        StorageImage(path = path, contentDescription = null, modifier = Modifier.fillMaxSize().alpha(if (ticked) 1f else 0.45f))
        Check(ticked, Modifier.align(Alignment.TopEnd).padding(5.dp))
    }
}

/** A video chosen « Du téléphone », « ▶ 0:18 »; a touch takes it out (it was never in the album). */
@Composable
private fun VideoTile(draft: StoryVideoDraft, modifier: Modifier, onRemove: () -> Unit) {
    val seconds = StoryDay.seconds(draft.prepared.durationMs)
    val length = "%d:%02d".format(seconds / 60, seconds % 60)
    val description = elidedStringResource(R.string.story_share_video, length)
    val on = stringResource(R.string.story_share_checked)
    Box(
        modifier
            .clip(FamRadius.SmallShape)
            .background(TripPathColors.Ink)
            .clickable(role = Role.Checkbox, onClick = onRemove)
            .semantics(mergeDescendants = true) { contentDescription = description; stateDescription = on },
    ) {
        coil.compose.AsyncImage(model = java.io.File(draft.prepared.thumbnail), contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Check(true, Modifier.align(Alignment.TopEnd).padding(5.dp))
        Text(
            "▶ $length",
            fontSize = FamSize.Note,
            fontWeight = FontWeight.ExtraBold,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(5.dp).clip(FamRadius.SmallShape).background(Color(0x99000000)).padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

@Composable
private fun Check(on: Boolean, modifier: Modifier) {
    Box(
        modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (on) TripPathColors.Ink else Color.White.copy(alpha = 0.8f))
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (on) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
    }
}

/** « + Du téléphone », dashed. */
@Composable
private fun FromPhoneTile(preparing: Float?, sending: Int, modifier: Modifier, onPick: () -> Unit) {
    val busy = preparing != null || sending > 0
    Box(
        modifier
            .clip(FamRadius.SmallShape)
            .drawBehind {
                drawRoundRect(
                    color = Dashed,
                    style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
                    cornerRadius = CornerRadius(12.dp.toPx()),
                )
            }
            .clickable(enabled = !busy, role = Role.Button, onClick = onPick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(24.dp), color = TripPathColors.Ink, strokeWidth = 3.dp)
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("+", fontSize = FamSize.Heading, fontWeight = FontWeight.Bold, color = Soft)
                Text(stringResource(R.string.story_share_from_phone), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Soft, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** « ✍️ UN MOT POUR LA FAMILLE · 163/280 »: 8 lines to see (190 dp), it grows with the text. */
@Composable
private fun WordCard(caption: String, onCaption: (String) -> Unit) {
    StoryCard {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.story_share_word).uppercase(java.util.Locale.FRANCE), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp, color = Label, modifier = Modifier.weight(1f).semantics { heading() })
            Text("${caption.length} / ${TripStories.MAX_CAPTION}", fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold)
        }
        val label = stringResource(R.string.story_share_word)
        BasicTextField(
            value = caption,
            onValueChange = onCaption,
            textStyle = TextStyle(fontSize = FamSize.Body, fontWeight = FontWeight.Bold, lineHeight = 22.sp, color = TripPathColors.Ink).inRunningFont(),
            minLines = 8,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 190.dp)
                .clip(FamRadius.CardShape)
                .border(1.5.dp, Fam.Line, FamRadius.CardShape)
                .padding(12.dp)
                .semantics { contentDescription = label },
        )
        Text(stringResource(R.string.story_share_word_hint), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
internal fun StoryCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Card).padding(12.dp), content = content)
}
