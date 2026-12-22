package fr.familia.app.feature.home

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import fr.familia.app.R
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.model.Surprise
import fr.familia.app.core.model.surprisesToConfirm
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalSpecialLook
import fr.familia.app.core.theme.photoTile
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.dayShortLabel
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.RsvpChoices
import fr.familia.app.core.ui.formatTime
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.usefulTextMaxLines
import fr.familia.app.feature.trips.now.NowTravelling
import fr.familia.app.feature.trips.now.TripDeparture
import java.time.LocalDate

/*
 * « Ma journée » dans la gazette (piste B, validée le 29/11) : plus de fermeture éclair ni d'écran à
 * part. Un bandeau de verre crème en haut du mur, replié par défaut : « ☀️ Ma journée · 3 à répondre ⌄ »
 * et l'action la plus urgente avec son bouton. Un toucher le déplie sur place, une ligne par chose
 * (à répondre, événement, défi), puis « Tout voir dans le Planning ». Au défilement, une pastille
 * collée en haut, seulement si une action est attendue.
 */

/** One line of the banner: what, its detail, and its one button. */
data class MyDayLine(
    val key: String,
    val emoji: String,
    val title: String,
    val detail: String?,
    val action: String,
    /** An event to answer: « Je viens » · « Peut-être » · « Non » under the line in place of [action]. */
    val onAnswer: ((RsvpStatus) -> Unit)? = null,
    /** The page of the event to answer, where its place and its details are (ACC-13); null for an event of another family. */
    val onOpen: (() -> Unit)? = null,
    /** A line drawn by its feature (« L'histoire sans fin » and its two buttons, maquette R). */
    val content: (@Composable () -> Unit)? = null,
    /** « Plus tard » beside [action]: the line leaves until tomorrow (REG-102). Null: it only leaves once done. */
    val onLater: (() -> Unit)? = null,
    val onAction: () -> Unit,
)

/** The cream glass of the banner (prototype piste B). */
private val BannerCream = Color(0xF2FFFAF2)
private val BannerBrown = Fam.Ink
private val BannerSoft = Fam.InkSoft
private val BannerRed = Fam.Danger
private val BannerLink = Fam.Accent
private val BannerRule = Color(0x1F3A2A1A)

/**
 * The banner at the top of the gazette. [answers] wait for me (their count is the red badge), then
 * [others] (the event of the day or the next one, the challenge). Folded, it shows its first line and
 * the most urgent answer; a calm day says [calm] (« Rien d'urgent ») on one line.
 * [extra] goes under the lines when unfolded (the places shared with me).
 */
@Composable
fun MyDayBanner(
    answers: List<MyDayLine>,
    others: List<MyDayLine>,
    calm: String,
    open: Boolean,
    onToggle: () -> Unit,
    onOpenPlanning: () -> Unit,
    modifier: Modifier = Modifier,
    extra: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier
            .fillMaxWidth()
            // DEV-1 (20/12): in glass on a photo, like the tiles of the gazette.
            .photoTile(FamRadius.LargeShape, BannerCream)
            .animateContentSize(),
    ) {
        BannerTop(answers.size, calm, open, onToggle)
        if (!open) {
            answers.firstOrNull()?.let { first ->
                Rule()
                BannerRow(first)
            }
        } else {
            (answers + others).forEach { line ->
                Rule()
                BannerRow(line)
            }
            extra?.let {
                Rule()
                Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) { it() }
            }
            Rule()
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button, onClick = onOpenPlanning),
            ) {
                Text(stringResource(R.string.home_banner_planning), color = BannerLink, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

/** « ☀️ Ma journée [3] à répondre ⌄ », the whole width a button of 56 dp that folds or unfolds. */
@Composable
private fun BannerTop(count: Int, calm: String, open: Boolean, onToggle: () -> Unit) {
    val title = stringResource(R.string.home_photo_my_day)
    val said = if (count > 0) pluralStringResource(R.plurals.home_banner_count, count, count) else calm
    val state = stringResource(if (open) R.string.home_banner_unfolded else R.string.home_banner_folded)
    // The count and « à répondre », beside the title, or on their own line in large text (AUDIT-25, ACC-03)
    // and on a small phone, where « à répon… » was cut (audit design 20/12).
    val big = isLargeText() || LocalConfiguration.current.screenWidthDp < NARROW_PHONE_DP
    val saidPart = @Composable { start: androidx.compose.ui.unit.Dp, modifier: Modifier ->
        if (count > 0) {
            CountBadge(count, Modifier.padding(start = start))
            Text(
                stringResource(R.string.home_banner_to_answer),
                color = BannerSoft,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                maxLines = usefulTextMaxLines(),
                overflow = TextOverflow.Ellipsis,
                modifier = modifier.padding(start = 8.dp),
            )
        } else {
            Text(
                calm,
                color = BannerSoft,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                maxLines = usefulTextMaxLines(),
                overflow = TextOverflow.Ellipsis,
                modifier = modifier.padding(start = start),
            )
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onToggle)
            .clearAndSetSemantics {
                contentDescription = "$title, $said"
                stateDescription = state
                role = Role.Button
                heading()
            }
            .padding(start = 16.dp, end = 8.dp, bottom = if (big) 8.dp else 0.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text("☀️", fontSize = FamSize.Title)
            Text(
                title,
                color = BannerBrown,
                fontSize = FamSize.Lead,
                // Thèmes spéciaux: « À la une » in the title font of the theme, the rest in Nunito.
                fontFamily = LocalSpecialLook.current?.titleFont,
                fontWeight = LocalSpecialLook.current?.titleWeight ?: FontWeight.ExtraBold,
                maxLines = usefulTextMaxLines(),
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp).then(if (big) Modifier.weight(1f) else Modifier),
            )
            if (!big) saidPart(10.dp, Modifier.weight(1f))
            Chevron(open, Modifier.padding(start = 8.dp))
        }
        if (big) {
            Row(verticalAlignment = Alignment.CenterVertically) { saidPart(0.dp, Modifier.weight(1f)) }
        }
    }
}

/** Under this width (a phone of 320 dp), « 1 à répondre » goes under « À la une ». */
private const val NARROW_PHONE_DP = 360

/** As wide as it is high at least, and [min] wide: a figure alone stays in a round when the text grows. */
private fun Modifier.atLeastSquare(min: Dp): Modifier = layout { measurable, constraints ->
    val height = measurable.minIntrinsicHeight(constraints.maxWidth)
    val width = maxOf(min.roundToPx(), height).coerceAtMost(constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(minWidth = maxOf(constraints.minWidth, width)))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** The red round with the number of actions. */
@Composable
private fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Text(
        count.toString(),
        color = Color.White,
        fontSize = FamSize.Note,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center,
        maxLines = 1,
        // A round, never an oval, at every size of the text (GAZ-22, ACC-115): as wide as it is high at least.
        modifier = modifier.atLeastSquare(28.dp).clip(CircleShape).background(LocalSpecialLook.current?.badge ?: BannerRed).padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** ⌄ or ⌃ in a white round of 40 dp. */
@Composable
private fun Chevron(open: Boolean, modifier: Modifier = Modifier) {
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(40.dp).clip(CircleShape).background(Color.White)) {
        Icon(
            if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
            contentDescription = null,
            tint = BannerBrown,
        )
    }
}

@Composable
private fun Rule() {
    Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(BannerRule))
}

/** One thing of the day, with its button (« Répondre », « Voir », « Ouvrir ») of 56 dp to touch. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BannerRow(line: MyDayLine) {
    line.content?.let {
        it()
        return
    }
    val onAnswer = line.onAnswer
    if (onAnswer != null) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
            val opens = line.onOpen?.let { Modifier.clip(FamRadius.SmallShape).clickable(role = Role.Button, onClickLabel = stringResource(R.string.home_banner_open_event), onClick = it) } ?: Modifier
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().then(opens).heightIn(min = 56.dp)) {
                ModuleEmoji(line.emoji, FamSize.Figure)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(line.title, color = BannerBrown, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, maxLines = if (isLargeText()) 4 else 2, overflow = TextOverflow.Ellipsis)
                    line.detail?.let {
                        Text(it, color = BannerSoft, fontSize = FamSize.Note, fontWeight = FontWeight.SemiBold, maxLines = usefulTextMaxLines(), overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // AUDIT-3 (19/12): the track on the whole width of the banner, under the line.
            RsvpChoices(null, onChoose = onAnswer, modifier = Modifier.padding(top = 6.dp), who = line.title)
        }
        return
    }
    val big = isLargeText()
    val action = @Composable { modifier: Modifier ->
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .heightIn(min = 56.dp)
                .clip(FamRadius.Circle)
                .clickable(role = Role.Button, onClickLabel = line.title, onClick = line.onAction)
                .padding(start = 8.dp, end = 4.dp),
        ) {
            Text(
                line.action,
                color = Color.White,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.ExtraBold,
                maxLines = usefulTextMaxLines(),
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(FamRadius.Circle).background(BannerBrown).padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            ModuleEmoji(line.emoji, FamSize.Figure)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(line.title, color = BannerBrown, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold, maxLines = if (big) 4 else 2, overflow = TextOverflow.Ellipsis)
                line.detail?.let {
                    Text(it, color = BannerSoft, fontSize = FamSize.Note, fontWeight = FontWeight.SemiBold, maxLines = usefulTextMaxLines(), overflow = TextOverflow.Ellipsis)
                }
            }
            if (!big && line.onLater == null) action(Modifier)
        }
        // In large text the button goes under, so the words keep the whole width (« Aujourd'h / ui »).
        val later = line.onLater
        if (later != null) {
            FlowRow(Modifier.padding(start = 32.dp)) {
                action(Modifier)
                FamTextButton(stringResource(R.string.first_steps_later), onClick = later)
            }
        } else if (big) {
            action(Modifier.padding(start = 32.dp))
        }
    }
}

/**
 * The banner folded into a pill of 56 dp at the top of the screen while the gazette scrolls down (only
 * while something waits, règle 1 du 29/11): a touch brings the gazette back to the top, unfolded.
 */
@Composable
fun MyDayPill(count: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val title = stringResource(R.string.home_photo_my_day)
    val spoken = stringResource(R.string.home_banner_pill_a11y, pluralStringResource(R.plurals.home_banner_count, count, count))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, FamRadius.LargeShape)
            .clip(FamRadius.LargeShape)
            // Opaque: through a clear cream the shadow drew a second edge (ACC-24).
            .background(Fam.Cream)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
            }
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp),
    ) {
        Text("☀️", fontSize = FamSize.Body)
        val special = LocalSpecialLook.current
        Text(title, color = BannerBrown, fontSize = FamSize.Text, fontFamily = special?.titleFont, fontWeight = special?.titleWeight ?: FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 8.dp))
        CountBadge(count, Modifier.padding(start = 8.dp))
        Text(
            stringResource(R.string.home_banner_to_answer),
            color = BannerSoft,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            maxLines = usefulTextMaxLines(),
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp).weight(1f),
        )
        Chevron(open = false, Modifier.padding(start = 8.dp))
    }
}

/**
 * The thing of the banner after the answers: the first one of today, else the first of the next days
 * of the frise. Null: nothing in the 7 days.
 */
internal fun nextOfTheDay(days: List<HomeDay>, today: LocalDate): Pair<LocalDate, DayItem>? =
    days.filter { !it.date.isBefore(today) }.sortedBy { it.date }.firstNotNullOfOrNull { day -> day.first?.let { day.date to it } }

/**
 * Whether the banner shows unfolded: folded by default, and as the member left it, until the next
 * day (« mémorisé jusqu'à la prochaine visite du lendemain »).
 */
internal fun bannerOpen(savedDay: Long?, savedOpen: Boolean, today: LocalDate): Boolean = savedDay == today.toEpochDay() && savedOpen

/**
 * Whether the banner shows unfolded: as the member left it, but folded while nothing waits, unless
 * a « rejoins-moi » is there or the member touched it (l'admin, 01/12).
 */
internal fun bannerShown(saved: Boolean, waiting: Int, joinMe: Boolean, touched: Boolean): Boolean =
    saved && (waiting > 0 || joinMe || touched)

/** Where the banner keeps whether it is unfolded, and the day it was. */
class MyDayBannerPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("familia", Context.MODE_PRIVATE)

    fun isOpen(today: LocalDate): Boolean =
        bannerOpen(prefs.getLong(DAY_KEY, Long.MIN_VALUE).takeIf { it != Long.MIN_VALUE }, prefs.getBoolean(OPEN_KEY, false), today)

    fun setOpen(open: Boolean, today: LocalDate) {
        prefs.edit {
            putBoolean(OPEN_KEY, open)
            putLong(DAY_KEY, today.toEpochDay())
        }
    }

    private companion object {
        const val OPEN_KEY = "myDayBannerOpen"
        const val DAY_KEY = "myDayBannerDay"
    }
}

/** A surprise of mine with proposals I have not rated yet: who it is for, and how many. */
data class PhotoSurpriseToRate(val surpriseId: String, val beneficiaryName: String, val count: Int)

/** The lines of the banner: [answers] first (their count is the badge), then [others]; [calm] when nothing waits. */
class MyDayLines(val answers: List<MyDayLine>, val others: List<MyDayLine>, val calm: String)

/**
 * What « Ma journée » showed, now in the banner (règle 3 du 29/11): the surprise of the day, the
 * answers, the votes and the surprises to rate, then the event of today (or the
 * next one of the 7 days) and the challenge of the month. The rest is in the Planning.
 */
@Composable
internal fun myDayLines(
    ready: HomeUiState.Ready,
    days: List<HomeDay>,
    surprises: List<Surprise>,
    toRate: List<PhotoSurpriseToRate>,
    actions: HomeActions,
    r1: HomeR1bisActions,
    onOpenChallenge: (() -> Unit)?,
    defiLine: fr.familia.app.feature.defis.DefiDayLine? = null,
    /** « 📍 À Port-Joie · Changer » (récit 135), for the member of the calendar of custody only. */
    custodyLine: MyDayLine? = null,
    /** AUDIT-28: « ✈️ Demain, départ pour … · Valise » or « 🧳 En voyage : … · Voir » ([travelLine]). */
    travelLine: MyDayLine? = null,
    /** AUDIT-28: « 🌱 Mes premiers pas · Continuer » for a new member, last of the list. */
    firstStepsLine: MyDayLine? = null,
    /** « L'histoire sans fin continue » (maquette R), among the answers while it waits for me. */
    taleLine: MyDayLine? = null,
): MyDayLines {
    val today = ready.today
    val reply = stringResource(R.string.home_banner_reply)
    val openLabel = stringResource(R.string.home_banner_open)
    val onOpenSurprise = actions.onOpenSurprise
    val answers = buildList {
        // The surprise of the day comes first, as in « À répondre » before.
        if (onOpenSurprise != null) {
            surprisesToConfirm(surprises, today)?.let { s ->
                val detail = if (s.count == 1) s.firstTitle else pluralStringResource(R.plurals.home_photo_surprises_count, s.count, s.count)
                add(
                    MyDayLine("surprise", "🎁", stringResource(R.string.home_photo_surprise_day), detail, stringResource(R.string.home_photo_surprise_confirm)) {
                        if (s.count == 1) onOpenSurprise(s.firstId) else actions.onOpenGifts()
                    },
                )
            }
        }
        taleLine?.let { add(it) }
        ready.todos.forEach { todo ->
            when (todo) {
                is HomeTodo.Answer -> {
                    val event = todo.event
                    val detail = event.time?.let { "${dayShortLabel(event.date, today)}\u00A0· ${formatTime(it)}" } ?: dayShortLabel(event.date, today)
                    val family = todo.family
                    // AUDIT-3 (17/12): the three answers of the page of the event under the line.
                    // AUDIT-3 (21/12): an event of another family of mine, its name first, answered there.
                    add(
                        MyDayLine(
                            family?.let { "answer-${it.id}-${event.id}" } ?: "answer-${event.id}",
                            fr.familia.app.core.ui.Picto.Calendar.emoji,
                            event.title,
                            withFamily(family, detail),
                            "",
                            onAction = {},
                            onOpen = if (family == null) ({ actions.onOpenEvent(event.id) }) else null,
                            onAnswer = { status -> if (family != null) r1.onAnswerIn(family.id, event.id, status) else r1.onAnswer(event.id, status) },
                        ),
                    )
                }
                // « À apporter » (20/12): until the list is complete or I say « Non concerné »; once I bring
                // something, « Ouvrir » instead of « Répondre ».
                is HomeTodo.Bring -> {
                    val event = todo.event
                    val detail = "${dayShortLabel(event.date, today)} · ${pluralStringResource(R.plurals.bring_count, todo.taken, todo.taken, todo.total)}"
                    val family = todo.family
                    add(
                        MyDayLine(family?.let { "bring-${it.id}-${event.id}" } ?: "bring-${event.id}", "🧺", elidedStringResource(R.string.home_banner_bring_title, event.title), withFamily(family, detail), if (todo.mine) openLabel else reply) {
                            if (family != null) actions.onOpenEventIn(family.id, event.id) else actions.onOpenEvent(event.id)
                        },
                    )
                }
                is HomeTodo.Vote -> add(
                    MyDayLine("vote-${todo.poll.id}", "🗳️", todo.poll.question, elidedStringResource(R.string.home_r1_poll_by, todo.poll.authorName), stringResource(R.string.home_r1_vote)) {
                        actions.onOpenPoll(todo.poll.id)
                    },
                )
            }
        }
        if (onOpenSurprise != null) {
            toRate.forEach { rate ->
                val title = if (rate.beneficiaryName.isBlank()) {
                    stringResource(R.string.home_photo_surprise_rate_anonymous)
                } else {
                    elidedStringResource(R.string.home_photo_surprise_rate_title, rate.beneficiaryName)
                }
                add(
                    MyDayLine("rate-${rate.surpriseId}", "🎁", title, pluralStringResource(R.plurals.home_photo_surprise_rate_count, rate.count, rate.count), reply) {
                        onOpenSurprise(rate.surpriseId)
                    },
                )
            }
        }
    }
    val todayItems = days.firstOrNull { it.date == today }?.items.orEmpty()
    // The event that waits for an answer is already above: it is not repeated as « the next thing » (retour d'essai du 03/12).
    val answeredEvents = ready.todos.mapNotNull { (it as? HomeTodo.Answer)?.event?.id ?: (it as? HomeTodo.Bring)?.event?.id }.toSet()
    val next = nextOfTheDay(days, today)?.takeUnless { (_, item) -> (item.open as? DayOpen.Event)?.id in answeredEvents }
    val others = buildList {
        custodyLine?.let { add(it) }
        travelLine?.let { add(it) }
        if (todayItems.size >= 2) {
            // « 2 choses aujourd'hui · Prochaine : Dentiste à 17 h 30 » (prototype v225): the Planning tells the rest.
            val first = todayItems.first()
            val firstWhat = first.family?.let { "${dayItemWhat(first)} (${it.name})" } ?: dayItemWhat(first)
            val at = first.time?.let { "$firstWhat à ${formatTime(it)}" } ?: firstWhat
            add(
                MyDayLine("day", fr.familia.app.core.ui.Picto.Calendar.emoji, pluralStringResource(R.plurals.home_banner_today_count, todayItems.size, todayItems.size), stringResource(R.string.home_banner_today_next, at), openLabel) {
                    actions.onOpenPlanning()
                },
            )
        } else if (next != null) {
            val (date, item) = next
            val day = dayShortLabel(date, today)
            add(MyDayLine("day", dayItemEmoji(item), dayItemWhat(item), withFamily(item.family, item.time?.let { "$day\u00A0· ${formatTime(it)}" } ?: day), openLabel) { openDayItem(item, actions) })
        }
        // Le défi du mois (récit 35 ter): « Défi du mois : Le mois de Noël · 3 / 9 · encore 21 jours · Partager ›», all the month.
        onOpenChallenge?.let {
            if (defiLine != null) {
                add(MyDayLine("challenge", "🏆", defiLine.title, defiLine.detail, stringResource(R.string.defi_myday_share), onAction = it))
            } else {
                add(MyDayLine("challenge", "🏆", stringResource(R.string.home_banner_challenge), null, stringResource(R.string.home_banner_see), onAction = it))
            }
        }
        firstStepsLine?.let { add(it) }
    }
    // Only « Rien d'urgent » on the folded line, never the start of the next thing (l'admin, 01/12): it is in the list.
    // Thèmes spéciaux: the word of the theme where the app already says « Rien d'urgent » (Piraterie…).
    val calm = stringResource(LocalSpecialLook.current?.calm ?: R.string.home_banner_calm)
    return MyDayLines(answers, others, calm)
}

@Composable
private fun dayItemWhat(item: DayItem): String =
    if (item.open is DayOpen.Birthday) elidedStringResource(R.string.home_r1_birthday, item.what) else item.what

private fun dayItemEmoji(item: DayItem): String = when (item.open) {
    is DayOpen.Birthday -> "🎂"
    is DayOpen.Event -> fr.familia.app.core.ui.Picto.Calendar.emoji
}

/**
 * AUDIT-3 (21/12): « Famille 2 · Demain · 18 h » for a line of another family of mine, as the Planning
 * marks it; the line of the open family unchanged.
 */
internal fun withFamily(family: fr.familia.app.core.family.FamilyTag?, detail: String): String =
    if (family == null) detail else "${family.name} · $detail"

/** A thing of the frise opens its page, as its line of the day did; a birthday without envies opens the Planning. */
private fun openDayItem(item: DayItem, actions: HomeActions) {
    when (val target = item.open) {
        is DayOpen.Event -> item.family?.let { actions.onOpenEventIn(it.id, target.id) } ?: actions.onOpenEvent(target.id)
        is DayOpen.Birthday -> actions.onOpenWishes?.invoke(target.memberId) ?: actions.onOpenPlanning()
    }
}

/**
 * AUDIT-28 (18/12): the cards « Départ » and « En ce moment » of the old Accueil, now a line of the
 * banner. The day before and on the day of a trip I go on: « ✈️ Demain, départ pour Ajaccio ·
 * Valise » (opens the Valise); during a trip: « 🧳 En voyage : Corse · Jour 3 · Voir » (opens the
 * trip). The departure wins over a trip under way. Null otherwise. Never in the red count.
 */
@Composable
internal fun travelLine(
    departure: TripDeparture?,
    now: NowTravelling?,
    onPacking: (tripId: String) -> Unit,
    onOpenTrip: (tripId: String) -> Unit,
): MyDayLine? {
    if (departure != null) {
        val where = departure.place ?: departure.title
        return MyDayLine(
            key = "departure-${departure.tripId}",
            emoji = "✈️",
            title = stringResource(if (departure.tomorrow) R.string.departure_tomorrow else R.string.departure_today, where),
            detail = null,
            action = stringResource(R.string.departure_packing),
            onAction = { onPacking(departure.tripId) },
        )
    }
    if (now == null) return null
    return MyDayLine(
        key = "travelling-${now.tripId}",
        emoji = "🧳",
        title = stringResource(R.string.home_banner_travelling, now.title),
        detail = stringResource(R.string.home_banner_travelling_day, now.day),
        action = stringResource(R.string.home_banner_see),
        onAction = { onOpenTrip(now.tripId) },
    )
}
