package fr.familia.app.feature.albums

import androidx.compose.foundation.background
import fr.familia.app.core.ui.elidedStringResource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamSize
import fr.familia.app.R
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.feature.all.ModuleFamily
import fr.familia.app.feature.feed.FeedTag
import fr.familia.app.feature.feed.FeedTone
import fr.familia.app.feature.month.monthName
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/**
 * « Albums » v2 (récit 130, maquette albums-v2 écran 1): the photo of the theme and the cream glass
 * of the Planning, the white title, the search, the thin tags Tout / Événements / Voyages /
 * Moments, « Diaporama de <mois> » in cream, then each month in a grid of 2 cream cards, and the
 * floating « ＋ Nouvel album » (style D). Every album is one document of the server: a cover and a
 * count, never its photos. Stateless.
 */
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
    /** « Notre année », its card at the head (récit 143): it left Tout Familia; null: no year to open. */
    onOpenYear: (() -> Unit)? = null,
    onRetry: () -> Unit = {},
) {
    var naming by rememberSaveable { mutableStateOf(false) }
    val fab = rememberFabScroll()
    // Two a line, one at a very large font size so the titles stay whole.
    val perLine = if (isVeryLargeText()) 1 else 2
    val monthLabel = monthLabeler()
    val sections = remember(state, monthLabel) { albumListSections(state.albums, state.feed, state.filter, state.query, monthLabel) }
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
    GlassPage(
        title = stringResource(R.string.albums_title),
        onBack = onBack,
        modifier = Modifier.nestedScroll(fab.connection),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> SkeletonList(Modifier.fillMaxSize().padding(horizontal = ClaySpacing.screen, vertical = 16.dp))
                state.isEmpty && state.failed -> ErrorState(onRetry = onRetry, modifier = Modifier.padding(16.dp).creamGlass(), title = stringResource(R.string.albums_error_title))
                state.isEmpty -> GlassInk {
                    Column(Modifier.fillMaxSize()) {
                        if (onOpenYear != null) {
                            YearInReviewCard(onOpenYear, Modifier.padding(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 4.dp))
                        }
                        EmptyState(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = stringResource(R.string.albums_empty_title),
                            body = stringResource(R.string.albums_empty_body),
                            action = {
                                if (onOpenTrips != null) ClayLink(stringResource(R.string.albums_empty_trips), onClick = onOpenTrips)
                                else ClayLink(stringResource(R.string.empty_go_back), onClick = onBack)
                            },
                            modifier = Modifier.padding(16.dp).creamGlass(),
                        )
                    }
                }
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = ClaySpacing.screen,
                        end = ClaySpacing.screen,
                        top = 4.dp,
                        bottom = if (onNewAlbum != null) FamiliaFabDefaults.ListBottomSpace else 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (onOpenYear != null && state.query.isBlank()) {
                        item(key = "yearInReview") { YearInReviewCard(onOpenYear) }
                    }
                    item(key = "search") { AlbumSearchField(state.query, onQuery) }
                    item(key = "filters") { AlbumFilterTags(state.filter, onFilter) }
                    // The diaporama reads the albums of the events and the trips: the newest month that has one.
                    state.slideshowMonth(today)?.takeIf { state.query.isBlank() }?.let { month ->
                        item(key = "slideshow") { SlideshowButton(month) { onOpenMonth(month) } }
                    }
                    if (sections.isEmpty()) {
                        item(key = "none") {
                            GlassInk {
                                Text(
                                    stringResource(R.string.albums_search_none),
                                    fontWeight = FontWeight.Bold,
                                    color = GlassColors.Soft,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().creamGlass(20.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                                )
                            }
                        }
                    }
                    sections.forEach { section ->
                        item(key = "month-${section.month}") { MonthHeading(stringResource(R.string.albums_month, monthName(section.month), section.month.year)) }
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
            if (onNewAlbum != null && !state.loading) {
                FamiliaFab(
                    stringResource(R.string.album_new),
                    onClick = { naming = true },
                    expanded = fab.expanded,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
}

/** « Novembre 2026 »: white and shadowed on the photo, as the title; the usual ink on a plain theme. */
@Composable
internal fun MonthHeading(text: String, modifier: Modifier = Modifier) {
    val onPhoto = LocalPhotoTheme.current != null
    Text(
        text,
        color = if (onPhoto) Color.White else MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.ExtraBold,
        style = MaterialTheme.typography.titleLarge.copy(shadow = if (onPhoto) PhotoTitleShadow else null),
        modifier = modifier.padding(top = 8.dp, start = 4.dp).semantics { heading() },
    )
}

/** « novembre 2026 », as the search finds a month. */
@Composable
private fun monthLabeler(): (YearMonth) -> String = remember<(YearMonth) -> String> { { month -> "${monthName(month)} ${month.year}" } }

/** The cream pill of the glass pages: 🔍, the hint, ✕ once something is typed. */
@Composable
private fun AlbumSearchField(query: String, onQuery: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val hint = stringResource(R.string.albums_search)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .shadow(4.dp, FamRadius.Circle, clip = false)
            .clip(FamRadius.Circle)
            .background(GlassColors.Cream)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = GlassColors.Soft, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(hint, color = GlassColors.Soft, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {})
            }
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = GlassColors.Brown, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(GlassColors.Brown),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        if (query.isNotEmpty()) {
            IconButton(onClick = { onQuery("") }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.albums_search_clear), tint = GlassColors.Brown)
            }
        } else {
            Box(Modifier.size(56.dp))
        }
    }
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
            val shape = FamRadius.Circle
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .widthIn(min = 56.dp)
                    .selectable(selected = active, role = Role.Tab, onClick = { onFilter(filter) }),
            ) {
                Text(
                    stringResource(filterWord(filter)),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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
private val MomentsTone = AlbumTone(FamPastels[4], Fam.Ink)
private val BrownTone = AlbumTone(Fam.Sand, Fam.Ink)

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

/** « 🗓️ Événement », « 🧳 Voyage », « ✨ Moments », « 📁 Album »: the pill on a cover. */
@Composable
internal fun kindLabel(kind: AlbumKind): String = when (kind) {
    AlbumKind.Event -> "${fr.familia.app.core.ui.Picto.Calendar.emoji} " + stringResource(R.string.albums_kind_event)
    AlbumKind.Trip -> "🧳 " + stringResource(R.string.albums_kind_trip)
    AlbumKind.Moments -> "✨ " + stringResource(R.string.albums_kind_moments)
    AlbumKind.Custom -> "📁 " + stringResource(R.string.albums_kind_custom)
}

/** The name of an album: its own, or « Photos de novembre » for Moments. */
@Composable
internal fun albumTitle(album: IndexedAlbum): String =
    if (album.kind == AlbumKind.Moments) elidedStringResource(R.string.albums_moments_title, monthName(album.month).lowercase(Locale.FRENCH))
    else album.title

/** « ▶ Diaporama de novembre », a cream pill across the width (maquette albums-v2 écran 1). */
@Composable
private fun SlideshowButton(month: YearMonth, onClick: () -> Unit) {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .creamGlass(28.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Icon(Icons.Outlined.Slideshow, contentDescription = null, tint = GlassColors.Brown)
        Text(
            elidedStringResource(R.string.albums_slideshow, monthName(month).lowercase()),
            color = GlassColors.Brown,
            fontWeight = FontWeight.ExtraBold,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/**
 * « Notre année · Le récap de l'année » (récit 143): the cream glass of the diaporama, the ✨ in its
 * green round of « Se souvenir », the name in bold and its phrase, as on the tiles of Tout Familia.
 */
@Composable
private fun YearInReviewCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .creamGlass(28.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp).clip(CircleShape).background(ModuleFamily.Remember.round)) {
            ModuleEmoji("✨", size = FamSize.Large)
        }
        Column(Modifier.padding(start = 10.dp).weight(1f)) {
            Text(stringResource(R.string.all_year_in_review), color = GlassColors.Brown, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.all_year_in_review_phrase), color = GlassColors.Soft, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val COVER = FamRadius.SmallShape

@Composable
private fun AlbumTileView(album: IndexedAlbum, modifier: Modifier, onClick: () -> Unit) {
    val count = pluralStringResource(R.plurals.trip_photo_count, album.photoCount, album.photoCount)
    val tone = kindTone(album.kind)
    // The cover of an album of another family is in its own files (07/12).
    fr.familia.app.core.family.FamilyPhotos(album.family?.id) {
    Tile(
        cover = album.coverThumb,
        placeholder = { Icon(if (album.kind == AlbumKind.Trip) Icons.Outlined.CardTravel else Icons.Outlined.Event, contentDescription = null) },
        title = albumTitle(album),
        detail = count,
        pill = kindLabel(album.kind),
        pillColors = tone.pale to tone.ink,
        modifier = modifier,
        onClick = onClick,
        family = album.family,
    )
    }
}

@Composable
private fun FeedTileView(album: FeedPhotoAlbum, modifier: Modifier, onClick: () -> Unit) {
    val count = pluralStringResource(R.plurals.trip_photo_count, album.photos.size, album.photos.size)
    Tile(
        cover = album.cover.thumbnailPath,
        placeholder = {},
        title = stringResource(R.string.albums_feed_title),
        detail = count,
        pill = stringResource(R.string.albums_feed_pill),
        pillColors = FeedTone.Green.labelBackground to FeedTone.Green.label,
        modifier = modifier,
        onClick = onClick,
    )
}

/** A cream card: the square cover and its pill, the title, then « n photos »; the whole card opens. */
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
    /** Plusieurs familles (récit 145): the family of the album, for a member of several. */
    family: fr.familia.app.core.family.FamilyTag? = null,
) {
    GlassInk {
        Column(
            modifier
                .creamGlass(20.dp)
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.albums_open), onClick = onClick)
                .semantics(mergeDescendants = true) {}
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(COVER).background(GlassColors.Line),
                contentAlignment = Alignment.Center,
            ) {
                if (cover != null) StorageImage(cover, null, Modifier.fillMaxSize()) else placeholder()
                pill?.let {
                    fr.familia.app.core.ui.PictoText(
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
            Text(
                title,
                color = GlassColors.Brown,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            family?.let { fr.familia.app.feature.families.FamilyMark(it, Modifier.padding(horizontal = 4.dp)) }
            Text(
                detail,
                color = GlassColors.Soft,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}
