package fr.familia.app.feature.feed

import fr.familia.app.core.data.gazetteThreadId
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.WeeklyQuestionRepository
import fr.familia.app.core.model.WeeklyAnswer
import fr.familia.app.core.model.WeeklyQuestion
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.KinAvatar
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant

/**
 * « Question de la semaine » (récit 67): the questions published in the window, with their number
 * of answers. « Répondre » until I answered or passed, then « Voir les réponses ». Two questions at
 * most: one a week, and the window is two weeks.
 */
class WeeklyFeedSource(private val questions: WeeklyQuestionRepository, private val meId: String) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        questions.observeLatest(2 * window.pages).map { list -> weeklyForFeed(list, window.since).map { WeeklyFeedCard(it, questions, meId) } }
}

/** The questions of the fil: published since [since]. */
fun weeklyForFeed(list: List<WeeklyQuestion>, since: Instant): List<WeeklyQuestion> = list.filter { !it.publishedAt.isBefore(since) }

/**
 * What the card shows of the answers: who answered, the latest first, and the latest answer with a
 * text. « Passer » is not an answer (récit 37): never shown, never counted.
 */
data class WeeklyPreview(val answerers: List<WeeklyAnswer>, val last: WeeklyAnswer?)

fun weeklyPreview(answers: List<WeeklyAnswer>): WeeklyPreview {
    val real = answers
        .filter { !it.skipped && !it.text.isNullOrBlank() }
        .sortedByDescending { it.updatedAt ?: Instant.EPOCH }
    return WeeklyPreview(real, real.firstOrNull())
}

/** The avatars of the stack (36 dp), then « +2 » for the others. */
const val WEEKLY_AVATARS_SHOWN = 3

/** Version B « verre crème » (spec du 30/11): the cream glass, the coral strip, the pills of the bar. */
private val WeeklyCream = FeedCream(background = Color(0xF0FFF8EC), strip = Color(0xFFE8A98C), pill = Color(0xFFFBF4EA))
private val WeeklyTitle = Color(0xFFB5481F)
private val WeeklyCountBackground = Color(0xFFFBE3D6)
private val WeeklyInk = Color(0xFF3A2A1A)

class WeeklyFeedCard(
    val question: WeeklyQuestion,
    private val questions: WeeklyQuestionRepository?,
    private val meId: String,
) : FeedCard {
    override val key: String = "weekly:${question.id}"

    /** J'aime and comments on its thread (récit 115). */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_weekly)
    override val at: Instant = question.publishedAt

    /** Familia asks it: it counts in the badge for everyone. */
    override val authorId: String? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        // Mine (answered or passed), and the others' answers once the rules allow them: after mine,
        // or from revealAt. Before that, the count alone, no name (récit 37).
        val state = remember(question.id, questions) {
            val repo = questions ?: return@remember flowOf(WeeklyCardState(false, WeeklyPreview(emptyList(), null)))
            repo.observeMyAnswer(question.id, meId).catch { emit(null) }.flatMapLatest { mine ->
                val canSee = mine != null || question.isRevealed(Instant.now())
                val answers = if (canSee) repo.observeAnswers(question.id).catch { emit(emptyList()) } else flowOf(emptyList())
                answers.map { WeeklyCardState(mine != null, weeklyPreview(it)) }
            }
        }.collectAsStateWithLifecycle(initialValue = WeeklyCardState(false, WeeklyPreview(emptyList(), null)))
        val shown by state
        val done = shown.answered
        val count = pluralStringResource(R.plurals.weekly_answer_count, question.answerCount, question.answerCount)
        FeedCardShell(tone = FeedTone.Peach, onOpen = navigation.onOpenWeeklyQuestion, cream = WeeklyCream) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // « QUESTION DE LA SEMAINE » and the count, on one line.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.feed_label_weekly).uppercase(),
                        color = WeeklyTitle,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Text(
                        count,
                        color = WeeklyTitle,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(WeeklyCountBackground)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Text(
                    question.text,
                    color = WeeklyInk,
                    fontSize = 21.sp,
                    lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                val preview = shown.preview
                if (preview.answerers.isNotEmpty()) {
                    WeeklyAnswerers(preview.answerers, count)
                }
                preview.last?.let { WeeklyLastAnswer(it) }
                if (!context.readOnly || done) {
                    val label = if (done || context.readOnly) {
                        stringResource(R.string.weekly_see_answers)
                    } else {
                        "✎ " + stringResource(R.string.feed_weekly_answer)
                    }
                    FormSubmitButton(text = label, onClick = navigation.onOpenWeeklyQuestion)
                }
            }
        }
    }
}

private data class WeeklyCardState(val answered: Boolean, val preview: WeeklyPreview)

/** The stack of avatars (36 dp, overlapping), « +2 » for the others, then « 5 réponses ». */
@Composable
private fun WeeklyAnswerers(answerers: List<WeeklyAnswer>, count: String) {
    val shown = answerers.take(WEEKLY_AVATARS_SHOWN)
    val more = answerers.size - shown.size
    val names = answerers.joinToString(", ") { it.memberName }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "$count : $names" },
    ) {
        Box {
            shown.forEachIndexed { index, answer ->
                KinAvatar(
                    answer.memberId,
                    answer.memberName,
                    size = 36.dp,
                    modifier = Modifier.offset(x = (index * 26).dp).border(2.dp, Color.White, CircleShape),
                )
            }
            if (more > 0) {
                Box(
                    Modifier
                        .offset(x = (shown.size * 26).dp)
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(WeeklyCountBackground)
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Text("+$more", color = WeeklyTitle, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
            // The room the offsets take.
            Box(Modifier.size(width = (((shown.size + if (more > 0) 1 else 0) - 1) * 26 + 36).dp, height = 36.dp))
        }
        Text(count, color = WeeklyInk, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
    }
}

/** « Prénom · sa réponse », the latest one, in a white frame. */
@Composable
private fun WeeklyLastAnswer(answer: WeeklyAnswer) {
    Text(
        buildAnnotatedString {
            pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
            append(answer.memberName)
            pop()
            append(" · ")
            append(answer.text.orEmpty().replace(Regex("\\s+"), " "))
        },
        color = WeeklyInk,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    )
}
