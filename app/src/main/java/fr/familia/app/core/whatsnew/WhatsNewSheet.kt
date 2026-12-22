package fr.familia.app.core.whatsnew

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.data.AppConfig
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.discover.DiscoverModule
import fr.familia.app.feature.discover.DiscoverPreferences

/**
 * Opens « Quoi de neuf ? » once per opening, when there are cards for [currentMember] (PRD, récit
 * 6 septies). [freshInstall]: this opening showed the tutorial. Nothing shows and nothing is kept
 * in « Voir comme ». Once a card is seen, « À découvrir » skips its module (AVIS-19).
 */
@Composable
fun WhatsNewHost(
    appConfig: AppConfig?,
    currentMember: Member,
    installedVersion: Long,
    freshInstall: Boolean,
    // The admin principal alone reads the corrections (AUDIT-10); null while the family loads.
    owner: Boolean?,
    onOpen: (WhatsNewTarget) -> Unit,
    /** Another sheet is already up (a new version): the news come after it, never over it (ACC-23). */
    waiting: Boolean = false,
    onShown: (Boolean) -> Unit = {},
) {
    if (LocalViewAs.current.viewed != null) return
    val context = LocalContext.current
    val decider = remember(context) { WhatsNewDecider(WhatsNewPreferences(context.applicationContext)) }
    val discover = remember(context) { DiscoverPreferences(context.applicationContext) }
    // Decided once per opening: a module switched on meanwhile shows at the next one.
    var decided by rememberSaveable(currentMember.id) { mutableStateOf(false) }
    var cards by remember(currentMember.id) { mutableStateOf(emptyList<ShownCard>()) }
    val child = WhatsNew.isChild(currentMember.profile)
    LaunchedEffect(appConfig != null, owner != null, currentMember.id) {
        // Noted at once, even before config/app is read, so a new install closed early stays one.
        if (freshInstall) decider.noteFreshInstall(currentMember.id)
        if (appConfig == null || owner == null || decided) return@LaunchedEffect
        decided = true
        cards = decider.cardsToShow(currentMember.id, appConfig.whatsNew, installedVersion, child, owner)
    }
    if (cards.isEmpty() || waiting) return
    TellShown(onShown)
    val close = { later: Boolean ->
        if (later) decider.postpone(currentMember.id, cards) else decider.markSeen(currentMember.id, cards)
        val modules = DiscoverModule.entries.filter { m -> cards.any { it.card.feature == m.key } }.map { it.key }
        if (modules.isNotEmpty()) discover.save(currentMember.id, discover.load(currentMember.id) + modules)
        cards = emptyList()
    }
    // Just after an update (maquette mise-a-jour v2, E): « C'est à jour · version x.y.z » heads the sheet.
    val upToDate = cards.firstOrNull { it.release.versionCode == installedVersion }?.release?.versionName?.takeIf { it.isNotBlank() }
    WhatsNewSheet(cards, child, upToDate = upToDate, onGo = { close(false) }, onLater = { close(true) }, onTry = { target ->
        close(false)
        onOpen(target)
    })
}

/** The sheets that may open by themselves when Familia opens. */
enum class OpeningSheet { News, NewVersion }

/**
 * One sheet at a time at the opening (ACC-23): the first one up keeps the place until it leaves. Both ready in
 * the same frame, the second to come finds the place taken and waits; neither gives way to the other forever.
 */
class OpeningSheetTurn {
    private var up: OpeningSheet? by mutableStateOf(null)

    /** Another sheet than [sheet] is up. */
    fun mustWait(sheet: OpeningSheet): Boolean = up != null && up != sheet

    /** [sheet] comes up when [shown], or leaves. */
    fun tell(sheet: OpeningSheet, shown: Boolean) {
        if (shown) {
            if (up == null) up = sheet
        } else if (up == sheet) {
            up = null
        }
    }
}

/** Tells [onShown] that a sheet is up, then that it is gone. */
@Composable
fun TellShown(onShown: (Boolean) -> Unit) {
    val latest by rememberUpdatedState(onShown)
    DisposableEffect(Unit) {
        latest(true)
        onDispose { latest(false) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhatsNewSheet(
    cards: List<ShownCard>,
    child: Boolean,
    onGo: () -> Unit,
    onLater: () -> Unit,
    onTry: (WhatsNewTarget) -> Unit,
    upToDate: String? = null,
) {
    // The cream glass over the photo of the app (maquette du 01/12): always light, brown ink.
    ModalBottomSheet(
        onDismissRequest = onLater,
        containerColor = WhatsNewSheetColor,
        contentColor = GlassColors.Brown,
        dragHandle = { BottomSheetDefaults.DragHandle(color = WhatsNewDots.Off) },
    ) {
        WhatsNewSheetContent(cards, child, onGo, onLater, onTry, upToDate)
    }
}

/** The cream of the sheet, nearly opaque so the texts keep their contrast on any photo. */
internal val WhatsNewSheetColor = GlassColors.Cream.copy(alpha = 0.97f)

/**
 * The content of the sheet, apart for previews and screenshots: one novelty per page, swiped, with
 * its big colored tile, « Essayer », the dots, « C'est parti » and « Plus tard ». The corrections come
 * last, as a ticked list (maquette design/quoi-de-neuf/quoi-de-neuf-v1, 01/12).
 */
@Composable
fun WhatsNewSheetContent(
    cards: List<ShownCard>,
    child: Boolean,
    onGo: () -> Unit,
    onLater: () -> Unit,
    onTry: (WhatsNewTarget) -> Unit,
    upToDate: String? = null,
) {
    val pager = rememberPagerState { cards.size }
    GlassInk {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (upToDate != null) {
                Text(
                    stringResource(R.string.whats_new_up_to_date, upToDate),
                    color = UpToDateInk,
                    fontWeight = FontWeight.Black,
                    fontSize = FamSize.Note,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(UpToDateGreen)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
            HorizontalPager(pager, pageSpacing = 18.dp, verticalAlignment = Alignment.Top) { page ->
                WhatsNewPage(cards[page], child, onTry)
            }
            if (cards.size > 1) {
                val page = pager.currentPage
                val position = stringResource(R.string.whats_new_position, page + 1, cards.size)
                Row(
                    Modifier.padding(top = 14.dp, bottom = 6.dp).semantics { contentDescription = position },
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(cards.size) { index ->
                        Box(
                            Modifier
                                .size(width = if (index == page) 26.dp else 9.dp, height = 9.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (index == page) WhatsNewDots.On else WhatsNewDots.Off),
                        )
                    }
                }
                // Without the peek of the next card, this line still says there is more (retour du 17/11).
                if (page < cards.size - 1) {
                    Text(
                        pluralStringResource(R.plurals.whats_new_swipe_hint, cards.size - page - 1, cards.size - page - 1),
                        color = GlassColors.Soft,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = FamSize.Note,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            FamButton(stringResource(R.string.whats_new_go), onClick = onGo, modifier = Modifier.fillMaxWidth())
            FamTextButton(stringResource(R.string.whats_new_later), onClick = onLater, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
}

/** « C'est à jour » (maquette mise-a-jour v2, E): dark green on a pale green. */
private val UpToDateGreen = Fam.SuccessPale
private val UpToDateInk = Fam.Success

/** The dots of the sheet: the page shown is a long brown pill, the others small beige dots. */
internal object WhatsNewDots {
    val On = GlassColors.Brown
    val Off = Color(0xFFD9CDBB)
}

/**
 * One page of the sheet: « NOUVEAU · VERSION 0.2.801 » in orange (« ET AUSSI, CORRIGÉ » in green for the
 * corrections), the big tile, the title, then the sentence and « Essayer », or the ticked list.
 */
@Composable
private fun WhatsNewPage(shown: ShownCard, child: Boolean, onTry: (WhatsNewTarget) -> Unit) {
    val card = shown.card
    val target = card.target
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val label = when {
            card.fixes -> stringResource(R.string.whats_new_sheet_fixes_label)
            shown.release.versionName.isNotBlank() -> stringResource(R.string.whats_new_sheet_label_version, shown.release.versionName)
            else -> stringResource(R.string.whats_new_sheet_label)
        }
        Text(
            label.uppercase(java.util.Locale.FRANCE),
            color = if (card.fixes) GlassColors.Green else GlassColors.Orange,
            fontWeight = FontWeight.ExtraBold,
            fontSize = FamSize.Note,
            letterSpacing = 1.5.sp,
            textAlign = TextAlign.Center,
        )
        WhatsNewTile(card, size = 116.dp, radius = 36.dp, emojiSize = 58.sp, modifier = Modifier.padding(top = 12.dp, bottom = 14.dp))
        Text(
            card.titleFor(child),
            fontWeight = FontWeight.ExtraBold,
            fontSize = FamSize.Large,
            lineHeight = 28.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (card.fixes) {
            FixesList(fixLines(card.bodyFor(child)), Modifier.padding(top = 14.dp))
        } else {
            Text(
                card.bodyFor(child),
                color = WhatsNewInk.Body,
                fontWeight = FontWeight.SemiBold,
                fontSize = FamSize.Body,
                lineHeight = 22.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
            if (target != null) {
                FamButton(
                    stringResource(R.string.whats_new_try),
                    onClick = { onTry(target) },
                    kind = FamButtonKind.Secondary,
                    modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
                )
            }
        }
    }
}

/** The colored tile of a card: the emoji of its screen on its pale color, a wrench for the corrections. */
@Composable
internal fun WhatsNewTile(card: WhatsNewCard, size: Dp, radius: Dp, emojiSize: TextUnit, modifier: Modifier = Modifier) {
    val target = card.target
    val emoji = when {
        card.fixes -> WhatsNewTarget.FIXES_EMOJI
        target != null -> target.emoji
        else -> WhatsNewTarget.DEFAULT_EMOJI
    }
    val tint = when {
        card.fixes -> WhatsNewTarget.fixesTint
        target != null -> target.tint
        else -> WhatsNewTarget.defaultTint
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clip(RoundedCornerShape(radius)).background(tint).clearAndSetSemantics { },
    ) {
        ModuleEmoji(emoji, emojiSize)
    }
}

/** The lines of a corrections card, without the « • » or « - » the workflow may put before them. */
internal fun fixLines(body: String): List<String> = body.lines()
    .map { it.trim().removePrefix("•").removePrefix("-").removePrefix("✓").trim() }
    .filter { it.isNotEmpty() }

/** The corrections as a ticked list, in a small white card ([framed]) or straight on the glass. */
@Composable
internal fun FixesList(lines: List<String>, modifier: Modifier = Modifier, framed: Boolean = true) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (framed) {
                    Modifier.clip(shape).background(Color.White).border(1.5.dp, WhatsNewInk.Edge, shape).padding(horizontal = 14.dp, vertical = 12.dp)
                } else {
                    Modifier
                },
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        lines.forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✓", color = GlassColors.Green, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Text, modifier = Modifier.clearAndSetSemantics { })
                Text(line, fontWeight = FontWeight.SemiBold, fontSize = FamSize.Text, lineHeight = 20.sp, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** The inks of « Quoi de neuf ? » on the cream glass. */
internal object WhatsNewInk {
    val Body = Color(0xFF5A4A3A)
    val Edge = Color(0xFFE6DAC8)
}

/** Fictional cards, for previews and screenshots. */
internal val previewWhatsNew = WhatsNewRelease(
    id = "exemple",
    versionCode = 200,
    versionName = "1.200",
    cards = listOf(
        WhatsNewCard("carnet", "Le carnet de recettes", "Garde les plats de la famille et ajoute la photo du tien.", open = "recipes"),
        WhatsNewCard(
            "voyages", "Les voyages", "Prépare le prochain voyage et dis «\u00A0bien arrivé\u00A0» en un geste.",
            childBody = "Regarde où part la famille et ajoute tes photos.", open = "trips",
        ),
        WhatsNewCard("theme", "Plus de couleurs", "Choisis la couleur de l'appli dans les réglages."),
        WhatsNewCard(
            "corrections-200", "Ce qui a été corrigé",
            "• Cadeaux s'ouvre tout en haut\n• La photo d'une fiche s'ouvre en plein écran", fixes = true,
        ),
    ),
)

@FamiliaPreviews
@Composable
private fun WhatsNewSheetPreview() {
    FamiliaTheme {
        Surface(color = WhatsNewSheetColor) {
            WhatsNewSheetContent(previewWhatsNew.cards.map { ShownCard(it, previewWhatsNew) }, child = false, onGo = {}, onLater = {}, onTry = {})
        }
    }
}
