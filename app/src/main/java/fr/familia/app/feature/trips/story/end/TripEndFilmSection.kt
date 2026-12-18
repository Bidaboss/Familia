package fr.familia.app.feature.trips.story.end

import fr.familia.app.core.ui.SideBySide
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.album.FilmState
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.TripEndFilm
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.data.currentDayFlow
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.share.FilmDownloadLine
import fr.familia.app.core.share.FilmSource
import fr.familia.app.core.share.galleryFilmName
import fr.familia.app.core.share.playVideo
import fr.familia.app.core.share.playVideoUrl
import fr.familia.app.core.share.rememberFilmDownload
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.feature.trips.photos.FilmAiSheet
import fr.familia.app.feature.trips.photos.TripFilmPlan
import fr.familia.app.feature.trips.photos.rememberTripAlbum
import fr.familia.app.feature.trips.photos.writeTitleCard
import fr.familia.app.feature.trips.word.filmDurationText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius

/**
 * La fin du voyage (récit 142, écran F des maquettes figées): « Le film du voyage » made of all the
 * stories, then « Les stories » to watch again. Shown once the trip is over and its stories hold
 * at least 2 elements; nothing otherwise. The creator of the trip publishes the film in the gazette;
 * « Télécharger » and « Vrai film avec une IA » are for everyone who follows the trip.
 */
@Composable
fun TripEndFilmSection(
    container: AppContainer?,
    trip: Trip,
    me: Member,
    /** Opens the viewer of a story (lot 3); null shows the covers without a touch. */
    onOpenStory: ((LocalDate) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tripId = trip.id
    val album = rememberTripAlbum(container, me, tripId)
    val albumState by album.uiState.collectAsStateWithLifecycle()
    val stories by remember(container, tripId) {
        container?.tripStoryRepository?.observe(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } ?: flowOf(emptyList())
    }.collectAsStateWithLifecycle(emptyList())
    val published by remember(container, tripId) {
        container?.tripEndFilmRepository?.observe(tripId)?.catch { e -> if (e is CancellationException) throw e else emit(null) } ?: flowOf(null)
    }.collectAsStateWithLifecycle(null)
    val family by remember(container) {
        container?.memberRepository?.observeFamily()?.catch { e -> if (e is CancellationException) throw e else emit(Family(emptyList(), emptyList())) }
            ?: flowOf(Family(emptyList(), emptyList()))
    }.collectAsStateWithLifecycle(Family(emptyList(), emptyList()))
    val today by remember { currentDayFlow() }.collectAsStateWithLifecycle(familyToday())
    val over = isTripOver(trip, today)
    // DESIGN-2 (récit 151): the day after the return, the whole route of the traces shared, above the film.
    val shared = fr.familia.app.feature.trips.trace.rememberSharedTraces(container.takeIf { over }, tripId, day = null)
    if (!over) return
    val byId = remember(albumState.photos) { albumState.photos.associateBy { it.id } }
    val faces = remember(family) { family.members.associateBy { it.id } }
    val plan = remember(trip, stories, byId) { storyFilmPlan(trip, stories, byId) }
    if (plan == null) {
        fr.familia.app.feature.trips.trace.TripRouteCard(shared, trip.participantIds, { faces[it] }, modifier)
        return
    }

    val context = LocalContext.current
    val filmsDir = File(context.cacheDir, "films")
    val appContext = context.applicationContext
    val viewModel: TripEndFilmViewModel = viewModel(
        key = "trip-end-film-$tripId",
        factory = viewModelFactory {
            initializer {
                TripEndFilmViewModel(container?.photoStorage, container?.filmMaker, container?.tripEndFilmRepository, tripId, filmsDir) { title, dir ->
                    writeTitleCard(appContext, title, dir)
                }
            }
        },
    )
    val film by viewModel.filmState.collectAsStateWithLifecycle()
    val publishing by viewModel.publishState.collectAsStateWithLifecycle()
    LaunchedEffect(plan) { viewModel.keepFor(plan) }
    val aiSubject = remember(trip, stories, byId) { storyAiSubject(trip, stories, byId) }
    var aiOpen by rememberSaveable { mutableStateOf(false) }
    if (aiOpen) FilmAiSheet(aiSubject, container?.photoStorage) { aiOpen = false }
    val contributors = remember(stories) { storyContributors(stories) }.mapNotNull { faces[it] }
    val canPublish = viewModel.canPublish && canPublishEndFilm(trip, me.id, today, published != null)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        fr.familia.app.feature.trips.trace.TripRouteCard(shared, trip.participantIds, { faces[it] })
        EndFilmCard(
            plan = plan,
            film = film,
            published = published,
            publishing = publishing,
            contributors = contributors,
            canPublish = canPublish,
            downloadName = galleryFilmName("voyage", trip.title),
            playPublished = { f -> container?.tripEndFilmRepository?.playUrl(tripId, f) },
            onMake = { viewModel.make(plan) },
            onCancel = viewModel::cancel,
            onPublish = { viewModel.publish(me, plan) },
            onAiFilm = { aiOpen = true },
        )
        StoriesStrip(stories, byId.let { photos -> { story: TripStory -> storyElements(tripId, story, photos).firstOrNull() } }, onOpenStory)
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(FamRadius.LargeShape).background(Color.White).padding(horizontal = 12.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text.uppercase(),
        color = Label,
        fontSize = FamSize.Note,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = 0.84.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** « 🎬 Le film du voyage » (écran F): the cover, the faces, « Publier », « Télécharger » and the IA. */
@Composable
private fun EndFilmCard(
    plan: TripFilmPlan,
    film: FilmState,
    published: TripEndFilm?,
    publishing: EndFilmPublish,
    contributors: List<Member>,
    canPublish: Boolean,
    downloadName: String,
    playPublished: suspend (TripEndFilm) -> String?,
    onMake: () -> Unit,
    onCancel: () -> Unit,
    onPublish: () -> Unit,
    onAiFilm: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val download = rememberFilmDownload()
    var playWhenReady by rememberSaveable { mutableStateOf(false) }
    var saveWhenReady by rememberSaveable { mutableStateOf(false) }
    var noPlayer by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(film) {
        val ready = film as? FilmState.Ready
        if (ready != null && playWhenReady) {
            playWhenReady = false
            noPlayer = !playVideo(context, File(ready.path))
        }
        if (ready != null && saveWhenReady) {
            saveWhenReady = false
            download?.download(FilmSource.Local(File(ready.path), downloadName))
        }
        if (film is FilmState.Failed) {
            playWhenReady = false
            saveWhenReady = false
        }
    }
    val stories = plan.storyCount()
    val line = stringResource(
        R.string.story_end_film_line,
        filmDurationText(published?.seconds?.toDouble() ?: plan.seconds),
        pluralStringResource(R.plurals.story_end_film_stories, published?.storyCount ?: stories, published?.storyCount ?: stories),
    )
    SectionCard {
        SectionTitle(stringResource(R.string.story_end_film_title))
        // The cover: 180 dp, the first image of the film, a white ▶ in the middle (écran F).
        Box(
            Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(FamRadius.CardShape)
                .background(CoverDark)
                .clickable(role = Role.Button, enabled = film != FilmState.Making) {
                    val f = published
                    if (f != null) {
                        scope.launch { noPlayer = playPublished(f)?.let { !playVideoUrl(context, it) } ?: true }
                    } else {
                        val ready = film as? FilmState.Ready
                        if (ready != null) noPlayer = !playVideo(context, File(ready.path)) else { playWhenReady = true; onMake() }
                    }
                }
                .semantics(mergeDescendants = true) { },
        ) {
            plan.coverPath()?.let { StorageImage(it, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop) }
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))))
            Box(Modifier.align(Alignment.Center).size(54.dp).background(Color.White, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Ink, modifier = Modifier.size(30.dp))
            }
            Column(Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) {
                Text(stringResource(R.string.story_end_film_watch), color = Color.White, fontSize = FamSize.Text, fontWeight = FontWeight.Black)
                Text(line, color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
            }
        }
        if (film == FilmState.Making || publishing == EndFilmPublish.Working) {
            Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    stringResource(if (publishing == EndFilmPublish.Working) R.string.story_end_film_publishing else R.string.album_film_making),
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(Modifier.fillMaxWidth())
                TextButton(onClick = { playWhenReady = false; saveWhenReady = false; onCancel() }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.album_film_cancel))
                }
            }
        }
        // The faces of those who added to the stories, then how many they are.
        if (contributors.isNotEmpty()) {
            Row(Modifier.padding(start = 2.dp, top = 10.dp, end = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    contributors.take(MAX_FACES).forEach { MemberAvatar(it, size = 28.dp) }
                }
                Text(
                    pluralStringResource(R.plurals.story_end_film_travellers, contributors.size, contributors.size),
                    color = Muted,
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        when {
            canPublish -> Button(
                onClick = onPublish,
                enabled = publishing != EndFilmPublish.Working && film != FilmState.Making,
                shape = FamRadius.Circle,
                colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).heightIn(min = 56.dp),
            ) {
                Text(stringResource(R.string.story_end_film_publish), fontSize = FamSize.Text, fontWeight = FontWeight.Black)
            }
            published != null -> Text(
                stringResource(R.string.story_end_film_published, published.authorName),
                color = Muted,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(start = 2.dp, top = 10.dp),
            )
        }
        when (val p = publishing) {
            is EndFilmPublish.Done -> Text(
                stringResource(if (p.alreadyThere) R.string.story_end_film_already else R.string.story_end_film_done),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp),
            )
            is EndFilmPublish.Failed -> Text(
                stringResource(if (p.tooBig) R.string.story_end_film_too_big else R.string.story_end_film_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 6.dp),
            )
            else -> Unit
        }
        if (film == FilmState.Failed) {
            Text(stringResource(R.string.album_film_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
        }
        if (noPlayer) {
            Text(stringResource(R.string.album_film_no_player), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
        }
        // One under the other in large text (AUDIT-25, SideBySide).
        SideBySide(Modifier.fillMaxWidth().padding(top = 8.dp)) { item ->
            if (download != null) {
                LightButton(stringResource(R.string.story_end_film_download), item) {
                    val f = published
                    val ready = film as? FilmState.Ready
                    when {
                        f != null -> download.download(FilmSource.Published({ playPublished(f) }, downloadName))
                        ready != null -> download.download(FilmSource.Local(File(ready.path), downloadName))
                        else -> { saveWhenReady = true; onMake() }
                    }
                }
            }
            LightButton(stringResource(R.string.story_end_film_ai), item, onClick = onAiFilm)
        }
        FilmDownloadLine(download)
    }
}

/** The white buttons with the sand border of the maquettes (.btnl): 48 dp seen in a touch of 56. */
@Composable
private fun LightButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = FamRadius.LargeShape,
        border = BorderStroke(1.5.dp, Sand),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Ink),
        modifier = modifier.heightIn(min = 56.dp).padding(vertical = 4.dp),
    ) {
        Text(text, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, lineHeight = 18.sp)
    }
}

/** « 📖 Les stories »: a cover of 62 × 84 dp a day, the first day first. */
@Composable
private fun StoriesStrip(stories: List<TripStory>, coverOf: (TripStory) -> StoryElement?, onOpen: ((LocalDate) -> Unit)?) {
    val days = stories.sortedBy { it.day }.mapNotNull { s -> coverOf(s)?.let { s to it } }
    if (days.isEmpty()) return
    SectionCard {
        SectionTitle(stringResource(R.string.story_end_stories_title))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            days.forEach { (story, cover) ->
                val path = when (cover) {
                    is StoryElement.Photo -> cover.photo.thumbnailPath
                    is StoryElement.Video -> cover.thumbnailPath
                }
                val label = stringResource(R.string.story_end_story_open, storyDayLabel(story.day))
                Box(
                    Modifier
                        .width(62.dp)
                        .height(84.dp)
                        .clip(FamRadius.SmallShape)
                        .background(CoverDark)
                        .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClickLabel = label) { onOpen(story.day) } else Modifier)
                        .semantics(mergeDescendants = true) { },
                ) {
                    StorageImage(path, contentDescription = label, modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                }
            }
        }
        if (onOpen != null) {
            Text(stringResource(R.string.story_end_stories_hint), color = Label, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

/** At most this many faces in the row; the count says the rest. */
private const val MAX_FACES = 5

/** The colors of the maquettes (story-journee-FIGE-v1, écran F). */
private val Ink = Fam.Ink
private val Label = Fam.InkSoft
private val Muted = Fam.InkSoft
private val Sand = Color(0xFFCBBBA6)
private val CoverDark = Fam.Ink
