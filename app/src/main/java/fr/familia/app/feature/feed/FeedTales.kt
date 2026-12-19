package fr.familia.app.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.data.TaleRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.ui.LocalSay
import fr.familia.app.feature.tales.TaleRevealDialog
import fr.familia.app.feature.tales.TaleOpenTile
import fr.familia.app.feature.tales.TaleRevealedTile
import fr.familia.app.feature.tales.TaleTileActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant

/*
 * « L'histoire sans fin » dans la gazette (récit 158, maquette FIGE-v6, H à M): the story being
 * written, on top of the day it began (no J'aime nor Commenter: they would spoil the surprise), then
 * revealed, on top of the day it showed, with the foot of 19/12 on its thread « tale:id ».
 */

/** The stories of the window: the one being written with what I read of my own part, the revealed ones. */
@OptIn(ExperimentalCoroutinesApi::class)
class TaleFeedSource(private val tales: TaleRepository, private val meId: String) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        tales.observeLatest(window.limit).catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }.flatMapLatest { list ->
            val shown = talesForFeed(list, window.since)
            val open = shown.firstOrNull { !it.revealed }
            val revealed = shown.filter { it.revealed }.map { TaleRevealedFeedCard(it, tales) }
            if (open == null) {
                flowOf(revealed)
            } else {
                tales.observeMine(open.id, meId).catch { e -> if (e is CancellationException) throw e else emit(null) }.map { mine ->
                    listOf<FeedCard>(TaleOpenFeedCard(open, mine, tales)) + revealed
                }
            }
        }
}

/** The stories of the gazette: the open one always, a revealed one when it showed since [since]. */
fun talesForFeed(list: List<Tale>, since: Instant): List<Tale> =
    list.filter { tale -> if (tale.revealed) tale.revealedAt?.isBefore(since) == false else tale.startedAt != null }

/** The story being written (H, I, J, R2). */
class TaleOpenFeedCard(val tale: Tale, val mine: TaleMine?, private val tales: TaleRepository?) : FeedCard {
    override val key: String = "tale:${tale.id}"
    override val at: Instant = tale.startedAt ?: Instant.EPOCH
    // Who began it stays secret: the card counts for everyone, never as « mine ».
    override val authorId: String? = null
    override val pinRank: Int = 0

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val say = LocalSay.current
        val failed = stringResource(R.string.tale_failed)
        val scope = rememberCoroutineScope()
        var confirm by rememberSaveable { mutableStateOf(false) }
        val reveal: () -> Unit = { confirm = true }
        TaleOpenTile(
            tale = tale,
            mine = mine,
            actions = TaleTileActions(
                onWrite = { navigation.onWriteTale() },
                onReveal = reveal,
                onAdminReveal = reveal.takeIf { LocalIsOwner.current && mine?.started != true && tale.count >= Tale.MIN_TO_REVEAL },
            ),
            readOnly = context.readOnly,
        )
        if (confirm) {
            TaleRevealDialog(
                onConfirm = {
                    confirm = false
                    scope.launch {
                        try {
                            tales?.reveal(tale.id)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            say(failed)
                        }
                    }
                },
                onDismiss = { confirm = false },
            )
        }
    }
}

/** The story revealed (K, L; M in its detail): on top of the day it showed, the foot of 19/12. */
class TaleRevealedFeedCard(val tale: Tale, private val tales: TaleRepository?) : FeedCard {
    override val key: String = "tale:${tale.id}"
    override val at: Instant = tale.revealedAt ?: tale.startedAt ?: Instant.EPOCH
    override val authorId: String? = null
    override val pinRank: Int = 0
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.tale_title)

    @Composable
    override fun Content(context: FeedContext) {
        val detail = LocalFeedCardDetail.current
        val inDetail = detail == null
        val say = LocalSay.current
        val failed = stringResource(R.string.tale_failed)
        val scope = rememberCoroutineScope()
        val hide: ((Int) -> Unit)? = if (LocalIsOwner.current && !context.readOnly && tales != null) {
            { index ->
                scope.launch {
                    try {
                        tales.hide(tale.id, index)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        say(failed)
                    }
                }
            }
        } else {
            null
        }
        TaleRevealedTile(
            tale = tale,
            members = context.family.members,
            today = context.today,
            inDetail = inDetail,
            onReadAll = detail,
            onHide = hide,
        ) { FeedCardSocial(detail) }
    }
}
