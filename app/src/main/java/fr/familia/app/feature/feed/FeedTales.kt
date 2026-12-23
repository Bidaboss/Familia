package fr.familia.app.feature.feed

import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import fr.familia.app.feature.tales.TaleBringBack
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
import fr.familia.app.core.model.writesTaleFor
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.ui.LocalSay
import androidx.compose.ui.res.pluralStringResource
import fr.familia.app.feature.tales.TaleSkipDialog
import fr.familia.app.feature.tales.TaleOpenTile
import fr.familia.app.feature.tales.TaleRevealedTile
import fr.familia.app.feature.tales.TaleTileActions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.Instant

/*
 * « L'histoire sans fin » dans la gazette (récit 158, maquette FIGE-v6, H à M): the story being
 * written, on top of the day of its last sentence (no J'aime nor Commenter: they would spoil the
 * surprise), then revealed, on top of the day it showed, with the foot of 19/12 on its thread
 * « tale:id ».
 */

/** The stories of the window: the one being written with what I read of my own part, the revealed ones. */
@OptIn(ExperimentalCoroutinesApi::class)
class TaleFeedSource(private val tales: TaleRepository, private val meId: String) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> = combine(
        current(window),
        tales.observeSouvenirs(window.since).catch { e -> if (e is CancellationException) throw e else emit(emptyList()) },
    ) { cards, souvenirs -> cards + souvenirs.map { TaleSouvenirFeedCard(it, tales) } }

    private fun current(window: FeedWindow): Flow<List<FeedCard>> =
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

/** The story being written (H, I, J, R2): back on top of the gazette at each new sentence (l'admin, 23/12). */
class TaleOpenFeedCard(val tale: Tale, val mine: TaleMine?, private val tales: TaleRepository?) : FeedCard {
    override val key: String = "tale:${tale.id}"
    override val at: Instant = tale.movedAt ?: Instant.EPOCH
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
        TaleOpenTile(
            tale = tale,
            mine = mine,
            actions = TaleTileActions(
                onWrite = { navigation.onWriteTale() },
                // The admin principal alone, from 2 sentences, even when they began it (FIN-5).
                onSkipToEnd = { confirm = true }.takeIf { LocalIsOwner.current && tale.count >= Tale.MIN_TO_REVEAL },
            ),
            readOnly = context.readOnly,
            kids = context.family.members.filter { writesTaleFor(context.me, it) },
            today = context.today,
        )
        if (confirm) {
            TaleSkipDialog(
                onConfirm = {
                    confirm = false
                    scope.launch {
                        try {
                            tales?.skipToEnd(tale.id)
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

/**
 * A story put back in the gazette (X, récit 158 bis): the green band of the memories, the date it
 * first showed, « Souvenir remis par Camille · 9 phrases, 6 auteurs », its 3 first sentences, then
 * « Relire toute l'histoire ». The same reactions and comments as the story (one thread per story).
 */
class TaleSouvenirFeedCard(val tale: Tale, private val tales: TaleRepository?) : FeedCard {
    override val key: String = "taleSouvenir:${tale.id}"
    override val at: Instant = tale.souvenirAt ?: tale.revealedAt ?: Instant.EPOCH
    override val authorId: String? = null
    override val pinRank: Int = 0
    override val social: FeedSocial = FeedSocial(gazetteThreadId("tale:${tale.id}"), title = R.string.tale_title)

    @Composable
    override fun Content(context: FeedContext) {
        val detail = LocalFeedCardDetail.current
        val sentences = pluralStringResource(R.plurals.tale_sentences, tale.count, tale.count)
        val authors = pluralStringResource(R.plurals.tale_authors, tale.authorCount, tale.authorCount)
        TaleRevealedTile(
            tale = tale,
            members = context.family.members,
            today = context.today,
            inDetail = detail == null,
            onReadAll = detail,
            band = GazetteBand.Memory,
            intro = stringResource(R.string.tale_souvenir_intro, tale.souvenirByName, sentences, authors),
            shownMax = TALE_SOUVENIR_LINES,
            readAllLabel = stringResource(R.string.tale_souvenir_read_all),
        ) { FeedCardSocial(detail) }
    }
}

/** The sentences of a souvenir in the gazette before « Relire toute l'histoire ». */
const val TALE_SOUVENIR_LINES = 3

/**
 * A past story read again from the menu (W): every sentence, the authors at a touch and « Montrer
 * tous les auteurs », then « ↻ Remettre dans la gazette » for who began it and the admin principal,
 * once per story; afterwards a line says when. Drawn inside the detail of the gazette, so the foot
 * J'aime / Commenter and the comments are the story's own.
 */
class TaleArchiveFeedCard(val tale: Tale, private val tales: TaleRepository?, private val canBringBack: Boolean) : FeedCard {
    override val key: String = "taleArchive:${tale.id}"
    override val at: Instant = tale.revealedAt ?: tale.startedAt ?: Instant.EPOCH
    override val authorId: String? = null
    override val social: FeedSocial = FeedSocial(gazetteThreadId("tale:${tale.id}"), title = R.string.tale_title)

    @Composable
    override fun Content(context: FeedContext) {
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
        val sentences = pluralStringResource(R.plurals.tale_sentences, tale.count, tale.count)
        val authors = pluralStringResource(R.plurals.tale_authors, tale.authorCount, tale.authorCount)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            TaleRevealedTile(
                tale = tale,
                members = context.family.members,
                today = context.today,
                inDetail = true,
                onReadAll = null,
                onHide = hide,
                intro = stringResource(R.string.tale_archive_intro, sentences, authors),
            )
            TaleBringBack(tale, canBringBack && !context.readOnly && tales != null) {
                scope.launch {
                    try {
                        tales?.bringBack(tale.id)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        say(failed)
                    }
                }
            }
        }
    }
}
