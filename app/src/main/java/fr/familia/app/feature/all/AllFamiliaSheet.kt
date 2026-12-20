package fr.familia.app.feature.all

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.ClayBorder
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalClayColors
import fr.familia.app.core.theme.LocalClayStyle
import fr.familia.app.core.ui.LARGE_TEXT_SCALE
import fr.familia.app.core.ui.VERY_LARGE_TEXT_SCALE
import fr.familia.app.core.ui.animationsOff
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * How the sheet lays its modules out (feuille v2, 19/12): 4 columns at the usual size, 3 with rounds
 * 1.3 times larger from a text at 130 %, one line per module from 200 % (the threshold of a single
 * column of the app, [VERY_LARGE_TEXT_SCALE]).
 */
enum class SheetLayout(val columns: Int, val round: Dp) {
    Grid(4, 56.dp),
    Large(3, 73.dp),
    Lines(1, 62.dp),
}

/** The layout of the sheet for the font scale of the phone. */
fun sheetLayoutFor(fontScale: Float): SheetLayout = when {
    fontScale >= VERY_LARGE_TEXT_SCALE -> SheetLayout.Lines
    fontScale >= LARGE_TEXT_SCALE -> SheetLayout.Large
    else -> SheetLayout.Grid
}

/** Rise 300 ms on the emphasized decelerate curve of Material 3; fall 200 ms on its accelerate one. */
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
private const val RISE_MS = 300
private const val FALL_MS = 200

/** With the animations off on the phone: a fade of 150 ms only. */
private const val FADE_MS = 150

/** The veil over the screen, 45 % (measured on a light and a dark photo). */
private val Veil = Color.Black.copy(alpha = 0.45f)

/** Dragged down by more than this part of its height, or flung, the sheet closes. */
private const val CLOSE_AT = 0.25f
private const val CLOSE_SPEED = 1200f

/** The colors of the sheet: the light surface of the theme, cream in Argile and the photo themes. */
@Immutable
private data class SheetColors(val sheet: Color, val panel: Color, val ink: Color, val panelInk: Color, val border: ClayBorder?)

@Composable
private fun sheetColors(): SheetColors {
    val scheme = MaterialTheme.colorScheme
    val border = LocalClayStyle.current.border
    // Argile at night (dark mode of the phone) and Contraste fort: the surface and the ink of the theme,
    // the panels a step lighter or bordered (feuille v2, « Thèmes »).
    return when {
        LocalClayColors.current.tintAsStripe -> SheetColors(scheme.surfaceContainerLow, scheme.surfaceContainerHighest, scheme.onSurface, scheme.onSurfaceVariant, null)
        border != null -> SheetColors(scheme.surface, scheme.surface, scheme.onSurface, scheme.onSurface, border)
        else -> SheetColors(Fam.Cream, Fam.Panel, Fam.Ink, Fam.PanelInk, null)
    }
}

/**
 * « Tout Familia » as a sheet over the screen (DESIGN-1 et DESIGN-2 du 19/12, feuille v2): the round
 * of the bar opens it, it stops above the bar, which stays visible, under a veil of 45 %. It closes
 * with the ✕ of the round, a touch on the veil, a drag down, Retour (the sheet follows the predictive
 * gesture), a tab of the bar or a module (the sheet closes, then the module opens).
 *
 * [barSpace] is what the bar keeps at the bottom of the screen; [underRound] is the part of the sheet
 * hidden by the round that rises above the bar, left empty at the end of the list.
 */
@Composable
fun AllFamiliaSheet(
    open: Boolean,
    modules: List<AllModule>,
    onClose: () -> Unit,
    barSpace: Dp,
    modifier: Modifier = Modifier,
    underRound: Dp = 0.dp,
    /** A search already typed (captures and tests only). */
    startSearch: String? = null,
) {
    val context = LocalContext.current
    val still = LocalInspectionMode.current || remember { animationsOff(context) }
    val visible = remember { MutableTransitionState(open) }
    visible.targetState = open
    // How far the finger pulled the sheet down, and how far the predictive Retour went (0 to 1).
    var drag by remember { mutableFloatStateOf(0f) }
    var back by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(open) {
        if (open) {
            drag = 0f
            back = 0f
        }
    }
    // Composed at each opening, so that it comes before the Retour of the screens behind.
    if (open) PredictiveBackHandler { progress ->
        try {
            progress.collect { back = it.progress }
            onClose()
        } catch (cancelled: CancellationException) {
            back = 0f
        }
    }
    // The keyboard of « Chercher un module » lifts the sheet above it.
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    // A touch beside the sheet closes it. The touch is read here, by the parent, so that the tiles of the
    // sheet take theirs first: a veil beside the sheet, as a sibling, took the touches of the tiles.
    Box(
        modifier
            .fillMaxSize()
            .then(if (open) Modifier.pointerInput(Unit) { detectTapGestures { onClose() } } else Modifier),
    ) {
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(if (still) FADE_MS else RISE_MS)),
            exit = fadeOut(tween(if (still) FADE_MS else FALL_MS)),
        ) {
            // The ✕ of the round and Retour close it for TalkBack: the veil says nothing.
            Box(Modifier.fillMaxSize().background(Veil).clearAndSetSemantics { })
        }
        AnimatedVisibility(
            visibleState = visible,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
                .padding(bottom = maxOf(barSpace, keyboard)),
            enter = if (still) fadeIn(tween(FADE_MS)) else slideInVertically(tween(RISE_MS, easing = EmphasizedDecelerate)) { it },
            exit = if (still) fadeOut(tween(FADE_MS)) else slideOutVertically(tween(FALL_MS, easing = EmphasizedAccelerate)) { it },
        ) {
            SheetContent(
                modules = modules,
                onOpen = { module ->
                    onClose()
                    module.onOpen()
                },
                onClose = onClose,
                underRound = if (keyboard > barSpace) 0.dp else underRound,
                drag = { drag },
                onDrag = { drag = it },
                back = { back },
                startSearch = startSearch,
            )
        }
    }
}

/** The veil of the sheet over what the screen draws above it (the title bar of a tab): a touch closes. */
@Composable
fun AllFamiliaVeil(open: Boolean, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val still = LocalInspectionMode.current || remember { animationsOff(context) }
    AnimatedVisibility(
        visible = open,
        modifier = modifier,
        enter = fadeIn(tween(if (still) FADE_MS else RISE_MS)),
        exit = fadeOut(tween(if (still) FADE_MS else FALL_MS)),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Veil)
                .pointerInput(Unit) { detectTapGestures { onClose() } }
                .clearAndSetSemantics { },
        )
    }
}

@Composable
private fun SheetContent(
    modules: List<AllModule>,
    onOpen: (AllModule) -> Unit,
    onClose: () -> Unit,
    underRound: Dp,
    drag: () -> Float,
    onDrag: (Float) -> Unit,
    back: () -> Float,
    startSearch: String?,
) {
    val colors = sheetColors()
    val layout = sheetLayoutFor(LocalDensity.current.fontScale)
    val scope = rememberCoroutineScope()
    var height by remember { mutableIntStateOf(0) }
    var searching by rememberSaveable { mutableStateOf(startSearch != null) }
    var query by rememberSaveable { mutableStateOf(startSearch.orEmpty()) }
    val title = stringResource(R.string.home_r1_all)

    fun settle(velocity: Float) {
        if (drag() > height * CLOSE_AT || velocity > CLOSE_SPEED) {
            onClose()
        } else {
            scope.launch { animate(drag(), 0f, animationSpec = tween(FALL_MS)) { value, _ -> onDrag(value) } }
        }
    }
    // A drag down at the top of the list pulls the sheet; a drag up gives the pulled part back first.
    val pull = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                val pulled = drag()
                if (available.y < 0 && pulled > 0 && source == NestedScrollSource.UserInput) {
                    val used = maxOf(available.y, -pulled)
                    onDrag(pulled + used)
                    return Offset(0f, used)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y > 0 && source == NestedScrollSource.UserInput) {
                    onDrag(drag() + available.y)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag() > 0f) {
                    settle(available.y)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    val dragState = rememberDraggableState { delta -> onDrag((drag() + delta).coerceAtLeast(0f)) }

    Column(
        Modifier
            .widthIn(max = SHEET_MAX_WIDTH)
            .fillMaxWidth()
            // From 130 %: the whole height under the status bar, and the list scrolls.
            .then(if (layout == SheetLayout.Grid) Modifier else Modifier.fillMaxHeight())
            .onSizeChanged { height = it.height }
            .offset { IntOffset(0, drag().roundToInt()) }
            // The layer only during the gesture of Retour: at rest, nothing between the finger and the tiles.
            .then(
                if (back() > 0f) {
                    Modifier.graphicsLayer {
                        val scale = 1f - 0.1f * back()
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                } else {
                    Modifier
                },
            )
            // A touch on the sheet itself, between the tiles, does not close it.
            .pointerInput(Unit) { detectTapGestures { } }
            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            .background(colors.sheet)
            .semantics { paneTitle = title },
    ) {
        // The handle and the title: a drag here pulls the sheet down too.
        Column(
            Modifier
                .fillMaxWidth()
                .draggable(dragState, Orientation.Vertical, onDragStopped = { velocity -> settle(velocity) }),
        ) {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 2.dp)
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.ink.copy(alpha = 0.22f)),
            )
            SheetHeader(
                title = title,
                searching = searching,
                query = query,
                onQuery = { query = it },
                onSearch = { searching = true },
                onEndSearch = {
                    query = ""
                    searching = false
                },
                colors = colors,
            )
        }
        val named = modules.map { it to stringResource(it.spec.labelRes) }
        val shown = filterModules(named, query)
        Column(
            Modifier
                .weight(1f, fill = false)
                .nestedScroll(pull)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .padding(top = 4.dp, bottom = underRound + 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (shown.isEmpty()) {
                Text(
                    stringResource(R.string.all_none),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.ink,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp),
                )
            }
            ModuleFamily.entries.forEach { family ->
                val inFamily = shown.filter { it.family == family }
                if (inFamily.isNotEmpty()) GroupPanel(family, inFamily, layout, colors, onOpen)
            }
        }
    }
}

/** A tablet keeps the sheet at the width of a phone, centered (DESIGN-4 du 04/12). */
private val SHEET_MAX_WIDTH = 640.dp

/** « Tout Familia » and its round magnifier; or the field « Chercher un module » and its ✕. */
@Composable
private fun SheetHeader(
    title: String,
    searching: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onSearch: () -> Unit,
    onEndSearch: () -> Unit,
    colors: SheetColors,
) {
    val focus = remember { FocusRequester() }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = if (searching) 12.dp else 20.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searching) {
            OutlinedTextField(
                value = query,
                onValueChange = onQuery,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.all_search)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Fam.Surface,
                    unfocusedContainerColor = Fam.Surface,
                    focusedBorderColor = colors.ink,
                    focusedTextColor = Fam.Ink,
                    unfocusedTextColor = Fam.Ink,
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 56.dp)
                    .focusRequester(focus),
            )
            Spacer(Modifier.width(8.dp))
            RoundAction(Icons.Outlined.Close, stringResource(R.string.all_search_close), colors, onEndSearch)
            LaunchedEffect(Unit) { focus.requestFocus() }
        } else {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 23.sp, fontWeight = FontWeight.SemiBold),
                color = colors.ink,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            RoundAction(Icons.Outlined.Search, stringResource(R.string.all_search), colors, onSearch)
        }
    }
}

/** A round tonal action of 48 dp (the magnifier, the ✕ of the search). */
@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, colors: SheetColors, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(colors.panel)
            .then(colors.border?.let { Modifier.border(it.width, it.color, CircleShape) } ?: Modifier)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { onClick(); true }
            },
    ) {
        Icon(icon, contentDescription = null, tint = colors.ink, modifier = Modifier.size(26.dp))
    }
}

/** A group in its beige panel: the dot of its color and its name, then its modules. */
@Composable
private fun GroupPanel(family: ModuleFamily, modules: List<AllModule>, layout: SheetLayout, colors: SheetColors, onOpen: (AllModule) -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.panel)
            .then(colors.border?.let { Modifier.border(it.width, it.color, shape) } ?: Modifier)
            .padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(start = 10.dp, bottom = 2.dp)
                .semantics(mergeDescendants = true) { heading() },
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(family.dot))
            Text(
                stringResource(family.labelRes),
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                color = colors.panelInk,
                modifier = Modifier.padding(start = 6.dp),
            )
        }
        if (layout == SheetLayout.Lines) {
            modules.forEach { ModuleLine(it, colors, onOpen) }
        } else {
            modules.chunked(layout.columns).forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEach { ModuleCell(it, layout, colors, onOpen, Modifier.weight(1f)) }
                    repeat(layout.columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** The text of a module: never cut inside a word (« Qui » then « est‑ce ? » at worst). */
@Composable
private fun nameStyle() = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading, hyphens = Hyphens.None)

/**
 * The whole tile is the target (≥ 80 × 85 dp): under the finger, a dark veil of 9 % in its corners of
 * 18 dp with the ripple, the layout does not move. TalkBack reads « Sondages, 2 nouveautés ».
 */
@Composable
private fun ModuleCell(module: AllModule, layout: SheetLayout, colors: SheetColors, onOpen: (AllModule) -> Unit, modifier: Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .pressable(module, colors, onOpen)
            .padding(horizontal = 2.dp, vertical = 8.dp),
    ) {
        ModuleRound(module, layout.round, colors, badge = true)
        Text(
            stringResource(module.spec.labelRes),
            fontSize = FamSize.Text,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
            textAlign = TextAlign.Center,
            style = nameStyle(),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
        )
    }
}

/** From 200 %: one line per module, its round, its name, the badge on the right. */
@Composable
private fun ModuleLine(module: AllModule, colors: SheetColors, onOpen: (AllModule) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .pressable(module, colors, onOpen)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        ModuleRound(module, SheetLayout.Lines.round, colors, badge = false)
        Text(
            stringResource(module.spec.labelRes),
            fontSize = FamSize.Title,
            fontWeight = FontWeight.Bold,
            color = colors.ink,
            style = nameStyle(),
            modifier = Modifier
                .weight(1f)
                .padding(start = 14.dp, end = 8.dp),
        )
        if (module.badge > 0) NewsBadge(module.badge, colors)
    }
}

@Composable
private fun Modifier.pressable(module: AllModule, colors: SheetColors, onOpen: (AllModule) -> Unit): Modifier {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val news = if (module.badge > 0) pluralStringResource(R.plurals.home_r1_all_news, module.badge, module.badge) else null
    val shape = RoundedCornerShape(18.dp)
    return this
        .clip(shape)
        .background(if (pressed) colors.ink.copy(alpha = 0.09f) else Color.Transparent)
        .clickable(interactionSource = touch, indication = ripple(), role = Role.Button) { onOpen(module) }
        // Emoji and badge are decorative: the name, then « 2 nouveautés ».
        .semantics(mergeDescendants = true) { if (news != null) stateDescription = news }
}

/** The emoji in its round tinted by its group; the yellow badge leans out on its right. */
@Composable
private fun ModuleRound(module: AllModule, size: Dp, colors: SheetColors, badge: Boolean) {
    // The emoji follows the round, not the text size, so that 🎁🎁 always fits in it.
    val emoji = with(LocalDensity.current) { (size * 0.43f).toSp() }
    Box(Modifier.size(size)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(module.family.round),
        ) {
            val icon = module.spec.icon
            if (icon != null) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.62f),
                )
            } else {
                fr.familia.app.core.ui.ModuleEmoji(module.spec.emoji, size = emoji, double = module.spec.double)
            }
        }
        if (badge && module.badge > 0) {
            NewsBadge(module.badge, colors, Modifier.align(Alignment.TopEnd).offset(x = 12.dp, y = (-4).dp))
        }
    }
}

/** The yellow count of what is new, edged with the color of its panel. */
@Composable
private fun NewsBadge(count: Int, colors: SheetColors, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
            .clip(CircleShape)
            .background(Fam.Highlight)
            .border(2.dp, colors.panel, CircleShape)
            .padding(horizontal = 6.dp)
            .clearAndSetSemantics { },
    ) {
        Text(if (count > 9) "9+" else count.toString(), fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold, color = Fam.Ink, maxLines = 1)
    }
}
