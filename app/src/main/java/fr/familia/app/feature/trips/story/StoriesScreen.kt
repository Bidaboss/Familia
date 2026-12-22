package fr.familia.app.feature.trips.story

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.keepPhotoAccess
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.SideBySide
import fr.familia.app.core.ui.UndoQueue
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.video.AndroidVideoPublisher
import fr.familia.app.core.viewas.ViewAsContainer
import fr.familia.app.feature.trips.TripPage
import fr.familia.app.feature.trips.detail.TripDays
import fr.familia.app.feature.trips.detail.TripDetailUiState
import fr.familia.app.feature.trips.detail.TripDetailViewModel
import fr.familia.app.feature.trips.detail.TripNotLoaded
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.detail.placeName
import fr.familia.app.feature.trips.photos.rememberTripAlbum
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import fr.familia.app.feature.trips.story.end.TripEndFilmSection
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private val Soft = Fam.InkSoft
private val Orange = Fam.Accent
private val TodayCream = Color(0xFFFFF4E8)
private val PastCard = Color(0xFFF3F8FB)
private val ComingCard = Color(0xFFE9F1F5)

/**
 * « Stories » of a trip (récit 142, maquette d'accès écran C): one card per day, the most recent at
 * the top; today with « Partager ma story » or « Ajouter mes photos » for those who go; the days
 * before with ▶; the days to come greyed. [share]: « Ma story » opens at once (from the page).
 * [viewer] plays a story (the visionneuse of the gazette); null: no ▶ yet.
 */
@Composable
fun TripStoriesRoute(
    container: AppContainer?,
    currentMember: Member,
    tripId: String,
    share: Boolean,
    onBack: () -> Unit,
    viewer: (@Composable (TripStory, onClose: () -> Unit) -> Unit)? = null,
) {
    val context = LocalContext.current
    val detail: TripDetailViewModel = viewModel(
        key = "trip-stories-$tripId",
        factory = viewModelFactory { initializer { TripDetailViewModel(container?.tripRepository, container?.memberRepository, currentMember.id, tripId) } },
    )
    val state by detail.uiState.collectAsStateWithLifecycle()
    val repository = container?.tripStoryRepository
    val stories by remember(repository, tripId) { repository?.observe(tripId) ?: flowOf(emptyList()) }.collectAsState(initial = emptyList())
    val album = rememberTripAlbum(container, currentMember, tripId)
    val photos by album.uiState.collectAsStateWithLifecycle()
    val shareModel: StoryShareViewModel = viewModel(
        key = "trip-story-share-$tripId",
        factory = viewModelFactory {
            initializer {
                StoryShareViewModel(
                    stories = repository,
                    videos = repository?.takeIf { container !is ViewAsContainer }?.let { AndroidVideoPublisher(context.applicationContext, container?.openFamilyId) },
                    tripId = tripId,
                    me = currentMember,
                )
            }
        },
    )
    val shareState by shareModel.uiState.collectAsStateWithLifecycle()
    var sharing by rememberSaveable(tripId) { mutableStateOf(share) }
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    // VOB-13: an element taken out goes from the screen at once, from the story once « Annuler » is no longer offered.
    val takenOut = remember(tripId) { UndoQueue<StoryPart>(scope, onFailure = { failed = true }) }
    val gone = remember(tripId) { mutableStateListOf<StoryPart>() }
    DisposableEffect(takenOut) { onDispose { takenOut.flush() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxOf(2, minOf(photos.placesLeft, 10)))) { uris ->
        val (videos, images) = uris.partition { isVideo(context, it) }
        if (images.isNotEmpty()) {
            keepPhotoAccess(context, images)
            album.addPhotos(images.map { it.toString() })
        }
        videos.firstOrNull()?.let { shareModel.addVideo(it.toString()) }
    }

    val success = state as? TripDetailUiState.Success
    if (success == null) {
        TripPage(title = stringResource(R.string.stories_title), onBack = onBack) { TripNotLoaded(state, detail::retry, onBack) }
        return
    }
    val trip = success.trip
    val today = success.today
    val todayStory = stories.firstOrNull { it.day == today }
    val zone = remember { ZoneId.systemDefault() }
    val mine = remember(photos.photos, today) { StoryDay.myPhotosOf(photos.photos, currentMember.id, today, zone) }
    val offered = remember(mine, todayStory) { StoryDay.offered(mine, todayStory, currentMember.id) }
    LaunchedEffect(shareState.done) {
        if (shareState.done != null) {
            sharing = false
            shareModel.reset()
        }
    }
    var playing by remember { mutableStateOf<TripStory?>(null) }
    playing?.let { story -> viewer?.invoke(story) { playing = null } }

    StoriesScreen(
        trip = trip,
        steps = success.steps,
        today = today,
        stories = remember(stories, gone.toList()) { stories.map { withoutParts(it, currentMember.id, gone) } },
        meId = currentMember.id,
        isParticipant = success.isParticipant,
        onShare = { sharing = true }.takeIf { success.isParticipant && repository != null },
        onPlay = viewer?.let { { story: TripStory -> playing = story } },
        onRemoveMine = { story, photoIds, videoIds ->
            val part = StoryPart(story.day, photoIds, videoIds)
            failed = false
            gone += part
            takenOut.start(part) {
                try {
                    repository?.remove(tripId, story.day, currentMember.id, photoIds, videoIds)
                } catch (e: Exception) {
                    gone -= part
                    throw e
                }
            }
            AppMessages.say(context.getString(R.string.stories_removed_mine), context.getString(R.string.action_cancel)) {
                if (takenOut.undo(part)) gone -= part
            }
        },
        onCaption = { story, text ->
            scope.launch { failed = runCatching { repository?.setCaption(tripId, story.day, text) }.isFailure }
        },
        onRemoveAll = { story ->
            scope.launch { failed = runCatching { repository?.delete(tripId, story.day) }.isFailure }
        },
        failed = failed,
        onBack = onBack,
        // La fin du voyage (écran F): the film of the trip and its stories, at the top once the trip is over.
        top = {
            TripEndFilmSection(
                container,
                trip,
                currentMember,
                onOpenStory = viewer?.let { { day: LocalDate -> playing = stories.firstOrNull { it.day == day } } },
            )
        },
    )
    if (sharing && success.isParticipant && StoryDay.isDuring(trip, today)) {
        StoryShareSheet(
            content = StoryShareContent(
                creating = todayStory == null,
                subtitle = stringResource(R.string.story_share_subtitle, trip.title, StoryDay.dayNumber(trip, today), frenchDate(today, "d MMMM")),
                offered = offered,
                already = todayStory?.size ?: 0,
                followers = success.followers,
                sending = photos.sending,
                onFromPhone = {
                    picker.launch(PickVisualMediaRequest(if (shareModel.canAddVideos) ActivityResultContracts.PickVisualMedia.ImageAndVideo else ActivityResultContracts.PickVisualMedia.ImageOnly))
                }.takeIf { photos.canAdd && (photos.placesLeft > 0 || shareModel.canAddVideos) },
            ),
            state = shareState,
            viewModel = shareModel,
            onPublish = { shareModel.share(today, offered.map { it.id }, todayStory) },
            onDismiss = { sharing = false },
        )
    }
}

/** What the member just took out of the story of [day]. */
internal data class StoryPart(val day: LocalDate, val photoIds: Set<String>, val videoIds: Set<String>)

/** Pure rule (VOB-13): [story] as it shows once the [parts] of its day are taken out. */
internal fun withoutParts(story: TripStory, meId: String, parts: List<StoryPart>): TripStory {
    val ofDay = parts.filter { it.day == story.day }
    if (ofDay.isEmpty()) return story
    val entries = fr.familia.app.core.data.TripStories.withRemoved(
        story.entries, meId, ofDay.flatMap { it.photoIds }.toSet(), ofDay.flatMap { it.videoIds }.toSet(),
    )
    return story.copy(entries = entries)
}

private fun isVideo(context: Context, uri: Uri): Boolean = context.contentResolver.getType(uri)?.startsWith("video/") == true

/** Stateless: the cards of « Stories ». */
@Composable
fun StoriesScreen(
    trip: Trip,
    steps: List<TripStep>,
    today: LocalDate,
    stories: List<TripStory>,
    meId: String,
    isParticipant: Boolean,
    onShare: (() -> Unit)?,
    onPlay: ((TripStory) -> Unit)?,
    onRemoveMine: (TripStory, photoIds: Set<String>, videoIds: Set<String>) -> Unit,
    onCaption: (TripStory, String) -> Unit,
    onRemoveAll: (TripStory) -> Unit,
    failed: Boolean,
    onBack: () -> Unit,
    /** Shown above the days: the end of the trip (its film) once it is over. */
    top: (@Composable () -> Unit)? = null,
) {
    val rows = remember(trip, today, stories) { StoryDay.rows(trip, today, stories) }
    val days = remember(trip.startDate, trip.endDate) { TripDays.of(trip) }
    val begun = StoryDay.daysBegun(trip, today)
    val subtitle = pluralStringResource(R.plurals.stories_subtitle, stories.size, trip.title, stories.size, begun)
    val folder = tripAlbumFolder(trip.id)
    TripPage(title = stringResource(R.string.stories_title), subtitle = subtitle, onBack = onBack) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (top != null) item(key = "end") { top() }
            if (failed) item(key = "failed") { Text(stringResource(R.string.stories_failed), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Fam.Danger) }
            if (rows.none { it !is StoryDay.Row.Coming }) {
                item(key = "none") { Text(stringResource(R.string.stories_none), fontSize = FamSize.Text, fontWeight = FontWeight.Bold, color = Soft, modifier = Modifier.padding(4.dp)) }
            }
            items(rows, key = { it.day.toString() }) { row ->
                val place = dayPlace(steps, row.day, days)
                when (row) {
                    is StoryDay.Row.Today -> TodayCard(trip, row, place, folder, meId, isParticipant, onShare, onPlay, onRemoveMine, onCaption, onRemoveAll)
                    is StoryDay.Row.Past -> PastCard(trip, row.story, place, folder, onPlay)
                    is StoryDay.Row.Coming -> ComingCard(trip, row.day)
                }
            }
        }
    }
}

/** The name of the place of [day]: its first destination. */
private fun dayPlace(steps: List<TripStep>, day: LocalDate, days: List<LocalDate>): String? =
    if (days.isEmpty()) null else TripDays.stepsOf(steps, day, days).firstOrNull()?.let(::placeName)

@Composable
private fun TodayCard(
    trip: Trip,
    row: StoryDay.Row.Today,
    place: String?,
    folder: String,
    meId: String,
    isParticipant: Boolean,
    onShare: (() -> Unit)?,
    onPlay: ((TripStory) -> Unit)?,
    onRemoveMine: (TripStory, Set<String>, Set<String>) -> Unit,
    onCaption: (TripStory, String) -> Unit,
    onRemoveAll: (TripStory) -> Unit,
) {
    val story = row.story
    Column(
        Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(TodayCream).border(2.dp, Orange, FamRadius.LargeShape).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(story?.let { StoryDay.coverPath(folder, trip.id, it) })
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(stringResource(R.string.stories_today, StoryDay.dayNumber(trip, row.day)), fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                val elements = story?.let { pluralStringResource(R.plurals.stories_elements, it.size, it.size) } ?: stringResource(R.string.stories_today_empty)
                Text(place?.let { stringResource(R.string.stories_place_elements, it, elements) } ?: elements, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft)
                if (story != null) Text(StoryDay.contributors(story).joinToString(", "), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (story != null && story.authorId == meId) CreatorMenu(story, onCaption, onRemoveAll)
        }
        // One under the other in large text (AUDIT-25, SideBySide).
        SideBySide { item ->
            if (story != null && onPlay != null) DarkButton(stringResource(R.string.stories_see), item, light = true) { onPlay(story) }
            if (isParticipant && onShare != null) {
                DarkButton(stringResource(if (story == null) R.string.story_share_mine else R.string.story_add_mine), item, onClick = onShare)
            }
        }
        val mine = story?.entries?.get(meId)
        if (story != null && mine != null) {
            Text(
                stringResource(R.string.stories_mine_title) + " · " + pluralStringResource(R.plurals.stories_mine_count, mine.size, mine.size),
                fontSize = FamSize.Note,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 4.dp).semantics { heading() },
            )
            val remove = stringResource(R.string.stories_remove_mine)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                mine.photoIds.take(5).forEach { id ->
                    MineTile(StoryDay.thumbnailOf(folder, id), remove) { onRemoveMine(story, setOf(id), emptySet()) }
                }
                mine.videos.take((5 - mine.photoIds.size).coerceAtLeast(0)).forEach { video ->
                    MineTile(fr.familia.app.core.data.TripStories.thumbnailPath(trip.id, meId, video.id), remove) { onRemoveMine(story, emptySet(), setOf(video.id)) }
                }
            }
            Text(stringResource(R.string.stories_mine_hint), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft)
        }
    }
}

/** « ✎ Modifier la légende » and « Retirer toute la story », for its creator. */
@Composable
private fun CreatorMenu(story: TripStory, onCaption: (TripStory, String) -> Unit, onRemoveAll: (TripStory) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.stories_menu), tint = TripPathColors.Ink)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.stories_edit_caption), fontWeight = FontWeight.ExtraBold) },
                onClick = { open = false; editing = story.caption },
                modifier = Modifier.heightIn(min = 56.dp),
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.stories_remove_all), fontWeight = FontWeight.ExtraBold, color = Fam.Danger) },
                onClick = { open = false; confirm = true },
                modifier = Modifier.heightIn(min = 56.dp),
            )
        }
    }
    editing?.let { text ->
        FamConfirmDialog(
            title = stringResource(R.string.stories_caption_title),
            confirm = stringResource(R.string.stories_caption_save),
            onConfirm = { onCaption(story, text); editing = null },
            onDismiss = { editing = null },
            content = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { editing = it.take(fr.familia.app.core.data.TripStories.MAX_CAPTION) },
                    minLines = 4,
                    supportingText = { Text("${text.length} / ${fr.familia.app.core.data.TripStories.MAX_CAPTION}") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
        )
    }
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.stories_remove_all_title),
            body = stringResource(R.string.stories_remove_all_body),
            confirm = stringResource(R.string.dialog_remove_story),
            danger = true,
            onConfirm = { onRemoveAll(story); confirm = false },
            onDismiss = { confirm = false },
        )
    }
}

/** One of my elements, its ✕ in red at the corner: the whole tile takes it out (56 dp). */
@Composable
private fun MineTile(path: String?, label: String, onRemove: () -> Unit) {
    Box(Modifier.size(56.dp).clip(FamRadius.SmallShape).clickable(role = Role.Button, onClickLabel = label, onClick = onRemove)) {
        if (path != null) StorageImage(path = path, contentDescription = label, modifier = Modifier.fillMaxSize())
        Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(18.dp).clip(CircleShape).background(Fam.Danger), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
        }
    }
}

@Composable
private fun PastCard(trip: Trip, story: TripStory, place: String?, folder: String, onPlay: ((TripStory) -> Unit)?) {
    val day = frenchDate(story.day, "EEE d MMMM").replaceFirstChar { it.titlecase(java.util.Locale.FRANCE) }
    val elements = pluralStringResource(R.plurals.stories_elements, story.size, story.size)
    val play = stringResource(R.string.stories_play, day)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(FamRadius.LargeShape)
            .background(PastCard)
            .then(if (onPlay != null) Modifier.clickable(role = Role.Button, onClickLabel = play) { onPlay(story) } else Modifier)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(StoryDay.coverPath(folder, trip.id, story))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(stringResource(R.string.stories_day, day, StoryDay.dayNumber(trip, story.day)), fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            Text(place?.let { stringResource(R.string.stories_place_elements, it, elements) } ?: elements, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft)
            Text(StoryDay.contributors(story).joinToString(", "), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onPlay != null) Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = TripPathColors.Ink, modifier = Modifier.size(32.dp))
    }
}

@Composable
private fun ComingCard(trip: Trip, day: LocalDate) {
    val label = frenchDate(day, "EEE d MMMM").replaceFirstChar { it.titlecase(java.util.Locale.FRANCE) }
    Row(
        // AUDIT-29 (VOB-11): the texts at full ink (5,9:1, 2,6:1 under the old 60 % opacity); only the image says « à venir ».
        Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(ComingCard).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 76.dp, height = 92.dp).clip(FamRadius.CardShape).background(Color.White.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
            Text("🌅", fontSize = FamSize.Large, modifier = Modifier.alpha(0.6f))
        }
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(stringResource(R.string.stories_day, label, StoryDay.dayNumber(trip, day)), fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = Soft)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Outlined.Schedule, contentDescription = null, tint = Soft, modifier = Modifier.size(16.dp))
                Text(stringResource(R.string.stories_coming), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = Soft)
            }
        }
    }
}

/** The cover of a story, 76 × 92 dp. */
@Composable
private fun Cover(path: String?) {
    Box(Modifier.size(width = 76.dp, height = 92.dp).clip(FamRadius.CardShape).background(Color.White)) {
        if (path != null) StorageImage(path = path, contentDescription = null, modifier = Modifier.fillMaxSize())
        else Text("📷", fontSize = FamSize.Large, modifier = Modifier.align(Alignment.Center))
    }
}

/** The dark pill of the trips, 56 dp; [light]: white with a dark edge (« ▶ Voir »). */
@Composable
internal fun DarkButton(text: String, modifier: Modifier = Modifier, light: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 56.dp)
            .clip(FamRadius.Circle)
            .background(if (light) Color.White else Fam.Ink)
            .then(if (light) Modifier.border(1.5.dp, Fam.Ink, FamRadius.Circle) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, color = if (light) Fam.Ink else Color.White, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
