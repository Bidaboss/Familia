package fr.familia.app.feature.trips.map

import android.content.Context
import fr.familia.app.core.crash.CrashCatcher
import fr.familia.app.core.crash.PendingCrashStore
import fr.familia.app.core.crash.pendingCrash
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * The journal of the map of a trip (retour d'essai du 01/12: « Satellite » still showed the plan).
 * What the map was asked and what it did, with the time of each line: the look and the 3D of the
 * settings, the style asked and the style loaded, the pitch of the camera, the errors of Mapbox
 * (tiles, imagery, style) and the failures of loadStyle. Only technical lines: never a name, a
 * place or a token (the errors go through [mapErrorLine], which hides it).
 */
class MapJournalLines(private val max: Int = MAX_LINES) {
    private val lines = ArrayDeque<String>()

    /** Adds « 23:34:05 text », the oldest line going once there are [max]. */
    fun add(time: LocalTime, text: String) {
        lines.addLast("${time.format(TIME)} ${text.take(LINE_MAX)}")
        while (lines.size > max) lines.removeFirst()
    }

    val size: Int get() = lines.size

    /**
     * Whether something went wrong worth a report: a refused tile (429), a saturated imagery, a style
     * that is not the setting, a failure, a refused layer. A map that only lost the network for a
     * moment says nothing (l'admin, 02/12): its journal does not go to « Plantages ».
     */
    fun hasProblem(): Boolean = lines.any { line ->
        PROBLEM_MARKS.any { it in line } || ("erreur Mapbox" in line && !isNetworkLoss(line))
    }

    /** The journal for « Plantages », its first line saying what it is, within what a report holds. */
    fun report(where: String): String {
        val text = (listOf("Journal de la carte ${where.ifBlank { "?" }}") + lines).joinToString("\n")
        // Too long: the oldest lines go first, the last ones say what happened.
        return if (text.length <= REPORT_MAX) text else "…" + text.takeLast(REPORT_MAX - 1)
    }

    fun clear() = lines.clear()

    companion object {
        private val PROBLEM_MARKS = listOf("429", "saturée", "différent", "échoué", "abandon", "refusées", "Esri refusée")
        const val MAX_LINES = 60
        const val LINE_MAX = 110

        /** The trace of a report holds 8 000 characters at most (rules of crashReports). */
        const val REPORT_MAX = 7_500
        private val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")
    }
}

/** The short name of a style for the journal: « satellite-streets-v12 », or « aucun ». */
internal fun styleName(uri: String?): String = uri?.substringAfterLast('/')?.ifBlank { null } ?: "aucun"

/** The journal of the map as it opens on a screen, sent to « Plantages » when the map closes. */
object MapJournal {
    /**
     * Only for the admin (set by the app once the member is known): the journal is there to find why
     * a map does not show as asked, and the other phones of the family would only fill « Plantages ».
     */
    @Volatile var enabled: Boolean = false

    private val journal = MapJournalLines()

    fun note(text: String) {
        if (!enabled) return
        synchronized(journal) { journal.add(LocalTime.now(), text) }
        android.util.Log.i("MapJournal", text)
    }

    /** A new map opens: its journal starts again. */
    fun start(text: String) {
        if (!enabled) return
        synchronized(journal) { journal.clear() }
        note(text)
    }

    /**
     * The map closes: its journal goes with the crashes kept on the phone, and reaches « Plantages »
     * at the next launch of the app. Each opening of the map is one report.
     */
    fun send(context: Context, where: String = CrashCatcher.screen) {
        if (!enabled) return
        val text = synchronized(journal) {
            if (journal.size == 0) return
            val problem = journal.hasProblem()
            // A journal with no problem is not sent: it would only fill « Plantages ».
            journal.report(where).takeIf { problem }.also { journal.clear() } ?: return
        }
        runCatching {
            val crash = pendingCrash(MapJournalReport(), "Journal carte ${where.ifBlank { "?" }}".take(80), System.currentTimeMillis())
            PendingCrashStore(context.applicationContext).add(crash.copy(trace = text))
        }
    }
}

/** The kind of the report of [MapJournal] in « Plantages »: not an error, the journal of a map. */
class MapJournalReport : Exception()
