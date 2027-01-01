package fr.familia.app.feature.feed

import fr.familia.app.core.theme.FamEmoji
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.AlbumPhotoRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.data.TripStoryRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.feature.trips.detail.TripDays
import fr.familia.app.feature.trips.detail.placeName
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import fr.familia.app.feature.trips.story.STORY_PHOTO_MILLIS
import fr.familia.app.feature.trips.story.StoryElement
import fr.familia.app.feature.trips.story.StoryElements
import fr.familia.app.feature.trips.story.StoryShown
import fr.familia.app.feature.trips.story.StoryViewer
import fr.familia.app.feature.trips.story.rememberStorySeen
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/*
 * La story du jour dans la gazette (récit 142, lot 3, maquette figée story-journee-FIGE-v1, écran C):
 * UNE carte par voyage et par jour, la tuile « ticket » de l'Image du jour avec le bandeau bleu des
 * Voyages, le nom du voyage seul en titre, la pastille jaune « JOUR 3 · PORT-BLEU » et 🎞️. Dessous,
 * une seule ligne « Publiée par … / avec … » (TOUS les participants), puis directement la photo, qui
 * défile doucement ; un toucher ouvre la visionneuse. ♡ et 💬 visent la story du jour (fil
 * story:{t}:{jour}). Pas d'étiquette. La carte change quand quelqu'un complète : jamais une seconde.
 */

/** The trips whose stories the gazette listens to, at most: three listeners each. */
const val FEED_STORY_TRIPS_MAX = 10

/**
 * The trips whose stories the gazette may show: those [meId] follows (the audience of the trip, as
 * the story itself and its notice, règle 2), started by [today] and not ended before [since] less
 * a margin, the most recent first.
 */
fun feedStoryTrips(trips: List<Trip>, meId: String, since: LocalDate, today: LocalDate): List<Trip> {
    val from = since.minusDays(FEED_WORD_MARGIN_DAYS)
    return trips
        .filter { trip -> meId in trip.readerIds && !trip.startDate.isAfter(today) && !trip.endDate.isBefore(from) }
        .sortedWith(compareByDescending<Trip> { it.startDate }.thenBy { it.id })
        .take(FEED_STORY_TRIPS_MAX)
}

/** « Port-Bleu »: the first step of [day] (as the card of the day of the page of the trip), or null. */
fun storyPlace(trip: Trip, steps: List<TripStep>, day: LocalDate): String? {
    val days = TripDays.of(trip)
    return TripDays.stepsOf(steps, day, days).firstOrNull()?.let(::placeName)
}

/**
 * The cards of the stories: one per story created since [since] that still holds something, newest
 * first, [limit] at most. A story just created, with no server time yet, waits for it.
 */
fun storyCards(
    trips: List<Trip>,
    stories: List<List<TripStory>>,
    steps: List<List<TripStep>>,
    albums: List<List<AlbumPhoto>>,
    since: Instant,
    limit: Int,
): List<StoryFeedCard> =
    trips.indices.flatMap { i ->
        val trip = trips[i]
        stories[i].mapNotNull { story ->
            val at = story.createdAt
            if (at == null || at.isBefore(since) || story.size == 0) return@mapNotNull null
            StoryFeedCard(trip, StoryElements.shown(trip, story, albums[i], storyPlace(trip, steps[i], story.day)), at)
        }
    }
        .sortedWith(compareByDescending<StoryFeedCard> { it.at }.thenBy { it.key })
        .take(limit)

/** La story du jour (récit 142): the stories of the trips I follow. */
class StoryFeedSource(
    private val trips: TripRepository?,
    private val stories: TripStoryRepository?,
    private val albums: AlbumPhotoRepository?,
    private val meId: String,
    private val today: LocalDate,
) : FeedSource {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        val repository = trips
        val storyRepository = stories
        if (repository == null || storyRepository == null) return flowOf(emptyList())
        val sinceDay = window.since.atZone(FAMILY_ZONE).toLocalDate()
        return repository.observeFollowedTrips(meId).catch { emit(emptyList()) }
            .distinctUntilChanged()
            .flatMapLatest { followed ->
                val list = feedStoryTrips(followed, meId, sinceDay, today)
                if (list.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    // A trip that cannot be read counts as empty: the rest of the gazette still shows.
                    val perTrip = list.map { trip ->
                        combine(
                            storyRepository.observe(trip.id).safe(),
                            repository.observeSteps(trip.id).safe(),
                            albums?.observePhotos(tripAlbumFolder(trip.id))?.safe() ?: flowOf(emptyList()),
                        ) { s, st, a -> Triple(s, st, a) }
                    }
                    combine(perTrip) { all ->
                        storyCards(list, all.map { it.first }, all.map { it.second }, all.map { it.third }, window.since, window.limit)
                    }
                }
            }
    }
}

private fun <T> Flow<List<T>>.safe(): Flow<List<T>> = catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }

class StoryFeedCard(val trip: Trip, val shown: StoryShown, override val at: Instant) : FeedCard {
    override val key: String = shown.key

    /** J'aime and comments on the thread of the story (story:{tripId}:{day}), its detail on black. */
    override val social: FeedSocial = FeedSocial(shown.threadId, title = R.string.story_detail_title, dark = true)
    override val authorId: String = shown.authorId

    @Composable
    override fun Content(context: FeedContext) {
        var opened by rememberSaveable(key) { mutableStateOf(false) }
        // Opened by the gazette itself when it can: its tile may leave the screen when the phone turns.
        val opener = LocalStoryOpener.current
        val open = { if (opener != null) opener(key) else opened = true }
        val author = context.member(shown.authorId)
        val companions = StoryElements.companions(trip, shown.authorId, context.family)
        // The ring stays orange until I open it, again once someone completed it; never for a story of mine alone.
        val seen = rememberStorySeen(key, shown.size)
        val unseen = !seen && shown.contributorIds.any { it != context.me.id }
        val dark = LocalFeedDetailDark.current
        if (dark) {
            StoryDarkDetail(shown, author, companions, context, onOpen = open)
        } else {
            StoryTicket(
                shown = shown,
                author = author,
                companions = companions,
                unseen = unseen,
                member = { context.member(it) },
                onOpen = open,
                bar = {
                    val social = LocalFeedCardSocial.current
                    val env = LocalFeedSocialEnv.current
                    if (social != null && env != null) {
                        FeedSocialBar(social, env, onOpen = open, onDetail = LocalFeedCardDetail.current)
                    }
                },
            )
        }
        if (opened) Viewer(context, LocalFeedSocialEnv.current, onClose = { opened = false })
    }

    /** The story, the whole screen. */
    @Composable
    fun Viewer(context: FeedContext, env: FeedSocialEnv?, onClose: () -> Unit) {
        // Récit 151, écran G: the traces shared that day close the story (read only once it is open).
        val traces = fr.familia.app.feature.trips.trace.rememberSharedTraces(env?.container, trip.id, shown.day)
        val colors = fr.familia.app.feature.trips.trace.rememberTraceColors(trip.participantIds, context.family.members)
        StoryViewer(shown, context, env, onClose = onClose, traces = traces, traceColors = colors)
    }
}

/** Opens the story of a card, by its key, from the gazette and not from its tile (as LocalVideoOpener). */
internal val LocalStoryOpener = staticCompositionLocalOf<((key: String) -> Unit)?> { null }

private val CardCream = Color(0xE6FFFAF2)
private val Ink = Fam.TripNavy
private val Soft = Color(0xFF46606E)
private val BandFrom = Color(0xFF1F6E92)
private val BandTo = Color(0xFF4C9FC2)
private val Sticker = Color(0xFFF1BF00)
private val StickerInk = Fam.AnswerChosen
private val RingFrom = Color(0xFFE8743B)
private val RingMid = Color(0xFFD9487A)
private val RingSeen = Color(0xFFC9D3DA)

/** « JOUR 3 · PORT-BLEU », « JOUR 3 » without a step that day. */
fun storySticker(dayLabel: String, place: String?): String =
    listOfNotNull(dayLabel, place).joinToString(" · ").uppercase(Locale.FRENCH)

/**
 * The ticket of a story, stateless (screenshots): the blue band, the line of who, the cover that
 * goes from element to element every 5 s when [animate], and [bar] (J'aime, Commenter).
 */
@Composable
fun StoryTicket(
    shown: StoryShown,
    author: Member?,
    companions: List<Member>,
    unseen: Boolean,
    member: (String) -> Member?,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    bar: @Composable () -> Unit = {},
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(FamRadius.LargeShape)
            .background(CardCream),
    ) {
        StoryBand(shown)
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 4.dp)) {
            WhoLine(shown, author, companions, unseen, Ink, Soft)
            Spacer(Modifier.height(10.dp))
            StoryCover(shown, member, onOpen, animate, Modifier.fillMaxWidth().height(300.dp).clip(FamRadius.CardShape))
            Spacer(Modifier.height(6.dp))
            bar()
        }
    }
}

/** 84 dp, blue 135°, the yellow sticker leaning −2°, the name of the trip in white, a film on the right. */
@Composable
private fun StoryBand(shown: StoryShown) {
    // VOB-07 (audit 18/12): a Column, no longer a Box with the name at a fixed 34 dp: at 200 % the sticker
    // grew over the name of the trip. Sticker, 6 dp, then the name; the band grows past 84 dp if needed.
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .background(Brush.linearGradient(listOf(BandFrom, BandTo))),
    ) {
        Icon(
            Icons.Outlined.Movie,
            contentDescription = null,
            tint = Fam.Surface,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 10.dp).size(36.dp),
        )
        Column(Modifier.fillMaxWidth().heightIn(min = 84.dp).padding(end = 72.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Text(
                storySticker(stringResource(R.string.story_card_day, shown.dayNumber), shown.place),
                color = StickerInk,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Black,
                letterSpacing = 0.4.sp,
                maxLines = fr.familia.app.core.ui.usefulTextMaxLines(),
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 12.dp, top = 10.dp)
                    .rotate(-2f)
                    .clip(FamRadius.SmallShape)
                    .background(Sticker)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                shown.tripTitle,
                color = Fam.OnDark,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(
                    fontFamily = titleFontFamily,
                    fontSize = FamSize.Large,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    shadow = Shadow(Fam.PhotoShade.copy(alpha = 0.35f), Offset(0f, 1f), 3f),
                ),
                modifier = Modifier
                    .padding(start = 14.dp, bottom = 10.dp)
                    .semantics { heading() },
            )
        }
    }
}

/** The face of the creator in its ring, the faces of the others, « Publiée par … / avec … ». */
@Composable
private fun WhoLine(shown: StoryShown, author: Member?, companions: List<Member>, unseen: Boolean, ink: Color, soft: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (author != null) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (unseen) Brush.sweepGradient(listOf(RingFrom, RingMid, RingFrom)) else Brush.linearGradient(listOf(RingSeen, RingSeen))),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(CardCream), contentAlignment = Alignment.Center) {
                    MemberAvatar(author, size = 32.dp)
                }
            }
        }
        if (companions.isNotEmpty()) {
            // The others overlap by 8 dp (maquette: 26 dp faces with a white edge of 2 dp).
            Box {
                companions.take(4).forEachIndexed { i, m ->
                    Box(
                        Modifier
                            .padding(start = (18 * i).dp)
                            .clip(CircleShape)
                            .background(Fam.Surface)
                            .padding(2.dp),
                    ) {
                        MemberAvatar(m, size = 22.dp)
                    }
                }
            }
        }
        val by = stringResource(R.string.story_card_by, author?.firstName ?: shown.authorName)
        val along = companions.takeIf { it.isNotEmpty() }?.let {
            stringResource(R.string.story_card_with, StoryElements.names(it.map { m -> m.firstName }, stringResource(R.string.story_and)))
        }
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = ink, fontWeight = FontWeight.ExtraBold)) { append(by) }
                if (along != null) {
                    append("\n")
                    append(along)
                }
            },
            color = soft,
            fontSize = FamSize.Note,
            lineHeight = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * The cover: each element in turn (a video by its first image), its bars at the top, the caption of
 * the day and « Inès · 19 h 12 · Touche pour voir » on a dark shade. A touch opens the viewer.
 */
@Composable
private fun StoryCover(shown: StoryShown, member: (String) -> Member?, onOpen: () -> Unit, animate: Boolean, modifier: Modifier) {
    var at by rememberSaveable(shown.key) { mutableIntStateOf(0) }
    val count = shown.elements.size
    // Animations off on the phone: the cover stays on its first image (TRA-21).
    val still = animationsOff(LocalContext.current)
    if (animate && !still && count > 1) {
        LaunchedEffect(shown.key, count) {
            while (true) {
                delay(STORY_PHOTO_MILLIS)
                at = (at + 1) % count
            }
        }
    }
    val element = shown.elements.getOrNull(at.coerceIn(0, maxOf(0, count - 1)))
    val open = stringResource(R.string.story_card_open)
    val large = isLargeText()
    Box(modifier.background(Fam.TabInk).clickable(role = Role.Button, onClickLabel = open, onClick = onOpen)) {
        Crossfade(targetState = element, label = "cover") { shownElement ->
            if (shownElement != null) {
                StorageImage(shownElement.imagePath, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        fr.familia.app.feature.trips.story.StoryBars(count, at, 1f, Modifier.padding(10.dp))
        if (element is StoryElement.Video) {
            // In large text the words take the middle: ▶ goes to the top (VOB-109).
            Text(
                "▶",
                color = Fam.OnDark,
                fontSize = FamEmoji.Badge,
                modifier = if (large) Modifier.align(Alignment.TopEnd).padding(top = 20.dp, end = 12.dp).clearAndSetSemantics { } else Modifier.align(Alignment.Center).clearAndSetSemantics { },
            )
        }
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                // VOB-07 (AUDIT-36): the shade is behind the words, whatever their height, with a fade above them.
                .drawBehind {
                    val fade = (32.dp.toPx() / size.height).coerceAtMost(1f)
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, fade to Fam.PhotoShade.copy(alpha = 0.6f), 1f to Fam.PhotoShade.copy(alpha = 0.82f)))
                }
                .padding(start = 12.dp, end = 12.dp, top = 36.dp, bottom = 12.dp),
        ) {
            if (shown.caption.isNotBlank()) {
                Text(shown.caption, color = Fam.OnDark, fontSize = FamSize.Note, lineHeight = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = if (large) 2 else 3, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
            }
            if (element != null) {
                val name = member(element.authorId)?.firstName ?: element.authorName
                val time = element.takenAt?.let { formatTime(it.atZone(FAMILY_ZONE).toLocalTime()) }
                Text(
                    listOfNotNull(name, time, open.takeUnless { large }).joinToString(" · "),
                    color = Fam.OnDark.copy(alpha = 0.9f),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

/** On the black of the detail (its comments): the band, then the cover square, the line of who in white. */
@Composable
private fun StoryDarkDetail(shown: StoryShown, author: Member?, companions: List<Member>, context: FeedContext, onOpen: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StoryBand(shown)
        StoryCover(shown, { context.member(it) }, onOpen, animate = true, Modifier.fillMaxWidth().aspectRatio(4f / 5f))
        Box(Modifier.padding(horizontal = 16.dp)) { WhoLine(shown, author, companions, unseen = false, ink = Fam.OnDark, soft = DetailCream) }
    }
}
