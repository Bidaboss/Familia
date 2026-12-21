package fr.familia.app.core.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.edit
import fr.familia.app.R
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.launch

/**
 * Ne plus perdre une saisie (audit global du 21/12, AUDIT-35). A form being filled ([dirty]) is
 * never closed by a touch beside it, a swipe or Retour without a question: « Abandonner ? »
 * (Abandonner / Continuer). Use it from a screen, a window ([FamConfirmDialog] with `dirty`) or a
 * sheet ([rememberGuardedSheet]):
 *
 * ```
 * val guard = rememberLeaveGuard(dirty = text.isNotBlank(), onLeave = onDismiss)
 * IconButton(onClick = guard::leave) { … }   // the ✕ or the arrow asks too
 * ```
 *
 * While [dirty], the form is counted in [UnsavedWork]: the silent update waits (REG-101).
 */
@Stable
class LeaveGuard internal constructor(private val askingState: MutableState<Boolean>) {
    @Volatile
    internal var dirty = false
    internal var asking: Boolean
        get() = askingState.value
        set(value) { askingState.value = value }
    internal var onLeave: () -> Unit = {}

    /** The ✕, the arrow or Retour: asks first when something was typed, else leaves at once. */
    fun leave() {
        if (dirty) asking = true else onLeave()
    }
}

/**
 * The guard of a form: Retour asks while [dirty] (a [BackHandler]), [LeaveGuard.leave] for the ✕ or
 * the arrow, and the window « Abandonner ? » when needed. [title], [body], [discard] and [keep] name
 * what would be lost when the default words do not fit (« Jeter cette note ? »).
 */
@Composable
fun rememberLeaveGuard(
    dirty: Boolean,
    onLeave: () -> Unit,
    title: String = stringResource(R.string.leave_guard_title),
    body: String? = stringResource(R.string.leave_guard_body),
    discard: String = stringResource(R.string.leave_guard_discard),
    keep: String = stringResource(R.string.leave_guard_keep),
    /** False when the form lives in a window or a sheet, which get Retour themselves. */
    handleBack: Boolean = true,
): LeaveGuard {
    // Kept across a rotation: the question is still on screen after it.
    val asking = rememberSaveable { mutableStateOf(false) }
    val guard = remember(asking) { LeaveGuard(asking) }
    guard.dirty = dirty
    guard.onLeave = onLeave
    UnsavedWork.Track(dirty)
    BackHandler(enabled = handleBack && dirty) { guard.asking = true }
    LaunchedEffect(dirty) { if (!dirty) guard.asking = false }
    // Saved or emptied meanwhile: nothing to ask any more.
    if (guard.asking && dirty) {
        ConfirmWindow(
            title = title,
            confirm = discard,
            onConfirm = { guard.asking = false; onLeave() },
            onDismiss = { guard.asking = false },
            body = body,
            dismiss = keep,
            danger = true,
            confirmEnabled = true,
            filled = false,
            content = null,
        )
    }
    return guard
}

/** The state of a bottom sheet holding a form, and what to give its `onDismissRequest`. See [rememberGuardedSheet]. */
@OptIn(ExperimentalMaterial3Api::class)
class GuardedSheet internal constructor(val state: SheetState, val onDismissRequest: () -> Unit)

/**
 * A bottom sheet that holds a form: while [guard] is dirty, neither a touch on the dimmed screen,
 * nor a swipe down, nor Retour closes it; it stays (or comes back up) and asks « Abandonner ? »
 * (CAD-26 and the sheets of the app). Otherwise it closes through the guard's `onLeave`.
 *
 * ```
 * val guard = rememberLeaveGuard(dirty, onLeave = onDismiss, handleBack = false)
 * val sheet = rememberGuardedSheet(guard)
 * ModalBottomSheet(onDismissRequest = sheet.onDismissRequest, sheetState = sheet.state) { … }
 * ```
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberGuardedSheet(guard: LeaveGuard, skipPartiallyExpanded: Boolean = true): GuardedSheet {
    val current by rememberUpdatedState(guard)
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartiallyExpanded) { target ->
        // A swipe down or a touch on the dimmed screen: refused while something is typed.
        if (target == SheetValue.Hidden && current.dirty) {
            current.asking = true
            false
        } else {
            true
        }
    }
    val scope = rememberCoroutineScope()
    return remember(state, scope) {
        GuardedSheet(state) {
            // Retour may have hidden the sheet already: it comes back up under the question.
            if (current.dirty) {
                current.asking = true
                scope.launch { state.show() }
            } else {
                current.onLeave()
            }
        }
    }
}

/**
 * The forms being filled right now, for the silent update (REG-101): it never installs while one is
 * open, even when Android stopped the app meanwhile (the mark is kept on the phone, and dropped when
 * the screens of the app open again or after [STALE_AFTER_MS]).
 */
object UnsavedWork {
    private const val PREFS = "familia"
    private const val SINCE_KEY = "unsavedWorkSince"

    /** A mark older than this is forgotten: the form was left long ago, the update may go. */
    const val STALE_AFTER_MS = 12L * 60 * 60 * 1000

    private val open = AtomicInteger(0)

    @Volatile
    private var context: Context? = null

    /**
     * Called once by the application: the mark is written on the phone from then on. Not cleared
     * here: the install itself starts the application in the background, the mark must still hold.
     */
    fun init(appContext: Context) {
        context = appContext.applicationContext
    }

    /** The screens of the app open: no form is open yet, a restored one marks itself again. */
    fun screensOpened() {
        if (open.get() == 0) write(0L)
    }

    /** How many forms hold something typed right now. */
    val count: Int get() = open.get()

    /** True while a form holds something typed (here, or before Android stopped the app). */
    fun active(appContext: Context, now: Long = System.currentTimeMillis()): Boolean {
        if (open.get() > 0) return true
        val since = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(SINCE_KEY, 0L)
        return markHolds(since, now)
    }

    internal fun markHolds(since: Long, now: Long): Boolean = since > 0L && now - since in 0 until STALE_AFTER_MS

    internal fun opened() {
        if (open.incrementAndGet() == 1) write(System.currentTimeMillis())
    }

    internal fun closed() {
        if (open.decrementAndGet() <= 0) {
            open.set(0)
            write(0L)
        }
    }

    private fun write(since: Long) {
        context?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit { putLong(SINCE_KEY, since) }
    }

    /** Counts this form while [dirty]. Called by [rememberLeaveGuard]; the screens with their own question call it too. */
    @Composable
    fun Track(dirty: Boolean) {
        DisposableEffect(dirty) {
            if (dirty) opened()
            onDispose { if (dirty) closed() }
        }
    }
}
