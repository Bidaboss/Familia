package fr.familia.app.feature.feed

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
import androidx.compose.foundation.shape.RoundedCornerShape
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
private val TicketCream = Color(0xFFFFF8EC)
private val TicketInk = Color(0xFF3A2A1A)
private val TicketSoft = Color(0xFF6B5A48)
private val TicketLabel = Color(0xFFFFD84D)
private val DotGrey = Color(0xFFE6DED3)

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
 * The ticket: a band of the month's dark gradient (round confetti, the yellow label, the white
 * title with a shadow, the big emoji in its corner, never over the text), then the cream body: the
 * sentence, a dot per member with the app (framed: took part, grey: not yet), « 3 / 9 ont
 * participé · encore 21 jours » and the button of the month's color. Stateless.
 */
@OptIn(ExperimentalLayoutApi::class)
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
    val color = defi.draft.color
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(TicketCream)
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier),
    ) {
        // The band.
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 132.dp)
                .background(Brush.linearGradient(listOf(color.top, color.bottom)))
                .drawBehind {
                    val dot = Color.White.copy(alpha = 0.16f)
                    drawCircle(dot, radius = 18.dp.toPx(), center = Offset(size.width * 0.62f, 22.dp.toPx()))
                    drawCircle(dot, radius = 11.dp.toPx(), center = Offset(size.width * 0.34f, size.height * 0.8f))
                    drawCircle(dot, radius = 26.dp.toPx(), center = Offset(4.dp.toPx(), 6.dp.toPx()))
                },
        ) {
            Text(
                defi.draft.emoji,
                fontSize = 64.sp,
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 8.dp).clearAndSetSemantics { },
            )
            Column(Modifier.padding(start = 18.dp, top = 16.dp, bottom = 16.dp, end = 96.dp)) {
                Text(
                    if (defi.isNew(today)) stringResource(R.string.defi_card_new) else stringResource(R.string.defi_card_of_month, ofMonthName(defi.month)),
                    color = TicketInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier
                        .rotate(-3f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(TicketLabel)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
                Text(
                    defi.draft.title,
                    color = Color.White,
                    style = TextStyle(
                        fontSize = 26.sp,
                        lineHeight = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        shadow = Shadow(Color.Black.copy(alpha = 0.35f), Offset(0f, 3f), 6f),
                    ),
                    modifier = Modifier.padding(top = 10.dp).widthIn(max = 220.dp).semantics { heading() },
                )
            }
        }
        // The body.
        Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (defi.draft.sentence.isNotBlank()) {
                Text(defi.draft.sentence, color = TicketInk, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, maxLines = 3)
            }
            val took = defi.took(members)
            val takenNames = members.filter { it.id in defi.participantIds }.joinToString(", ") { it.firstName }
            val count = stringResource(R.string.defi_card_took, took, members.size)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.clearAndSetSemantics { contentDescription = if (takenNames.isEmpty()) count else "$count : $takenNames" },
            ) {
                members.forEach { m -> DefiDot(m, m.id in defi.participantIds) }
            }
            val days = defi.daysLeft(today)
            val left = if (days <= 1) stringResource(R.string.defi_card_last_day) else pluralStringResource(R.plurals.defi_card_days_left, days, days)
            Text("$count · $left", color = TicketSoft, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (myShares > 0) {
                Text(
                    pluralStringResource(R.plurals.defi_card_my_shares, myShares, myShares),
                    color = color.bottom,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
            if (onShare != null) {
                Button(
                    onClick = onShare,
                    shape = RoundedCornerShape(28.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = color.top, contentColor = Color.White),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        if (myShares > 0) stringResource(R.string.defi_card_share_another) else defi.draft.button,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

/**
 * A member: their photo (or initial, through KinAvatar) framed in white when they took part; when
 * not yet, the same photo in grey and faded, or a grey initial without a photo (retour de l'admin, 1/12).
 */
@Composable
private fun DefiDot(member: Member, took: Boolean) {
    if (took) {
        KinAvatar(member.id, member.firstName, size = 30.dp, modifier = Modifier.border(2.dp, Color.White, CircleShape))
        return
    }
    val photo = LocalMemberPhotos.current[member.id]
    if (photo != null) {
        Image(
            bitmap = photo,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }),
            alpha = 0.55f,
            modifier = Modifier.size(30.dp).clip(CircleShape).background(DotGrey),
        )
    } else {
        Box(Modifier.size(30.dp).clip(CircleShape).background(DotGrey), contentAlignment = Alignment.Center) {
            Text(member.firstName.take(1).uppercase(), color = TicketSoft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}
