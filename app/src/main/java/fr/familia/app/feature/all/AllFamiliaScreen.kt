package fr.familia.app.feature.all

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import fr.familia.app.R
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalClayColors
import fr.familia.app.core.theme.LocalPhotoHaze
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.theme.PhotoSectionShadow
import fr.familia.app.core.theme.PhotoSectionText
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.theme.themeBackground
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.LARGE_TEXT_SCALE
import fr.familia.app.core.ui.ModuleEmoji
import java.text.Normalizer
import java.util.Locale

/**
 * The three groups of « Tout Familia » (récit 120), each with the color of its rounds and the dot
 * before its title (refonte en tuiles, 01/12).
 */
enum class ModuleFamily(@StringRes val labelRes: Int, val round: Color, val dot: Color) {
    Organise(R.string.all_family_organise, Color(0xFFE3EEF8), Color(0xFF7FB0E0)),
    Treat(R.string.all_family_treat, Color(0xFFFBE3EE), Color(0xFFF29BC0)),
    Remember(R.string.all_family_remember, Color(0xFFE4F0DA), Color(0xFF8CCB6B)),
}

/**
 * What « Tout Familia » may show, in its exact order (récit 120, brief §3): its picto, its name, the
 * phrase under it (what it is for, kept in strings.xml so the words change easily), its group. Which ones show depends on the modules switched on (FamiliaApp.allModules).
 */
enum class ModuleSpec(
    val key: String,
    @StringRes val labelRes: Int,
    @StringRes val phraseRes: Int,
    val emoji: String,
    val family: ModuleFamily,
    val double: Boolean = false,
) {
    Planning("planning", R.string.all_planning, R.string.all_planning_phrase, "🗓️", ModuleFamily.Organise),
    // Entraide, Bons plans and On se prête are gone (récit 129 bis): a coup de main is a sondage.
    Polls("polls", R.string.all_polls, R.string.all_polls_phrase, "📊", ModuleFamily.Organise),
    /** Until « Dire où je suis » of the gazette (récit 117): then it leaves the menu. */
    Gifts("gifts", R.string.all_gifts, R.string.all_gifts_phrase, "🎁", ModuleFamily.Treat, double = true),
    Trips("trips", R.string.all_trips, R.string.all_trips_phrase, "🧳", ModuleFamily.Treat, double = true),
    Recipes("recipes", R.string.all_recipes, R.string.all_recipes_phrase, "📖", ModuleFamily.Treat),
    Challenges("challenges", R.string.all_challenges, R.string.all_challenges_phrase, "🏆", ModuleFamily.Treat),
    Albums("albums", R.string.all_albums, R.string.all_albums_phrase, "🖼️", ModuleFamily.Remember),
    Capsule("capsule", R.string.all_capsule, R.string.all_capsule_phrase, "⏳", ModuleFamily.Remember),
    // « Notre année » left the menu for the head of Albums (récit 143, AUDIT-4).
    WhoIsIt("whoIsIt", R.string.all_who_is_it, R.string.all_who_is_it_phrase, "🧐", ModuleFamily.Remember),
}

/** One round of the menu: only the modules on for me, each opening its screen. */
class AllModule(
    val spec: ModuleSpec,
    val badge: Int = 0,
    val onOpen: () -> Unit,
) {
    val key: String get() = spec.key
    val family: ModuleFamily get() = spec.family
}

/** The modules whose name matches [query], accents and capitals aside; all of them for a blank query. */
fun filterModules(modules: List<Pair<AllModule, String>>, query: String): List<AllModule> {
    val wanted = plain(query.trim())
    return modules.filter { (_, name) -> wanted.isEmpty() || plain(name).contains(wanted) }.map { it.first }
}

private fun plain(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase(Locale.FRANCE)

/** Under this width, the tiles of a line of 2 take a smaller round and name (ACC-01). */
private val NARROW_TILES = 380.dp

/** How many tiles a line holds: 2, then 1 at full width from a text at 130 % (refonte en tuiles, 01/12). */
fun modulesPerLine(fontScale: Float): Int = if (fontScale >= LARGE_TEXT_SCALE) 1 else 2

/**
 * « Tout Familia » on one screen, without scrolling at the normal text size (récit 120, refonte en
 * tuiles du 01/12, piste A): the title, « Chercher un module » just under it, then each group, its
 * title with the dot of its color, above its tiles of cream glass, 2 a line: a round of 46 dp with the
 * emoji, the name in bold and a phrase saying what the module is for. The yellow badge counts what is
 * new. From a text at 130 % a tile takes the whole width and the screen may scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AllFamiliaScreen(modules: List<AllModule>, onBack: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val named = modules.map { it to stringResource(it.spec.labelRes) }
    val shown = filterModules(named, query)
    val perLine = modulesPerLine(LocalDensity.current.fontScale)
    val photo = LocalPhotoTheme.current
    val scroll = remember { PhotoScroll() }
    Box(Modifier.fillMaxSize().then(if (photo == null) Modifier.themeBackground() else Modifier)) {
        CompositionLocalProvider(LocalPhotoHaze provides remember { dev.chrisbanes.haze.HazeState() }) {
            if (photo != null) PhotoBackdrop(photo, scroll)
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    FamiliaTopBar(
                        title = {
                            Text(
                                stringResource(R.string.home_r1_all),
                                style = if (photo != null) LocalTextStyle.current.copy(shadow = PhotoTitleShadow) else LocalTextStyle.current,
                            )
                        },
                        navigationIcon = { BackButton(onClick = onBack) },
                        contentColor = if (photo != null) PhotoSectionText else Color.Unspecified,
                    )
                },
            ) { padding ->
                BoxWithConstraints(Modifier.fillMaxSize().padding(padding)) {
                    // Tall phone at the usual size: the 5 lines of tiles share the free height (validé par
                    // l'admin le 05/12, spec tout-familia/etirement). Small phone or text at 130 %: no stretch,
                    // the screen scrolls as before.
                    val stretch = perLine == 2 && maxHeight >= STRETCH_FROM
                    val narrow = perLine == 2 && maxWidth < NARROW_TILES
                    val viewport = maxHeight - 24.dp
                    StretchColumn(
                        minHeight = if (stretch) viewport else 0.dp,
                        rowMax = TILE_MAX,
                        modifier = Modifier
                            .fillMaxWidth()
                            .nestedScroll(scroll.connection)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = ClaySpacing.screen)
                            .padding(bottom = 24.dp),
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            placeholder = { Text(stringResource(R.string.all_search)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = LocalClayColors.current.card,
                                unfocusedContainerColor = LocalClayColors.current.card,
                            ),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        )
                        if (shown.isEmpty()) {
                            Text(
                                stringResource(R.string.all_none),
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, shadow = if (photo != null) PhotoSectionShadow else null),
                                color = if (photo != null) PhotoSectionText else MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
                            )
                        }
                        ModuleFamily.entries.forEach { family ->
                            val inFamily = shown.filter { it.family == family }
                            if (inFamily.isNotEmpty()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp).semantics(mergeDescendants = true) { heading() },
                                ) {
                                    Box(Modifier.size(10.dp).clip(CircleShape).background(family.dot))
                                    Text(
                                        stringResource(family.labelRes),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = FamSize.Title,
                                            fontWeight = FontWeight.ExtraBold,
                                            shadow = if (photo != null) PhotoSectionShadow else null,
                                        ),
                                        color = if (photo != null) PhotoSectionText else MaterialTheme.colorScheme.onBackground,
                                        modifier = Modifier.padding(start = 8.dp),
                                    )
                                }
                                inFamily.chunked(perLine).forEachIndexed { index, row ->
                                    if (index > 0) Spacer(Modifier.height(8.dp))
                                    // Same height for the two tiles of a line, the tallest phrase leading.
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).layoutId(TILE_ROW),
                                    ) {
                                        // A tile alone on its line (« Qui est-ce ? » of the 3 of « Se souvenir ») takes the
                                        // whole width, so the grid of 9 has no hole (récit 143).
                                        row.forEach { module -> ModuleTile(module, large = stretch, narrow = narrow, modifier = Modifier.weight(1f).fillMaxHeight()) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** From this height free under the title bar (phones of about 720 dp and more), the tiles fill the screen. */
private val STRETCH_FROM = 640.dp

/** A tile stretches up to about 120 dp; beyond, the space stays under the last one. */
private val TILE_MAX = 120.dp

private const val TILE_ROW = "tileRow"

/**
 * A column whose lines of tiles ([TILE_ROW]) share what is left of [minHeight] once everything is
 * laid out at its natural height, each up to [rowMax] (never shorter than its natural height).
 */
@Composable
private fun StretchColumn(minHeight: Dp, rowMax: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val loose = Constraints(minWidth = width, maxWidth = width)
        val isRow = measurables.map { it.layoutId == TILE_ROW }
        // The others first, then the natural height of each line of tiles.
        val others = measurables.mapIndexed { i, m -> if (isRow[i]) null else m.measure(Constraints(maxWidth = width)) }
        val natural = measurables.mapIndexed { i, m -> if (isRow[i]) m.minIntrinsicHeight(width) else 0 }
        val used = others.sumOf { it?.height ?: 0 } + natural.sum()
        val heights = stretchedRowHeights(
            natural = natural.filterIndexed { i, _ -> isRow[i] },
            free = minHeight.roundToPx() - used,
            max = rowMax.roundToPx(),
        )
        var next = 0
        val placeables = measurables.mapIndexed { i, m ->
            others[i] ?: m.measure(loose.copy(minHeight = heights[next], maxHeight = heights[next++]))
        }
        val height = maxOf(placeables.sumOf { it.height }, constraints.minHeight)
        layout(width, height) {
            var y = 0
            placeables.forEach {
                it.placeRelative(0, y)
                y += it.height
            }
        }
    }
}

/**
 * The height of each line of tiles: the [free] space shared equally, each line growing up to [max]
 * at most (a line already taller keeps its own height). Nothing free: the natural heights.
 */
internal fun stretchedRowHeights(natural: List<Int>, free: Int, max: Int): List<Int> {
    if (free <= 0 || natural.isEmpty()) return natural
    val share = free / natural.size
    return natural.map { h -> if (h >= max) h else minOf(h + share, max) }
}

/** The yellow of the badge of what is new, with its white edge of 2 dp. */
private val NewsYellow = Color(0xFFF2C14E)

/** The cream glass of a tile, rgba(255,248,236,.94) as in the maquette. */
private val TileCream = Color(0xF0FFF8EC)
private val TileName = Color(0xFF3A2A1A)
private val TilePhrase = Color(0xFF6B5D4E)

@Composable
private fun ModuleTile(module: AllModule, large: Boolean, narrow: Boolean, modifier: Modifier) {
    val news = if (module.badge > 0) pluralStringResource(R.plurals.home_r1_all_news, module.badge, module.badge) else null
    // The badge leans out of the corner of the tile, so it sits outside its clip.
    Box(modifier) {
        // On a tall phone: a round of 52 and a name of 16 sp (spec du 05/12). On a phone under 380 dp,
        // the round goes above the name, which then has the whole tile, so that « Sondages » keeps its
        // letters together (AUDIT-25, ACC-01). Sizes of FamSize, line heights of the theme (REG-27).
        val round: @Composable () -> Unit = {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(if (large) 52.dp else if (narrow) 40.dp else 46.dp).clip(CircleShape).background(module.family.round)) {
                ModuleEmoji(module.spec.emoji, size = if (large) FamSize.Large else FamSize.Figure, double = module.spec.double)
            }
        }
        val texts: @Composable (Modifier) -> Unit = { textModifier ->
            Column(textModifier) {
                Text(
                    stringResource(module.spec.labelRes),
                    fontSize = if (large) FamSize.Body else FamSize.Text,
                    fontWeight = FontWeight.ExtraBold,
                    color = TileName,
                    style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
                )
                // Never cut: 2 or 3 lines are fine.
                Text(
                    stringResource(module.spec.phraseRes),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                    color = TilePhrase,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        val tile = Modifier
            .fillMaxSize()
            .heightIn(min = 76.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(TileCream)
            .clickable(role = Role.Button, onClick = module.onOpen)
            // TalkBack reads « Sondages, Une date, un choix, un coup de main, 1 nouveauté »: emoji and badge are decorative.
            .semantics(mergeDescendants = true) { if (news != null) stateDescription = news }
            .padding(horizontal = 10.dp, vertical = if (large) 10.dp else 8.dp)
        if (narrow) {
            Column(tile) {
                round()
                texts(Modifier.fillMaxWidth().padding(top = 6.dp))
            }
        } else {
            Row(tile, verticalAlignment = Alignment.CenterVertically) {
                round()
                texts(Modifier.padding(start = 10.dp).weight(1f))
            }
        }
        if (module.badge > 0) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-5).dp)
                    .heightIn(min = 22.dp)
                    .widthIn(min = 22.dp)
                    .clip(CircleShape)
                    .background(NewsYellow)
                    .border(2.dp, Color.White, CircleShape)
                    .padding(horizontal = 6.dp)
                    .clearAndSetSemantics { },
            ) {
                Text(module.badge.toString(), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1B1B1B))
            }
        }
    }
}
