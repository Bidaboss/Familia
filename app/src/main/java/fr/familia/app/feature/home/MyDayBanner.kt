package fr.familia.app.feature.home

import android.content.Context
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import fr.familia.app.R
import fr.familia.app.core.model.WeeklyQuestion
import fr.familia.app.core.model.HelpRequest
import fr.familia.app.core.model.Surprise
import fr.familia.app.core.model.surprisesToConfirm
import fr.familia.app.core.ui.dayShortLabel
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.helprequests.kindLabel
import fr.familia.app.feature.helprequests.whenLabel
import java.time.LocalDate
import java.util.Locale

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
    val onAction: () -> Unit,
)

/** The cream glass of the banner (prototype piste B). */
private val BannerCream = Color(0xF2FFFAF2)
private val BannerBrown = Color(0xFF3A2A1A)
private val BannerSoft = Color(0xFF7A6250)
private val BannerRed = Color(0xFFD8452F)
private val BannerLink = Color(0xFFC0461E)
private val BannerRule = Color(0x1F3A2A1A)

/**
 * The banner at the top of the gazette. [answers] wait for me (their count is the red badge), then
 * [others] (the event of the day or the next one, the challenge). Folded, it shows its first line and
 * the most urgent answer; a calm day says [calm] (« Rien d'urgent · Judo, demain ») on one line.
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
            .clip(RoundedCornerShape(24.dp))
            .background(BannerCream)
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
                Text(stringResource(R.string.home_banner_planning), color = BannerLink, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onToggle)
            .clearAndSetSemantics {
                contentDescription = "$title, $said"
                stateDescription = state
                role = Role.Button
                heading()
            }
            .padding(start = 16.dp, end = 8.dp),
    ) {
        Text("☀️", fontSize = 18.sp)
        Text(
            title,
            color = BannerBrown,
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
            modifier = Modifier.padding(start = 10.dp),
        )
        if (count > 0) {
            CountBadge(count, Modifier.padding(start = 10.dp))
            Text(
                stringResource(R.string.home_banner_to_answer),
                color = BannerSoft,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp).weight(1f),
            )
        } else {
            Text(
                calm,
                color = BannerSoft,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 10.dp).weight(1f),
            )
        }
        Chevron(open, Modifier.padding(start = 8.dp))
    }
}

/** The red round with the number of actions. */
@Composable
private fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    Text(
        count.toString(),
        color = Color.White,
        fontSize = 13.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier.clip(CircleShape).background(BannerRed).padding(horizontal = 8.dp, vertical = 1.dp),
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
@Composable
private fun BannerRow(line: MyDayLine) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
    ) {
        Text(line.emoji, fontSize = 20.sp, modifier = Modifier.clearAndSetSemantics { })
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(line.title, color = BannerBrown, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            line.detail?.let {
                Text(it, color = BannerSoft, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(28.dp))
                .clickable(role = Role.Button, onClickLabel = line.title, onClick = line.onAction)
                .padding(start = 8.dp, end = 4.dp),
        ) {
            Text(
                line.action,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(BannerBrown).padding(horizontal = 14.dp, vertical = 8.dp),
            )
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
            .shadow(6.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(BannerCream)
            .clickable(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
            }
            .heightIn(min = 56.dp)
            .padding(start = 16.dp, end = 4.dp),
    ) {
        Text("☀️", fontSize = 16.sp)
        Text(title, color = BannerBrown, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, modifier = Modifier.padding(start = 8.dp))
        CountBadge(count, Modifier.padding(start = 8.dp))
        Text(
            stringResource(R.string.home_banner_to_answer),
            color = BannerSoft,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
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

/** The lines of the banner: [answers] first (their count is the badge), then [others]; [calm] when nothing waits. */
class MyDayLines(val answers: List<MyDayLine>, val others: List<MyDayLine>, val calm: String)

/**
 * What « Ma journée » showed, now in the banner (règle 3 du 29/11): the surprise of the day, the
 * answers, the coups de main, the votes and the surprises to rate, then the event of today (or the
 * next one of the 7 days) and the challenge of the month. The rest is in the Planning.
 */
@Composable
internal fun myDayLines(
    ready: HomeUiState.Ready,
    days: List<HomeDay>,
    helpRequests: List<HelpRequest>,
    surprises: List<Surprise>,
    toRate: List<PhotoSurpriseToRate>,
    actions: HomeActions,
    r1: HomeR1bisActions,
    onOpenChallenge: (() -> Unit)?,
    weeklyToAnswer: WeeklyQuestion? = null,
    onOpenWeeklyQuestion: () -> Unit = {},
    defiLine: fr.familia.app.feature.defis.DefiDayLine? = null,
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
        val requests = helpRequests + ready.todos.filterIsInstance<HomeTodo.Help>().map { it.request }
        ready.todos.forEach { todo ->
            when (todo) {
                is HomeTodo.Answer -> {
                    val event = todo.event
                    val detail = event.time?.let { "${dayShortLabel(event.date, today)} · ${formatTime(it)}" } ?: dayShortLabel(event.date, today)
                    add(MyDayLine("answer-${event.id}", "📅", event.title, detail, stringResource(R.string.home_r1_going)) { r1.onAnswer(event.id, true) })
                }
                is HomeTodo.Vote -> add(
                    MyDayLine("vote-${todo.poll.id}", "🗳️", todo.poll.question, stringResource(R.string.home_r1_poll_by, todo.poll.authorName), stringResource(R.string.home_r1_vote)) {
                        actions.onOpenPoll(todo.poll.id)
                    },
                )
                is HomeTodo.Help -> Unit
            }
        }
        requests.distinctBy { it.id }.forEach { request ->
            val what = request.title.ifBlank { kindLabel(request.kind) }
            add(
                MyDayLine("help-${request.id}", "🤝", stringResource(R.string.home_banner_help, request.authorName), "$what · ${whenLabel(request, today)}", reply) {
                    actions.onOpenHelpRequest(request.id)
                },
            )
        }
        if (onOpenSurprise != null) {
            toRate.forEach { rate ->
                val title = if (rate.beneficiaryName.isBlank()) {
                    stringResource(R.string.home_photo_surprise_rate_anonymous)
                } else {
                    stringResource(R.string.home_photo_surprise_rate_title, rate.beneficiaryName)
                }
                add(
                    MyDayLine("rate-${rate.surpriseId}", "🎁", title, pluralStringResource(R.plurals.home_photo_surprise_rate_count, rate.count, rate.count), reply) {
                        onOpenSurprise(rate.surpriseId)
                    },
                )
            }
        }
        // The question of the week (l'admin, 30/11): last of the answers, so it leads the folded
        // banner only when nothing else waits; it leaves once I answered or passed.
        weeklyToAnswer?.let { question ->
            add(MyDayLine("weekly-${question.id}", "💭", stringResource(R.string.feed_label_weekly), question.text, reply, onOpenWeeklyQuestion))
        }
    }
    val todayItems = days.firstOrNull { it.date == today }?.items.orEmpty()
    val next = nextOfTheDay(days, today)
    val others = buildList {
        if (todayItems.size >= 2) {
            // « 2 choses aujourd'hui · Prochaine : Dentiste à 17 h 30 » (prototype v225): the Planning tells the rest.
            val first = todayItems.first()
            val firstWhat = dayItemWhat(first)
            val at = first.time?.let { "$firstWhat à ${formatTime(it)}" } ?: firstWhat
            add(
                MyDayLine("day", "📅", pluralStringResource(R.plurals.home_banner_today_count, todayItems.size, todayItems.size), stringResource(R.string.home_banner_today_next, at), openLabel) {
                    actions.onOpenPlanning()
                },
            )
        } else if (next != null) {
            val (date, item) = next
            val day = dayShortLabel(date, today)
            add(MyDayLine("day", dayItemEmoji(item), dayItemWhat(item), item.time?.let { "$day · ${formatTime(it)}" } ?: day, openLabel) { openDayItem(item, actions) })
        }
        // Le défi du mois (récit 35 ter): « Défi du mois : Le mois de Noël · 3 / 9 · encore 21 jours · Partager ›», all the month.
        onOpenChallenge?.let {
            if (defiLine != null) {
                add(MyDayLine("challenge", "🏆", defiLine.title, defiLine.detail, stringResource(R.string.defi_myday_share), it))
            } else {
                add(MyDayLine("challenge", "🏆", stringResource(R.string.home_banner_challenge), null, stringResource(R.string.home_banner_see), it))
            }
        }
    }
    val calm = next?.let { (date, item) ->
        stringResource(R.string.home_banner_calm_next, "${dayItemWhat(item)}, ${dayShortLabel(date, today).lowercase(Locale.FRANCE)}")
    } ?: stringResource(R.string.home_banner_calm)
    return MyDayLines(answers, others, calm)
}

@Composable
private fun dayItemWhat(item: DayItem): String =
    if (item.open is DayOpen.Birthday) stringResource(R.string.home_r1_birthday, item.what) else item.what

private fun dayItemEmoji(item: DayItem): String = when (item.open) {
    is DayOpen.Birthday -> "🎂"
    is DayOpen.Help -> "🤝"
    is DayOpen.Event -> "📅"
}

/** A thing of the frise opens its page, as its line of the day did; a birthday without envies opens the Planning. */
private fun openDayItem(item: DayItem, actions: HomeActions) {
    when (val target = item.open) {
        is DayOpen.Event -> actions.onOpenEvent(target.id)
        is DayOpen.Help -> actions.onOpenHelpRequest(target.id)
        is DayOpen.Birthday -> actions.onOpenWishes?.invoke(target.memberId) ?: actions.onOpenPlanning()
    }
}
