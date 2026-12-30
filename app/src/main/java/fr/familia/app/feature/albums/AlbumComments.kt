package fr.familia.app.feature.albums

import fr.familia.app.core.theme.Fam
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.events.album.eventAlbumFolder
import fr.familia.app.feature.events.comments.CommentsSection
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.canRemoveGazetteComment
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/*
 * Les commentaires dans les albums (spec Albums v2, « Commentaires dans les albums », maquette
 * écrans 2 et 6): UN SEUL fil par carte de la gazette, jamais une copie. Une photo a celui de sa
 * publication (« post:p1 ») ou le sien (« photo:events:e1:m1_3 »). Un album d'événement ou de
 * voyage a ceux des cartes « Nouvelles photos » de la gazette, une par jour d'ajout
 * (« album:events:e1:2026-11-21 »): ce qui s'écrit sous l'album se lit sous la carte, et inversement.
 */

/** One thread of comments, and the day of its card in the gazette (null: the thread of a photo). */
data class CommentThread(val threadId: String, val day: LocalDate? = null)

/** The folder of the photos of an event or a trip; null for Moments and an album made by hand. */
fun albumFolder(album: IndexedAlbum): String? = when (album.kind) {
    AlbumKind.Event -> eventAlbumFolder(album.refId)
    AlbumKind.Trip -> tripAlbumFolder(album.refId)
    AlbumKind.Moments, AlbumKind.WhoIsIt, AlbumKind.Custom -> null
}

/**
 * The threads of the gazette cards of [folder] (AlbumFeedCard: one per day of Paris on which
 * photos were added), the newest day first. A comment written under the album goes to the first.
 */
fun albumCommentThreads(folder: String, photos: List<AlbumPhoto>): List<CommentThread> =
    photos.mapNotNull { it.createdAt?.atZone(FAMILY_ZONE)?.toLocalDate() }
        .distinct()
        .sortedDescending()
        .map { day -> CommentThread(gazetteThreadId("album:$folder:$day"), day) }

/** The count of all [threads], and their latest 2 comments, the newest first. */
fun mergedComments(threads: List<GazetteThread>): Pair<Int, List<GazetteLastComment>> =
    threads.sumOf { it.commentCount } to
        threads.flatMap { it.last }.sortedByDescending { it.at }.take(2).reversed()

/**
 * « 💬 Commentaires · N » after the grid of an event or a trip (maquette écran 2): the 2 latest,
 * « Voir les N commentaires › », and « Écrire un commentaire… », which opens them all.
 */
@Composable
fun AlbumCommentsCard(threads: List<CommentThread>, env: FeedSocialEnv, onOpen: () -> Unit) {
    val flow: Flow<List<GazetteThread>> = remember(threads, env.threads) {
        if (threads.isEmpty()) {
            flowOf(emptyList())
        } else {
            combine(threads.map { thread -> env.threads.observe(thread.threadId).catch { emit(GazetteThread()) } }) { it.toList() }
        }
    }
    val read by flow.collectAsStateWithLifecycle(initialValue = emptyList())
    val (count, last) = mergedComments(read)
    GlassInk {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).creamGlass(20.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                "💬 " + stringResource(R.string.album_comments_title, count).uppercase(java.util.Locale.FRANCE),
                color = GlassColors.Soft,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.bodySmall,
                letterSpacing = 0.6.sp,
                modifier = Modifier.semantics { heading() },
            )
            last.forEach { comment ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(comment.authorName, color = GlassColors.Brown, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
                    Text(comment.text, color = GlassColors.Brown, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            if (count > last.size) {
                Text(
                    pluralStringResource(R.plurals.album_comments_all, count, count) + " ›",
                    color = GlassColors.Orange,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable(role = Role.Button, onClick = onOpen)
                        .padding(vertical = 16.dp),
                )
            }
            if (!env.readOnly) {
                // Looks like the field of the maquette; a touch opens the sheet, where one writes.
                Text(
                    stringResource(R.string.album_comments_write),
                    color = GlassColors.Soft,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(FamRadius.CardShape)
                        .background(Fam.Surface)
                        .border(1.5.dp, GlassColors.Line, FamRadius.CardShape)
                        .clickable(role = Role.Button, onClick = onOpen)
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                )
            } else if (count == 0) {
                Text(stringResource(R.string.feed_detail_no_comment), color = GlassColors.Soft, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/**
 * « 💬 Commentaires · N » in a sheet (maquette écran 6), the same as in the gazette: its height
 * follows the comments up to about 60 % of the screen, so the photo stays seen above. Several
 * cards (an album whose photos came on several days): each one under its day, newest first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumCommentsSheet(threads: List<CommentThread>, env: FeedSocialEnv, onClose: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.6f).dp
    ModalBottomSheet(onDismissRequest = onClose, sheetState = sheet, containerColor = GlassColors.Cream) {
        GlassInk {
            Column(Modifier.heightIn(max = maxHeight).navigationBarsPadding().imePadding().padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "💬 " + stringResource(R.string.album_comments_sheet),
                            fontWeight = FontWeight.ExtraBold,
                            style = MaterialTheme.typography.titleLarge,
                            color = GlassColors.Brown,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(stringResource(R.string.album_comments_same), color = GlassColors.Soft, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.album_sheet_close))
                    }
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
                ) {
                    threads.forEach { thread ->
                        if (threads.size > 1 && thread.day != null) {
                            Text(
                                stringResource(R.string.album_comments_day, frenchDate(thread.day, "d MMMM")),
                                color = GlassColors.Brown,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.semantics { heading() },
                            )
                        }
                        CommentsSection(
                            repository = env.comments,
                            container = env.container,
                            currentMember = env.me,
                            key = "album-comments-${thread.threadId}",
                            parentId = thread.threadId,
                            readOnly = env.readOnly,
                            canRemove = ::canRemoveGazetteComment,
                            // No notice of the comments of the gazette yet: nothing to mute, as in the gazette.
                            canMute = false,
                        )
                    }
                }
            }
        }
    }
}
