package fr.familia.app.feature.feed

import fr.familia.app.core.theme.FamGazetteShapes
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.CapsuleRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Capsule
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.feature.yearago.MemoryAlbum
import fr.familia.app.feature.yearago.YearAgoMemory
import fr.familia.app.feature.yearago.yearAgoTitle
import fr.familia.app.feature.yearinreview.YEAR_IN_REVIEW_START
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/*
 * Se souvenir en un seul lieu (récit 71, DESIGN-28, maquette SF1): the capsule, « Il y a un an », « La
 * semaine de la famille » and « Notre année » come by themselves into the fil, as cards. Each source
 * follows the switch of its module; none writes anything.
 */

/**
 * The capsules that open for me today, newest first: « La capsule de Jeanne s'ouvre aujourd'hui ».
 * The day itself only (récit 132): the next day it waits in « Capsules temporelles ».
 */
fun openedCapsules(capsules: List<Capsule>, today: LocalDate, limit: Int): List<Capsule> =
    capsules.filter { it.isOpened && it.openAt == today }
        .sortedWith(compareByDescending<Capsule> { it.openedAt }.thenBy { it.id })
        .take(limit)

/** How many whole months ago the capsule was written, at least one; null when the day is unknown. */
fun capsuleMonthsAgo(capsule: Capsule, today: LocalDate): Long? =
    capsule.createdAt?.atZone(FAMILY_ZONE)?.toLocalDate()?.let { ChronoUnit.MONTHS.between(it, today).coerceAtLeast(1) }

/** « Capsule temporelle » (pêche): the day a capsule opens, for its recipients only (observeOpenedFor). */
class CapsuleFeedSource(private val capsules: CapsuleRepository, private val meId: String) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        val today = familyToday(window.now)
        return capsules.observeOpenedFor(meId)
            .map { list -> openedCapsules(list, today, window.limit).map { CapsuleFeedCard(it, today) } }
            .catch { emit(emptyList()) }
    }
}

class CapsuleFeedCard(val capsule: Capsule, private val today: LocalDate) : FeedCard {
    override val key: String = "capsule:${capsule.id}"
    override val at: Instant = capsule.openedAt ?: Instant.EPOCH
    override val authorId: String = capsule.authorId

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val tone = FeedTone.Peach
        val open = { navigation.onOpenCapsule(capsule.id) }
        val months = capsuleMonthsAgo(capsule, today)
        // The « ticket » v2 (spec-tuiles-gazette-v2 §2): the memories in green, one action in the foot.
        GazetteAutoTile(
            title = stringResource(R.string.feed_label_capsule),
            label = null,
            emoji = "💌",
            band = GazetteBand.Memory,
            action = "💌 " + stringResource(R.string.feed_capsule_open),
            onAction = open,
            onOpen = open,
        ) {
            Text(stringResource(R.string.feed_capsule_opened, capsule.authorName), style = GazettePostStyle.copy(fontSize = FamSize.Title, lineHeight = 24.sp))
            val detail = when {
                months == null -> null
                months < 12 -> pluralStringResource(R.plurals.feed_capsule_written_months, months.toInt(), months.toInt())
                else -> (months / 12).toInt().let { pluralStringResource(R.plurals.feed_capsule_written_years, it, it) }
            }
            detail?.let { Text(it, color = LocalGazettePalette.current.softText, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)) }
        }
    }
}

/**
 * « Il y a un an » (vert): the souvenir of the day the Accueil already picks (YearAgoViewModel), at
 * the start of [today]. [memory] is null on a day without one.
 */
class YearAgoFeedSource(private val memory: Flow<YearAgoMemory?>, private val today: LocalDate) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        memory.map { m -> listOfNotNull(m?.let { YearAgoFeedCard(it, today) }) }.catch { emit(emptyList()) }
}

class YearAgoFeedCard(val memory: YearAgoMemory, day: LocalDate) : FeedCard {
    override val key: String = "yearAgo:${memory.key}"
    override val at: Instant = day.atStartOfDay(FAMILY_ZONE).toInstant()
    override val authorId: String? = null

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val tone = FeedTone.Green
        val thumbnail: String?
        val title: String
        val detail: String
        val open: () -> Unit
        when (val m = memory) {
            is YearAgoMemory.News -> {
                thumbnail = m.news.photoIds.firstOrNull()?.let { m.news.thumbnailPath(it) }
                title = m.news.text
                detail = stringResource(R.string.year_ago_news, m.news.authorName)
                open = { navigation.onOpenGoodNews(m.news.id) }
            }
            is YearAgoMemory.Photo -> {
                thumbnail = m.photo.thumbnailPath
                title = m.album.title
                detail = stringResource(
                    if (m.album.kind == MemoryAlbum.Kind.Trip) R.string.year_ago_trip else R.string.year_ago_event,
                    m.photo.authorName,
                )
                open = { navigation.onOpenAlbumPhoto(m.album, m.photo.id) }
            }
        }
        // The « ticket » v2 (spec-tuiles-gazette-v2 §2, §5): green, the photo, the line, « Revoir ».
        GazetteAutoTile(
            title = yearAgoTitle(memory.years),
            label = gazetteDateLabel(at.atZone(FAMILY_ZONE).toLocalDate().minusYears(memory.years.toLong())),
            emoji = "⏳",
            band = GazetteBand.Memory,
            action = "📷 " + stringResource(R.string.feed_year_ago_again),
            onAction = open,
            onOpen = open,
        ) {
            thumbnail?.let {
                StorageImage(it, null, Modifier.fillMaxWidth().height(150.dp).clip(FamGazetteShapes.Photo))
                Spacer(Modifier.height(8.dp))
            }
            if (title.isNotBlank()) {
                Text(title, style = GazettePostStyle.copy(fontSize = FamSize.Title, lineHeight = 24.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(detail, color = LocalGazettePalette.current.softText, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** « Notre année » (vert), from 26/12 to 10/01: [year] when its card shows, else nothing. */
class YearInReviewFeedSource(private val year: Int?) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> = flowOf(listOfNotNull(year?.let(::YearInReviewFeedCard)))
}

class YearInReviewFeedCard(val year: Int) : FeedCard {
    override val key: String = "yearInReview:$year"

    /** The day the year can be watched: it stays there, under its day, until the 10/01. */
    override val at: Instant = YEAR_IN_REVIEW_START.atYear(year).atStartOfDay(FAMILY_ZONE).toInstant()
    override val authorId: String? = null

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val tone = FeedTone.Green
        val open = { navigation.onOpenYear(year) }
        // The « ticket » v2 (spec-tuiles-gazette-v2 §2): green, the year, « Regarder ».
        GazetteAutoTile(
            title = stringResource(R.string.feed_label_year),
            label = year.toString(),
            emoji = "🎞️",
            band = GazetteBand.Memory,
            action = "▶️ " + stringResource(R.string.feed_year_watch),
            onAction = open,
            onOpen = open,
        ) {
            Text(stringResource(R.string.year_title, year), style = GazettePostStyle.copy(fontSize = FamSize.Title, lineHeight = 24.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}
