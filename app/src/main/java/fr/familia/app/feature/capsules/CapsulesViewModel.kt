package fr.familia.app.feature.capsules

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.CapsuleReadMarks
import fr.familia.app.core.data.CapsuleRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.Reloads
import fr.familia.app.core.data.openedCapsuleOrder
import fr.familia.app.core.data.sealedCapsuleOrder
import fr.familia.app.core.model.Capsule
import fr.familia.app.core.model.Family
import fr.familia.app.feature.trips.firstNames
import fr.familia.app.feature.trips.joinNames
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** A capsule of a list, with its recipients by first name (« Noé et Lou »), and whether one wrote it. */
data class CapsuleRow(val capsule: Capsule, val recipients: String, val isMine: Boolean)

sealed interface CapsulesUiState {
    data object Loading : CapsulesUiState
    data object Failed : CapsulesUiState

    /**
     * [toRead]: opened for me and not opened from its envelope yet (récit 132); [sealed]: mine, still
     * closed; [opened]: the others opened for me, or written by me and opened.
     */
    data class Ready(val opened: List<CapsuleRow>, val sealed: List<CapsuleRow>, val toRead: List<CapsuleRow> = emptyList()) : CapsulesUiState {
        val isEmpty: Boolean get() = opened.isEmpty() && sealed.isEmpty() && toRead.isEmpty()
    }
}

/** Opened for me by someone else, and not opened from its envelope on this phone ([read] null: all read). */
internal fun isToRead(capsule: Capsule, me: String, read: Set<String>?): Boolean =
    read != null && capsule.authorId != me && me in capsule.openedFor && capsule.id !in read

internal fun capsuleRow(capsule: Capsule, family: Family, me: String) =
    CapsuleRow(capsule, joinNames(firstNames(capsule.recipientIds, family)), capsule.authorId == me)

/**
 * « Capsules temporelles » (PRD, récits 39 et 132): « À lire », mine still sealed, then « Déjà
 * ouvertes ». Without [readMarks] (tests, previews), every opened capsule counts as read.
 */
class CapsulesViewModel(
    capsules: CapsuleRepository?,
    members: MemberRepository?,
    currentMemberId: String,
    readMarks: CapsuleReadMarks? = null,
) : ViewModel() {

    private val reloads = Reloads()

    /** « Réessayer », or the network is back: a failed read is over, so this starts a new one. */
    fun retry() = reloads.again()

    val uiState: StateFlow<CapsulesUiState> =
        if (capsules == null || members == null) {
            MutableStateFlow(CapsulesUiState.Ready(emptyList(), emptyList())) // Firebase not configured (previews).
        } else {
            reloads.states<CapsulesUiState>(CapsulesUiState.Loading) {
                combine(
                    capsules.observeWrittenBy(currentMemberId),
                    capsules.observeOpenedFor(currentMemberId),
                    members.observeFamily(),
                    readMarks?.read ?: flowOf(null),
                ) { mine, forMe, family, read ->
                    // A capsule one wrote for oneself shows once.
                    val opened = (forMe + mine.filter { it.isOpened }).distinctBy { it.id }.sortedWith(openedCapsuleOrder)
                    val (toRead, seen) = opened.partition { isToRead(it, currentMemberId, read) }
                    val ready: CapsulesUiState = CapsulesUiState.Ready(
                        opened = seen.map { capsuleRow(it, family, currentMemberId) },
                        sealed = mine.filterNot { it.isOpened }.sortedWith(sealedCapsuleOrder).map { capsuleRow(it, family, currentMemberId) },
                        toRead = toRead.map { capsuleRow(it, family, currentMemberId) },
                    )
                    ready
                }
                    .catch { e -> if (e is CancellationException) throw e else emit(CapsulesUiState.Failed) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CapsulesUiState.Loading)
        }
}

sealed interface CapsuleDetailUiState {
    data object Loading : CapsuleDetailUiState

    /** Removed meanwhile, or not readable (still sealed for someone else). */
    data object Missing : CapsuleDetailUiState

    /** Not read (no network, a server error): it may well still be there. */
    data object Error : CapsuleDetailUiState

    /** [envelope]: opened for me, not opened from its envelope yet (récit 132): the envelope shows first. */
    data class Ready(val row: CapsuleRow, val removeFailed: Boolean = false, val envelope: Boolean = false) : CapsuleDetailUiState

    data object Removed : CapsuleDetailUiState
}

/** One capsule. Its author reads it at any time and may remove it; the recipients once opened. */
class CapsuleDetailViewModel(
    private val capsules: CapsuleRepository?,
    members: MemberRepository?,
    private val currentMemberId: String,
    private val capsuleId: String,
    private val writeTimeoutMillis: Long = 4_000,
    private val readMarks: CapsuleReadMarks? = null,
) : ViewModel() {

    private val removal = MutableStateFlow<Boolean?>(null) // null: nothing asked; true: removed; false: failed.

    private val reloads = Reloads()

    /** « Réessayer », or the network is back: a failed read is over, so this starts a new one. */
    fun retry() = reloads.again()

    val uiState: StateFlow<CapsuleDetailUiState> =
        if (capsules == null || members == null) {
            MutableStateFlow(CapsuleDetailUiState.Missing)
        } else {
            reloads.states<CapsuleDetailUiState>(CapsuleDetailUiState.Loading) {
                combine(capsules.observeCapsule(capsuleId), members.observeFamily(), removal, readMarks?.read ?: flowOf(null)) { capsule, family, removed, read ->
                    val state: CapsuleDetailUiState = when {
                        removed == true -> CapsuleDetailUiState.Removed
                        capsule == null -> CapsuleDetailUiState.Missing
                        // The rules already hide it; this keeps a sealed one closed if a cache still holds it.
                        capsule.authorId != currentMemberId && currentMemberId !in capsule.openedFor -> CapsuleDetailUiState.Missing
                        else -> CapsuleDetailUiState.Ready(capsuleRow(capsule, family, currentMemberId), removed == false, envelope = isToRead(capsule, currentMemberId, read))
                    }
                    state
                }
                    .catch { e -> if (e is CancellationException) throw e else emit(CapsuleDetailUiState.Error) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CapsuleDetailUiState.Loading)
        }

    /** « Ouvrir la capsule »: the envelope opens, and the capsule leaves « À lire ». */
    fun openEnvelope() {
        readMarks?.markRead(capsuleId)
    }

    /** Removes the capsule and its photos, after the screen asked for confirmation. Its author only, while sealed. */
    fun remove() {
        val repo = capsules ?: return
        val ready = uiState.value as? CapsuleDetailUiState.Ready ?: return
        if (!ready.row.isMine || ready.row.capsule.isOpened) return
        viewModelScope.launch {
            removal.value = try {
                // Offline, the removal waits in Firestore and is sent later.
                withTimeoutOrNull(writeTimeoutMillis) { repo.deleteCapsule(capsuleId) }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
        }
    }
}
