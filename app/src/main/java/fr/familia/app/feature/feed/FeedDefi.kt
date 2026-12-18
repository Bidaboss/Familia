package fr.familia.app.feature.feed

import androidx.compose.ui.text.style.TextOverflow
import fr.familia.app.core.ui.isLargeText
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.DefiRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.defiMembers
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.KinAvatar
import fr.familia.app.core.ui.LocalMemberPhotos
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * « Le défi du mois » (récit 35 ter, carte-defi-v2.png, « Le ticket joyeux »): one card, the défi of
 * this month once the server launched it, dated from its launch and on top of its day. It goes
 * when the month ends. Who took part shows as dots; never a ranking nor a count per person.
 */
class DefiFeedSource(
    private val defis: DefiRepository,
    private val meId: String,
    private val month: YearMonth = YearMonth.now(ZoneId.of("Europe/Paris")),
) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        defis.observeDefi(month).catch { emit(null) }.map { defi ->
            if (defi == null || defi.ended) emptyList() else listOf(DefiFeedCard(defi, defis, meId))
        }
}

/** The 1st at 9 h in Paris, when the server did not say. */
private fun launchOf(month: YearMonth): Instant = month.atDay(1).atTime(9, 0).atZone(ZoneId.of("Europe/Paris")).toInstant()

/** The ticket's cream body, its ink and the yellow label. */

class DefiFeedCard(
    val defi: MonthDefi,
    private val defis: DefiRepository?,
    private val meId: String,
) : FeedCard {
    override val key: String = "defi:${defi.month}"
    override val at: Instant = defi.startedAt ?: launchOf(defi.month)
    override val authorId: String? = null
    override val pinRank: Int = 0

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val shares by remember(defi.month, meId, defis) {
            defis?.observeMyShares(meId, defi.month)?.catch { emit(0) } ?: flowOf(0)
        }.collectAsStateWithLifecycle(initialValue = 0)
        DefiTicket(
            defi = defi,
            members = defiMembers(context.family),
            today = context.today,
            myShares = shares,
            onOpen = navigation.onOpenDefi,
            onShare = if (context.readOnly) null else navigation.onShareDefi,
        )
    }
}

/** « de décembre », « d'avril ». */
fun ofMonthName(month: YearMonth): String {
    val name = month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRENCH)
    return if (name.first() in "aeiouéèh") "d'$name" else "de $name"
}

/**
 * The « ticket » v2 (spec-tuiles-gazette-v2 §4, §5, §9): the blue light band « Défi du mois », the
 * month in yellow and the emoji of the défi; the cream body with its title in serif, its sentence,
 * the blue bar of who took part and « 3 / 9 ont participé · encore 21 jours »; the foot
 * « ✅ Je relève le défi › ». Stateless.
 */
@Composable
fun DefiTicket(
    defi: MonthDefi,
    members: List<Member>,
    today: LocalDate,
    myShares: Int,
    onOpen: (() -> Unit)?,
    onShare: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val action = if (myShares > 0) stringResource(R.string.defi_card_share_another) else defi.draft.button
    GazetteAutoTile(
        title = stringResource(R.string.defi_card_title),
        label = if (defi.isNew(today)) stringResource(R.string.defi_card_new_label) else gazetteMonthLabel(defi.month),
        emoji = defi.draft.emoji,
        band = GazetteBand.Auto,
        action = onShare?.let { "✅ $action" },
        onAction = onShare,
        onOpen = onOpen,
        modifier = modifier,
    ) {
        val palette = LocalGazettePalette.current
        Text(defi.draft.title, style = GazettePostStyle.copy(fontSize = 19.sp, lineHeight = 25.sp), modifier = Modifier.semantics { heading() })
        if (defi.draft.sentence.isNotBlank()) {
            Text(
                defi.draft.sentence,
                color = palette.softText,
                fontSize = FamSize.Text,
                lineHeight = 20.sp,
                fontWeight = FontWeight.SemiBold,
                // Never cut flat: « … » at the end, and room for the whole rule in large text (AUDIT-25, CAD-08).
                maxLines = if (isLargeText()) 6 else 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        val took = defi.took(members)
        val takenNames = members.filter { it.id in defi.participantIds }.joinToString(", ") { it.firstName }
        val count = pluralStringResource(R.plurals.defi_card_took, took, took, members.size)
        GazetteProgress(
            if (members.isEmpty()) 0f else took.toFloat() / members.size,
            Modifier.padding(top = 10.dp).clearAndSetSemantics { contentDescription = if (takenNames.isEmpty()) count else "$count : $takenNames" },
        )
        val days = defi.daysLeft(today)
        val left = if (days <= 1) stringResource(R.string.defi_card_last_day) else pluralStringResource(R.plurals.defi_card_days_left, days, days)
        Text("$count · $left", color = palette.softText, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
        if (myShares > 0) {
            Text(
                pluralStringResource(R.plurals.defi_card_my_shares, myShares, myShares),
                color = palette.link,
                fontSize = FamSize.Text,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}
