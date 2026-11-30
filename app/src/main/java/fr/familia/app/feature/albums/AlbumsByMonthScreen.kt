package fr.familia.app.feature.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.feature.feed.FeedTag
import fr.familia.app.feature.feed.FeedTone
import fr.familia.app.feature.month.monthName
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * « Albums » v2 (récit 130, maquette albums-v2 écran 1): the search, the thin tags Tout /
 * Événements / Voyages / Moments, the black « Diaporama de <mois> », then each month in a grid of
 * 2. Every album is one document of the server: a cover and a count, never its photos. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumsByMonthScreen(
    state: AlbumListUiState,
    today: LocalDate,
    onBack: () -> Unit,
    onFilter: (AlbumFilter) -> Unit,
    onQuery: (String) -> Unit,
    onOpenAlbum: (IndexedAlbum) -> Unit,
    onOpenMonth: (YearMonth) -> Unit,
    onOpenFeedPhotos: (YearMonth) -> Unit,
    onOpenTrips: (() -> Unit)? = null,
    /** « ＋ Nouvel album » (Q3 de PRODUIT): its name, then it opens; null in « Voir comme ». */
    onNewAlbum: ((String) -> Unit)? = null,
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    val fab = rememberFabScroll()
    // Two a line, one at a very large font size so the titles stay whole.
    val perLine = if (LocalDensity.current.fontScale >= 1.8f) 1 else 2
    val monthLabel = monthLabeler()
    val sections = remember(state, monthLabel) { albumListSections(state.albums, state.feed, state.filter, state.query, monthLabel) }
    Scaffold(
        topBar = {
            FamiliaTopBar(
                title = { Text(stringResource(R.string.albums_title)) },
                navigationIcon = { BackButton(onClick = onBack) },
            )
        },
        floatingActionButton = {
            if (onNewAlbum != null && !state.loading) FamiliaFab(stringResource(R.string.album_new), { naming = true }, expanded = fab.expanded)
        },
    ) { padding ->
        if (naming && onNewAlbum != null) {
            AlbumNameDialog(
                title = stringResource(R.string.album_new_title),
                initial = "",
                confirm = stringResource(R.string.album_new_go),
                onDismiss = { naming = false },
                onConfirm = { title ->
                    naming = false
                    onNewAlbum(title)
                },
            )
        }
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                state.isEmpty -> EmptyState(
                    icon = Icons.Outlined.PhotoLibrary,
                    title = stringResource(R.string.albums_empty_title),
                    body = stringResource(R.string.albums_empty_body),
                    action = {
                        if (onOpenTrips != null) ClayLink(stringResource(R.string.albums_empty_trips), onClick = onOpenTrips)
                        else ClayLink(stringResource(R.string.empty_go_back), onClick = onBack)
                    },
                )
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize().nestedScroll(fab.connection),
                    contentPadding = PaddingValues(
                        start = ClaySpacing.screen,
                        end = ClaySpacing.screen,
                        top = 4.dp,
                        bottom = if (onNewAlbum != null) FamiliaFabDefaults.ListBottomSpace else 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "search") { AlbumSearchField(state.query, onQuery) }
                    item(key = "filters") { AlbumFilterTags(state.filter, onFilter) }
                    // The diaporama reads the albums of the events and the trips: the newest month that has one.
                    state.slideshowMonth(today)?.takeIf { state.query.isBlank() }?.let { month ->
                        item(key = "slideshow") { SlideshowButton(month) { onOpenMonth(month) } }
                    }
                    if (sections.isEmpty()) {
                        item(key = "none") {
                            Text(
                                stringResource(R.string.albums_search_none),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 16.dp),
                            )
                        }
                    }
                    sections.forEach { section ->
                        item(key = "month-${section.month}") {
                            Text(
                                stringResource(R.string.albums_month, monthName(section.month), section.month.year),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                            )
                        }
                        section.tiles.chunked(perLine).forEachIndexed { line, row ->
                            item(key = "line-${section.month}-$line") {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                                    row.forEach { tile ->
                                        when (tile) {
                                            is AlbumListTile.Indexed -> AlbumTileView(tile.album, Modifier.weight(1f)) { onOpenAlbum(tile.album) }
                                            is AlbumListTile.Feed -> FeedTileView(tile.album, Modifier.weight(1f)) { onOpenFeedPhotos(tile.album.month) }
                                        }
                                    }
                                    repeat(perLine - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** « novembre 2026 », as the search finds a month. */
@Composable
private fun monthLabeler(): (YearMonth) -> String = remember<(YearMonth) -> String> { { month -> "${monthName(month)} ${month.year}" } }

@Composable
private fun AlbumSearchField(query: String, onQuery: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(R.string.albums_search)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQuery("") }, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.albums_search_clear))
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = RoundedCornerShape(28.dp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    )
}

/**
 * Tout / Événements / Voyages / Moments: thin tags of the color of their type, as in the gazette
 * (30 dp seen, 12 sp, a touch zone of 56 dp around), the one chosen full, the others pale.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlbumFilterTags(selected: AlbumFilter, onFilter: (AlbumFilter) -> Unit) {
    // One line at the usual size; at a very large font the tags go on to a second line rather than being cut.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().selectableGroup()) {
        AlbumFilter.entries.forEach { filter ->
            val tone = filterTone(filter)
            val active = filter == selected
            val shape = RoundedCornerShape(15.dp)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .widthIn(min = 56.dp)
                    .selectable(selected = active, role = Role.Tab, onClick = { onFilter(filter) }),
            ) {
                Text(
                    stringResource(filterWord(filter)),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    color = if (active) Color.White else tone.ink,
                    modifier = Modifier
                        .clip(shape)
                        .background(if (active) tone.ink else tone.pale)
                        .heightIn(min = 30.dp)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .padding(horizontal = 12.dp),
                )
            }
        }
    }
}

private fun filterWord(filter: AlbumFilter): Int = when (filter) {
    AlbumFilter.All -> R.string.albums_filter_all
    AlbumFilter.Events -> R.string.albums_filter_events
    AlbumFilter.Trips -> R.string.albums_filter_trips
    AlbumFilter.Moments -> R.string.albums_filter_moments
}

/** The colors of a type of album: violet, turquoise, amber, and brown for « Tout » and an album made by hand. */
internal data class AlbumTone(val pale: Color, val ink: Color)

private val EventTone = AlbumTone(FeedTag.Event.background, FeedTag.Event.ink)
private val TripTone = AlbumTone(FeedTag.Trip.background, FeedTag.Trip.ink)
private val MomentsTone = AlbumTone(Color(0xFFFFF0C2), Color(0xFF7A5A00))
private val BrownTone = AlbumTone(Color(0xFFEEE6DA), Color(0xFF5A4630))

private fun filterTone(filter: AlbumFilter): AlbumTone = when (filter) {
    AlbumFilter.All -> BrownTone
    AlbumFilter.Events -> EventTone
    AlbumFilter.Trips -> TripTone
    AlbumFilter.Moments -> MomentsTone
}

internal fun kindTone(kind: AlbumKind): AlbumTone = when (kind) {
    AlbumKind.Event -> EventTone
    AlbumKind.Trip -> TripTone
    AlbumKind.Moments -> MomentsTone
    AlbumKind.Custom -> BrownTone
}

/** « 📅 Événement », « 🧳 Voyage », « ✨ Moments », « 📁 Album »: the pill on a cover. */
@Composable
internal fun kindLabel(kind: AlbumKind): String = when (kind) {
    AlbumKind.Event -> "📅 " + stringResource(R.string.albums_kind_event)
    AlbumKind.Trip -> "🧳 " + stringResource(R.string.albums_kind_trip)
    AlbumKind.Moments -> "✨ " + stringResource(R.string.albums_kind_moments)
    AlbumKind.Custom -> "📁 " + stringResource(R.string.albums_kind_custom)
}

/** The name of an album: its own, or « Photos de novembre » for Moments. */
@Composable
internal fun albumTitle(album: IndexedAlbum): String =
    if (album.kind == AlbumKind.Moments) stringResource(R.string.albums_moments_title, monthName(album.month).lowercase(Locale.FRENCH))
    else album.title

/** « Diaporama de novembre », black, the whole width (DESIGN-18: Albums and Diaporama together). */
@Composable
private fun SlideshowButton(month: YearMonth, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1B1B1B), contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Icon(Icons.Outlined.Slideshow, contentDescription = null)
        Text(
            stringResource(R.string.albums_slideshow, monthName(month).lowercase()),
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

private val COVER = RoundedCornerShape(20.dp)

@Composable
private fun AlbumTileView(album: IndexedAlbum, modifier: Modifier, onClick: () -> Unit) {
    val count = pluralStringResource(R.plurals.trip_photo_count, album.photoCount, album.photoCount)
    val tone = kindTone(album.kind)
    Tile(
        cover = album.coverThumb,
        placeholder = { Icon(if (album.kind == AlbumKind.Trip) Icons.Outlined.CardTravel else Icons.Outlined.Event, contentDescription = null) },
        title = albumTitle(album),
        detail = album.coverAuthor?.let { stringResource(R.string.albums_tile_detail, count, it) } ?: count,
        pill = kindLabel(album.kind),
        pillColors = tone.pale to tone.ink,
        modifier = modifier,
        onClick = onClick,
    )
}

@Composable
private fun FeedTileView(album: FeedPhotoAlbum, modifier: Modifier, onClick: () -> Unit) {
    val count = pluralStringResource(R.plurals.trip_photo_count, album.photos.size, album.photos.size)
    val names = album.authorNames
    val who = if (names.size == 1) names.first() else pluralStringResource(R.plurals.feed_album_authors, names.size - 1, names.first(), names.size - 1)
    Tile(
        cover = album.cover.thumbnailPath,
        placeholder = {},
        title = stringResource(R.string.albums_feed_title),
        detail = stringResource(R.string.albums_tile_detail, count, who),
        pill = stringResource(R.string.albums_feed_pill),
        pillColors = FeedTone.Green.labelBackground to FeedTone.Green.label,
        modifier = modifier,
        onClick = onClick,
    )
}

/** A square cover with corners of 20 dp, its title, then « n photos · auteur »; the whole tile opens. */
@Composable
private fun Tile(
    cover: String?,
    placeholder: @Composable () -> Unit,
    title: String,
    detail: String,
    pill: String?,
    pillColors: Pair<Color, Color>,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.albums_open), onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).clip(COVER).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (cover != null) StorageImage(cover, null, Modifier.fillMaxSize()) else placeholder()
            pill?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = pillColors.second,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(50))
                        .background(pillColors.first)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
