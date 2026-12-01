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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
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
    Planning("planning", R.string.all_planning, R.string.all_planning_phrase, "📅", ModuleFamily.Organise),
    // Entraide, Bons plans and On se prête are gone (récit 129 bis): a coup de main is a sondage.
    Polls("polls", R.string.all_polls, R.string.all_polls_phrase, "📊", ModuleFamily.Organise),
    /** Until « Dire où je suis » of the gazette (récit 117): then it leaves the menu. */
    Gifts("gifts", R.string.all_gifts, R.string.all_gifts_phrase, "🎁", ModuleFamily.Treat, double = true),
    Trips("trips", R.string.all_trips, R.string.all_trips_phrase, "🧳", ModuleFamily.Treat, double = true),
    Recipes("recipes", R.string.all_recipes, R.string.all_recipes_phrase, "📖", ModuleFamily.Treat),
    Challenges("challenges", R.string.all_challenges, R.string.all_challenges_phrase, "🏆", ModuleFamily.Treat),
    Albums("albums", R.string.all_albums, R.string.all_albums_phrase, "🖼️", ModuleFamily.Remember),
    Capsule("capsule", R.string.all_capsule, R.string.all_capsule_phrase, "⏳", ModuleFamily.Remember),
    YearInReview("yearInReview", R.string.all_year_in_review, R.string.all_year_in_review_phrase, "✨", ModuleFamily.Remember),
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

/** How many tiles a line holds: 2, then 1 at full width from a text at 130 % (refonte en tuiles, 01/12). */
fun modulesPerLine(fontScale: Float): Int = if (fontScale >= 1.3f) 1 else 2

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
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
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
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        shadow = if (photo != null) PhotoSectionShadow else null,
                                    ),
                                    color = if (photo != null) PhotoSectionText else MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                inFamily.chunked(perLine).forEach { row ->
                                    // Same height for the two tiles of a line, the tallest phrase leading.
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    ) {
                                        row.forEach { module -> ModuleTile(module, Modifier.weight(1f).fillMaxHeight()) }
                                        // Without « Notre année », a tile alone stays on the left.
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
}

/** The yellow of the badge of what is new, with its white edge of 2 dp. */
private val NewsYellow = Color(0xFFF2C14E)

/** The cream glass of a tile, rgba(255,248,236,.94) as in the maquette. */
private val TileCream = Color(0xF0FFF8EC)
private val TileName = Color(0xFF3A2A1A)
private val TilePhrase = Color(0xFF6B5D4E)

@Composable
private fun ModuleTile(module: AllModule, modifier: Modifier) {
    val news = if (module.badge > 0) pluralStringResource(R.plurals.home_r1_all_news, module.badge, module.badge) else null
    // The badge leans out of the corner of the tile, so it sits outside its clip.
    Box(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxSize()
                .heightIn(min = 76.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(TileCream)
                .clickable(role = Role.Button, onClick = module.onOpen)
                // TalkBack reads « Sondages, Une date, un choix, un coup de main, 1 nouveauté »: emoji and badge are decorative.
                .semantics(mergeDescendants = true) { if (news != null) stateDescription = news }
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(46.dp).clip(CircleShape).background(module.family.round)) {
                ModuleEmoji(module.spec.emoji, size = if (module.spec.double) 22.sp else 23.sp, double = module.spec.double)
            }
            Column(Modifier.padding(start = 9.dp).weight(1f)) {
                Text(
                    stringResource(module.spec.labelRes),
                    fontSize = 14.5.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TileName,
                )
                // Never cut: 2 or 3 lines are fine.
                Text(
                    stringResource(module.spec.phraseRes),
                    fontSize = 11.5.sp,
                    lineHeight = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TilePhrase,
                    modifier = Modifier.padding(top = 2.dp),
                )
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
                Text(module.badge.toString(), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1B1B1B))
            }
        }
    }
}
